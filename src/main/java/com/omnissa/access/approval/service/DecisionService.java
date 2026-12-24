package com.omnissa.access.approval.service;

import com.omnissa.access.approval.controller.SseController;
import com.omnissa.access.approval.interfaces.ApprovalsInterface;
import com.omnissa.access.approval.interfaces.EntitlementsInterface;
import com.omnissa.access.approval.model.ApprovalChain;
import com.omnissa.access.approval.model.ApprovalStage;
import com.omnissa.access.approval.model.ApprovalStep;
import com.omnissa.access.approval.model.CalloutRequest;
import com.omnissa.access.approval.model.CalloutResponse;
import com.omnissa.access.approval.model.ChainDecision;
import com.omnissa.access.approval.model.DecisionOutcome;
import com.omnissa.access.approval.model.RevokeOutcome;
import com.omnissa.access.approval.repository.ApprovalsRepository;
import com.omnissa.access.approval.util.AuditService;
import com.omnissa.access.approval.util.MailNotification;
import com.omnissa.access.approval.util.WebhookNotifier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;

/**
 * Shared approve/reject decision flow, so an interactive UI decision and an
 * out-of-band decision (Slack #50, later Teams/email) run through exactly the
 * same path with a consistent, resolved "who decided" attribution (design §3).
 * Delivers the decision to Access, applies JIT grant/TTL, sets `decidedBy`,
 * audits, and fires notifications — identically regardless of channel.
 */
@Service
public class DecisionService {

    @Autowired private ApprovalsInterface approvalsInterface;
    @Autowired private EntitlementsInterface entitlementsInterface;
    @Autowired private ApprovalsRepository approvalsRepository;
    @Autowired private AuditService auditService;
    @Autowired private WebhookNotifier webhookNotifier;
    @Autowired private MailNotification mailNotification;
    @Autowired private SseController sseController;
    @Autowired private ApprovalChainService approvalChainService;
    @Autowired private ApprovalStepService approvalStepService;
    @Autowired private RequesterNotificationService requesterNotificationService;

    /**
     * Deliver a decision and finalize it.
     *
     * <p>A request on an approval chain (#53) goes through
     * {@link #decideChained} instead.
     *
     * @param decider resolved identity of who decided (admin username, or the
     *                mapped Slack approver, …) — used for attribution + decidedBy.
     */
    public DecisionOutcome decide(String requestId, boolean approved, String message,
                                  Integer ttlMinutes, Boolean reRequestable, String decider) {
        CalloutRequest request = approvalsRepository.findByRequestId(requestId);
        if (request != null && request.getChainId() != null) {
            return decideChained(request, approved, message, ttlMinutes, reRequestable, null, decider).outcome();
        }
        return deliver(request, requestId, approved, message, ttlMinutes, reRequestable, decider, "").outcome();
    }

    /** Who the chat channel and the decision webhook see when a chain stage ran out of time. */
    public static final String STAGE_TIMEOUT_DECIDER = "approval-chain-timeout";

    /**
     * One lock per request (by hash), so a person's decision and the time
     * limit cannot both reach Access for the same request. In memory is enough:
     * the embedded database allows one running instance.
     */
    private final Object[] chainLocks = java.util.stream.IntStream.range(0, 64)
            .mapToObj(i -> new Object()).toArray();

    private Object chainLock(String requestId) {
        return chainLocks[Math.floorMod(requestId.hashCode(), chainLocks.length)];
    }

    /** A decision handed to Access, and whether its e-mail went out. */
    private record Delivery(DecisionOutcome outcome, boolean emailed) {
    }

    private Delivery deliver(CalloutRequest request, String requestId, boolean approved, String message,
                             Integer ttlMinutes, Boolean reRequestable, String decider, String chainNote) {
        String note = (message != null && !message.isBlank()) ? ". Message: " + message : "";
        return deliver(request, requestId, approved, message, ttlMinutes, reRequestable, decider, decider,
                approved ? "approved" : "rejected",
                (approved ? "Approved by " : "Rejected by ") + decider + chainNote + note);
    }

