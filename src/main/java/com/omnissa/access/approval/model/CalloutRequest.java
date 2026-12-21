package com.omnissa.access.approval.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import jakarta.persistence.*;

import java.io.Serializable;
import java.util.Date;
import java.util.HashMap;
import java.util.List;

@Entity
public class CalloutRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String MEDIA_TYPE_NAME = "application/vnd.vmware.horizon.manager.approval.responseMessage+json";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Nonnull
    private CalloutOperation operation;

    @Nonnull
    private String requestId;

    @Nonnull
    private String resourceUuid;

    @Nullable
    private String resourceName;

    @Nonnull
    private String userId;

    @Nullable
    private String userDeviceId;

    @Nullable
    @Lob
    private HashMap<String, List<String>> userAttributes;

    @Nullable
    private String userDeviceName;

    @Nullable
    @Transient
    private HashMap<String, String> deviceProperties;

    @Nullable
    private String notes;

    @Nullable
    @Transient
    private List<String> categories;

    @Temporal(value = TemporalType.TIMESTAMP)
    private Date receivedDate = new Date();

    @Temporal(value = TemporalType.TIMESTAMP)
    private Date responseDate;

    @Nullable
    private String responseMessage;

    /** Admin (or "system"/rule) that decided this request. */
    @Nullable
    private String decidedBy;

    private String state;

    // --- JIT / time-bound access (#49). All nullable → null = permanent grant. ---

    /** Granted access duration in minutes; null = permanent (default behavior). */
    @Nullable
    private Integer accessTtlMinutes;

    /** When the grant expires (= approval time + TTL). The expiry sweep revokes past this. */
    @Nullable
    @Temporal(value = TemporalType.TIMESTAMP)
    private Date accessExpiresAt;

    /** When the scheduler removed the entitlement in Access. */
    @Nullable
    @Temporal(value = TemporalType.TIMESTAMP)
    private Date revokedAt;

    /**
     * The requester's Access SCIM id, resolved and stored at approval time. The
     * inbound callout only carries a numeric userId that Access cannot map back
     * to a SCIM id, so we capture it once (when granting) and reuse it to add the
     * exclusion at expiry. Nullable = not yet/again resolved.
     */
    @Nullable
    private String scimUserId;

    /**
     * JIT re-request policy (#49). true (Option 2, default) = after the timed
     * grant expires and the user is excluded, lift the exclusion after a short
     * hold so the app becomes requestable again. false (Option 1) = permanent
     * revoke; the app never reappears. Null = permanent grant (no TTL).
     */
    @Nullable
    private Boolean reRequestable;

    /** How the user gets the app: "USER" (direct) or "GROUP". Detected at grant. */
    @Nullable
    private String assignmentType;

    /**
     * The user's Deployment Type in Access ("USER_ACTIVATED" or "AUTOMATIC"),
     * captured when access is granted so a later restore re-creates the original
     * assignment instead of silently converting an Automatic user to
     * User-Activated. Null = unknown; restore falls back to USER_ACTIVATED.
     */
    @Nullable
    private String activationPolicy;

    /** When to lift the exclusion for a re-requestable grant (= revoke time + hold). */
    @Nullable
    @Temporal(value = TemporalType.TIMESTAMP)
    private Date restoreAt;

    /** When the exclusion was lifted and the app re-opened for request. */
    @Nullable
    @Temporal(value = TemporalType.TIMESTAMP)
    private Date restoredAt;

    // --- Multi-stage approval chains (#53). Both nullable → null = today's
    // single-decision flow, unchanged. See ApprovalChain/ApprovalStage. ---

    /** The {@link ApprovalChain} this request was routed to at arrival; null = not chained. */
    @Nullable
    private Long chainId;

    /**
     * 1-based stage currently awaiting a decision. {@code state} stays
     * "pending" for the whole chain (not a separate "awaiting-stage" value)
     * so a chained request remains visible in the existing queue view
     * without any UI change — this field is the source of truth for chain
     * progress, not the state column.
     */
    @Nullable
    private Integer currentStage;

    /** When the current chain stage began waiting. Reminders and the stage time limit count from here. */
    @Nullable
    @Temporal(value = TemporalType.TIMESTAMP)
    private Date stageStartedAt;

    // --- Delegation and escalation (#51). All nullable → null = unclaimed,
    // never escalated; today's behaviour, unchanged. ---

    /**
     * App-identity string of the approver who holds this request — set from
     * their own session when they Claim it, or by an admin/approver when they
     * Assign it to someone. <strong>Advisory only, never authorization</strong>
     * (design decision D1): any APPROVER may still decide any request, claimed
     * or not. A claim that could deny a decision would turn a convenience into
     * an outage the moment its owner became unavailable.
     */
    @Nullable
    private String assignedOwner;

    /** When the claim/assignment was made — also the TTL clock for auto-release. */
    @Nullable
    @Temporal(value = TemporalType.TIMESTAMP)
    private Date assignedAt;

    /** When escalation fired; null = not yet. */
    @Nullable
    @Temporal(value = TemporalType.TIMESTAMP)
    private Date escalatedAt;

    /**
     * Which escalation stage has fired: null/0 none, 1 fired. A counter rather
     * than a boolean so a second stage needs no schema change.
     */
    @Nullable
    private Integer escalationStage;

    public CalloutRequest() {}

    public CalloutRequest(@Nonnull String userId) {
        this.userId = userId;
    }

    @JsonCreator
    public CalloutRequest(
            @Nonnull  @JsonProperty("operation")       final CalloutOperation operation,
            @Nonnull  @JsonProperty("requestId")       final String requestId,
            @Nonnull  @JsonProperty("resourceUuid")    final String resourceUuid,
            @Nullable @JsonProperty("resourceName")    final String resourceName,
            @Nonnull  @JsonProperty("userId")          final String userId,
            @Nullable @JsonProperty("userAttributes")  final HashMap<String, List<String>> userAttributes,
            @Nullable @JsonProperty("userDeviceId")    final String userDeviceId,
            @Nullable @JsonProperty("userDeviceName")  final String userDeviceName,
            @Nullable @JsonProperty("deviceProperties") final HashMap<String, String> deviceProperties,
            @Nullable @JsonProperty("notes")           final String notes,
            @Nullable @JsonProperty("categories")      final List<String> categories) {
        this.operation = operation;
        this.requestId = requestId;
        this.resourceUuid = resourceUuid;
        this.resourceName = resourceName;
        this.userId = userId;
        this.userAttributes = userAttributes;
        this.deviceProperties = deviceProperties;
        this.userDeviceId = userDeviceId;
        this.userDeviceName = userDeviceName;
        this.notes = notes;
        this.categories = categories;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    @Nonnull public CalloutOperation getOperation() { return operation; }
    @Nonnull public String getRequestId() { return requestId; }
    @Nonnull public String getResourceUuid() { return resourceUuid; }
    @Nullable public String getResourceName() { return resourceName; }
    @Nonnull public String getUserId() { return userId; }
    @Nullable public HashMap<String, List<String>> getUserAttributes() { return userAttributes; }
    @Nullable public String getUserDeviceId() { return userDeviceId; }
    @Nullable public String getUserDeviceName() { return userDeviceName; }
    @Nullable public HashMap<String, String> getDeviceProperties() { return deviceProperties; }
    @Nullable public String getNotes() { return notes; }
    @Nullable public List<String> getCategories() { return categories; }

    public Date getReceivedDate() { return receivedDate; }
    public void setReceivedDate(Date receivedDate) { this.receivedDate = receivedDate; }

    public Date getResponseDate() { return responseDate; }
    public void setResponseDate(Date responseDate) { this.responseDate = responseDate; }

    public String getState() { return state; }
    public void setState(String state) { this.state = state; }

    @Nullable public String getResponseMessage() { return responseMessage; }
    public void setResponseMessage(@Nullable String responseMessage) { this.responseMessage = responseMessage; }

    @Nullable public String getDecidedBy() { return decidedBy; }
    public void setDecidedBy(@Nullable String decidedBy) { this.decidedBy = decidedBy; }

    @Nullable public Integer getAccessTtlMinutes() { return accessTtlMinutes; }
    public void setAccessTtlMinutes(@Nullable Integer accessTtlMinutes) { this.accessTtlMinutes = accessTtlMinutes; }

    @Nullable public Date getAccessExpiresAt() { return accessExpiresAt; }
    public void setAccessExpiresAt(@Nullable Date accessExpiresAt) { this.accessExpiresAt = accessExpiresAt; }

    @Nullable public Date getRevokedAt() { return revokedAt; }
    public void setRevokedAt(@Nullable Date revokedAt) { this.revokedAt = revokedAt; }

    @Nullable public String getScimUserId() { return scimUserId; }
    public void setScimUserId(@Nullable String scimUserId) { this.scimUserId = scimUserId; }

    @Nullable public Boolean getReRequestable() { return reRequestable; }
    public void setReRequestable(@Nullable Boolean reRequestable) { this.reRequestable = reRequestable; }

    @Nullable public String getAssignmentType() { return assignmentType; }
    public void setAssignmentType(@Nullable String assignmentType) { this.assignmentType = assignmentType; }

    @Nullable public String getActivationPolicy() { return activationPolicy; }
    public void setActivationPolicy(@Nullable String activationPolicy) { this.activationPolicy = activationPolicy; }

    @Nullable public Date getRestoreAt() { return restoreAt; }
    public void setRestoreAt(@Nullable Date restoreAt) { this.restoreAt = restoreAt; }

    @Nullable public Date getRestoredAt() { return restoredAt; }
    public void setRestoredAt(@Nullable Date restoredAt) { this.restoredAt = restoredAt; }

    @Nullable public Long getChainId() { return chainId; }
    public void setChainId(@Nullable Long chainId) { this.chainId = chainId; }

    @Nullable public Integer getCurrentStage() { return currentStage; }
    public void setCurrentStage(@Nullable Integer currentStage) { this.currentStage = currentStage; }

    @Nullable public String getAssignedOwner() { return assignedOwner; }
    public void setAssignedOwner(@Nullable String assignedOwner) { this.assignedOwner = assignedOwner; }

    @Nullable public Date getAssignedAt() { return assignedAt; }
    public void setAssignedAt(@Nullable Date assignedAt) { this.assignedAt = assignedAt; }

    @Nullable public Date getEscalatedAt() { return escalatedAt; }
    public void setEscalatedAt(@Nullable Date escalatedAt) { this.escalatedAt = escalatedAt; }

    @Nullable public Integer getEscalationStage() { return escalationStage; }
    public void setEscalationStage(@Nullable Integer escalationStage) { this.escalationStage = escalationStage; }

    @Override
    public String toString() {
        return "CalloutRequest{id=" + id + ", operation=" + operation + ", requestId='" + requestId +
                "', resourceName='" + resourceName + "', userId='" + userId + "', state='" + state + "'}";
    }

    @Nullable public Date getStageStartedAt() { return stageStartedAt; }
    public void setStageStartedAt(@Nullable Date stageStartedAt) { this.stageStartedAt = stageStartedAt; }
}
