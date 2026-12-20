import type { ApprovalStage, ApprovalStep } from '../types'
import { formatDuration } from '../utils/duration'

/**
 * Longest message an approver can send, mirrored from ApprovalStep on the
 * server. The final message is stored in a 255-character column.
 */
export const MAX_MESSAGE_LENGTH = 255

/** Who may decide a stage, in words. */
export function describeStage(stage: Pick<ApprovalStage, 'approverType' | 'approverValue'>): string {
  if (stage.approverType === 'ROLE') return `Anyone with the ${stage.approverValue} role`
  if (stage.approverType === 'USER') return `${stage.approverValue} specifically`
  return `Anyone in Access group "${stage.approverValue}"`
}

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
