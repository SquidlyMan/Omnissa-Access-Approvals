import { useCallback, useEffect, useRef, useState } from 'react'
import type { ChainProgress } from '../types'
import { getCsrfToken } from '../utils/csrf'
import { formatDuration } from '../utils/duration'
import { FORBIDDEN_MESSAGE } from '../lib/permissions'
import { MAX_MESSAGE_LENGTH } from '../lib/chains'
import ChainHistory from './ChainHistory'
import { describeAge, ownerLabel } from './DelegationPanel'

interface Props {
  requestId: string
  resourceName: string
  /**
   * The request is on an approval chain. The dialog then shows what earlier
   * approvers decided, starts from their settings, and requires a message.
   */
  chained?: boolean
  /** Pre-select approve/reject — used by Teams deep links (#55). */
  initialDecision?: boolean | null
  onClose: () => void
  onComplete: () => void
}

// Time-bound (JIT) access options. null = permanent (today's default).
const TTL_OPTIONS: { label: string; minutes: number | null }[] = [
  { label: 'Permanent', minutes: null },
  { label: '5 minutes', minutes: 5 },
  { label: '15 minutes', minutes: 15 },
  { label: '1 hour', minutes: 60 },
  { label: '8 hours', minutes: 480 },
  { label: '24 hours', minutes: 1440 },
  { label: '7 days', minutes: 10080 },
  { label: '30 days', minutes: 43200 },
]

