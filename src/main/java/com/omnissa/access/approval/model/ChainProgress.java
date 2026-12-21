package com.omnissa.access.approval.model;

import jakarta.annotation.Nullable;

import java.util.Date;
import java.util.List;

/**
 * Where a request stands in its approval chain, for the review dialog and the
 * request page.
 *
 * @param chainName        null when the chain has been deleted and no stage was recorded
 * @param currentStage     1-based stage awaiting a decision, or the last one decided
 * @param stageCount       stages the chain has now
 * @param stages           the chain's stages as configured now
 * @param steps            decisions made so far, oldest first
 * @param assignedOwner    who claimed or was assigned the current stage; null when nobody
 * @param assignedAt       when they did
 * @param heldByCaller     whether that is the person asking
 * @param deadline         when the request is declined if this stage is still waiting; null = no limit
 * @param ineligibleReason why the caller may not decide the current stage; null
 *                         when they may, or when it was not asked for
 */
public record ChainProgress(@Nullable String chainName, int currentStage, int stageCount,
                            List<ApprovalStage> stages, List<ApprovalStep> steps,
                            @Nullable String assignedOwner, @Nullable Date assignedAt, boolean heldByCaller,
                            @Nullable Date deadline, @Nullable String ineligibleReason) {
}
