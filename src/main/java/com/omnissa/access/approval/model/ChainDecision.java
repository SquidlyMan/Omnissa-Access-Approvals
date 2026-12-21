package com.omnissa.access.approval.model;

/**
 * Result of deciding one stage of a chain.
 *
 * @param requesterNotified whether the approver's message reached at least one
 *                          channel to the requester. The approver is told when
 *                          it did not, because the message is required.
 */
public record ChainDecision(DecisionOutcome outcome, boolean requesterNotified) {
}
