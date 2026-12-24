import { useState, useEffect } from 'react'
import { useParams, useNavigate, useSearchParams } from 'react-router-dom'
import AppIcon from '../components/AppIcon'
import StatusBadge from '../components/StatusBadge'
import ApprovalDialog from '../components/ApprovalDialog'
import DeleteRequestDialog from '../components/DeleteRequestDialog'
import RevokeAccessDialog from '../components/RevokeAccessDialog'
import DelegationPanel from '../components/DelegationPanel'
import ChainHistory from '../components/ChainHistory'
import type { CalloutRequest, ChainProgress } from '../types'
import { requesterLabel } from '../utils/requester'
import { getCsrfToken } from '../utils/csrf'
import { formatDuration } from '../utils/duration'
import { useAuth } from '../hooks/useAuth'
import { canAdminister, canDecide, FORBIDDEN_MESSAGE } from '../lib/permissions'

export default function RequestDetailPage() {
  const { requestId } = useParams<{ requestId: string }>()
  const navigate = useNavigate()
  const { user } = useAuth()
  const mayDecide = canDecide(user)
  // Deleting the local record is admin-only — an approver gets 403 on DELETE.
  const mayDelete = canAdminister(user)
  const [req, setReq] = useState<CalloutRequest | null>(null)
  const [chain, setChain] = useState<ChainProgress | null>(null)
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState('')
  const [showDialog, setShowDialog] = useState(false)
  const [showDelete, setShowDelete] = useState(false)
  const [unblocking, setUnblocking] = useState(false)
  const [unblockMsg, setUnblockMsg] = useState('')
  const [revokeMode, setRevokeMode] = useState<null | 'temporary' | 'permanent'>(null)

  // Chat deep links (#55, #52) arrive as /requests/{id}?action=approve|reject —
  // open the review dialog with that choice pre-selected.
  const [searchParams, setSearchParams] = useSearchParams()
  const deepLinkAction = searchParams.get('action')

  // Held in state rather than derived from the URL on each render. Opening the
  // dialog and clearing the param happen in one effect, so React applies both
  // in a single re-render: a derived value would already have gone back to null
  // by the time the dialog mounted and captured it, leaving nothing selected —
  // which made Approve and Reject behave identically to Open request.
  const [initialDecision, setInitialDecision] = useState<boolean | null>(null)

  useEffect(() => {
    if (!req || req.state !== 'pending' || !deepLinkAction || !mayDecide) return
    setInitialDecision(deepLinkAction === 'approve' ? true : deepLinkAction === 'reject' ? false : null)
    setShowDialog(true)
    // Drop the param so a refresh or back-navigation doesn't reopen the dialog.
    searchParams.delete('action')
    setSearchParams(searchParams, { replace: true })
  }, [req, deepLinkAction, mayDecide, searchParams, setSearchParams])

  /** Lift a permanent decline: remove the user's exclusion in Omnissa Access. */
  async function allowReRequest() {
    setUnblocking(true)
    setUnblockMsg('')
    try {
      const res = await fetch(`/api/approvals/requests/${requestId}/allow-rerequest`, {
        method: 'POST',
        credentials: 'include',
        headers: { 'X-XSRF-TOKEN': getCsrfToken() },
      })
      if (res.status === 403) { setUnblockMsg(FORBIDDEN_MESSAGE); return }
      if (!res.ok) throw new Error(`Server error ${res.status}`)
      const data: { outcome?: string } = await res.json().catch(() => ({}))
      if (data.outcome === 'revoked') {
        // Refresh so the banner disappears and the timestamps update.
        const fresh = await fetch(`/api/approvals/requests/${requestId}`, { credentials: 'include' })
          .then(r => (r.ok ? r.json() : null))
        if (fresh) setReq(fresh)
      } else if (data.outcome === 'unreachable') {
        setUnblockMsg('Could not reach Omnissa Access. The block was not lifted. Try again.')
      } else if (data.outcome === 'not_blocked') {
        setUnblockMsg('This request does not carry a block.')
      } else {
        setUnblockMsg('Could not lift the block. Check the logs and try again.')
      }
    } catch (e: unknown) {
      setUnblockMsg(e instanceof Error ? e.message : 'Request failed')
    } finally {
      setUnblocking(false)
    }
  }

  useEffect(() => {
    fetch(`/api/approvals/requests/${requestId}`, { credentials: 'include' })
      .then(r => {
        if (r.status === 403) { setLoadError(FORBIDDEN_MESSAGE); return null }
        return r.ok ? r.json() : null
      })
      .then(setReq)
      .finally(() => setLoading(false))
  }, [requestId])

  // What each approver decided. Null chainId = not on a chain, nothing to show.
  const chainId = req?.chainId
  const owner = req?.assignedOwner
  useEffect(() => {
    if (chainId == null) { setChain(null); return }
    fetch(`/api/approvals/requests/${requestId}/chain`, { credentials: 'include' })
      .then(r => (r.ok ? r.json() : null))
      .then(setChain)
      .catch(() => setChain(null))
  }, [requestId, chainId, owner])

  if (loading) return <p className="text-sm text-gray-400 py-10 text-center">Loading…</p>
  if (!req) return <p className="text-sm text-red-500 py-10 text-center">{loadError || 'Request not found.'}</p>

  const requestor = requesterLabel(req)
  const email     = req.userAttributes?.['email']?.[0]     ?? req.userId

  return (
    <div className="max-w-2xl">
      {/* Back */}
      <button
        onClick={() => navigate(-1)}
        className="text-sm text-omnissa hover:underline mb-4 flex items-center gap-1"
      >
        ← Back
      </button>

      {/* App header */}
      <div className="bg-white rounded-xl border border-gray-200 p-5 mb-4 flex flex-wrap items-center gap-x-4 gap-y-2">
        <AppIcon resourceUuid={req.resourceUuid} resourceName={req.resourceName} size={56} />
        <div className="flex-1 min-w-[10rem]">
          <h1 className="text-xl font-semibold text-gray-900 truncate">{req.resourceName}</h1>
          <p className="text-sm text-gray-500 mt-0.5 break-all">Request ID: {req.requestId}</p>
        </div>
        <StatusBadge state={req.state} />
      </div>

      {/* Details grid */}
      <div className="bg-white rounded-xl border border-gray-200 divide-y divide-gray-100 mb-4">
        <Row label="Requestor">{requestor}</Row>
        <Row label="Email">{email}</Row>
        <Row label="Device">{req.userDeviceName || 'None'}</Row>
        <Row label="Operation">{req.operation}</Row>
        <Row label="Received">{formatDate(req.receivedDate)}</Row>
        {req.responseDate && <Row label="Decided">{formatDate(req.responseDate)}</Row>}
        {req.accessTtlMinutes != null && (
          <Row label="Access duration">{formatDuration(req.accessTtlMinutes)}</Row>
        )}
        {req.accessTtlMinutes != null && (
          <Row label="After expiry">
            {req.reRequestable ? 'Re-requestable (app re-opens after a short hold)' : 'One-time (permanent revoke)'}
          </Row>
        )}
        {req.accessExpiresAt && req.state !== 'revoked' && (
          <Row label="Access expires">{formatDate(req.accessExpiresAt)}</Row>
        )}
        {req.state === 'rejected' && req.reRequestable != null && (
          <Row label="Rejection">
            {req.reRequestable
              ? 'Temporary: the user may request again'
              : 'Permanent: user is blocked from re-requesting'}
          </Row>
        )}
        {req.revokedAt && <Row label="Access revoked">{formatDate(req.revokedAt)}</Row>}
        {req.restoredAt && <Row label="App re-opened">{formatDate(req.restoredAt)}</Row>}
        {req.responseMessage && <Row label="Message">{req.responseMessage}</Row>}
        {req.notes && <Row label="Notes">{req.notes}</Row>}
      </div>

      {/* Approval chain: every stage, what was decided and what is next. */}
      {chain && (
        <div className="bg-white rounded-xl border border-gray-200 overflow-hidden mb-4">
          <h2 className="px-5 py-3 text-sm font-semibold text-gray-700 border-b border-gray-100">
            Approval Chain{chain.chainName && <span className="font-normal text-gray-500"> · {chain.chainName}</span>}
          </h2>
          <div className="px-5 py-4 bg-gray-50">
            {req.state === 'pending' && (
              <p className="text-xs text-gray-500 mb-3">
                Each approver can overrule the one before. The final approver's choice is the official decision.
              </p>
            )}
            <ChainHistory
              progress={chain}
              pending={req.state === 'pending'}
              owner={req.assignedOwner}
              assignedAt={req.assignedAt}
            />
          </div>
        </div>
      )}

      {/* User attributes */}
      {Object.keys(req.userAttributes ?? {}).length > 0 && (
        <div className="bg-white rounded-xl border border-gray-200 overflow-hidden mb-4">
          <h2 className="px-5 py-3 text-sm font-semibold text-gray-700 border-b border-gray-100">User Attributes</h2>
          <div className="divide-y divide-gray-100">
            {Object.entries(req.userAttributes).map(([key, vals]) => (
              <Row key={key} label={key}>{vals.join(', ')}</Row>
            ))}
          </div>
        </div>
      )}

      {/* Ownership and escalation (#51) — pending requests only. */}
      {req.state === 'pending' && mayDecide && (
        <DelegationPanel request={req} onChanged={setReq} heldByCaller={chain?.heldByCaller} />
      )}

      {/* Action. Deliberately NOT gated on who holds the request: a claim is
          advisory, so hiding this button from a non-owner is exactly how
          decision D1 would die in practice. */}
      {req.state === 'pending' && mayDecide && (
        <button
          onClick={() => setShowDialog(true)}
          className="w-full py-2.5 rounded-xl bg-omnissa text-white font-medium hover:bg-omnissa-dark transition-colors"
        >
          Review this request
        </button>
      )}

      {/* Revoke an active grant on demand, without waiting for a TTL. */}
      {req.state === 'approved' && mayDecide && (
        <div className="mt-4 rounded-xl border border-gray-200 bg-white p-4">
          <p className="text-sm font-medium text-gray-800 mb-1">Revoke this access</p>
          <p className="text-xs text-gray-500 mb-3">
            Excludes the user in Omnissa Access, which removes the app they currently have.
            Choose whether the app may come back.
          </p>
          <div className="flex flex-wrap gap-2">
            <button
              onClick={() => setRevokeMode('temporary')}
              className="text-sm px-3 py-1.5 rounded-lg border border-gray-300 text-gray-700 hover:bg-gray-50 transition-colors"
            >
              Revoke access
            </button>
            <button
              onClick={() => setRevokeMode('permanent')}
              className="text-sm px-3 py-1.5 rounded-lg border border-red-200 text-red-600 hover:bg-red-50 transition-colors"
            >
              Revoke and block
            </button>
          </div>
          <p className="text-xs text-gray-400 mt-2">
            <span className="font-medium">Revoke access</span> returns the app to a requestable
            state after about a minute. <span className="font-medium">Revoke and block</span> keeps
            the user excluded until an admin or approver lifts it with Allow re-request.
          </p>
        </div>
      )}

      {/* Undo a permanent block — the recovery path for one applied in error. */}
      {(req.state === 'rejected' || req.state === 'revoked') && req.reRequestable === false && (
        <div className="mt-4 rounded-xl border border-amber-200 bg-amber-50 px-4 py-3">
          <p className="text-sm text-amber-900 font-medium mb-1">This user is blocked from re-requesting</p>
          <p className={`text-xs text-amber-800 ${mayDecide ? 'mb-3' : ''}`}>
            They are excluded from this app in Omnissa Access.
            {mayDecide && ' Lifting the block removes the exclusion so they can request it again.'}
          </p>
          {mayDecide && (
            <>
              {unblockMsg && <p className="text-xs text-amber-900 mb-2">{unblockMsg}</p>}
              <button
                onClick={allowReRequest}
                disabled={unblocking}
                className="text-sm px-3 py-1.5 rounded-lg border border-amber-300 bg-white text-amber-900 hover:bg-amber-100 disabled:opacity-50 transition-colors"
              >
                {unblocking ? 'Lifting…' : 'Allow re-request'}
              </button>
            </>
          )}
        </div>
      )}

      {/* Destructive: remove a stale/orphaned local record. Does not touch Access. */}
      {mayDelete && (
        <div className="mt-6 pt-4 border-t border-gray-100 flex items-center justify-between gap-3">
          <span className="text-xs text-gray-400">
            Remove this request from the tool. Local only: does not affect Omnissa Access.
          </span>
          <button
            onClick={() => setShowDelete(true)}
            className="shrink-0 text-sm px-3 py-1.5 rounded-lg border border-red-200 text-red-600 hover:bg-red-50 transition-colors"
          >
            Delete request
          </button>
        </div>
      )}

      {showDialog && (
        <ApprovalDialog
          requestId={req.requestId}
          resourceName={req.resourceName}
          chained={req.chainId != null}
          initialDecision={initialDecision}
          onClose={() => {
            setShowDialog(false)
            // Reviewing a chain stage claims it and Cancel gives it back, so reload.
            if (req.chainId != null) {
              setTimeout(() => fetch(`/api/approvals/requests/${requestId}`, { credentials: 'include' })
                .then(r => (r.ok ? r.json() : null))
                .then(fresh => { if (fresh) setReq(fresh) })
                .catch(() => { /* the page keeps what it had */ }), 400)
            }
          }}
          onComplete={() => {
            setShowDialog(false)
            navigate('/queue?state=pending')
          }}
        />
      )}

      {revokeMode && (
        <RevokeAccessDialog
          requestId={req.requestId}
          resourceName={req.resourceName}
          permanent={revokeMode === 'permanent'}
          onClose={() => setRevokeMode(null)}
          onDone={() => {
            setRevokeMode(null)
            fetch(`/api/approvals/requests/${requestId}`, { credentials: 'include' })
              .then(r => (r.ok ? r.json() : null))
              .then(fresh => { if (fresh) setReq(fresh) })
          }}
        />
      )}

      {showDelete && (
        <DeleteRequestDialog
          requestId={req.requestId}
          resourceName={req.resourceName}
          onClose={() => setShowDelete(false)}
          onDeleted={() => {
            setShowDelete(false)
            navigate('/queue?state=pending')
          }}
        />
      )}
    </div>
  )
}

function Row({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <div className="flex flex-col sm:flex-row px-5 py-3 text-sm gap-1 sm:gap-4">
      <span className="sm:w-32 shrink-0 text-gray-500">{label}</span>
      <span className="text-gray-900 break-all">{children}</span>
    </div>
  )
}

function formatDate(iso: string) {
  if (!iso) return 'None'
  return new Date(iso).toLocaleString()
}
