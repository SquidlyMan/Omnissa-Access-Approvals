package com.omnissa.access.approval.controller;

import com.omnissa.access.approval.interfaces.ApprovalsInterface;
import com.omnissa.access.approval.interfaces.EntitlementsInterface;
import com.omnissa.access.approval.model.ApprovalChain;
import com.omnissa.access.approval.model.ApprovalStage;
import com.omnissa.access.approval.model.ApprovalStep;
import com.omnissa.access.approval.model.AuditEvent;
import com.omnissa.access.approval.model.AutoRule;
import com.omnissa.access.approval.model.CalloutOperation;
import com.omnissa.access.approval.model.CalloutRequest;
import com.omnissa.access.approval.model.CalloutResponse;
import com.omnissa.access.approval.model.DecisionOutcome;
import com.omnissa.access.approval.model.GroupLookup;
import com.omnissa.access.approval.model.GroupMember;
import com.omnissa.access.approval.model.HubNotificationOutcome;
import com.omnissa.access.approval.repository.ApprovalChainRepository;
import com.omnissa.access.approval.repository.ApprovalStageRepository;
import com.omnissa.access.approval.repository.ApprovalStepRepository;
import com.omnissa.access.approval.repository.ApprovalsRepository;
import com.omnissa.access.approval.repository.AuditEventRepository;
import com.omnissa.access.approval.service.AccessGroupService;
import com.omnissa.access.approval.service.ApprovalChainService;
import com.omnissa.access.approval.service.ApprovalStepService;
import com.omnissa.access.approval.service.ChainTimeoutService;
import com.omnissa.access.approval.service.EscalationService;
import com.omnissa.access.approval.service.HubNotificationService;
import com.omnissa.access.approval.update.RegistryClient;
import com.omnissa.access.approval.util.MailNotification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * A chain end to end through the real endpoints: each approver's choice,
 * settings and message are kept for the next one, a rejection before the last
 * stage does not end the request, and only the final approver's decision
 * reaches Omnissa Access. Until 1.26.0 the settings picked before the last
 * stage were dropped, so "5 minutes" at stage 1 became permanent access.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:chain-decision-flow;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "omnissa.api.username=",
        "omnissa.bootstrap.url="
})
class ChainDecisionFlowTest {

    private static final String ID = "req-chain";

    @Autowired private MockMvc mockMvc;
    @Autowired private ApprovalChainRepository chains;
    @Autowired private ApprovalStageRepository stages;
    @Autowired private ApprovalStepRepository steps;
    @Autowired private ApprovalsRepository requests;
    @Autowired private AuditEventRepository audit;
    @Autowired private ApprovalStepService stepService;

    @MockitoBean private ApprovalsInterface access;
    @MockitoBean private EntitlementsInterface entitlements;
    @MockitoBean private MailNotification mail;
    @MockitoBean private HubNotificationService hub;
    @MockitoBean private RegistryClient registryClient;
    @MockitoBean private AccessGroupService groups;

    @Autowired private ChainTimeoutService timeouts;
    @Autowired private EscalationService escalation;
    @Autowired private ApprovalChainService chainService;

    private Long chainId;

    @BeforeEach
    void seed() {
        steps.deleteAll();
        stages.deleteAll();
        chains.deleteAll();
        requests.deleteAll();
        audit.deleteAll();

        ApprovalChain chain = new ApprovalChain();
        chain.setName("Office Apps");
        chain.setAppPattern("Word");
        chainId = chains.save(chain).getId();
        stage(1, "USER", "alice");
        stage(2, "USER", "bob");
        stage(3, "USER", "carol");
        save(ID, chainId, 1);

        when(entitlements.findRequesterId(any())).thenReturn("scim-1");
        when(hub.notifyUsers(any(), any(), any(), any())).thenReturn(Map.of("scim-1", HubNotificationOutcome.SENT));
        when(mail.sendStageNotification(any(), any())).thenReturn(true);
        when(mail.sendEmailNotification(anyString(), org.mockito.ArgumentMatchers.anyBoolean())).thenReturn(true);
        // What the real implementation does when Access accepts a decision.
        when(access.requestResponse(any())).thenAnswer(call -> {
            CalloutResponse response = call.getArgument(0);
            CalloutRequest stored = requests.findByRequestId(response.getRequestId());
            stored.setState(response.isApproved() ? "approved" : "rejected");
            stored.setResponseMessage(response.getMessage());
            stored.setResponseDate(new Date());
            requests.save(stored);
            return DecisionOutcome.DELIVERED;
        });
    }

