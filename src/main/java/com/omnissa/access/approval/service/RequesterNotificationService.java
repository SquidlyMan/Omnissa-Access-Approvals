package com.omnissa.access.approval.service;

import com.omnissa.access.approval.interfaces.EntitlementsInterface;
import com.omnissa.access.approval.model.ApprovalStep;
import com.omnissa.access.approval.model.CalloutRequest;
import com.omnissa.access.approval.model.HubNotificationOutcome;
import com.omnissa.access.approval.util.MailNotification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Sends each chain approver's message to the requester, by e-mail and as an
 * Intelligent Hub notification.
 *
 * <p>An earlier stage's notice always says it is not the final decision,
 * because a later approver can overrule it. No notice names the approver.
 * Nothing here throws: a message that cannot be delivered must not undo the
 * decision it reports. The result is stored on the step instead, and the
 * approver is told when neither channel worked.
 */
@Service
public class RequesterNotificationService {

    private static final Logger logger = LoggerFactory.getLogger(RequesterNotificationService.class);

    @Autowired private MailNotification mailNotification;
    @Autowired private HubNotificationService hubNotificationService;
    @Autowired private EntitlementsInterface entitlementsInterface;

    /** A stage before the last one was decided. Sets both delivery flags on {@code step}. */
    public void notifyStage(CalloutRequest request, ApprovalStep step) {
        step.setEmailed(mailNotification.sendStageNotification(request, step));
        step.setHubNotified(sendHub(request, stageTitle(step), stageText(request, step)));
    }

    /** The final stage was decided. Its e-mail is the ordinary decision e-mail, sent by the caller. */
    public void notifyFinalByHub(CalloutRequest request, ApprovalStep step) {
        step.setHubNotified(sendHub(request, finalTitle(step), finalText(request, step)));
    }

    private boolean sendHub(CalloutRequest request, String title, String text) {
        try {
            String scimId = entitlementsInterface.findRequesterId(request);
            if (scimId == null) {
                logger.info("No Hub notification to the requester of requestId={}: not found in Omnissa Access",
                        request.getRequestId());
                return false;
            }
            // The same call the approvers' notices use. No link: a requester
            // cannot sign in to this tool.
            return hubNotificationService.notifyUsers(List.of(scimId), title, text, null).get(scimId)
                    == HubNotificationOutcome.SENT;
        } catch (Exception e) {
            logger.warn("Hub notification to the requester of requestId={} failed: {}",
                    request.getRequestId(), e.getMessage());
            return false;
        }
    }

    static String stageTitle(ApprovalStep step) {
        return "Stage " + step.getStageNumber() + " of " + step.getStageCount() + ": "
                + (step.isApproved() ? "approved" : "rejected") + ", not final";
    }

    static String stageText(CalloutRequest request, ApprovalStep step) {
        return "Your request for " + request.getResourceName() + " was "
                + (step.isApproved() ? "approved" : "rejected") + " at stage " + step.getStageNumber()
                + " of " + step.getStageCount() + ". This is not the final decision. The next approver can "
                + "change it, and you will be told the outcome. Message: " + step.getMessage();
    }

    static String finalTitle(ApprovalStep step) {
        return "Request " + (step.isApproved() ? "approved" : "rejected");
    }

    static String finalText(CalloutRequest request, ApprovalStep step) {
        return "Your request for " + request.getResourceName() + " has been "
                + (step.isApproved() ? "approved" : "rejected") + ". This is the final decision. Message: "
                + step.getMessage();
    }
}
