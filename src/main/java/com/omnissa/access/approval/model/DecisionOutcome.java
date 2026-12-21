package com.omnissa.access.approval.model;

/**
 * Result of processing an approval decision — either delivering it (PUT) to
 * Omnissa Access, or, for a multi-stage chain (#53), advancing it internally
 * without contacting Access at all.
 */
public enum DecisionOutcome {

    /** Access accepted the decision; the local request is approved/rejected. */
    DELIVERED,

    /**
     * Access answered 4xx — the request no longer exists there. The local
     * request has been moved to the "expired" state.
     */
    EXPIRED,

    /**
     * Access was unreachable or answered 5xx — transient. The local request
     * is left pending so the decision can be retried.
     */
    UNREACHABLE,

    /**
     * A decision on a chained request (#53) at a stage before the last one.
     * Nothing was sent to Access — {@code currentStage} advanced and the
     * request stays pending, now awaiting the next stage's decision. Since
     * 1.26.0 a rejection does the same: each approver can overrule the one
     * before, and only the final stage's choice goes to Access.
     */
    STAGE_ADVANCED,

    /**
     * A decision on a chained request that has moved on since the approver
     * opened it. Nothing was stored or sent.
     */
    STAGE_CHANGED
}