    /**
     * @param decider     stored on the request and the audit entry
     * @param announcedAs who the chat channel and webhook name
     */
    private Delivery deliver(CalloutRequest request, String requestId, boolean approved, String message,
                             Integer ttlMinutes, Boolean reRequestable, String decider, String announcedAs,
                             String auditAction, String auditText) {
        boolean emailed = false;
        DecisionOutcome outcome = approvalsInterface.requestResponse(new CalloutResponse(requestId, approved, message));
        switch (outcome) {
            case DELIVERED -> {
                String ttlNote = approved
                        ? applyGrant(requestId, true, ttlMinutes, reRequestable, decider)
                        : applyDecline(requestId, reRequestable, decider);
                // Attribute the audit entry to the resolved decider — a Slack
                // approver has no Spring session, so currentAdmin() would say "system".
                auditService.recordFor(auditAction, request, auditText + ttlNote, decider);
                // Re-read: applyGrant/applyDecline persist the TTL and re-request
                // policy on their own instance, so `request` — loaded before the
                // decision was applied — still has none of it. The notification
                // states the consequence, so it must reflect what was actually
                // saved rather than what was asked for.
                CalloutRequest decided = approvalsRepository.findByRequestId(requestId);
                webhookNotifier.notifyDecision(decided != null ? decided : request,
                        approved, announcedAs, null);
                emailed = mailNotification.sendEmailNotification(requestId, approved);
                sseController.publishQueueUpdate("queue-updated");
            }
            case EXPIRED -> {
                auditService.recordFor("decision-undeliverable", request,
                        (approved ? "Approval by " : "Rejection by ") + decider
                                + " could not be delivered: request no longer exists in Omnissa Access",
                        decider);
                webhookNotifier.notifyExpired(request);
                sseController.publishQueueUpdate("queue-updated");
            }
            // UNREACHABLE leaves the request pending; the caller logs it and the
            // approver retries. requestResponse never returns the stage outcomes.
            default -> { }
        }
        return new Delivery(outcome, emailed);
    }

    /**
     * Decide the current stage of a request on an approval chain.
     *
     * <p>Before the last stage, an approval or a rejection is recorded with its
     * settings and handed to the next stage, and nothing is sent to Access.
     * Each approver can overrule the one before. The last stage's choice is the
     * official decision and takes the ordinary delivery path, with the settings
     * that approver submitted. Until 1.26.0 a rejection at any stage ended the
     * request, and the settings chosen before the last stage were dropped.
     *
     * <p>The message is required at every stage, and goes to the requester as
     * each stage is decided.
     *
     * @param expectedStage the stage the approver was looking at; null skips the check
     * @throws IllegalArgumentException when the message is missing or too long
     */
    public ChainDecision decideChained(CalloutRequest request, boolean approved, String message,
                                       Integer ttlMinutes, Boolean reRequestable, Integer expectedStage,
                                       String decider) {
        String text = message == null ? "" : message.trim();
        if (text.isEmpty()) {
            throw new IllegalArgumentException("A message to the requester is required. This request is on an "
                    + "approval chain, and every approver's message is sent to the requester.");
        }
        if (text.length() > ApprovalStep.MAX_MESSAGE_LENGTH) {
            throw new IllegalArgumentException("The message is too long. Use at most "
                    + ApprovalStep.MAX_MESSAGE_LENGTH + " characters.");
        }
        synchronized (chainLock(request.getRequestId())) {
            return decideStage(request, approved, text, ttlMinutes, reRequestable, expectedStage, decider);
        }
    }

