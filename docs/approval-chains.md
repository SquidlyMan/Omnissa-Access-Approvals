# Multi-Stage Approval Chains

A chain requires **sequential approval by different stages** — matched by
application-name pattern and/or Access group — before a request reaches
Omnissa Access, instead of any one approver deciding it outright.

> Not an Omnissa product — see [NOTICE.md](https://github.com/SquidlyMan/Omnissa-Access-Approvals/blob/main/NOTICE.md). Intended for
> testing/demo use only.

## How it works

1. Omnissa Access posts a callout; if it matches an enabled chain (by
   application-name pattern and/or Access group, the same matching auto-rules
   use), the request is routed into that chain at stage 1 instead of the
   ordinary single-decision flow.
2. **A chain-matched request is exempt from Auto-Approval Rules** — a chain
   exists specifically to require sequential human judgment, so a MATCH
   auto-rule is never allowed to auto-decide it on arrival.
3. Deciding a stage **before the last one** sends nothing to Omnissa Access,
   whether it approves or rejects. The choice, its settings and the message are
   recorded, the request stays in `pending`, `currentStage` advances by one,
   and whoever is eligible for the new stage is notified (see below).
4. Deciding the **last** stage is the official decision. It is delivered to
   Access exactly like an ordinary approval or rejection, with the settings the
   final approver submitted.

### Each approver overrules the one before

The review dialog shows what every earlier approver chose: approve or reject,
the access duration, whether the user may request again, and their message. It
starts from those settings, and the approver can change any of them.

| Stage | Example choice | What happens |
|---|---|---|
| 1 | Reject, permanent | Recorded. The user is not blocked. Stage 2 decides next |
| 2 | Approve for 8 hours | Overrules stage 1. Nothing is granted yet |
| 3, final | Approve for 1 hour | The official decision. Access is granted for 1 hour |

- **The final approver decides.** The dialog tells them so, and the Chains page
  marks the last stage **Final decision**.
- **Rejecting at an earlier stage does not end the request.** Until 1.26.0 a
  rejection at any stage did.
- **Two people deciding the same stage.** The first one counts. The second is
  told that nothing was submitted.
- **The request page** lists every stage with who decided it, when, the
  settings and the message. The queue marks the request **Chain · stage N**.

### Ownership of a stage

A [claim or an assignment](delegation-escalation.md) covers the current stage
only. The review dialog and the request page show who holds the stage and for
how long. When the stage is decided, the claim ends and the next stage starts
unclaimed. Ownership is advisory here too: anyone who may decide the stage can
do so, whoever holds it.

### A message from every approver

Every approver in a chain must write a message, up to 255 characters. It goes
to the requester as each stage is decided:

- by e-mail, when `SPRING_MAIL_HOST` is set, and
- as a Hub Notification, when the tenant supports it.

A message from an earlier stage shows the stage, such as 1 of 3, whether it was
approved or rejected, and says that the decision is not final. It does not name
the approver. If neither way works, the approver is told, and the request page
shows that the message was not sent.

A request that matches no chain is decided as before: one approver, and the
message is optional.

## Managing chains

Chains are managed on the **Chains** page (administrators only — readable by
Admin/Approver/Viewer, same as Auto-Approval Rules).

![Approval Chains page](images/tool-approval-chain.png)

- **Name**, an optional **app name pattern** (`*` wildcard, same syntax as
  auto-rules) and an optional **group name**, matched against the group names
  Access sends in the callout, not a group id. At least one of the two
  criteria is required, or the chain matches nothing (the same reasoning that
  makes an empty MATCH auto-rule select nothing rather than everything).
- An ordered list of **stages**, each requiring either:
  - **A role** — `ROLE_ADMIN`, `ROLE_APPROVER`, `ROLE_VIEWER` or
    `ROLE_AUDITOR`. Eligibility is a local check against the acting session's
    granted authorities; no Access API call.
  - **An Access group** — any user resolved as a member of that group, live,
    via SCIM. Read the group id the same place `OMNISSA_ROLE_MAP` ids come
    from: sign in and open `GET /api/auth/claims`.
  - **A specific person** — matched against the acting session's own identity
    (their username or email as they sign in). Unlike a group stage this works
    for local accounts. It is also the narrowest option, and therefore the only
    one that becomes undecidable when that person leaves or changes how they
    sign in — administrators can always decide any stage, which is what stops
    that being a dead end. Prefer a role or a group wherever a team, rather
    than a named individual, is what you actually mean.
- **A chain with no stages is never matched** — it would create a request
  nobody is eligible to decide, so it's skipped rather than routed to it.

### Saving stages

Editing the stage list does not change anything about matching until it is
saved. Adding, removing or reordering a stage marks the chain **Unsaved** and
the button says so; a save replaces the chain's whole stage list in one
transaction, then confirms.

![Unsaved changes on the stage editor](images/tool-chains-unsaved.png)

![Stages saved](images/tool-chains-saved.png)

### Who may decide a stage

- **Admins may always decide any stage of any chain** — the same break-glass
  precedent used elsewhere in this tool, so a chain whose stage requirement can
  no longer be satisfied (e.g. an Access group was deleted) is never a dead
  end.
- A **role** stage: anyone whose session holds that role and may decide requests. Deciding always needs the Admin or Approver role. A `ROLE_VIEWER` or `ROLE_AUDITOR` stage can therefore only be decided by someone who also holds Approver, or by an admin.
- A **group** stage: anyone resolved, live, as a member of that Access group.
  **Local (non-OIDC) accounts can never satisfy a group stage** — they carry no
  Access group membership to check, so this fails closed for them by design.
- Deciding a stage you are not eligible for returns `403` with a message
  naming the requirement.

### Notifications

Whoever is eligible for the current stage is pushed a **Hub Notification**
when a request first enters a chain and after every stage advance, if Hub
Notifications is available on your tenant (unavailable tenants are logged and
skipped, not treated as an error).

- **Role stage recipients**: every Access group mapped to that role in
  `OMNISSA_ROLE_MAP`, resolved to their members — reuses the role map you
  already have, no separate recipient list to maintain.
- **Group stage recipients**: that group's members, directly.
- **Person stage recipients**: that person, if they are a member of a group
  mapped in `OMNISSA_ROLE_MAP`. Someone outside every mapped group is not
  notified.
- These notifications are **informational only**. Deciding a request always
  happens by signing in to this tool — never from an action button on the
  notification itself. This is deliberate: a decision made from a notification
  surface is a second, unauthenticated path to authority that can drift from
  (and outlive) the real one, the exact reasoning that keeps Slack/Teams
  approvals as deep links rather than inline callbacks.

## What's not here yet

- **No per-stage timeout or escalation.** A stage nobody acts on is handled
  by the same whole-request expiry rule as an unstaged pending request, which
  rejects it whatever the earlier approvers chose. If
  that rule has an escalation interval, the request is escalated once, to the
  chat channel and the Approver and Admin pool. The stage's own approvers are
  not targeted, and a later stage does not escalate again.
- **Bulk "decide all pending" skips chained requests.** Deciding a specific
  stage's approver can't be a bulk action by definition; a chained request is
  logged and left for individual decision. (Unchained requests in a bulk action
  go through the same decision path as a single decision since 1.23.5 — the
  grant or decline is applied in Access, not just posted.)

## Audit trail

Every chain decision is recorded:

- `chain-matched` — a request was routed into a chain, naming the chain and
  stage count.
- `stage-approved` or `stage-rejected` — a stage before the last was decided,
  naming the stage number, the decider, the settings, the message, the stage it
  overruled if any, and the stage it now awaits.
- The final stage's decision is audited like any other approval or rejection,
  and names the decider as the final approver.

## Upgrading from before 1.26.0

- A request already part-way through a chain keeps its place. Its earlier
  stages show as decided before the settings were recorded; the audit trail has
  who approved them.
- `POST /api/approvals/response` refuses a decision on a chained request that
  has no `message`, with `400`. Scripts that decide chained requests need one.
  They can also send `stage`, and get `409` when the request has moved on.
- `GET /api/approvals/requests/{requestId}/chain` returns the stages and what
  each approver decided.
