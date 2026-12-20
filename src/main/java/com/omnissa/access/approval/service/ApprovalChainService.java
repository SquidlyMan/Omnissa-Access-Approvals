package com.omnissa.access.approval.service;

import com.omnissa.access.approval.model.ApprovalChain;
import com.omnissa.access.approval.model.ApprovalStage;
import com.omnissa.access.approval.model.ApprovalStep;
import com.omnissa.access.approval.model.CalloutRequest;
import com.omnissa.access.approval.model.ChainProgress;
import com.omnissa.access.approval.model.GroupLookup;
import com.omnissa.access.approval.model.GroupMember;
import com.omnissa.access.approval.model.HubNotificationOutcome;
import com.omnissa.access.approval.model.StageCheck;
import com.omnissa.access.approval.model.security.AuthorityName;
import com.omnissa.access.approval.repository.ApprovalChainRepository;
import com.omnissa.access.approval.repository.ApprovalStageRepository;
import com.omnissa.access.approval.security.GroupRoleMapper;
import com.omnissa.access.approval.util.RuleEngine;
import com.omnissa.access.approval.util.WebhookNotifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Matches incoming requests to a chain (#53) and decides whether the acting
 * user may act on a chained request's <em>current</em> stage specifically —
 * new ground for this codebase, since every other decision path treats any
 * APPROVER as eligible for any request (a deliberate, resolved decision —
 * see {@code iga-foundations.md}'s resolved-decisions log — that this class
 * does not change for non-chained requests).
 */
@Service
public class ApprovalChainService {

    private static final Logger logger = LoggerFactory.getLogger(ApprovalChainService.class);

    @Autowired private ApprovalChainRepository chainRepository;
    @Autowired private ApprovalStageRepository stageRepository;
    @Autowired private RuleEngine ruleEngine;
    @Autowired private AccessGroupService accessGroupService;
    @Autowired private HubNotificationService hubNotificationService;
    @Autowired private ApproverDirectoryService approverDirectory;
    @Autowired private ApprovalStepService approvalStepService;

    /** Same config GroupRoleMapper/SecurityConfig already read — reused to resolve a ROLE stage's notify targets. */
    @Value("${omnissa.rbac.role-map:}")
    private String roleMap;

    @Value("${app.base-url:}")
    private String appBaseUrl;

    /**
     * First enabled, non-empty chain (ascending id, oldest first) whose
     * appPattern/groupName matches this request — or null. A chain with no
     * stages configured is skipped (logged), never matched: an empty chain
     * would create a request nobody can ever be eligible to decide.
     */
    public ApprovalChain matchChain(CalloutRequest request) {
        for (ApprovalChain chain : chainRepository.findAll(Sort.by(Sort.Direction.ASC, "id"))) {
            if (!chain.isEnabled()) {
                continue;
            }
            if (!ruleEngine.matchesCriteria(chain.getAppPattern(), chain.getGroupName(), request, false)) {
                continue;
            }
            List<ApprovalStage> stages = stagesFor(chain.getId());
            if (stages.isEmpty()) {
                logger.warn("Approval chain #{} ('{}') matched requestId={} but has no stages configured "
                                + "— skipping rather than routing to an undecidable chain",
                        chain.getId(), chain.getName(), request.getRequestId());
                continue;
            }
            return chain;
        }
        return null;
    }

    public List<ApprovalStage> stagesFor(Long chainId) {
        return stageRepository.findByChainIdOrderByStageOrderAsc(chainId);
    }

    /**
     * Null if {@code authentication} may decide this request's current
     * stage (or the request isn't chained); otherwise a human-readable
     * reason it may not.
     *
     * <p>{@code ROLE_ADMIN} always passes — the same break-glass precedent
     * as everywhere else in this project (an admin must always be able to
     * unstick a stuck workflow). Anyone else who decided an earlier stage of
     * this request is refused, so a chain really has that many people in it.
     * Every other case is evaluated per {@link ApprovalStage#getApproverType()}.
     */
    public String ineligibilityReason(CalloutRequest request, Authentication authentication) {
        if (request.getChainId() == null) {
            return null;
        }
        if (authentication == null || !authentication.isAuthenticated()) {
            return "Not authenticated.";
        }
        if (hasAuthority(authentication, "ROLE_ADMIN")) {
            return null;
        }

        for (ApprovalStep step : approvalStepService.stepsFor(request.getRequestId())) {
            if (matchesNamedUser(authentication, step.getDecidedBy())) {
                return "You decided stage " + step.getStageNumber() + " of this request, so someone else has to "
                        + "decide this stage. An admin can always decide it.";
            }
        }

        List<ApprovalStage> stages = stagesFor(request.getChainId());
        int current = request.getCurrentStage() != null ? request.getCurrentStage() : 1;
        ApprovalStage stage = stages.stream().filter(s -> s.getStageOrder() == current).findFirst().orElse(null);
        if (stage == null) {
            return "This request's chain has no stage " + current + " configured — an admin can still "
                    + "decide it, but the chain needs to be fixed.";
        }

        if ("ROLE".equalsIgnoreCase(stage.getApproverType())) {
            String role = stage.getApproverValue();
            return hasAuthority(authentication, role) ? null
                    : "Stage " + current + " of this chain requires the " + AuthorityName.label(role) + " role.";
        }

        if ("GROUP".equalsIgnoreCase(stage.getApproverType())) {
            String identity = callerIdentityForGroupMatch(authentication);
            if (identity == null) {
                return "Stage " + current + " of this chain requires membership in an Access group, "
                        + "and this session has no Access identity to check group membership against "
                        + "(local accounts are never members of an Access group).";
            }
            List<GroupMember> members = accessGroupService.resolveMembers(stage.getApproverValue());
            boolean member = members.stream().anyMatch(m -> matchesIdentity(m, identity));
            return member ? null
                    : "Stage " + current + " of this chain requires membership in an Access group you're "
                            + "not currently resolved as a member of (or Access could not be reached to check).";
        }

        if ("USER".equalsIgnoreCase(stage.getApproverType())) {
            // Matched against the acting session's own identity — the same
            // string AuditService.currentAdmin() resolves, so whoever the
            // audit trail would name as the decider is exactly who this
            // compares. Local accounts work here too (unlike a GROUP stage),
            // because a username is something they actually have.
            String required = stage.getApproverValue();
            if (matchesNamedUser(authentication, required)) {
                return null;
            }
            return "Stage " + current + " of this chain is assigned to " + required + " specifically.";
        }

        return "Stage " + current + " of this chain has an unrecognized approver type ('"
                + stage.getApproverType() + "') — an admin needs to fix it.";
    }

    private static boolean hasAuthority(Authentication authentication, String authority) {
        return authentication.getAuthorities().stream()
                .anyMatch(a -> authority.equalsIgnoreCase(a.getAuthority()));
    }

    /**
     * The identity to match against a resolved group's members — email if
     * an OIDC session carries one, else null (never a local account: it has
     * no Access group membership at all, so it always fails a GROUP stage,
     * by design).
     */
    private static String callerIdentityForGroupMatch(Authentication authentication) {
        if (authentication.getPrincipal() instanceof OidcUser oidcUser) {
            return oidcUser.getEmail() != null ? oidcUser.getEmail() : oidcUser.getPreferredUsername();
        }
        return null;
    }

    /**
     * Does the acting session belong to the named individual?
     *
     * <p>Compares against every identity string that session legitimately
     * answers to — preferred_username, email and subject for an OIDC user,
     * the username for a local account — because an operator naming a person
     * in a stage will write whichever of those they know, and the stage would
     * be silently undecidable if only one form matched.
     */
    static boolean matchesNamedUser(Authentication authentication, String required) {
        if (required == null || required.isBlank() || authentication == null) {
            return false;
        }
        String wanted = required.trim();
        if (authentication.getPrincipal() instanceof OidcUser oidcUser) {
            if (equalsAny(wanted, oidcUser.getPreferredUsername(), oidcUser.getEmail(), oidcUser.getSubject())) {
                return true;
            }
        }
        return equalsAny(wanted, authentication.getName());
    }

    private static boolean equalsAny(String wanted, String... candidates) {
        for (String candidate : candidates) {
            if (candidate != null && !candidate.isBlank() && wanted.equalsIgnoreCase(candidate.trim())) {
                return true;
            }
        }
        return false;
    }

    private static boolean matchesIdentity(GroupMember member, String identity) {
        return identity != null && (identity.equalsIgnoreCase(member.email())
                || identity.equalsIgnoreCase(member.userName())
                || identity.equalsIgnoreCase(member.userPrincipalName()));
    }

    /**
     * Where a request stands in its chain and what was decided so far.
     *
     * @param ineligibleReason passed through; see {@link #ineligibilityReason}
     */
    public ChainProgress progress(CalloutRequest request, List<ApprovalStep> steps, Authentication caller,
                                  String ineligibleReason) {
        List<ApprovalStage> stages = stagesFor(request.getChainId());
        // The last recorded name covers a chain deleted while its request lives on.
        String name = chainName(request.getChainId());
        if (name == null && !steps.isEmpty()) {
            name = steps.get(steps.size() - 1).getChainName();
        }
        int current = request.getCurrentStage() != null ? request.getCurrentStage() : 1;
        return new ChainProgress(name, current, stages.size(), stages, steps,
                request.getAssignedOwner(), request.getAssignedAt(),
                matchesNamedUser(caller, request.getAssignedOwner()), deadline(request), ineligibleReason);
    }

    /** When the request is declined unless the current stage is decided first; null = no time limit. */
    public Date deadline(CalloutRequest request) {
        if (request.getChainId() == null || request.getStageStartedAt() == null
                || !"pending".equalsIgnoreCase(request.getState())) {
            return null;
        }
        Integer limit = chainRepository.findById(request.getChainId())
                .map(ApprovalChain::getStageTimeoutMinutes).orElse(null);
        return limit == null || limit <= 0 ? null
                : Date.from(request.getStageStartedAt().toInstant().plus(Duration.ofMinutes(limit)));
    }

    /**
     * Null if the caller may submit the current stage's decision as far as
     * ownership goes, otherwise who holds it. Only the owner submits, and
     * nobody can be locked out by that: whoever may decide the stage can take
     * it over, and an unclaimed stage belongs to whoever submits first.
     */
    public String ownershipProblem(CalloutRequest request, Authentication caller) {
        String owner = request.getAssignedOwner();
        if (request.getChainId() == null || owner == null || owner.isBlank() || matchesNamedUser(caller, owner)) {
            return null;
        }
        return "This stage is held by " + owner + ". Take it over first if you want to decide it.";
    }

    /** Whether the caller holds the request. */
    public boolean isHeldBy(CalloutRequest request, Authentication caller) {
        return matchesNamedUser(caller, request.getAssignedOwner());
    }

    /** The stage awaiting a decision, or null when the chain no longer has it. */
    public ApprovalStage currentStage(CalloutRequest request) {
        if (request.getChainId() == null) {
            return null;
        }
        int current = request.getCurrentStage() != null ? request.getCurrentStage() : 1;
        return stagesFor(request.getChainId()).stream()
                .filter(s -> s.getStageOrder() == current).findFirst().orElse(null);
    }

    /**
     * Who can be given the current stage: approvers who meet it and did not
     * decide an earlier one, and every administrator. Read live from Access,
     * like the rest of the approver list.
     */
    public List<GroupMember> peopleForCurrentStage(CalloutRequest request) {
        List<GroupMember> admins = approverDirectory.membersHolding(AuthorityName.ROLE_ADMIN);
        Map<String, GroupMember> people = new LinkedHashMap<>();
        ApprovalStage stage = currentStage(request);
        if (stage != null) {
            List<ApprovalStep> earlier = approvalStepService.stepsFor(request.getRequestId());
            deciders(stage, admins).stream()
                    .filter(m -> earlier.stream().noneMatch(s -> matchesIdentity(m, s.getDecidedBy())))
                    .forEach(m -> people.put(m.scimId(), m));
        }
        admins.forEach(m -> people.putIfAbsent(m.scimId(), m));
        return List.copyOf(people.values());
    }

    /** Whether {@code assignee} can be given the current stage. A local account can, when the stage names it. */
    public boolean canBeAssigned(CalloutRequest request, String assignee) {
        ApprovalStage stage = currentStage(request);
        if (stage != null && "USER".equalsIgnoreCase(stage.getApproverType())
                && assignee.trim().equalsIgnoreCase(stage.getApproverValue().trim())) {
            return true;
        }
        return peopleForCurrentStage(request).stream().anyMatch(m -> matchesIdentity(m, assignee.trim()));
    }

    /** People who meet a stage and hold Approver or Admin, which deciding always needs. */
    private List<GroupMember> deciders(ApprovalStage stage, List<GroupMember> admins) {
        Map<String, GroupMember> pool = new LinkedHashMap<>();
        approverDirectory.membersHolding(AuthorityName.ROLE_APPROVER).forEach(m -> pool.putIfAbsent(m.scimId(), m));
        admins.forEach(m -> pool.putIfAbsent(m.scimId(), m));
        if ("USER".equalsIgnoreCase(stage.getApproverType())) {
            return pool.values().stream().filter(m -> matchesIdentity(m, stage.getApproverValue())).toList();
        }
        Set<String> stageIds = new LinkedHashSet<>();
        resolveStageMembers(stage).forEach(m -> stageIds.add(m.scimId()));
        return pool.values().stream().filter(m -> stageIds.contains(m.scimId())).toList();
    }

    /**
     * Look every stage of a chain up in Access and say which ones cannot work.
     * A stage nobody can meet looks fine on the Chains page, and its requests
     * then wait for an administrator who was never told.
     */
    public List<StageCheck> checkStages(Long chainId) {
        List<GroupMember> admins = approverDirectory.membersHolding(AuthorityName.ROLE_ADMIN);
        Set<String> adminIds = new LinkedHashSet<>();
        admins.forEach(m -> adminIds.add(m.scimId()));
        return stagesFor(chainId).stream().map(stage -> {
            List<GroupMember> deciders = deciders(stage, admins);
            int people = (int) deciders.stream().filter(m -> !adminIds.contains(m.scimId())).count();
            return deciders.isEmpty() ? new StageCheck(stage.getStageOrder(), 0, null, stageProblem(stage))
                    : new StageCheck(stage.getStageOrder(), people, stageNote(stage, deciders.size()), null);
        }).toList();
    }

    /** One Access group that {@code OMNISSA_ROLE_MAP} gives a role to. */
    private record RoleGroup(String id, GroupLookup group, int members) {
        String describe() {
            return "\"" + (group.name() != null ? group.name() : id) + "\" ("
                    + (members == 1 ? "1 person" : members + " people") + ")";
        }
    }

    /**
     * The groups behind a role. The Chains page names them because the role
     * alone says nothing about who holds it or where to add somebody.
     */
    private List<RoleGroup> groupsGiving(AuthorityName role) {
        return GroupRoleMapper.parse(roleMap).entrySet().stream().filter(e -> e.getValue() == role)
                .map(e -> new RoleGroup(e.getKey(), accessGroupService.lookup(e.getKey()),
                        accessGroupService.resolveMembers(e.getKey()).size()))
                .toList();
    }

    private String stageNote(ApprovalStage stage, int deciders) {
        if ("ROLE".equalsIgnoreCase(stage.getApproverType())) {
            List<RoleGroup> groups = groupsGiving(AuthorityName.valueOf(stage.getApproverValue().toUpperCase(Locale.ROOT)));
            return AuthorityName.label(stage.getApproverValue()) + " comes from the Access group"
                    + (groups.size() == 1 ? " " : "s ")
                    + String.join(" and ", groups.stream().map(RoleGroup::describe).toList()) + ".";
        }
        if ("GROUP".equalsIgnoreCase(stage.getApproverType())) {
            int members = accessGroupService.resolveMembers(stage.getApproverValue()).size();
            return members <= deciders ? null : (members - deciders) + " of the " + members + " members of this group "
                    + "cannot decide, because they are not Approvers or Admins in this tool.";
        }
        return null;
    }

    private String roleProblem(String value) {
        AuthorityName role;
        try {
            role = AuthorityName.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return "\"" + value + "\" is not a role in this tool. Only admins can decide this stage.";
        }
        String label = AuthorityName.label(value);
        if (role != AuthorityName.ROLE_APPROVER && role != AuthorityName.ROLE_ADMIN) {
            return label + " alone cannot decide requests, and nobody holds it together with Approver. "
                    + "Use the Approver role or an Access group here. Only admins can decide this stage.";
        }
        String until = role == AuthorityName.ROLE_ADMIN ? " Until then, only a local admin account can decide this stage."
                : " Until then, only admins and local accounts with the role can decide this stage.";
        List<RoleGroup> groups = groupsGiving(role);
        if (groups.isEmpty()) {
            return "Nobody is an " + label + " through Omnissa Access, because OMNISSA_ROLE_MAP gives that role to "
                    + "no group. Add the ID of an Access group to it on the server." + until;
        }
        for (RoleGroup g : groups) {
            if (g.group().status() == GroupLookup.Status.UNREACHABLE) {
                return "Omnissa Access could not be reached to check who is an " + label + ".";
            }
            if (g.group().status() != GroupLookup.Status.FOUND) {
                return "OMNISSA_ROLE_MAP gives " + label + " to the group ID " + g.id() + ", and Omnissa Access has no "
                        + "such group. Correct the ID on the server." + until;
            }
        }
        return "Nobody is an " + label + " yet. The role comes from the Access group"
                + (groups.size() == 1 ? " " : "s ")
                + String.join(" and ", groups.stream().map(RoleGroup::describe).toList())
                + ". Add people to it in Omnissa Access." + until;
    }


    private String stageProblem(ApprovalStage stage) {
        String onlyAdmins = " Only admins can decide this stage.";
        if ("ROLE".equalsIgnoreCase(stage.getApproverType())) {
            return roleProblem(stage.getApproverValue());
        }
        if ("USER".equalsIgnoreCase(stage.getApproverType())) {
            return stage.getApproverValue() + " was not found among the people mapped to Approver or Admin in "
                    + "Omnissa Access. A local account with that name can still decide, but gets no notification.";
        }
        String group = stage.getApproverLabel() != null ? stage.getApproverLabel() : stage.getApproverValue();
        return switch (accessGroupService.lookup(stage.getApproverValue()).status()) {
            case NOT_FOUND -> "Omnissa Access has no group called \"" + group + "\"." + onlyAdmins;
            case AMBIGUOUS -> "Omnissa Access has more than one group called \"" + group + "\". Use the group's ID."
                    + onlyAdmins;
            case UNREACHABLE -> "Omnissa Access could not be reached to check the group \"" + group + "\".";
            case FOUND -> accessGroupService.resolveMembers(stage.getApproverValue()).isEmpty()
                    ? "The group \"" + group + "\" has no members in Omnissa Access." + onlyAdmins
                    : "Nobody in the group \"" + group + "\" is an Approver or Admin in this tool, which deciding "
                            + "always needs. Being in this group does not give them a role." + onlyAdmins;
        };
    }

    /**
     * SCIM ids to tell about a stage, without anyone who decided an earlier
     * stage of this request, because they may not decide this one. When nobody
     * is left, the administrators are told instead: only they can decide it.
     */
    public List<String> stageRecipientsOrAdmins(CalloutRequest request, ApprovalStage stage) {
        List<String> recipients = stageRecipients(request, stage);
        return !recipients.isEmpty() ? recipients
                : approverDirectory.membersHolding(AuthorityName.ROLE_ADMIN).stream().map(GroupMember::scimId).toList();
    }

    private List<String> stageRecipients(CalloutRequest request, ApprovalStage stage) {
        if (stage == null) {
            return List.of();
        }
        List<ApprovalStep> earlier = approvalStepService.stepsFor(request.getRequestId());
        List<GroupMember> members = resolveStageMembers(stage);
        if (earlier.isEmpty()) {
            return members.stream().map(GroupMember::scimId).toList();
        }
        // An administrator may decide any stage, so having decided one changes nothing.
        Set<String> adminIds = new LinkedHashSet<>();
        approverDirectory.membersHolding(AuthorityName.ROLE_ADMIN).forEach(m -> adminIds.add(m.scimId()));
        return members.stream()
                .filter(m -> adminIds.contains(m.scimId())
                        || earlier.stream().noneMatch(s -> matchesIdentity(m, s.getDecidedBy())))
                .map(GroupMember::scimId).toList();
    }

    /** The chain's name, or null when it has been deleted. */
    public String chainName(Long chainId) {
        return chainRepository.findById(chainId).map(ApprovalChain::getName).orElse(null);
    }

    /** {@link #notifyStageApprovers(CalloutRequest, Long, ApprovalStage, ApprovalStep)} for the first stage. */
    public void notifyStageApprovers(CalloutRequest request, Long chainId, ApprovalStage stage) {
        notifyStageApprovers(request, chainId, stage, null);
    }

    /**
     * Hub-notifies whoever is eligible for {@code stage} that it's now
     * awaiting a decision — called both when a request first enters a chain
     * (stage 1) and after each stage advance. Looks the chain up by id so
     * callers (the ingest path, the decision path) don't each need to carry
     * an {@link ApprovalChain} instance around just for this. Never throws:
     * a notification failure must not affect the decision it's reporting on.
     *
     * @param previous what the stage before decided, so the next approver knows
     *                 before opening the request; null for the first stage
     */
    public void notifyStageApprovers(CalloutRequest request, Long chainId, ApprovalStage stage,
                                     ApprovalStep previous) {
        try {
            ApprovalChain chain = chainRepository.findById(chainId).orElse(null);
            if (chain == null) {
                logger.warn("Stage notification skipped for requestId={} — chain #{} no longer exists",
                        request.getRequestId(), chainId);
                return;
            }
            List<String> recipients = stageRecipients(request, stage);
            boolean adminsInstead = recipients.isEmpty();
            if (adminsInstead) {
                recipients = stageRecipientsOrAdmins(request, stage);
                logger.warn("Stage {} of chain #{} ('{}') has no resolvable recipients for requestId={} — "
                                + "telling the administrators instead (approverType={}, approverValue={})",
                        stage.getStageOrder(), chain.getId(), chain.getName(), request.getRequestId(),
                        stage.getApproverType(), stage.getApproverValue());
            }
            if (recipients.isEmpty()) {
                return;
            }

            String title = "Approval needed: " + safe(request.getResourceName());
            String description = "Stage " + stage.getStageOrder() + " of chain \"" + chain.getName()
                    + "\" is awaiting your decision for " + safe(request.getResourceName())
                    + " (requested by " + safe(request.getUserId()) + ")."
                    + (previous == null ? "" : " Stage " + previous.getStageNumber() + " "
                            + (previous.isApproved() ? "approved" : "rejected") + " it: "
                            + previous.describeSettings() + ". You can change this.")
                    + (adminsInstead ? " Nobody was found for this stage (" + stage.describe()
                            + "), so it needs an admin." : "")
                    + deadlineNote(request);
            String deepLink = (appBaseUrl != null && !appBaseUrl.isBlank())
                    ? (appBaseUrl.endsWith("/") ? appBaseUrl.substring(0, appBaseUrl.length() - 1) : appBaseUrl)
                            + "/requests/" + request.getRequestId()
                    : null;

            Map<String, HubNotificationOutcome> outcomes =
                    hubNotificationService.notifyUsers(recipients, title, description, deepLink);
            long sent = outcomes.values().stream().filter(o -> o == HubNotificationOutcome.SENT).count();
            logger.info("Stage {} of chain #{} ('{}') requestId={}: Hub-notified {}/{} recipients",
                    stage.getStageOrder(), chain.getId(), chain.getName(), request.getRequestId(),
                    sent, recipients.size());
        } catch (Exception e) {
            logger.warn("Stage notification failed for requestId={} (chain #{}, stage {}): {}",
                    request.getRequestId(), chainId, stage.getStageOrder(), e.getMessage());
        }
    }

    /**
     * GROUP stage: that group's members, directly. ROLE stage: every Access
     * group id that {@code OMNISSA_ROLE_MAP} maps to that role, with their
     * members merged — reuses the existing role-map config rather than
     * requiring a second place to name who holds a role.
     */
    private List<GroupMember> resolveStageMembers(ApprovalStage stage) {
        if ("GROUP".equalsIgnoreCase(stage.getApproverType())) {
            return accessGroupService.resolveMembers(stage.getApproverValue());
        }
        if ("USER".equalsIgnoreCase(stage.getApproverType())) {
            // One named person. Their SCIM id is found by looking them up
            // among the approver pool rather than by a separate directory
            // call — if they hold no approver role there is nobody to notify,
            // which is itself worth surfacing.
            String wanted = stage.getApproverValue();
            return approverDirectoryMembers().stream()
                    .filter(m -> matchesIdentity(m, wanted))
                    .toList();
        }
        if ("ROLE".equalsIgnoreCase(stage.getApproverType())) {
            AuthorityName target;
            try {
                target = AuthorityName.valueOf(stage.getApproverValue().toUpperCase());
            } catch (IllegalArgumentException e) {
                return List.of();
            }
            Map<String, AuthorityName> parsedRoleMap = GroupRoleMapper.parse(roleMap);
            Map<String, GroupMember> members = new LinkedHashMap<>();
            parsedRoleMap.forEach((groupId, role) -> {
                if (role == target) {
                    accessGroupService.resolveMembers(groupId).forEach(m -> members.putIfAbsent(m.scimId(), m));
                }
            });
            return List.copyOf(members.values());
        }
        return List.of();
    }

    /** The whole approver pool, used to find a named user's SCIM id. */
    private List<GroupMember> approverDirectoryMembers() {
        Map<String, AuthorityName> parsedRoleMap = GroupRoleMapper.parse(roleMap);
        Set<String> seen = new LinkedHashSet<>();
        List<GroupMember> all = new java.util.ArrayList<>();
        parsedRoleMap.keySet().forEach(groupId ->
                accessGroupService.resolveMembers(groupId).forEach(m -> {
                    if (m.scimId() != null && seen.add(m.scimId())) {
                        all.add(m);
                    }
                }));
        return all;
    }

    /** For notices to approvers: what happens if the stage keeps waiting. Empty when there is no limit. */
    public String deadlineNote(CalloutRequest request) {
        Integer limit = chainRepository.findById(request.getChainId())
                .map(ApprovalChain::getStageTimeoutMinutes).orElse(null);
        return limit == null || limit <= 0 ? ""
                : " The request is declined automatically if nobody decides this stage within "
                        + WebhookNotifier.humanDuration(limit) + ".";
    }

    private static String safe(String value) {
        return value != null ? value : "";
    }
}
