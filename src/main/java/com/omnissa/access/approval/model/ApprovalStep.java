package com.omnissa.access.approval.model;

import jakarta.annotation.Nullable;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;

import java.util.Date;

/**
 * What one approver decided at one stage of an {@link ApprovalChain}: the
 * choice, its settings and the message to the requester.
 *
 * <p>Until 1.26.0 a non-final stage kept only a counter and an audit line, so
 * the next approver could not see what was decided before them, and the access
 * duration an earlier approver picked was silently dropped. Each row is a
 * recommendation to the next stage. Only the final stage's row
 * ({@link #finalStage}) is the decision Omnissa Access received.
 *
 * <p>Names are copied rather than referenced: a chain can be edited or deleted
 * while its requests live on, and the record must still say what was decided.
 */
@Entity
@Table(indexes = @Index(name = "idx_approval_step_request", columnList = "requestId"))
public class ApprovalStep {

    /**
     * Longest message an approver can send. The final stage's message is also
     * stored on {@link CalloutRequest}, whose column holds 255 characters.
     */
    public static final int MAX_MESSAGE_LENGTH = 255;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String requestId;
    private Long chainId;

    @Nullable
    private String chainName;

    /** 1-based stage this decision was made at. */
    private int stageNumber;

    /** How many stages the chain had at the time. */
    private int stageCount;

    private boolean approved;

    /** True when this was the last stage, so this is the decision sent to Access. */
    private boolean finalStage;

    /** True when this reversed the previous stage's approve or reject. */
    private boolean overruled;

    /** True when nobody decided in time and the tool declined the whole request. */
    private boolean timedOut;

    @Column(length = MAX_MESSAGE_LENGTH)
    private String message;

    /** Access duration for an approval; null = permanent. Always null on a rejection. */
    @Nullable
    private Integer ttlMinutes;

    /**
     * Whether the user may ask again: after a timed approval expires, or after
     * a rejection. Null on a permanent approval, where it has no meaning.
     */
    @Nullable
    private Boolean reRequestable;

    private String decidedBy;

    @Temporal(TemporalType.TIMESTAMP)
    private Date decidedAt;

    /** Whether the message was handed to the mail server for the requester. */
    private boolean emailed;

    /** Whether Access accepted an Intelligent Hub notification for the requester. */
    private boolean hubNotified;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }

    public Long getChainId() { return chainId; }
    public void setChainId(Long chainId) { this.chainId = chainId; }

    @Nullable public String getChainName() { return chainName; }
    public void setChainName(@Nullable String chainName) { this.chainName = chainName; }

    public int getStageNumber() { return stageNumber; }
    public void setStageNumber(int stageNumber) { this.stageNumber = stageNumber; }

    public int getStageCount() { return stageCount; }
    public void setStageCount(int stageCount) { this.stageCount = stageCount; }

    public boolean isApproved() { return approved; }
    public void setApproved(boolean approved) { this.approved = approved; }

    public boolean isFinalStage() { return finalStage; }
    public void setFinalStage(boolean finalStage) { this.finalStage = finalStage; }

    public boolean isOverruled() { return overruled; }
    public void setOverruled(boolean overruled) { this.overruled = overruled; }

    public boolean isTimedOut() { return timedOut; }
    public void setTimedOut(boolean timedOut) { this.timedOut = timedOut; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    @Nullable public Integer getTtlMinutes() { return ttlMinutes; }
    public void setTtlMinutes(@Nullable Integer ttlMinutes) { this.ttlMinutes = ttlMinutes; }

    @Nullable public Boolean getReRequestable() { return reRequestable; }
    public void setReRequestable(@Nullable Boolean reRequestable) { this.reRequestable = reRequestable; }

    public String getDecidedBy() { return decidedBy; }
    public void setDecidedBy(String decidedBy) { this.decidedBy = decidedBy; }

    public Date getDecidedAt() { return decidedAt; }
    public void setDecidedAt(Date decidedAt) { this.decidedAt = decidedAt; }

    public boolean isEmailed() { return emailed; }
    public void setEmailed(boolean emailed) { this.emailed = emailed; }

    public boolean isHubNotified() { return hubNotified; }
    public void setHubNotified(boolean hubNotified) { this.hubNotified = hubNotified; }

    /** The choice and its settings in words, for the audit trail. */
    public String describeSettings() {
        if (approved) {
            if (ttlMinutes == null) {
                return "permanent access";
            }
            return "access for " + com.omnissa.access.approval.util.WebhookNotifier.humanDuration(ttlMinutes) + ", "
                    + (Boolean.FALSE.equals(reRequestable) ? "one time only" : "may request again after");
        }
        return Boolean.FALSE.equals(reRequestable)
                ? "permanent, blocked from requesting again" : "temporary, may request again";
    }
}
