import { useState, useEffect, useCallback } from 'react'
import InfoTip from '../components/InfoTip'
import { roleLabelOf } from '../lib/accounts'
import { DEFAULT_STAGE_LIMIT, describeStage, STAGE_LIMITS } from '../lib/chains'
import { formatDuration } from '../utils/duration'
import { getCsrfToken } from '../utils/csrf'
import { useAuth } from '../hooks/useAuth'
import { canAdminister, FORBIDDEN_MESSAGE } from '../lib/permissions'
import type { ApprovalChain, ApprovalStage, StageCheck } from '../types'

const ROLE_OPTIONS = ['ROLE_ADMIN', 'ROLE_APPROVER', 'ROLE_VIEWER', 'ROLE_AUDITOR']

/** Viewer and Auditor never decide requests, so a stage asking for one needs a second role to work. */
const canDecide = (role: string) => role === 'ROLE_ADMIN' || role === 'ROLE_APPROVER'

// A stage row being edited locally, before "Save Stages" PUTs the whole
// ordered list — matches the backend's replace-the-list-in-one-call design
// (POST /api/chains/{id}/stages), so there's no way to submit gapped/duplicate
// ordering from here either.
type ApproverType = 'ROLE' | 'GROUP' | 'USER'

interface DraftStage {
  approverType: ApproverType
  approverValue: string
  approverLabel?: string | null
}

/** Same shape the server persists, so a saved list can be compared to the draft. */
function serializeStages(stages: DraftStage[]): string {
  return JSON.stringify(stages.map(s => [s.approverType, s.approverValue]))
}

const TYPE_LABELS: Record<ApproverType, string> = {
  ROLE: 'Role',
  GROUP: 'Access group',
  USER: 'Specific person',
}

const VALUE_LABELS: Record<ApproverType, string> = {
  ROLE: 'Role',
  GROUP: 'Group name in Omnissa Access',
  USER: 'Username or email',
}

/** The same explanation beside the form and beside each stage, so they cannot disagree. */
function StageTip({ type, role }: { type: ApproverType; role?: string }) {
  if (type === 'GROUP') {
    return (
      <InfoTip label="About Access group stages">
        <p>Any member of this Omnissa Access group can decide the stage, if they are also an Approver or Admin in this tool.</p>
        <p>Being in the group does not make someone an Approver. That comes from the Access group your server maps to the Approver role.</p>
      </InfoTip>
    )
  }
  if (type === 'USER') {
    return (
      <InfoTip label="About specific person stages">
        <p>Only this person can decide the stage, or any admin. They must be an Approver or Admin in this tool.</p>
        <p>If they are away, an admin has to step in. A role or a group is safer for a team.</p>
      </InfoTip>
    )
  }
  const label = role ? roleLabelOf(role) : 'Approver'
  return (
    <InfoTip label={`About the ${label} role`}>
      {role && !canDecide(role)
        ? <p>{label} alone cannot decide requests. This stage only works for someone who is also an Approver. Choose Approver instead.</p>
        : <p>Anyone with the {label} role in this tool can decide the stage{label === 'Admin' ? '' : ', and so can any admin'}.</p>}
      <p>
        The role comes from an Omnissa Access group. Your server links the two in OMNISSA_ROLE_MAP. To give someone
        the role, add them to that group in Omnissa Access. They get it the next time they sign in.
      </p>
      <p>If that group is empty, nobody has the role.</p>
    </InfoTip>
  )
}

function describeChain(chain: ApprovalChain): string {
  const app = chain.appPattern && chain.appPattern !== '*' ? `app "${chain.appPattern}"` : 'any app'
  const group = chain.groupName ? ` from group "${chain.groupName}"` : ''
  return `Requires sequential approval for ${app}${group}`
}

