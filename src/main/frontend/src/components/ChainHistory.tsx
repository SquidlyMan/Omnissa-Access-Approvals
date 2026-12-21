import type { ChainProgress } from '../types'
import { describeStage, describeStepSettings } from '../lib/chains'
import { describeAge, ownerLabel } from './DelegationPanel'

/**
 * Every stage of a request's approval chain: what was decided, by whom, with
 * which settings and message, and what is still to come. Shown on the request
 * page and, above the choices, in the review dialog.
 */
export default function ChainHistory({ progress, pending, owner, assignedAt }: {
  progress: ChainProgress
  pending: boolean
  /** Who holds the stage awaiting a decision. Passed in so the request page can show a claim made on it at once. */
  owner?: string | null
  assignedAt?: string | null
}) {
  const decided = progress.steps.length > 0 ? Math.max(...progress.steps.map(s => s.stageNumber)) : 0
  // Once decided, only what happened matters; the chain may have been edited since.
  const last = pending ? Math.max(progress.stageCount, progress.currentStage) : Math.max(decided, progress.currentStage)

  return (
    <ol className="space-y-2">
      {Array.from({ length: last }, (_, i) => i + 1).map(n => {
        const step = progress.steps.find(s => s.stageNumber === n)
        const stage = progress.stages.find(s => s.stageOrder === n)
        const isFinal = step ? step.finalStage : pending && n === last
        return (
          <li key={n} className="rounded-lg border border-gray-200 bg-white px-3 py-2 text-sm">
            <div className="flex flex-wrap items-center gap-x-2 gap-y-1">
              <span className="text-xs font-medium text-gray-500">Stage {n}</span>
              {isFinal && (
                <span className="rounded-full bg-omnissa-light text-omnissa px-2 py-0.5 text-xs font-medium">
                  Final decision
                </span>
              )}
              {step && (
                <span className={`rounded-full px-2 py-0.5 text-xs font-medium ${step.approved
                  ? 'bg-green-100 text-green-800' : 'bg-red-100 text-red-800'}`}>
                  {step.timedOut ? 'Timed out, request declined' : step.approved ? 'Approved' : 'Rejected'}
                </span>
              )}
              {step?.overruled && (
                <span className="rounded-full bg-amber-100 text-amber-800 px-2 py-0.5 text-xs font-medium">
                  Overruled the previous stage
                </span>
              )}
            </div>
            {step ? (
              <>
                <p className="mt-1 text-xs text-gray-500">
                  {step.timedOut ? 'Automatic' : ownerLabel(step.decidedBy)} · {new Date(step.decidedAt).toLocaleString()}
                </p>
                {!step.timedOut && <p className="mt-1 text-gray-700">{describeStepSettings(step)}</p>}
                <p className="mt-1 text-gray-900 break-words whitespace-pre-wrap">“{step.message}”</p>
                <p className={`mt-1 text-xs ${step.emailed || step.hubNotified ? 'text-gray-400' : 'text-amber-700'}`}>
                  {deliveryText(step.emailed, step.hubNotified)}
                </p>
              </>
            ) : (
              <>
              {pending && n === progress.currentStage && (
                <p className="mt-1 text-sm text-gray-700">
                  {owner
                    ? <>Held by <span className="font-medium">{ownerLabel(owner)}</span>
                        {assignedAt && <span className="text-gray-400"> · {describeAge(assignedAt)}</span>}</>
                    : 'Nobody has claimed this stage'}
                </p>
              )}
              {pending && n === progress.currentStage && progress.deadline && (
                <p className="mt-1 text-xs text-amber-700">
                  Declined automatically if not decided by {new Date(progress.deadline).toLocaleString()}
                </p>
              )}
              <p className="mt-1 text-xs text-gray-500">
                {n < progress.currentStage
                  ? 'Decided before this version recorded each stage. See the audit trail.'
                  : !pending ? 'The request ended before this stage was decided. See the audit trail.'
                  : `${n === progress.currentStage ? 'Awaiting decision' : 'Not reached yet'}${stage ? ` · ${describeStage(stage)}` : ''}`}
              </p>
              </>
            )}
          </li>
        )
      })}
    </ol>
  )
}

function deliveryText(emailed: boolean, hubNotified: boolean): string {
  if (emailed && hubNotified) return 'Sent to the requester by e-mail and Intelligent Hub'
  if (emailed) return 'Sent to the requester by e-mail'
  if (hubNotified) return 'Sent to the requester by Intelligent Hub'
  return 'The message could not be sent to the requester'
}