    private void stage(int order, String type, String value) {
        ApprovalStage stage = new ApprovalStage();
        stage.setChainId(chainId);
        stage.setStageOrder(order);
        stage.setApproverType(type);
        stage.setApproverValue(value);
        stages.save(stage);
    }

    private ResultActions postAs(RequestPostProcessor who, String path) throws Exception {
        return mockMvc.perform(post("/api/approvals/requests/" + path).with(who).with(csrf()));
    }

    /** Put the current stage's start this many minutes in the past. */
    private void waited(long minutes) {
        CalloutRequest request = requests.findByRequestId(ID);
        request.setStageStartedAt(Date.from(Instant.now().minus(Duration.ofMinutes(minutes))));
        requests.save(request);
    }

    private void limit(Integer minutes) {
        ApprovalChain chain = chains.findById(chainId).orElseThrow();
        chain.setStageTimeoutMinutes(minutes);
        chains.save(chain);
    }

    private void save(String requestId, Long chain, Integer stage) {
        CalloutRequest request = new CalloutRequest(CalloutOperation.activation, requestId, "uuid-1",
                "Word", "jdoe", null, null, null, null, null, null);
        request.setState("pending");
        request.setChainId(chain);
        request.setCurrentStage(stage);
        requests.save(request);
    }

    private static RequestPostProcessor approver(String name) {
        return user(name).roles("APPROVER");
    }

