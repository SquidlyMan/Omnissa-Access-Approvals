import type { ApprovalStage, ApprovalStep } from '../types'
import { formatDuration } from '../utils/duration'
import { roleLabelOf } from './accounts'

/**
 * Longest message an approver can send, mirrored from ApprovalStep on the
 * server. The final message is stored in a 255-character column.
 */
export const MAX_MESSAGE_LENGTH = 255

/** Who may decide a stage, in words. */
export function describeStage(stage: Pick<ApprovalStage, 'approverType' | 'approverValue' | 'approverLabel'>): string {
  if (stage.approverType === 'ROLE') return `Anyone with the ${roleLabelOf(stage.approverValue)} role`
  if (stage.approverType === 'USER') return `${stage.approverValue} specifically`
  return `Anyone in Access group "${stage.approverLabel ?? stage.approverValue}"`
}

/** Choices for how long one stage may wait. null = no limit. */
export const STAGE_LIMITS: { label: string; minutes: number | null }[] = [
  { label: 'No limit', minutes: null },
  { label: '4 hours', minutes: 240 },
  { label: '8 hours', minutes: 480 },
  { label: '1 day', minutes: 1440 },
  { label: '2 days', minutes: 2880 },
  { label: '3 days', minutes: 4320 },
  { label: '5 days', minutes: 7200 },
  { label: '7 days', minutes: 10080 },
  { label: '14 days', minutes: 20160 },
]

/** What a new chain starts with, so a forgotten stage cannot hold a request for ever. */
export const DEFAULT_STAGE_LIMIT = 4320

/** The settings an approver picked along with approve or reject. */
export function describeStepSettings(step: ApprovalStep): string {
  if (step.approved) {
    if (step.ttlMinutes == null) return 'Access duration: permanent'
    return `Access duration: ${formatDuration(step.ttlMinutes)}. `
      + (step.reRequestable === false
        ? 'One time only, removed after expiry'
        : 'The user may request again after expiry')
  }
  return step.reRequestable === false
    ? 'Permanent rejection: the user is blocked from requesting again'
    : 'Temporary rejection: the user may request again'
}