    private ChainDecision decideStage(CalloutRequest request, boolean approved, String text, Integer ttlMinutes,
                                      Boolean reRequestable, Integer expectedStage, String decider) {
        int current = request.getCurrentStage() != null ? request.getCurrentStage() : 1;
        if (!"pending".equalsIgnoreCase(request.getState())
                || (expectedStage != null && expectedStage != current)) {
            return new ChainDecision(DecisionOutcome.STAGE_CHANGED, false);
        }

        List<ApprovalStage> stages = approvalChainService.stagesFor(request.getChainId());
        List<ApprovalStep> earlier = approvalStepService.stepsFor(request.getRequestId());
        ApprovalStep previous = earlier.isEmpty() ? null : earlier.get(earlier.size() - 1);
        // A chain shortened or deleted while this request was on it: whoever
        // decides next is the last stage there is.
        int stageCount = Math.max(stages.size(), current);

        ApprovalStep step = new ApprovalStep();
        step.setRequestId(request.getRequestId());
        step.setChainId(request.getChainId());
        step.setChainName(approvalChainService.chainName(request.getChainId()));
        step.setStageNumber(current);
        step.setStageCount(stageCount);
        step.setApproved(approved);
        step.setFinalStage(current >= stages.size());
        step.setOverruled(previous != null && previous.isApproved() != approved);
        step.setMessage(text);
        boolean timed = approved && ttlMinutes != null && ttlMinutes > 0;
        step.setTtlMinutes(timed ? ttlMinutes : null);
        step.setReRequestable(approved && !timed ? null : !Boolean.FALSE.equals(reRequestable));
        step.setDecidedBy(decider);
        step.setDecidedAt(new Date());

        String overruled = step.isOverruled()
                ? ", overruling stage " + previous.getStageNumber()
                        + (previous.isApproved() ? "'s approval" : "'s rejection")
                : "";
        return step.isFinalStage()
                ? decideFinalStage(request, step, overruled, decider)
                : advanceStage(request, step, overruled, stages, decider);
    }

    /**
     * Decline a whole request because its current stage waited too long. The
     * reason goes to the requester, the audit trail and the request's own
     * history. The user is not blocked and may request the app again.
     *
     * @return true when the request was declined
     */
    public boolean declineTimedOut(String requestId, ApprovalChain chain) {
        synchronized (chainLock(requestId)) {
            // Read inside the lock: someone may have decided since the sweep listed it.
            CalloutRequest request = approvalsRepository.findByRequestId(requestId);
            if (request == null || !chain.getId().equals(request.getChainId())) {
                return false;
            }
            Date deadline = approvalChainService.deadline(request);
            if (deadline == null || deadline.after(new Date())) {
                return false;
            }
            int current = request.getCurrentStage() != null ? request.getCurrentStage() : 1;
            int stageCount = Math.max(approvalChainService.stagesFor(chain.getId()).size(), current);
            String limit = WebhookNotifier.humanDuration(chain.getStageTimeoutMinutes());
            List<ApprovalStep> earlier = approvalStepService.stepsFor(requestId);

            ApprovalStep step = new ApprovalStep();
            step.setRequestId(requestId);
            step.setChainId(chain.getId());
            step.setChainName(chain.getName());
            step.setStageNumber(current);
            step.setStageCount(stageCount);
            step.setApproved(false);
            step.setFinalStage(true);
            step.setTimedOut(true);
            step.setReRequestable(true);
            step.setDecidedBy("system");
            step.setDecidedAt(new Date());
            step.setMessage("Declined automatically because nobody decided stage " + current + " of " + stageCount
                    + " within " + limit + ". You can request it again.");

            ApprovalStage stage = approvalChainService.currentStage(request);
            String owner = request.getAssignedOwner();
            StringBuilder detail = new StringBuilder("Request declined automatically: stage ").append(current)
                    .append(" of ").append(stageCount).append(" in approval chain \"").append(chain.getName())
                    .append("\" waited longer than its limit of ").append(limit)
                    .append(", since ").append(request.getStageStartedAt().toInstant()).append(". It was waiting for ")
                    .append(stage != null ? stage.describe() : "a stage which no longer exists")
                    .append(owner == null || owner.isBlank() ? ", and nobody had claimed it."
                            : ", and was held by " + owner + ".");
            earlier.forEach(s -> detail.append(" Stage ").append(s.getStageNumber()).append(" was ")
                    .append(s.isApproved() ? "approved" : "rejected").append(" by ").append(s.getDecidedBy())
                    .append("."));

            Delivery delivery = deliver(request, requestId, false, step.getMessage(), null, true, "system",
                    STAGE_TIMEOUT_DECIDER, "stage-timed-out", detail.toString());
            if (delivery.outcome() != DecisionOutcome.DELIVERED) {
                return false; // UNREACHABLE is retried by the next sweep; EXPIRED is already recorded
            }
            step.setEmailed(delivery.emailed());
            requesterNotificationService.notifyFinalByHub(request, step);
            approvalStepService.saveQuietly(step);
            return true;
        }
    }