    private ResultActions decide(String who, String json) throws Exception {
        return mockMvc.perform(post("/api/approvals/response").with(approver(who)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private List<String> auditActions() {
        return audit.findAll().stream().map(AuditEvent::getAction).toList();
    }

    @Test
    @DisplayName("a rejection at stage 1 goes on, each approver sees the last one's settings, and the final choice decides")
    void eachStageOverrulesTheLastAndTheFinalOneDecides() throws Exception {
        decide("alice", """
                {"requestId":"req-chain","approved":false,"message":"Not needed","reRequestable":false,"stage":1}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("stage_advanced"))
                .andExpect(jsonPath("$.requesterNotified").value(true));
        decide("bob", """
                {"requestId":"req-chain","approved":true,"message":"Needed for a project","ttlMinutes":5,
                 "reRequestable":false,"stage":2}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("stage_advanced"));

        verify(access, never()).requestResponse(any());
        verify(entitlements, never()).revokeAccess(any());
        assertThat(requests.findByRequestId(ID).getState()).isEqualTo("pending");

        mockMvc.perform(get("/api/approvals/requests/req-chain/chain?eligibility=true").with(approver("carol")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.chainName").value("Office Apps"))
                .andExpect(jsonPath("$.currentStage").value(3))
                .andExpect(jsonPath("$.stageCount").value(3))
                .andExpect(jsonPath("$.ineligibleReason").value(nullValue()))
                .andExpect(jsonPath("$.steps", hasSize(2)))
                .andExpect(jsonPath("$.steps[0].approved").value(false))
                .andExpect(jsonPath("$.steps[0].reRequestable").value(false))
                .andExpect(jsonPath("$.steps[0].message").value("Not needed"))
                .andExpect(jsonPath("$.steps[0].decidedBy").value("alice"))
                .andExpect(jsonPath("$.steps[1].overruled").value(true))
                .andExpect(jsonPath("$.steps[1].ttlMinutes").value(5))
                .andExpect(jsonPath("$.steps[1].reRequestable").value(false));

        decide("carol", """
                {"requestId":"req-chain","approved":true,"message":"Approved for an hour","ttlMinutes":60,
                 "reRequestable":true,"stage":3}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("delivered"))
                .andExpect(jsonPath("$.requesterNotified").value(true));

        ArgumentCaptor<CalloutResponse> sent = ArgumentCaptor.forClass(CalloutResponse.class);
        verify(access, times(1)).requestResponse(sent.capture());
        assertThat(sent.getValue().isApproved()).isTrue();
        assertThat(sent.getValue().getMessage()).isEqualTo("Approved for an hour");

        CalloutRequest decided = requests.findByRequestId(ID);
        assertThat(decided.getState()).isEqualTo("approved");
        assertThat(decided.getAccessTtlMinutes()).isEqualTo(60);
        assertThat(decided.getReRequestable()).isTrue();
        assertThat(decided.getDecidedBy()).isEqualTo("carol");

        List<ApprovalStep> recorded = steps.findByRequestIdOrderByIdAsc(ID);
        assertThat(recorded).extracting(ApprovalStep::isFinalStage).containsExactly(false, false, true);
        assertThat(auditActions()).containsExactly("stage-rejected", "stage-approved", "approved");
        assertThat(audit.findAll().get(1).getMessage())
                .contains("Stage 2 of 3 approved by bob, overruling stage 1's rejection")
                .contains("access for 5 minutes, one time only").contains("Needed for a project");
        assertThat(audit.findAll().get(2).getMessage())
                .contains("Approved by carol as the final approver (stage 3 of 3)");

        // One message per stage, and the ordinary decision e-mail for the last.
        verify(mail, times(2)).sendStageNotification(any(), any());
        verify(mail, times(1)).sendEmailNotification(ID, true);
        verify(hub).notifyUsers(eq(List.of("scim-1")), contains("not final"), contains("Not needed"), eq(null));
        verify(hub).notifyUsers(eq(List.of("scim-1")), eq("Request approved"), contains("final decision"), eq(null));
    }

    @Test
    @DisplayName("the final approver can reject what every earlier approver approved")
    void finalRejectionOverrulesApprovals() throws Exception {
        decide("alice", "{\"requestId\":\"req-chain\",\"approved\":true,\"message\":\"ok\"}").andExpect(status().isOk());
        decide("bob", "{\"requestId\":\"req-chain\",\"approved\":true,\"message\":\"ok\"}").andExpect(status().isOk());
        decide("carol", "{\"requestId\":\"req-chain\",\"approved\":false,\"message\":\"No budget\"}")
                .andExpect(status().isOk());

        assertThat(requests.findByRequestId(ID).getState()).isEqualTo("rejected");
        assertThat(audit.findAll().get(2).getMessage()).contains("overruling stage 2's approval");
    }

    @Test
    @DisplayName("a message is required at every stage of a chain, and nothing is stored without one")
    void messageIsRequiredOnAChain() throws Exception {
        for (String message : List.of("", ",\"message\":null", ",\"message\":\"   \"")) {
            decide("alice", "{\"requestId\":\"req-chain\",\"approved\":true" + message + "}")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error", containsString("message to the requester is required")));
        }
        decide("alice", "{\"requestId\":\"req-chain\",\"approved\":true,\"message\":\"" + "x".repeat(256) + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("at most 255")));

        assertThat(steps.findAll()).isEmpty();
        assertThat(requests.findByRequestId(ID).getCurrentStage()).isEqualTo(1);
    }

    @Test
    @DisplayName("a request that is not on a chain is decided as before, with no message and no chain record")
    void unchainedRequestIsUnchanged() throws Exception {
        save("req-plain", null, null);

        decide("zoe", "{\"requestId\":\"req-plain\",\"approved\":true}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("delivered"))
                .andExpect(jsonPath("$.requesterNotified").doesNotExist());

        assertThat(steps.findAll()).isEmpty();
        verify(mail, never()).sendStageNotification(any(), any());
        verify(hub, never()).notifyUsers(any(), any(), any(), any());
        assertThat(audit.findAll().get(0).getMessage()).isEqualTo("Approved by zoe");
        mockMvc.perform(get("/api/approvals/requests/req-plain/chain").with(approver("zoe")))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("a dialog opened before someone else decided is refused, not counted as the next stage")
    void staleStageIsRefused() throws Exception {
        String first = "{\"requestId\":\"req-chain\",\"approved\":true,\"message\":\"ok\",\"stage\":1}";
        mockMvc.perform(post("/api/approvals/response").with(user("root").roles("ADMIN")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(first)).andExpect(status().isOk());
        mockMvc.perform(post("/api/approvals/response").with(user("root2").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(first))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error", containsString("Nothing was submitted")));

        assertThat(steps.findAll()).hasSize(1);
        assertThat(requests.findByRequestId(ID).getCurrentStage()).isEqualTo(2);
    }

    @Test
    @DisplayName("when two approvers submit the same stage together, only one is recorded")
    void simultaneousSubmitsRecordOnce() {
        CalloutRequest request = requests.findByRequestId(ID);
        assertThat(stepService.recordAndAdvance(request, step())).isTrue();
        assertThat(stepService.recordAndAdvance(requests.findByRequestId(ID), step())).isFalse();
        assertThat(steps.findAll()).hasSize(1);
        assertThat(requests.findByRequestId(ID).getCurrentStage()).isEqualTo(2);
    }

    @Test
    @DisplayName("a claim covers one stage: the chain shows it, and the next stage starts unclaimed")
    void claimEndsWithTheStage() throws Exception {
        mockMvc.perform(post("/api/approvals/requests/req-chain/claim").with(approver("alice")).with(csrf()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/approvals/requests/req-chain/chain").with(approver("bob")))
                .andExpect(jsonPath("$.assignedOwner").value("alice"));

        decide("alice", "{\"requestId\":\"req-chain\",\"approved\":true,\"message\":\"ok\"}").andExpect(status().isOk());

        CalloutRequest request = requests.findByRequestId(ID);
        assertThat(request.getAssignedOwner()).isNull();
        assertThat(request.getAssignedAt()).isNull();
        mockMvc.perform(get("/api/approvals/requests/req-chain/chain").with(approver("bob")))
                .andExpect(jsonPath("$.currentStage").value(2))
                .andExpect(jsonPath("$.assignedOwner").value(nullValue()));
        assertThat(audit.findAll().get(1).getMessage()).contains("claim by alice ended");
    }

    private static ApprovalStep step() {
        ApprovalStep step = new ApprovalStep();
        step.setRequestId(ID);
        step.setStageNumber(1);
        step.setStageCount(3);
        step.setMessage("ok");
        return step;
    }

    @Test
    @DisplayName("the approver is told when neither e-mail nor Hub reached the requester, and one is enough")
    void deliveryIsReported() throws Exception {
        when(mail.sendStageNotification(any(), any())).thenReturn(false);
        when(hub.notifyUsers(any(), any(), any(), any())).thenReturn(Map.of("scim-1", HubNotificationOutcome.UNAVAILABLE));
        decide("alice", "{\"requestId\":\"req-chain\",\"approved\":true,\"message\":\"ok\"}")
                .andExpect(jsonPath("$.requesterNotified").value(false));

        when(hub.notifyUsers(any(), any(), any(), any())).thenReturn(Map.of("scim-1", HubNotificationOutcome.SENT));
        decide("bob", "{\"requestId\":\"req-chain\",\"approved\":true,\"message\":\"ok\"}")
                .andExpect(jsonPath("$.requesterNotified").value(true));

        List<ApprovalStep> recorded = steps.findByRequestIdOrderByIdAsc(ID);
        assertThat(recorded).hasSize(2);
        assertThat(recorded).extracting(ApprovalStep::isEmailed).containsExactly(false, false);
        assertThat(recorded).extracting(ApprovalStep::isHubNotified).containsExactly(false, true);
    }

    @Test
    @DisplayName("a directory error while looking up the requester does not undo the decision")
    void lookupFailureDoesNotUndoTheDecision() throws Exception {
        when(entitlements.findRequesterId(any())).thenThrow(new IllegalStateException("Access unreachable"));
        decide("alice", "{\"requestId\":\"req-chain\",\"approved\":true,\"message\":\"ok\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("stage_advanced"));
        assertThat(requests.findByRequestId(ID).getCurrentStage()).isEqualTo(2);
    }

    @Test
    @DisplayName("a final decision Access did not receive is not recorded and can be retried")
    void undeliveredFinalDecisionIsNotRecorded() throws Exception {
        save("req-last", chainId, 3);
        org.mockito.Mockito.doReturn(DecisionOutcome.UNREACHABLE).when(access).requestResponse(any());

        decide("carol", "{\"requestId\":\"req-last\",\"approved\":true,\"message\":\"ok\",\"stage\":3}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("unreachable"));

        assertThat(steps.findAll()).isEmpty();
        assertThat(requests.findByRequestId("req-last").getState()).isEqualTo("pending");
        verify(hub, never()).notifyUsers(any(), any(), any(), any());
    }

    @Test
    @DisplayName("someone who does not meet the stage is told why, before and after submitting")
    void ineligibleApproverIsTold() throws Exception {
        mockMvc.perform(get("/api/approvals/requests/req-chain/chain?eligibility=true").with(approver("bob")))
                .andExpect(jsonPath("$.ineligibleReason", containsString("assigned to alice")));
        decide("bob", "{\"requestId\":\"req-chain\",\"approved\":true,\"message\":\"ok\"}")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error", containsString("assigned to alice")));
        assertThat(steps.findAll()).isEmpty();
    }

    @Test
    @DisplayName("a chain deleted while a request is on it leaves one last decision")
    void deletedChainStillDecides() throws Exception {
        stages.deleteAll();
        chains.deleteAll();
        mockMvc.perform(post("/api/approvals/response").with(user("root").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requestId\":\"req-chain\",\"approved\":true,\"message\":\"ok\",\"stage\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("delivered"));
    }

    @Test
    @DisplayName("only the owner submits; anyone who may decide the stage can take it over")
    void onlyTheOwnerSubmits() throws Exception {
        stages.deleteAll();
        stage(1, "ROLE", "ROLE_APPROVER");
        stage(2, "ROLE", "ROLE_APPROVER");
        postAs(approver("alice"), "req-chain/claim").andExpect(status().isOk());

        String json = "{\"requestId\":\"req-chain\",\"approved\":true,\"message\":\"ok\",\"stage\":1}";
        decide("bob", json).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error", containsString("held by alice")));
        // Not even an administrator submits past the owner without taking over.
        mockMvc.perform(post("/api/approvals/response").with(user("root").roles("ADMIN")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json)).andExpect(status().isConflict());
        postAs(approver("bob"), "req-chain/claim").andExpect(status().isConflict());
        assertThat(steps.findAll()).isEmpty();

        postAs(approver("bob"), "req-chain/take-over").andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedOwner").value("bob"));
        assertThat(audit.findAll().get(1).getMessage()).contains("Taken over by bob from alice");
        mockMvc.perform(get("/api/approvals/requests/req-chain/chain").with(approver("bob")))
                .andExpect(jsonPath("$.heldByCaller").value(true));
        mockMvc.perform(get("/api/approvals/requests/req-chain/chain").with(approver("alice")))
                .andExpect(jsonPath("$.heldByCaller").value(false));
        decide("alice", json).andExpect(status().isConflict());
        decide("bob", json).andExpect(status().isOk());
    }

    @Test
    @DisplayName("closing the dialog releases only the caller's own claim")
    void releaseMineLeavesOthersAlone() throws Exception {
        postAs(approver("alice"), "req-chain/claim").andExpect(status().isOk());
        postAs(approver("bob"), "req-chain/release?mine=true").andExpect(status().isOk());
        assertThat(requests.findByRequestId(ID).getAssignedOwner()).isEqualTo("alice");
        postAs(approver("alice"), "req-chain/release?mine=true").andExpect(status().isOk());
        assertThat(requests.findByRequestId(ID).getAssignedOwner()).isNull();
    }

    @Test
    @DisplayName("a stage can only be claimed, taken over or assigned by or to someone who may decide it")
    void ownershipNeedsEligibility() throws Exception {
        postAs(approver("bob"), "req-chain/claim").andExpect(status().isForbidden());
        postAs(approver("bob"), "req-chain/take-over").andExpect(status().isForbidden());
        postAs(user("vic").roles("VIEWER"), "req-chain/take-over").andExpect(status().isForbidden());
        mockMvc.perform(post("/api/approvals/requests/req-chain/assign").with(approver("bob")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"assignee\":\"carol\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error", containsString("can't decide")));
        mockMvc.perform(post("/api/approvals/requests/req-chain/assign").with(approver("bob")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"assignee\":\"alice\"}"))
                .andExpect(status().isOk());

        save("req-plain", null, null);
        postAs(approver("bob"), "req-plain/claim").andExpect(status().isOk());
        decide("zoe", "{\"requestId\":\"req-plain\",\"approved\":true}").andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value("delivered"));
    }

    @Test
    @DisplayName("one person cannot decide two stages of a request, but an admin can")
    void onePersonOneStage() throws Exception {
        stages.deleteAll();
        stage(1, "ROLE", "ROLE_APPROVER");
        stage(2, "ROLE", "ROLE_APPROVER");
        stage(3, "ROLE", "ROLE_ADMIN");
        String json = "{\"requestId\":\"req-chain\",\"approved\":true,\"message\":\"ok\"}";
        decide("alice", json).andExpect(status().isOk());
        decide("alice", json).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error", containsString("You decided stage 1")));
        postAs(approver("alice"), "req-chain/claim").andExpect(status().isForbidden());

        for (int i = 0; i < 2; i++) {
            mockMvc.perform(post("/api/approvals/response").with(user("root").roles("ADMIN")).with(csrf())
                    .contentType(MediaType.APPLICATION_JSON).content(json)).andExpect(status().isOk());
        }
        assertThat(requests.findByRequestId(ID).getState()).isEqualTo("approved");
    }

    @Test
    @DisplayName("a stage that waits past the limit declines the whole request and says why everywhere")
    void stageTimeLimitDeclinesTheRequest() throws Exception {
        limit(60);
        decide("alice", "{\"requestId\":\"req-chain\",\"approved\":true,\"message\":\"ok\",\"ttlMinutes\":5}")
                .andExpect(status().isOk());
        postAs(approver("bob"), "req-chain/claim").andExpect(status().isOk());
        waited(59);
        assertThat(timeouts.declineOverdue()).as("not due yet").isZero();

        waited(61);
        assertThat(timeouts.declineOverdue()).isEqualTo(1);
        assertThat(timeouts.declineOverdue()).as("declined once").isZero();

        CalloutRequest declined = requests.findByRequestId(ID);
        assertThat(declined.getState()).isEqualTo("rejected");
        assertThat(declined.getReRequestable()).as("the user is not blocked").isTrue();
        assertThat(declined.getResponseMessage()).contains("nobody decided stage 2 of 3 within 1 hour");
        verify(entitlements, never()).revokeAccess(any());
        ArgumentCaptor<CalloutResponse> sent = ArgumentCaptor.forClass(CalloutResponse.class);
        verify(access, times(1)).requestResponse(sent.capture());
        assertThat(sent.getValue().isApproved()).isFalse();

        ApprovalStep last = steps.findByRequestIdOrderByIdAsc(ID).get(1);
        assertThat(last.isTimedOut()).isTrue();
        assertThat(last.isFinalStage()).isTrue();
        assertThat(last.getStageNumber()).isEqualTo(2);
        assertThat(last.getDecidedBy()).isEqualTo("system");

        AuditEvent entry = audit.findAll().get(audit.findAll().size() - 1);
        assertThat(entry.getAction()).isEqualTo("stage-timed-out");
        assertThat(entry.getAdminUsername()).isEqualTo("system");
        assertThat(entry.getMessage()).contains("stage 2 of 3 in approval chain \"Office Apps\"")
                .contains("longer than its limit of 1 hour").contains("waiting for bob")
                .contains("held by bob").contains("Stage 1 was approved by alice");
        verify(mail).sendEmailNotification(ID, false);
        verify(hub).notifyUsers(eq(List.of("scim-1")), eq("Request denied"), contains("within 1 hour"), eq(null));
    }

    @Test
    @DisplayName("each stage gets the full time, chains without a limit wait, and an unreachable Access is retried")
    void stageTimeLimitEdges() throws Exception {
        waited(100_000);
        assertThat(timeouts.declineOverdue()).as("no limit set").isZero();

        limit(60);
        decide("alice", "{\"requestId\":\"req-chain\",\"approved\":true,\"message\":\"ok\"}").andExpect(status().isOk());
        assertThat(timeouts.declineOverdue()).as("stage 2 has only just started").isZero();

        CalloutRequest old = requests.findByRequestId(ID);
        old.setStageStartedAt(null);
        old.setReceivedDate(Date.from(Instant.now().minus(Duration.ofDays(90))));
        requests.save(old);
        assertThat(timeouts.declineOverdue()).as("entered the chain before the clock existed").isZero();
        assertThat(requests.findByRequestId(ID).getStageStartedAt()).isNotNull();

        waited(61);
        org.mockito.Mockito.doReturn(DecisionOutcome.UNREACHABLE).when(access).requestResponse(any());
        assertThat(timeouts.declineOverdue()).isZero();
        assertThat(requests.findByRequestId(ID).getState()).isEqualTo("pending");
        assertThat(steps.findAll()).hasSize(1);
    }

    @Test
    @DisplayName("each stage gets its own reminder, sent to that stage's approvers")
    void remindersArePerStage() throws Exception {
        stages.deleteAll();
        stage(1, "GROUP", "Office Managers");
        stage(2, "GROUP", "Team Leads");
        when(groups.resolveMembers("Office Managers")).thenReturn(List.of(member("m-1")));
        when(groups.resolveMembers("Team Leads")).thenReturn(List.of(member("t-1"), member("t-2")));
        AutoRule rule = new AutoRule();
        rule.setId(7L);
        rule.setAction("reject");
        rule.setExpiryDays(30);
        rule.setEscalateAfterMinutes(60);

        waited(61);
        assertThat(escalation.escalateFor(rule)).isEqualTo(1);
        assertThat(escalation.escalateFor(rule)).as("once per stage").isZero();
        verify(hub).notifyUsers(eq(List.of("m-1")), contains("Still waiting"), contains("at stage 1"), any());

        mockMvc.perform(post("/api/approvals/response").with(user("root").roles("ADMIN")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"requestId\":\"req-chain\",\"approved\":true,\"message\":\"ok\"}")).andExpect(status().isOk());
        assertThat(requests.findByRequestId(ID).getEscalationStage()).isNull();
        assertThat(escalation.escalateFor(rule)).as("stage 2 has only just started").isZero();
        waited(61);
        assertThat(escalation.escalateFor(rule)).isEqualTo(1);
        verify(hub).notifyUsers(eq(List.of("t-1", "t-2")), contains("Still waiting"), contains("at stage 2"), any());
    }

    @Test
    @DisplayName("someone who decided an earlier stage is not asked to decide the next one; admins are, if nobody is left")
    void earlierDecidersAreNotAskedAgain() throws Exception {
        stages.deleteAll();
        stage(1, "GROUP", "Team Leads");
        stage(2, "GROUP", "Team Leads");
        when(groups.resolveMembers("Team Leads")).thenReturn(List.of(member("alice"), member("bob")));
        ApprovalStep first = step();
        first.setDecidedBy("alice");
        first.setApproved(true);
        first.setTtlMinutes(480);
        steps.save(first);

        CalloutRequest request = requests.findByRequestId(ID);
        chainService.notifyStageApprovers(request, chainId, chainService.stagesFor(chainId).get(1), first);
        verify(hub).notifyUsers(eq(List.of("bob")), any(), contains("access for 8 hours"), any());
    }

    private static GroupMember member(String scimId) {
        return new GroupMember(scimId, scimId, scimId, scimId + "@example.com", null);
    }

    @Test
    @DisplayName("saving a stage checks the Access group, stores its id and keeps its name")
    void groupStagesAreChecked() throws Exception {
        String id = "11111111-2222-3333-4444-555555555555";
        when(groups.lookup("Office Managers")).thenReturn(new GroupLookup(GroupLookup.Status.FOUND, id, "Office Managers"));
        when(groups.lookup("Nobody")).thenReturn(GroupLookup.of(GroupLookup.Status.NOT_FOUND));
        when(groups.lookup("Twice")).thenReturn(GroupLookup.of(GroupLookup.Status.AMBIGUOUS));
        when(groups.lookup("Offline")).thenReturn(GroupLookup.of(GroupLookup.Status.UNREACHABLE));

        saveGroupStage("Office Managers").andExpect(status().isOk())
                .andExpect(jsonPath("$[0].approverValue").value(id))
                .andExpect(jsonPath("$[0].approverLabel").value("Office Managers"));
        saveGroupStage("Nobody").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("no group called")));
        saveGroupStage("Twice").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("more than one group")));
        assertThat(stages.findByChainIdOrderByStageOrderAsc(chainId)).as("a refused save changes nothing")
                .extracting(ApprovalStage::getApproverValue).containsExactly(id);
        saveGroupStage("Offline").andExpect(status().isOk()).andExpect(jsonPath("$[0].approverValue").value("Offline"));
    }

    private ResultActions saveGroupStage(String group) throws Exception {
        return mockMvc.perform(put("/api/chains/" + chainId + "/stages").with(user("root").roles("ADMIN")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("[{\"approverType\":\"GROUP\",\"approverValue\":\"" + group + "\"}]"));
    }

    @Test
    @DisplayName("the chain check names stages nobody can decide")
    void chainCheckExplains() throws Exception {
        stages.deleteAll();
        stage(1, "GROUP", "Office Managers");
        stage(2, "ROLE", "ROLE_APPROVER");
        when(groups.lookup("Office Managers")).thenReturn(new GroupLookup(GroupLookup.Status.FOUND, "g", "Office Managers"));
        when(groups.resolveMembers("Office Managers")).thenReturn(List.of(member("m-1")));
        mockMvc.perform(get("/api/chains/" + chainId + "/check").with(user("root").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].people").value(0))
                .andExpect(jsonPath("$[0].problem", containsString("Nobody in the group \"Office Managers\" is an Approver")))
                .andExpect(jsonPath("$[1].problem", containsString("OMNISSA_ROLE_MAP gives that role to no group")));
    }

    @Test
    @DisplayName("the stage limit is validated, and zero means no limit")
    void stageLimitIsValidated() throws Exception {
        for (String[] c : new String[][]{{"4", "400"}, {"-5", "400"}, {"600000", "400"}, {"0", "200"}, {"4320", "200"}}) {
            mockMvc.perform(put("/api/chains/" + chainId).with(user("root").roles("ADMIN")).with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"enabled\":true,\"name\":\"Office Apps\",\"appPattern\":\"Word\",\"stageTimeoutMinutes\":" + c[0] + "}"))
                    .andExpect(status().is(Integer.parseInt(c[1])));
        }
        assertThat(chains.findById(chainId).orElseThrow().getStageTimeoutMinutes()).isEqualTo(4320);
    }

    @Test
    @DisplayName("deleting a request removes its recorded stages")
    void deletingARequestRemovesItsSteps() throws Exception {
        decide("alice", "{\"requestId\":\"req-chain\",\"approved\":true,\"message\":\"ok\"}").andExpect(status().isOk());
        CalloutRequest request = requests.findByRequestId(ID);
        request.setState("expired");
        requests.save(request);

        mockMvc.perform(delete("/api/approvals/requests/req-chain").with(user("root").roles("ADMIN")).with(csrf()))
                .andExpect(status().isOk());
        assertThat(steps.findAll()).isEmpty();
    }
}