export default function ApprovalDialog({ requestId, resourceName, chained = false, initialDecision = null, onClose, onComplete }: Props) {
  const [approved, setApproved] = useState<boolean | null>(initialDecision)
  const [message, setMessage] = useState('')
  const [ttlMinutes, setTtlMinutes] = useState<number | null>(null)
  const [reRequestable, setReRequestable] = useState(true) // Option 2 default
  const [declineReRequestable, setDeclineReRequestable] = useState(true) // temporary decline default
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState('')
  const [expired, setExpired] = useState(false)
  const [chain, setChain] = useState<ChainProgress | null>(null)
  // The decision was recorded, but the requester could not be told.
  const [notNotified, setNotNotified] = useState(false)

  // Set when this dialog made the claim, so Cancel gives the stage back.
  const claimedHere = useRef(false)
  const [takingOver, setTakingOver] = useState(false)

  /** Claim the stage, or take it over. Resolves to the chain as it is afterwards. */
  const hold = useCallback(async (progress: ChainProgress, action: 'claim' | 'take-over'): Promise<ChainProgress> => {
    const res = await fetch(`/api/approvals/requests/${requestId}/${action}`, {
      method: 'POST', credentials: 'include', headers: { 'X-XSRF-TOKEN': getCsrfToken() },
    })
    if (!res.ok) {
      const body: { error?: string } | null = await res.json().catch(() => null)
      throw new Error(body?.error || `Server error ${res.status}`)
    }
    const data: { assignedOwner: string } = await res.json()
    claimedHere.current = true
    return { ...progress, assignedOwner: data.assignedOwner, assignedAt: new Date().toISOString(), heldByCaller: true }
  }, [requestId])

  async function takeOver() {
    if (!chain) return
    setTakingOver(true)
    setError('')
    try {
      setChain(await hold(chain, 'take-over'))
    } catch (e: unknown) {
      setError(e instanceof Error ? e.message : 'Could not take over this stage')
    } finally {
      setTakingOver(false)
    }
  }

  function cancel() {
    if (claimedHere.current) {
      // mine=true: never ends the claim of someone who took over meanwhile.
      fetch(`/api/approvals/requests/${requestId}/release?mine=true`, {
        method: 'POST', credentials: 'include', headers: { 'X-XSRF-TOKEN': getCsrfToken() },
      }).catch(() => { /* the claim stays visible and anyone eligible can take it over */ })
    }
    onClose()
  }

  useEffect(() => {
    if (!chained) return
    let stale = false
    fetch(`/api/approvals/requests/${requestId}/chain?eligibility=true`, { credentials: 'include' })
      .then(r => r.ok ? r.json() : Promise.reject(new Error(`Server error ${r.status}`)))
      // Opening the review claims an unclaimed stage. If someone else claims it
      // in that moment, the dialog shows them as the owner instead.
      .then((progress: ChainProgress) =>
        stale || progress.ineligibleReason || progress.assignedOwner ? progress
          : hold(progress, 'claim').catch(() =>
              fetch(`/api/approvals/requests/${requestId}/chain?eligibility=true`, { credentials: 'include' })
                .then(r => r.ok ? r.json() : progress)))
      .then((progress: ChainProgress) => {
        if (stale) return
        setChain(progress)
        // Start from what the earlier approvers chose, so leaving a setting
        // alone keeps it rather than resetting it to a default.
        const newestFirst = [...progress.steps].reverse()
        const approval = newestFirst.find(s => s.approved)
        const rejection = newestFirst.find(s => !s.approved)
        if (approval) {
          setTtlMinutes(approval.ttlMinutes)
          if (approval.ttlMinutes != null) setReRequestable(approval.reRequestable !== false)
        }
        if (rejection) setDeclineReRequestable(rejection.reRequestable !== false)
        if (newestFirst.length > 0) setApproved(choice => choice ?? newestFirst[0].approved)
      })
      .catch(() => { if (!stale) setError('Could not load the approval chain. Close this and try again.') })
    return () => { stale = true }
  }, [chained, requestId, hold])

  const finalStage = chain !== null && chain.currentStage >= chain.stageCount
  const blocked = chain?.ineligibleReason ?? null
  const heldByOther = chain !== null && !blocked && !chain.heldByCaller
  const messageMissing = chained && message.trim() === ''
  const done = expired || notNotified
  const submitLabel = !chain ? 'Submit' : finalStage ? 'Submit final decision' : `Submit stage ${chain.currentStage}`

  async function submit() {
    if (approved === null || messageMissing || heldByOther || (chained && !chain)) return
    setSubmitting(true)
    setError('')
    try {
      const res = await fetch('/api/approvals/response', {
        method: 'POST',
        credentials: 'include',
        headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': getCsrfToken() },
        // reRequestable carries the post-decision policy for BOTH outcomes:
        // on approve it governs what happens after a timed grant expires; on
        // reject, false = permanent decline (user is excluded and cannot re-request).
        body: JSON.stringify({
          requestId, approved, message,
          ttlMinutes: approved ? ttlMinutes : null,
          reRequestable: approved
            ? (ttlMinutes != null ? reRequestable : null)
            : declineReRequestable,
          // Refused if someone else decided this stage in the meantime.
          ...(chain ? { stage: chain.currentStage } : {}),
        }),
      })
      if (!res.ok) {
        const body: { error?: string } | null = chained ? await res.json().catch(() => null) : null
        throw new Error(body?.error || (res.status === 403 ? FORBIDDEN_MESSAGE : `Server error ${res.status}`))
      }
      const data: { outcome?: string; requesterNotified?: boolean } | null = await res.json().catch(() => null)
      const outcome = data?.outcome ?? 'delivered'
      if (outcome === 'expired') {
        setExpired(true)
        setSubmitting(false)
      } else if (outcome === 'unreachable') {
        setError('Could not reach Omnissa Access. The decision was not delivered. Try again.')
        setSubmitting(false)
      } else if (data?.requesterNotified === false) {
        setNotNotified(true)
        setSubmitting(false)
      } else {
        onComplete()
      }
    } catch (e: unknown) {
      setError(e instanceof Error ? e.message : 'Request failed')
      setSubmitting(false)
    }
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 backdrop-blur-sm p-4">
      <div className={`bg-white rounded-xl shadow-xl w-full p-6 max-h-full overflow-y-auto ${chained ? 'max-w-lg' : 'max-w-md'}`}>
        <h2 className="text-lg font-semibold text-gray-900 mb-1">Review Request</h2>
        <p className="text-sm text-gray-500 mb-5">
          Application: <span className="font-medium text-gray-700">{resourceName}</span>
        </p>

        {chained && !chain && !error && <p className="text-sm text-gray-400 mb-5">Loading the approval chain…</p>}
        {chain && (
          <div className="mb-5">
            <div className="rounded-lg bg-omnissa-light px-3 py-2 text-sm text-omnissa mb-3">
              <p className="font-medium">
                Stage {chain.currentStage} of {Math.max(chain.stageCount, chain.currentStage)}
                {chain.chainName && <> · {chain.chainName}</>}
              </p>
              <p className="mt-0.5">
                {finalStage
                  ? 'You are the final approver. Your choice overrules the earlier ones and is the official decision sent to Omnissa Access.'
                  : `Your choice ${chain.currentStage > 1 ? 'overrules the stage before it and ' : ''}goes to the next approver, who can change it. The final approver makes the official decision.`}
              </p>
            </div>
            <ChainHistory progress={chain} pending owner={chain.assignedOwner} assignedAt={chain.assignedAt} />
            {blocked && (
              <p className="mt-3 rounded-lg bg-amber-50 border border-amber-200 px-3 py-2 text-sm text-amber-800">
                You can't decide this stage. {blocked}
              </p>
            )}
            {heldByOther && (
              <div className="mt-3 rounded-lg bg-amber-50 border border-amber-200 px-3 py-2 text-sm text-amber-800 flex flex-wrap items-center justify-between gap-2">
                <span>
                  Held by <span className="font-medium">{chain.assignedOwner ? ownerLabel(chain.assignedOwner) : 'someone else'}</span>
                  {chain.assignedAt && ` for ${describeAge(chain.assignedAt)}`}. Only the owner can submit.
                </span>
                <button
                  onClick={takeOver}
                  disabled={takingOver}
                  className="px-3 py-1.5 text-sm rounded-lg border border-amber-300 bg-white text-amber-900 hover:bg-amber-100 disabled:opacity-50 transition-colors"
                >
                  {takingOver ? 'Taking over…' : 'Take over'}
                </button>
              </div>
            )}
            {chain.steps.length > 0 && !blocked && (
              <p className="mt-3 text-xs text-gray-500">
                The choices below start from the earlier approvers' settings. Change any of them.
              </p>
            )}
          </div>
        )}

        <div className="flex gap-3 mb-5">
          <button
            onClick={() => setApproved(true)}
            disabled={done}
            className={`flex-1 rounded-lg border-2 py-2.5 text-sm font-medium transition-colors disabled:opacity-50
              ${approved === true
                ? 'border-green-500 bg-green-50 text-green-700'
                : 'border-gray-200 text-gray-600 hover:border-green-300'}`}
          >
            ✓ Approve
          </button>
          <button
            onClick={() => setApproved(false)}
            disabled={done}
            className={`flex-1 rounded-lg border-2 py-2.5 text-sm font-medium transition-colors disabled:opacity-50
              ${approved === false
                ? 'border-red-500 bg-red-50 text-red-700'
                : 'border-gray-200 text-gray-600 hover:border-red-300'}`}
          >
            ✗ Reject
          </button>
        </div>

        {approved === true && !done && (
          <div className="mb-5">
            <label className="block text-sm font-medium text-gray-700 mb-1">Access duration</label>
            <select
              value={ttlMinutes ?? ''}
              onChange={e => setTtlMinutes(e.target.value === '' ? null : Number(e.target.value))}
              className="w-full rounded-lg border border-gray-200 px-3 py-2 text-sm text-gray-700 focus:outline-none focus:ring-2 focus:ring-omnissa"
            >
              {TTL_OPTIONS.map(o => (
                <option key={o.label} value={o.minutes ?? ''}>{o.label}</option>
              ))}
              {/* An earlier approver may have set another length through the API. */}
              {ttlMinutes != null && !TTL_OPTIONS.some(o => o.minutes === ttlMinutes) && (
                <option value={ttlMinutes}>{formatDuration(ttlMinutes)}</option>
              )}
            </select>
            <p className="mt-1 text-xs text-gray-400">
              {ttlMinutes == null
                ? 'Access stays until manually removed.'
                : 'Access is automatically revoked in Omnissa Access when the time expires.'}
            </p>

            {ttlMinutes != null && (
              <label className="mt-3 flex items-start gap-2 text-sm text-gray-700 cursor-pointer">
                <input
                  type="checkbox"
                  checked={reRequestable}
                  onChange={e => setReRequestable(e.target.checked)}
                  className="mt-0.5 accent-omnissa"
                />
                <span>
                  Allow the user to re-request after expiration
                  <span
                    className="ml-1 text-gray-400 cursor-help"
                    title={
                      'On: when the time expires the user is excluded (access removed and the app '
                      + 'deprovisioned), then after a short hold the exclusion is lifted so the app '
                      + 'returns to a requestable state.\n\n'
                      + 'Off: one-time access. After expiry the user stays excluded and the app '
                      + 'does not reappear (permanent revoke).'
                    }
                  >
                    ⓘ
                  </span>
                  <span className="block text-xs text-gray-400 mt-0.5">
                    {reRequestable
                      ? 'One-time now; app becomes requestable again shortly after expiry.'
                      : 'One-time only; app is permanently removed after expiry.'}
                  </span>
                </span>
              </label>
            )}
          </div>
        )}

        {approved === false && !done && (
          <div className="mb-5">
            <label className="block text-sm font-medium text-gray-700 mb-1">After rejection</label>
            <select
              value={declineReRequestable ? 'temporary' : 'permanent'}
              onChange={e => setDeclineReRequestable(e.target.value === 'temporary')}
              className="w-full rounded-lg border border-gray-200 px-3 py-2 text-sm text-gray-700 focus:outline-none focus:ring-2 focus:ring-omnissa"
            >
              <option value="temporary">Temporary: the user may request again</option>
              <option value="permanent">Permanent: block the user from re-requesting</option>
            </select>
            <p className="mt-1 text-xs text-gray-400">
              {declineReRequestable
                ? 'Only this request is rejected; the app stays available to request.'
                : 'The user is excluded from this app in Omnissa Access and it will not reappear for them. This can be undone later from the request details.'}
            </p>
          </div>
        )}

        {chained && (
          <label htmlFor="decision-message" className="block text-sm font-medium text-gray-700 mb-1">
            Message to the requester <span className="text-red-600">(required)</span>
          </label>
        )}
        <textarea
          id="decision-message"
          value={message}
          onChange={e => setMessage(e.target.value)}
          disabled={done}
          required={chained}
          maxLength={MAX_MESSAGE_LENGTH}
          placeholder={chained ? 'Tell the requester why…' : 'Optional message to the requestor…'}
          rows={3}
          className="w-full rounded-lg border border-gray-200 px-3 py-2 text-sm text-gray-700 focus:outline-none focus:ring-2 focus:ring-omnissa resize-none overflow-x-hidden disabled:opacity-50"
        />
        <p className="text-xs text-gray-400 mb-4">
          {chained && 'Sent to the requester when you submit, and kept in the request history. '}
          {(chained || message.length > MAX_MESSAGE_LENGTH - 50) && `${message.length} of ${MAX_MESSAGE_LENGTH} characters`}
        </p>

        {notNotified && (
          <div className="mb-3 rounded-lg bg-amber-50 border border-amber-200 px-3 py-2 text-sm text-amber-800">
            Your decision was recorded, but your message could not be sent to the requester by e-mail or
            Intelligent Hub. It is kept in the request history.
          </div>
        )}

        {expired && (
          <div className="mb-3 rounded-lg bg-amber-50 border border-amber-200 px-3 py-2 text-sm text-amber-800">
            Request no longer exists in Omnissa Access. It was moved to Deactivated.
          </div>
        )}
        {error && <p className="text-red-600 text-sm mb-3">{error}</p>}

        <div className="flex justify-end gap-3">
          {done ? (
            <button
              onClick={onComplete}
              className="px-4 py-2 text-sm rounded-lg bg-omnissa text-white font-medium hover:bg-omnissa-dark transition-colors"
            >
              Close
            </button>
          ) : (
            <>
              <button
                onClick={cancel}
                disabled={submitting}
                className="px-4 py-2 text-sm rounded-lg border border-gray-200 text-gray-600 hover:bg-gray-50 transition-colors"
              >
                Cancel
              </button>
              <button
                onClick={submit}
                disabled={approved === null || submitting || messageMissing || blocked !== null || heldByOther || (chained && !chain)}
                className="px-4 py-2 text-sm rounded-lg bg-omnissa text-white font-medium hover:bg-omnissa-dark disabled:opacity-50 transition-colors"
              >
                {submitting ? 'Submitting…' : submitLabel}
              </button>
            </>
          )}
        </div>
      </div>
    </div>
  )
}