    private ChainDecision decideFinalStage(CalloutRequest request, ApprovalStep step, String overruled,
                                           String decider) {
        if (!approvalStepService.stillAtStage(request, step.getStageNumber())) {
            return new ChainDecision(DecisionOutcome.STAGE_CHANGED, false);
        }
        Delivery delivery = deliver(request, request.getRequestId(), step.isApproved(), step.getMessage(),
                step.getTtlMinutes(), step.getReRequestable(), decider,
                " as the final approver (stage " + step.getStageNumber() + " of " + step.getStageCount() + ")"
                        + overruled);
        if (delivery.outcome() != DecisionOutcome.DELIVERED) {
            return new ChainDecision(delivery.outcome(), false);
        }
        step.setEmailed(delivery.emailed());
        requesterNotificationService.notifyFinalByHub(request, step);
        approvalStepService.saveQuietly(step);
        return new ChainDecision(DecisionOutcome.DELIVERED, step.isEmailed() || step.isHubNotified());
    }

    /**
     * Finalize a rejection (#57). A <b>temporary</b> decline (the default) only
     * records the outcome — the user may request the app again. A
     * <b>permanent</b> decline additionally excludes the user in Access so the
     * app does not reappear for them: a directly-assigned user is flipped to
     * excluded, a group-assigned user gains an exclusion, leaving the group
     * entitlement untouched. Returns an audit-note suffix.
     */
    public String applyDecline(String requestId, Boolean reRequestable, String decider) {
        CalloutRequest fresh = approvalsRepository.findByRequestId(requestId);
        if (fresh == null) {
            return "";
        }
        boolean permanent = Boolean.FALSE.equals(reRequestable);
        fresh.setReRequestable(!permanent);
        if (decider != null) {
            fresh.setDecidedBy(decider);
        }
        String note = permanent ? " (permanent: user blocked from re-requesting)" : "";
        if (permanent) {
            // revokeAccess resolves + records scimUserId/assignmentType on the entity,
            // so the block can be lifted later without re-deriving identity.
            RevokeOutcome outcome = entitlementsInterface.revokeAccess(fresh);
            if (outcome == RevokeOutcome.REVOKED || outcome == RevokeOutcome.ALREADY_ABSENT) {
                fresh.setRevokedAt(new Date());
                auditService.recordFor("access-blocked", fresh,
                        "Permanently declined by " + decider
                                + ", user excluded from the app in Omnissa Access; cannot re-request", decider);
            } else {
                // Don't claim a block that did not happen.
                note = " (permanent decline requested, but the exclusion could NOT be applied: "
                        + outcome + "; the user can still re-request)";
                fresh.setReRequestable(true);
                auditService.recordFor("access-block-failed", fresh,
                        "Permanent decline by " + decider + " could not be enforced (" + outcome
                                + "), no exclusion applied", decider);
            }
        }
        approvalsRepository.save(fresh);
        return note;
    }

    /** Hold before lifting the exclusion, so Access finishes deprovisioning first. */
    private static final long REVOKE_RESTORE_HOLD_MINUTES = 1;

    /**
     * Revoke an already-granted app on demand, without waiting for a TTL.
     *
     * <p>Both modes exclude the user in Access (a directly-assigned user is
     * flipped to excluded; a group-assigned user gains an exclusion), which is
     * what actually deprovisions the running app.
     *
     * @param permanent {@code false} = the exclusion is lifted after a short hold
     *                  so the app returns to a requestable state;
     *                  {@code true} = the exclusion stays and the app does not
     *                  reappear until an admin lifts it.
     */
    public RevokeOutcome revokeNow(CalloutRequest request, boolean permanent, String actor) {
        RevokeOutcome outcome = entitlementsInterface.revokeAccess(request);
        if (outcome != RevokeOutcome.REVOKED && outcome != RevokeOutcome.ALREADY_ABSENT) {
            return outcome; // nothing changed — don't record a revocation that didn't happen
        }
        Date now = new Date();
        request.setState("revoked");
        request.setRevokedAt(now);
        request.setReRequestable(!permanent);
        if (!permanent) {
            request.setRestoreAt(Date.from(now.toInstant().plusSeconds(REVOKE_RESTORE_HOLD_MINUTES * 60)));
        } else {
            request.setRestoreAt(null);
        }
        approvalsRepository.save(request);
        auditService.recordFor("access-revoked", request,
                "Access revoked by " + actor + ", user excluded in Omnissa Access"
                        + (permanent
                            ? "; permanent, the app will not reappear until an admin lifts the block"
                            : "; the app will return to a requestable state shortly"), actor);
        webhookNotifier.notifyRevoked(request);
        sseController.publishQueueUpdate("queue-updated");
        return outcome;
    }