/** How long one stage may wait. Keeps a length set through the API that is not in the list. */
function LimitSelect({ id, value, onChange, disabled = false }: {
  id: string
  value: number | null
  onChange: (minutes: number | null) => void
  disabled?: boolean
}) {
  return (
    <select
      id={id}
      value={value ?? ''}
      disabled={disabled}
      onChange={e => onChange(e.target.value === '' ? null : Number(e.target.value))}
      className="rounded-lg border border-gray-200 px-3 py-2 text-sm text-gray-700 focus:outline-none focus:ring-2 focus:ring-omnissa disabled:opacity-60"
    >
      {STAGE_LIMITS.map(l => <option key={l.label} value={l.minutes ?? ''}>{l.label}</option>)}
      {value != null && !STAGE_LIMITS.some(l => l.minutes === value) && (
        <option value={value}>{formatDuration(value)}</option>
      )}
    </select>
  )
}

export default function ChainsPage() {
  const { user } = useAuth()
  const editable = canAdminister(user)
  const [chains, setChains] = useState<ApprovalChain[]>([])
  const [error, setError] = useState('')

  const [expandedId, setExpandedId] = useState<number | null>(null)
  const [draftStages, setDraftStages] = useState<DraftStage[]>([])
  /** What the server last confirmed, so "unsaved" is a fact rather than a guess. */
  const [savedStages, setSavedStages] = useState('')
  const [stagesLoading, setStagesLoading] = useState(false)
  const [stagesError, setStagesError] = useState('')
  const [stagesSaved, setStagesSaved] = useState(false)
  const [stagesSaving, setStagesSaving] = useState(false)
  const [newStageType, setNewStageType] = useState<ApproverType>('ROLE')
  const [newStageValue, setNewStageValue] = useState(ROLE_OPTIONS[0])

  const dirty = serializeStages(draftStages) !== savedStages

  // Add-chain form state
  const [name, setName] = useState('')
  const [appPattern, setAppPattern] = useState('')
  const [groupName, setGroupName] = useState('')
  const [stageLimit, setStageLimit] = useState<number | null>(DEFAULT_STAGE_LIMIT)
  // Live result per stage for the open chain; null while loading or unknown.
  const [checks, setChecks] = useState<StageCheck[] | null>(null)
  const [submitting, setSubmitting] = useState(false)
  const [formError, setFormError] = useState('')

  const load = useCallback(() => {
    fetch('/api/chains', { credentials: 'include' })
      .then(r => r.ok ? r.json() : Promise.reject(new Error(`Server error ${r.status}`)))
      .then((data: ApprovalChain[]) => {
        setChains([...data].sort((a, b) => a.id - b.id))
        setError('')
      })
      .catch(() => setError('Failed to load approval chains.'))
  }, [])

  useEffect(() => { load() }, [load])

  async function toggleChain(chain: ApprovalChain) {
    try {
      const res = await fetch(`/api/chains/${chain.id}`, {
        method: 'PUT',
        credentials: 'include',
        headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': getCsrfToken() },
        body: JSON.stringify({ ...chain, enabled: !chain.enabled }),
      })
      if (res.status === 403) { setError(FORBIDDEN_MESSAGE); return }
      if (!res.ok) throw new Error(`Server error ${res.status}`)
      load()
    } catch {
      setError('Failed to update chain.')
    }
  }

  async function changeLimit(chain: ApprovalChain, minutes: number | null) {
    try {
      const res = await fetch(`/api/chains/${chain.id}`, {
        method: 'PUT',
        credentials: 'include',
        headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': getCsrfToken() },
        body: JSON.stringify({ ...chain, stageTimeoutMinutes: minutes }),
      })
      if (res.status === 403) { setError(FORBIDDEN_MESSAGE); return }
      if (!res.ok) throw new Error(`Server error ${res.status}`)
      load()
    } catch {
      setError('Failed to change the time limit.')
    }
  }

  /** Ask who can decide each saved stage right now. Only admins can fix what it finds. */
  const checkStages = useCallback((chainId: number) => {
    setChecks(null)
    if (!editable) return
    fetch(`/api/chains/${chainId}/check`, { credentials: 'include' })
      .then(r => (r.ok ? r.json() : null))
      .then(setChecks)
      .catch(() => setChecks(null))
  }, [editable])

  async function deleteChain(chain: ApprovalChain) {
    try {
      const res = await fetch(`/api/chains/${chain.id}`, {
        method: 'DELETE',
        credentials: 'include',
        headers: { 'X-XSRF-TOKEN': getCsrfToken() },
      })
      if (res.status === 403) { setError(FORBIDDEN_MESSAGE); return }
      if (!res.ok) throw new Error(`Server error ${res.status}`)
      if (expandedId === chain.id) setExpandedId(null)
      load()
    } catch {
      setError('Failed to delete chain.')
    }
  }

  async function addChain(e: React.FormEvent) {
    e.preventDefault()
    setSubmitting(true)
    setFormError('')
    try {
      const res = await fetch('/api/chains', {
        method: 'POST',
        credentials: 'include',
        headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': getCsrfToken() },
        body: JSON.stringify({
          enabled: true,
          name: name.trim(),
          appPattern: appPattern.trim() || null,
          groupName: groupName.trim() || null,
          stageTimeoutMinutes: stageLimit,
        }),
      })
      if (!res.ok) {
        let msg = res.status === 403 ? FORBIDDEN_MESSAGE : `Server error ${res.status}`
        try {
          const data = await res.json()
          if (data?.error) msg = data.error
        } catch { /* non-JSON error body */ }
        throw new Error(msg)
      }
      setName('')
      setAppPattern('')
      setGroupName('')
      setStageLimit(DEFAULT_STAGE_LIMIT)
      load()
    } catch (err: unknown) {
      setFormError(err instanceof Error ? err.message : 'Request failed')
    } finally {
      setSubmitting(false)
    }
  }

  async function expandChain(chain: ApprovalChain) {
    if (expandedId === chain.id) {
      setExpandedId(null)
      return
    }
    setExpandedId(chain.id)
    setStagesLoading(true)
    // Clear any banner left over from another chain — an error or a "Saved"
    // that belonged to a different row reads as if it applies to this one.
    setStagesError('')
    setStagesSaved(false)
    try {
      const res = await fetch(`/api/chains/${chain.id}/stages`, { credentials: 'include' })
      if (!res.ok) throw new Error(`Server error ${res.status}`)
      const data: ApprovalStage[] = await res.json()
      const loaded: DraftStage[] = data
        .sort((a, b) => a.stageOrder - b.stageOrder)
        .map(s => ({ approverType: s.approverType as ApproverType, approverValue: s.approverValue, approverLabel: s.approverLabel }))
      setDraftStages(loaded)
      setSavedStages(serializeStages(loaded))
      checkStages(chain.id)
    } catch {
      setStagesError('Failed to load stages.')
      setDraftStages([])
      setSavedStages(serializeStages([]))
    } finally {
      setStagesLoading(false)
    }
  }

  /** Any edit invalidates a previous "Saved" — it no longer describes the draft. */
  function markEdited() {
    setStagesSaved(false)
    setStagesError('')
  }

  function addDraftStage() {
    if (!newStageValue.trim()) return
    setDraftStages(prev => [...prev, { approverType: newStageType, approverValue: newStageValue.trim() }])
    if (newStageType !== 'ROLE') setNewStageValue('')
    markEdited()
  }

  function removeDraftStage(index: number) {
    setDraftStages(prev => prev.filter((_, i) => i !== index))
    markEdited()
  }

  function moveDraftStage(index: number, direction: -1 | 1) {
    setDraftStages(prev => {
      const next = [...prev]
      const target = index + direction
      if (target < 0 || target >= next.length) return prev
      ;[next[index], next[target]] = [next[target], next[index]]
      return next
    })
    markEdited()
  }

  async function saveStages(chainId: number) {
    setStagesSaving(true)
    setStagesError('')
    setStagesSaved(false)
    try {
      const res = await fetch(`/api/chains/${chainId}/stages`, {
        method: 'PUT',
        credentials: 'include',
        headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': getCsrfToken() },
        body: JSON.stringify(draftStages),
      })
      if (!res.ok) {
        let msg = res.status === 403 ? FORBIDDEN_MESSAGE : `Server error ${res.status}`
        try {
          const data = await res.json()
          if (data?.error) msg = data.error
        } catch { /* non-JSON error body */ }
        throw new Error(msg)
      }
      // Re-seed the baseline from what the server actually stored, not from
      // the draft we sent — the server assigns stage order, so this is the
      // only version that is definitely true.
      const stored: ApprovalStage[] = await res.json()
      const confirmed: DraftStage[] = stored
        .sort((a, b) => a.stageOrder - b.stageOrder)
        .map(s => ({ approverType: s.approverType as ApproverType, approverValue: s.approverValue, approverLabel: s.approverLabel }))
      setDraftStages(confirmed)
      setSavedStages(serializeStages(confirmed))
      setStagesSaved(true)
      checkStages(chainId)
    } catch (err: unknown) {
      setStagesError(err instanceof Error ? err.message : 'Failed to save stages.')
    } finally {
      setStagesSaving(false)
    }
  }

  return (
    <div>
      <h1 className="text-2xl font-semibold text-gray-900 mb-2">Approval Chains</h1>
      <p className="text-sm text-gray-500 mb-2 max-w-3xl">
        A request that matches a chain's app name or group goes through every stage in order.
        Each approver sees what the earlier ones chose and can overrule it. The last stage is the
        final approver, whose choice is the official decision sent to Omnissa Access.
      </p>
      <p className="text-xs text-gray-400 mb-6 max-w-3xl">
        Rejecting at an earlier stage does not end the request; it goes to the next approver.
        Every approver in a chain must write a message, which is sent to the requester as each
        stage is decided. Each stage has one owner at a time, and only the owner submits its decision.
        One person cannot decide two stages of the same request, except an admin. A matched request is exempt from Auto-Approval Rules — a chain exists specifically to
        require sequential human judgment. Each stage requires anyone holding a role, anyone in a
        specific Access group, or one named person; a stage nobody can satisfy makes the chain
        unusable, so a chain with no stages is never matched.
      </p>

      {error && (
        <div className="mb-4 rounded-lg bg-red-50 border border-red-200 px-4 py-2 text-sm text-red-700">
          {error}
        </div>
      )}

      <div className="bg-white rounded-xl border border-gray-200 overflow-hidden mb-6">
        {chains.length === 0 ? (
          <p className="text-sm text-gray-400 px-5 py-8 text-center">No approval chains defined yet.</p>
        ) : (
          <ul className="divide-y divide-gray-100">
            {chains.map(chain => (
              <li key={chain.id}>
                <div className="flex flex-wrap items-center gap-x-4 gap-y-2 px-5 py-4 hover:bg-gray-50 transition-colors">
                  <button
                    onClick={() => expandChain(chain)}
                    className="flex-1 min-w-[10rem] text-left"
                  >
                    <p className={`font-medium truncate ${chain.enabled ? 'text-gray-900' : 'text-gray-400'}`}>
                      {chain.name}
                    </p>
                    <p className="text-xs text-gray-500 truncate">{describeChain(chain)}</p>
                    {!chain.enabled && <p className="text-xs text-gray-400">Disabled</p>}
                  </button>
                  {expandedId === chain.id && dirty && (
                    <span
                      title="These stage changes have not been saved yet"
                      className="shrink-0 inline-block rounded-full bg-amber-100 text-amber-800 px-2.5 py-0.5 text-xs font-medium"
                    >
                      Unsaved
                    </span>
                  )}
                  <button
                    onClick={() => expandChain(chain)}
                    className="text-xs text-gray-500 underline shrink-0"
                  >
                    {expandedId === chain.id ? 'Hide stages' : 'Edit stages'}
                  </button>
                  {editable && (
                    <div className="shrink-0 flex items-center gap-3">
                      <button
                        onClick={() => toggleChain(chain)}
                        role="switch"
                        aria-checked={chain.enabled}
                        title={chain.enabled ? 'Disable chain' : 'Enable chain'}
                        className={`relative inline-flex h-6 w-11 items-center rounded-full transition-colors
                          ${chain.enabled ? 'bg-green-500' : 'bg-gray-300'}`}
                      >
                        <span
                          className={`inline-block h-4 w-4 rounded-full bg-white shadow transform transition-transform
                            ${chain.enabled ? 'translate-x-6' : 'translate-x-1'}`}
                        />
                      </button>
                      <button
                        onClick={() => deleteChain(chain)}
                        className="text-sm px-3 py-1.5 rounded-lg border border-gray-200 text-red-600 hover:bg-red-50 transition-colors"
                      >
                        Delete
                      </button>
                    </div>
                  )}
                </div>

                {expandedId === chain.id && (
                  <div className="px-5 pb-5 bg-gray-50 border-t border-gray-100">
                    {stagesLoading ? (
                      <p className="text-sm text-gray-400 py-4">Loading stages…</p>
                    ) : (
                      <>
                        {stagesError && <p className="text-sm text-red-600 py-2">{stagesError}</p>}
                        {draftStages.length === 0 ? (
                          <p className="text-sm text-gray-400 py-4">
                            No stages yet — this chain will never be matched until it has at least one.
                          </p>
                        ) : (
                          <ol className="py-3 space-y-2">
                            {draftStages.map((stage, i) => (
                              <li key={i} className="bg-white rounded-lg border border-gray-200 px-3 py-2">
                              <div className="flex flex-wrap items-center gap-x-3 gap-y-2">
                                <span className="text-xs font-medium text-gray-400 w-14 shrink-0">Stage {i + 1}</span>
                                <span className="flex-1 min-w-[10rem] text-sm text-gray-700">
                                  {describeStage(stage)}{' '}
                                  <StageTip type={stage.approverType} role={stage.approverValue} />
                                </span>
                                {i === draftStages.length - 1 && (
                                  <span
                                    title="This stage's choice is the official decision sent to Omnissa Access"
                                    className="shrink-0 rounded-full bg-omnissa-light text-omnissa px-2 py-0.5 text-xs font-medium"
                                  >
                                    Final decision
                                  </span>
                                )}
                                {editable && (
                                  <div className="flex items-center gap-1 shrink-0">
                                    <button
                                      onClick={() => moveDraftStage(i, -1)}
                                      disabled={i === 0}
                                      title="Move earlier"
                                      className="px-2 py-1 text-xs rounded border border-gray-200 text-gray-500 hover:bg-gray-50 disabled:opacity-30"
                                    >
                                      ↑
                                    </button>
                                    <button
                                      onClick={() => moveDraftStage(i, 1)}
                                      disabled={i === draftStages.length - 1}
                                      title="Move later"
                                      className="px-2 py-1 text-xs rounded border border-gray-200 text-gray-500 hover:bg-gray-50 disabled:opacity-30"
                                    >
                                      ↓
                                    </button>
                                    <button
                                      onClick={() => removeDraftStage(i)}
                                      className="px-2 py-1 text-xs rounded border border-gray-200 text-red-600 hover:bg-red-50"
                                    >
                                      Remove
                                    </button>
                                  </div>
                                )}
                              </div>
                              {/* Only for saved stages: a check describes what the server has. */}
                              {!dirty && checks && (check => check && (
                                check.problem
                                  ? <p className="mt-1 text-xs text-amber-700">⚠ {check.problem}</p>
                                  : <p className="mt-1 text-xs text-gray-400">
                                      {check.people === 0 ? 'Admins can decide this stage'
                                        : `${check.people} ${check.people === 1 ? 'person' : 'people'} can decide this stage, and any admin`}
                                      {check.note && `. ${check.note}`}
                                    </p>
                              ))(checks.find(c => c.stageOrder === i + 1))}
                              </li>
                            ))}
                          </ol>
                        )}

                        <div className="py-3 border-t border-gray-200">
                          <label className="block text-xs font-medium text-gray-700 mb-1" htmlFor={`limit-${chain.id}`}>
                            Decline the request if a stage waits longer than
                          </label>
                          <LimitSelect
                            id={`limit-${chain.id}`}
                            value={chain.stageTimeoutMinutes}
                            disabled={!editable}
                            onChange={m => changeLimit(chain, m)}
                          />
                          <p className="mt-1 text-xs text-gray-400">
                            Each stage gets the full time, claimed or not. A change applies at once, so requests that have
                            already waited longer are declined within minutes.
                          </p>
                        </div>

                        {editable && (
                          <>
                            <div className="flex flex-wrap items-end gap-3 py-3 border-t border-gray-200">
                              <div>
                                <label className="block text-xs font-medium text-gray-700 mb-1">
                                  Type{' '}
                                  <InfoTip label="About stage types">
                                    <p><strong>Role:</strong> everyone who holds a role in this tool, such as Approver.</p>
                                    <p><strong>Access group:</strong> the members of one Omnissa Access group, such as a team's managers.</p>
                                    <p><strong>Specific person:</strong> one named person.</p>
                                    <p>Whichever you choose, only an Approver or Admin in this tool can decide.</p>
                                  </InfoTip>
                                </label>
                                <select
                                  value={newStageType}
                                  onChange={e => {
                                    const t = e.target.value as ApproverType
                                    setNewStageType(t)
                                    setNewStageValue(t === 'ROLE' ? ROLE_OPTIONS[0] : '')
                                  }}
                                  className="rounded-lg border border-gray-200 px-3 py-2 text-sm text-gray-700 focus:outline-none focus:ring-2 focus:ring-omnissa"
                                >
                                  {(Object.keys(TYPE_LABELS) as ApproverType[]).map(t => (
                                    <option key={t} value={t}>{TYPE_LABELS[t]}</option>
                                  ))}
                                </select>
                              </div>
                              <div className="flex-1 min-w-[10rem]">
                                <label className="block text-xs font-medium text-gray-700 mb-1">
                                  {VALUE_LABELS[newStageType]}{' '}
                                  <StageTip type={newStageType} role={newStageValue} />
                                </label>
                                {newStageType === 'ROLE' ? (
                                  <select
                                    value={newStageValue}
                                    onChange={e => setNewStageValue(e.target.value)}
                                    className="w-full rounded-lg border border-gray-200 px-3 py-2 text-sm text-gray-700 focus:outline-none focus:ring-2 focus:ring-omnissa"
                                  >
                                    {ROLE_OPTIONS.map(r => (
                                      <option key={r} value={r}>
                                        {roleLabelOf(r)}{canDecide(r) ? '' : ' (cannot decide on its own)'}
                                      </option>
                                    ))}
                                  </select>
                                ) : (
                                  <input
                                    type="text"
                                    value={newStageValue}
                                    onChange={e => setNewStageValue(e.target.value)}
                                    placeholder={newStageType === 'GROUP'
                                      ? 'The exact name of a group in Omnissa Access, e.g. Office Managers'
                                      : 'Their username or email, as they sign in'}
                                    className="w-full rounded-lg border border-gray-200 px-3 py-2 text-sm text-gray-700 focus:outline-none focus:ring-2 focus:ring-omnissa"
                                  />
                                )}
                              </div>
                              <button
                                onClick={addDraftStage}
                                className="px-4 py-2 text-sm rounded-lg border border-gray-200 text-gray-700 hover:bg-gray-50 transition-colors"
                              >
                                Add Stage
                              </button>
                            </div>
                            <div className="flex flex-wrap items-center gap-3">
                              <button
                                onClick={() => saveStages(chain.id)}
                                disabled={stagesSaving || draftStages.length === 0 || !dirty}
                                className="px-4 py-2 text-sm rounded-lg bg-omnissa text-white font-medium hover:bg-omnissa-dark disabled:opacity-50 transition-colors"
                              >
                                {stagesSaving ? 'Saving…' : 'Save Stages'}
                              </button>
                              {/* Three distinct states, because "nothing
                                  happened" was indistinguishable from "saved"
                                  and from "failed". */}
                              {dirty && !stagesSaving && (
                                <span className="text-sm text-amber-700">
                                  Unsaved changes
                                </span>
                              )}
                              {!dirty && stagesSaved && !stagesSaving && (
                                <span className="text-sm text-green-700">✓ Stages saved</span>
                              )}
                              {!dirty && !stagesSaved && !stagesSaving && draftStages.length > 0 && (
                                <span className="text-sm text-gray-400">No changes to save</span>
                              )}
                            </div>
                          </>
                        )}
                      </>
                    )}
                  </div>
                )}
              </li>
            ))}
          </ul>
        )}
      </div>

      {editable && (
        <div className="bg-white rounded-xl border border-gray-200 p-4 sm:p-6 max-w-2xl">
          <h2 className="font-semibold text-gray-800 mb-4">Add Chain</h2>
          <form onSubmit={addChain} className="space-y-4">
            <div className="grid gap-4 sm:grid-cols-3 sm:items-end">
              <div>
                <label className="block text-sm font-medium text-gray-700 mb-1">
                  Chain name <span className="font-normal text-gray-400">(a label for admins)</span>
                </label>
                <input
                  type="text"
                  required
                  value={name}
                  onChange={e => setName(e.target.value)}
                  placeholder="e.g. Finance apps"
                  className="w-full rounded-lg border border-gray-200 px-3 py-2 text-sm text-gray-700 focus:outline-none focus:ring-2 focus:ring-omnissa"
                />
              </div>
              <div>
                <label className="block text-sm font-medium text-gray-700 mb-1">
                  App name pattern <span className="font-normal text-gray-400">(optional)</span>
                </label>
                <input
                  type="text"
                  value={appPattern}
                  onChange={e => setAppPattern(e.target.value)}
                  placeholder="e.g. My App or * for any"
                  className="w-full rounded-lg border border-gray-200 px-3 py-2 text-sm text-gray-700 focus:outline-none focus:ring-2 focus:ring-omnissa"
                />
              </div>
              <div>
                <label className="block text-sm font-medium text-gray-700 mb-1">
                  Requester's Access group <span className="font-normal text-gray-400">(optional)</span>
                </label>
                <input
                  type="text"
                  value={groupName}
                  onChange={e => setGroupName(e.target.value)}
                  placeholder="Exact name in Omnissa Access"
                  className="w-full rounded-lg border border-gray-200 px-3 py-2 text-sm text-gray-700 focus:outline-none focus:ring-2 focus:ring-omnissa"
                />
              </div>
            </div>
            <p className="text-xs text-gray-400">
              Fill in the app name pattern, the group, or both. The group is the one the requester belongs to in
              Omnissa Access, not a group of approvers. Approvers are set per stage after you add the chain. A chain
              with neither matches nothing, the same as an empty Auto-Approval Rule.
            </p>
            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1" htmlFor="new-chain-limit">
                Decline the request if a stage waits longer than
              </label>
              <LimitSelect id="new-chain-limit" value={stageLimit} onChange={setStageLimit} />
            </div>

            {formError && <p className="text-red-600 text-sm">{formError}</p>}

            <button
              type="submit"
              disabled={submitting}
              className="px-4 py-2 text-sm rounded-lg bg-omnissa text-white font-medium hover:bg-omnissa-dark disabled:opacity-50 transition-colors"
            >
              {submitting ? 'Adding…' : 'Add Chain'}
            </button>
          </form>
        </div>
      )}
    </div>
  )
}
