package com.omnissa.access.approval.model;

import jakarta.annotation.Nullable;

/**
 * Whether a chain's stage can work, looked up live in Omnissa Access.
 *
 * @param people  how many people besides administrators can decide the stage
 * @param problem what is wrong in words; null when nothing is
 */
public record StageCheck(int stageOrder, int people, @Nullable String problem) {
}