    /**
     * Lift a permanent decline (#57): remove the exclusion so the user may
     * request the app again. Returns the outcome so the caller can report it.
     */
    public RevokeOutcome allowReRequest(CalloutRequest request, String actor) {
        RevokeOutcome outcome = entitlementsInterface.restoreAccess(request);
        if (outcome == RevokeOutcome.REVOKED) {
            request.setReRequestable(true);
            request.setRestoredAt(new Date());
            approvalsRepository.save(request);
            auditService.recordFor("access-reopened", request,
                    "Permanent decline lifted by " + actor + ", the user may request this app again", actor);
            webhookNotifier.notifyReopened(request);
            sseController.publishQueueUpdate("queue-updated");
        }
        return outcome;
    }

    /**
     * Finalize a just-approved request: lift any exclusion + record the SCIM id
     * and assignment type, stamp the JIT TTL / re-request policy, and (when a
     * decider is supplied) set decidedBy. No-op when not approved. Returns an
     * audit-note suffix. Shared by the decision flow and the auto-rule path.
     */
    public String applyGrant(String requestId, boolean approved, Integer ttlMinutes,
                             Boolean reRequestable, String decider) {
        if (!approved) {
            return "";
        }
        CalloutRequest fresh = approvalsRepository.findByRequestId(requestId);
        if (fresh == null) {
            return "";
        }
        entitlementsInterface.grantAccess(fresh); // resolves + records scimUserId + assignmentType
        String note = "";
        if (ttlMinutes != null && ttlMinutes > 0) {
            fresh.setAccessTtlMinutes(ttlMinutes);
            fresh.setAccessExpiresAt(Date.from(Instant.now().plus(ttlMinutes, ChronoUnit.MINUTES)));
            boolean canReRequest = !Boolean.FALSE.equals(reRequestable);
            fresh.setReRequestable(canReRequest);
            note = " (time-bound: access expires in " + ttlMinutes + " min"
                    + (canReRequest ? ", re-requestable after" : ", permanent revoke") + ")";
        }
        if (decider != null) {
            fresh.setDecidedBy(decider);
        }
        approvalsRepository.save(fresh);
        return note;
    }

    /**
     * Record a stage before the last one and hand the request to the next,
     * without contacting Access. {@code state} is deliberately left "pending"
     * — see {@code CalloutRequest.currentStage}'s javadoc for why. Tells the
     * next stage's approvers, and sends the message to the requester.
     */
    private ChainDecision advanceStage(CalloutRequest request, ApprovalStep step, String overruled,
                                       List<ApprovalStage> stages, String decider) {
        String owner = request.getAssignedOwner();
        if (!approvalStepService.recordAndAdvance(request, step)) {
            return new ChainDecision(DecisionOutcome.STAGE_CHANGED, false);
        }
        int next = step.getStageNumber() + 1;
        auditService.recordFor(step.isApproved() ? "stage-approved" : "stage-rejected", request,
                "Stage " + step.getStageNumber() + " of " + step.getStageCount()
                        + (step.isApproved() ? " approved by " : " rejected by ") + decider + overruled
                        + " (" + step.describeSettings() + ")"
                        + (owner == null || owner.isBlank() ? "" : ", claim by " + owner + " ended")
                        + ", now awaiting stage " + next + ". Message: " + step.getMessage(), decider);
        sseController.publishQueueUpdate("queue-updated");
        stages.stream().filter(s -> s.getStageOrder() == next).findFirst()
                .ifPresent(nextStage -> approvalChainService.notifyStageApprovers(
                        request, request.getChainId(), nextStage, step));
        requesterNotificationService.notifyStage(request, step);
        approvalStepService.saveQuietly(step);
        return new ChainDecision(DecisionOutcome.STAGE_ADVANCED, step.isEmailed() || step.isHubNotified());
    }
}
