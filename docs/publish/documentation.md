---
title: "Access Approval Tool for Omnissa"
subtitle: "Complete Documentation: Features, Deployment, Configuration, and Proof-of-Concept Walkthrough"
author: "Dean Flaming (SquidlyMan)"
date: "Version 1.26.1 • MIT License"
---

![](assets/logo.png){.logo width="0.52in"}

**Repository:** <https://github.com/SquidlyMan/Omnissa-Access-Approvals>
**Container:** `ghcr.io/squidlyman/omnissa-access-approvals`

> ### ⚠️ LEGAL & NON-PRODUCTION DISCLAIMER
>
> **This tool is provided as-is, without warranty of any kind, for testing and
> demonstration of Omnissa Access application approvals only.** It is **not** an
> official Omnissa product and is **not supported by Omnissa**.
>
> **Do not use in production or with production data.** The tool modifies real
> application entitlements in whichever tenant it is configured against.
>
> **All use is entirely at your own risk.** "Omnissa" and "Workspace ONE" are
> trademarks of Omnissa, LLC, used here only to describe interoperability.

---

## 1. Introduction

The Access Approval Tool for Omnissa is a self-hosted approval gateway for the
application-approval capability built into Omnissa Access (formerly VMware
Workspace ONE Access). When approvals are enabled in an Access tenant, users
must request certain catalog applications before launching them, and Access
sends each request to an external REST endpoint for a decision. Access itself
ships no reviewer interface for these requests. An external service must
receive them, present them to a human (or a rule), and post the decision back.

This tool fills the gap. It receives approval callouts from your tenant,
presents them in a live web queue, lets administrators decide each one from a
desktop or a phone, and returns every decision to Access through the tenant's
own API. Around this core loop it adds a full access lifecycle, role-based
access control, an audit trail, auto-approval rules, chat integration, health
monitoring and operational tooling.

### 1.1 Architecture at a Glance

- **Backend:** Spring Boot 4.2 with an embedded H2 file database. No
  external database is required. The code targets Java 17. The container runs
  on the Eclipse Temurin 25 JRE.
- **Frontend:** React + TypeScript single-page app (Vite, Tailwind), served by
  the same container, fully responsive on phones.
- **Packaging:** a single Docker image published to GitHub Container Registry on
  every merge; all state lives on one mounted volume (`/app/data`).
- **Integration:** two OAuth clients in your Access tenant. One is a service
  client for posting decisions, the other an OIDC client for administrator
  sign-in and role resolution.

![](assets/architecture.png)

*Figure 1: request flow, decision delivery, and integration points. Only the
callout path requires internet exposure.*

---

## 2. Feature Reference

### 2.1 Approval Queue

The Queue page shows every request under five tabs: Awaiting Review, Approved,
Rejected, Deactivated, and Audit. New requests appear live through Server-Sent
Events, with no refresh needed. Each pending row offers a Review dialog with
Approve/Reject, an access duration, and an optional message returned to the
requester.

### 2.2 Dashboard and Tenant Connectivity

The Dashboard summarizes request counts by state and lists items awaiting
review. A tenant status tile performs a live service-client token check
against your Access tenant (cached for sixty seconds) and displays Connected
or Unreachable, catching expired client secrets before they cause silent
failures.

![](assets/queue-dashboard.png)

*Figure 2: the Dashboard (top) with the tenant tile and state counts, and the
Queue (bottom) with its five tabs.*

### 2.3 Access Lifecycle

This is the heart of the tool beyond simple approve/reject.

![](assets/review-dialog.png)

*Figure 3: the Review dialog, with approve or reject, an access duration from
permanent through 5 minutes to 30 days, and an optional message returned to the
requester.*

**Time-bound (JIT) grants.** An approval can be permanent or time-bound, from
5 minutes through 30 days. When the TTL elapses, a sweep running every minute
revokes the entitlement in Omnissa Access, which genuinely deprovisions the
application for the user.

**After-expiry policy.** A time-bound grant is either *re-requestable* (the
exclusion is lifted after a short hold and the app returns to the catalog as
requestable) or *one-time* (the exclusion stays and the app does not reappear).

![](assets/approved-time-bound.png)

*Figure 4: choosing a duration reveals the after-expiry policy. Ticked, the app
becomes requestable again shortly after expiry; cleared, the grant is one-time
and the app does not return.*

**Decline modes.** A plain **Reject** is temporary: the user may request the
app again. **Reject and block** additionally excludes the user in Access so the
application does not reappear for them.

![](assets/reject-options.png)

*Figure 5: the two decline modes. The wording states the consequence rather
than the direction of the decision.*

**On-demand revoke.** Any approved request can be revoked without waiting for a
TTL: **Revoke access** (the app returns to a requestable state after a short
hold) or **Revoke and block** (the exclusion stays until an administrator lifts
it).

![](assets/approved-revoke.png)

*Figure 6: revoke controls on an approved request, and the separate local-only
Delete request action (2.14).*

![](assets/revoke-and-block.png)

*Figure 7: Revoke and block says the exclusion persists, and names the control
which undoes it.*

**Allow re-request.** Any blocked record (from a permanent decline, a revoke
and block, or an expired one-time grant) offers **Allow re-request**, which
removes the exclusion and lets the user request the app again.

![](assets/allow-re-request.png)

*Figure 8: Allow re-request on a deactivated record, the recovery path out of
any blocked state.*

**How revocation actually works.** Access does not offer a "remove this user's
access" call which works for group-entitled applications. The tool instead
writes a **per-user exclusion** (a negative entitlement), which overrides a
group grant for one person while leaving the group entitlement untouched.
Restoring deletes the exclusion for a group-assigned user, or re-provisions a
directly-assigned user with their **original Deployment Type**, which is
captured at grant time rather than assumed.

> **Deployment Type decides what happens when an exclusion lifts.** With
> **Automatic**, Omnissa Access re-provisions the app immediately. The user
> never requests it, so no approval occurs and an auto-approval rule is not
> involved. With **User-Activated**, the app simply reappears in the catalog
> as requestable; nothing is granted until the user clicks **Request**, at
> which point a matching auto-approval rule may approve it instantly. An
> auto-approval rule never returns access on its own. It acts on the *next
> request*, which only exists under User-Activated.

A revoke or block which cannot be applied is **never recorded as if it
succeeded**.

### 2.4 Roles and Access Control

Authorization is driven by **Omnissa Access group membership**, so there is no
second user directory to maintain.

| Role | Permitted |
|---|---|
| **Admin** | Users, auto-approval rule and approval chain changes, tenant configuration, update approval, log bundle, request deletion. Plus everything below |
| **Approver** | Decide requests: approve, reject, revoke, revoke-and-block, allow re-request. Claim, assign, release and escalate requests, pull from Access, export the request table |
| **Viewer** | Read the queue, request details, statistics, rules, chains and the audit trail |
| **Auditor** | The audit trail and both CSV exports. No live queue, no decisions |

Configure with `OMNISSA_ROLE_MAP` as comma-separated `<groupId>:<ROLE>` pairs.
Sign in and open `/api/auth/claims` to read your tenant's group ids paired with
their display names.

There is no list of approvers to fill in here. Everyone in a mapped group
holds its role, and an empty group means nobody does. To make someone an
Approver, add them to the mapped group in Omnissa Access.

Points which matter in practice:

- **Matching is on group *ids*, not names.** Renaming a group in Access would
  otherwise silently drop everyone to Viewer with no error anywhere.
- **Requires the `group` scope** on the OIDC client. Without it Access emits no
  group claim at all and every user silently becomes a Viewer.
- **Viewer is a fallback, not a floor.** A user whose groups match nothing
  gets Viewer; once any group matches, the matched roles are exactly what they
  hold. With no map configured *every* user is a Viewer, so setting the map is
  the deliberate act which grants privilege.
- **Matched roles are additive and the most permissive wins.**
- **Changes apply at next sign-in.** Roles come from the token, which is a
  snapshot.
- **Do not combine Auditor with another role.** It is the only restrictive role,
  so pairing it with any other silently defeats it; alongside Admin or Approver
  it is also a separation-of-duties conflict. The tool logs a warning at sign-in
  when it sees this.
- **Use groups created for this purpose.** Mapping an existing operational group
  means anyone added to it for unrelated reasons silently gains the ability to
  revoke and block entitlements in your tenant.

**Bulk export is gated separately from reading**, because an export is an
extraction rather than a read. It produces a file which leaves the tool's
controls entirely. A Viewer may read the audit trail on screen but not download
it.

### 2.5 Audit Trail

Every event is recorded with full attribution: request received, deactivation
received, approval, rejection, auto-rule decisions, undeliverable decisions,
revocations, blocks, account changes.

Each entry records both **who acted** and **who the access was for**. The
second is stored on the event rather than looked up through the request,
because an administrator can delete a request record while its audit history
remains. Without it, the subject of every entry would become unrecoverable.

Human decisions carry the identity of the Admin or Approver who decided; rule decisions carry
the rule number. Every audit entry is also written to the application log with an
`AUDIT` prefix, so the same events flow into the downloadable log bundle and any
configured syslog destination.

**Exports.** `Export audit trail` downloads the trail itself (timestamp, actor,
action, request, application, requester, message). `Export requests` downloads
the request table. Both are on the Audit tab; both are restricted (see 2.4).

![](assets/audit-trail.png)

*Figure 9: the Audit tab. Note the separate ACTOR and REQUESTED FOR columns,
`system` as the actor for rule and sweep decisions, and messages stating the
consequence rather than the direction.*

![](assets/audit-new-actions.png)

*Figure 10: the actions added by chains and by ownership, each with its own
color: `chain-matched` and `stage-approved` record a chain's progress,
`request-claimed`, `request-released` and `request-escalated` record who was
attending to a request and when nobody was.*

### 2.6 Auto-Approval Rules

The Rules page manages two rule types:

- **Match rules** decide requests the moment they arrive. Each rule sets an
  action (approve or reject), an application-name pattern, and an optional Access
  group. Pattern matching is case-insensitive against the full application name;
  `*` matches any sequence of characters and may appear multiple times. Group
  matching is an exact, case-insensitive comparison against the requesting user's
  group list. Approve rules may grant time-bound access.
- **Expiry rules** auto-reject requests left pending longer than a chosen
  number of days, evaluated hourly. They accept the same optional
  application-name pattern and group as a match rule; leaving both blank (the
  usual case) expires every stale request.

**Precedence:** rules evaluate in ascending rule number (creation order); the
first enabled matching rule wins and later rules are ignored. All rule decisions
appear in the audit trail and fire decision webhooks with rule attribution.

![](assets/rules.png)

*Figure 11: the Rules page. Rules carry their evaluation number, may be
disabled without deleting, and the Add Rule panel switches between the match
form (left) and the expiry form (right).*

![](assets/expiry-rule.png)

*Figure 12: the expiry form close up. Application pattern and group are
optional and scope which stale requests the rule rejects; leaving both blank
(the usual case) expires every one of them.*

### 2.7 Approval Chains

The Chains page manages **multi-stage approval chains**. Only administrators can change a chain; Approvers and Viewers can read them. A request matching a chain's application-name pattern and/or Access group needs
a decision from every one of the chain's stages, in order, rather than any one
approver deciding it outright.

- **Each approver overrules the one before.** The review dialog shows what every
  earlier approver chose, with the access duration, whether the user may request
  again, and the message. It starts from those settings, and any of them can be
  changed.
- **The final approver makes the official decision.** Only the last stage's
  choice and settings are sent to Omnissa Access. Rejecting at an earlier stage
  does not end the request; it goes to the next approver.
- **Every approver must write a message**, up to 255 characters. It goes to the
  requester as each stage is decided, by e-mail and as a Hub Notification where
  available, marked as not final and without naming the approver. If neither can
  be delivered, the approver is told. Outside a chain the message is optional.

- A matched request is exempt from Auto-Approval Rules. A chain exists
  specifically to require sequential human judgment, so an auto-rule is never
  allowed to auto-decide it on arrival.
- Each stage requires **anyone holding a role** (normally Approver or Admin),
  **anyone in a specific Access group** (its exact name in Omnissa Access, or
  its ID), or **one named person**, matched against the acting session's own
  identity, which unlike a group stage also works for local accounts. A
  named-person stage is the narrowest, and so the only one which becomes
  undecidable when the person leaves; the administrator override is what keeps
  this from being a dead end.
- **The Approver role comes from an Access group**, the one `OMNISSA_ROLE_MAP`
  links to `APPROVER`. A stage set to Approver means everyone in the group,
  and nobody if it is empty. Members of any other group, such as Office
  Managers, also need the Approver or Admin role before they can decide a
  stage set to their group. Being in the group does not give them the role.
- The request stays pending until the last stage is decided. The request page
  lists every stage, and the queue marks the request **Chain · stage N**.
- **Each stage has one owner, and only the owner can submit.** Opening the
  review claims the stage and Cancel gives it back. Anyone who may decide the
  stage can take it over, so an absent owner never blocks a request.
- **One person cannot decide two stages** of the same request, except an admin.
- **A stage which waits too long declines the whole request**, if the chain
  has a time limit. New chains start at 3 days. The requester is told why and
  may request again, and the reason is kept on the request page and in the
  audit trail.
- Administrators may always decide any stage of any chain. This is the same
  break-glass precedent used elsewhere in the tool, so a chain whose stage
  requirement can no longer be satisfied (e.g. a deleted Access group) is never
  a dead end.
- A chain with no stages configured is never matched.
- Whoever is eligible for the current stage is pushed a Hub Notification (if
  available on your tenant) when a request enters a chain and after every
  stage advance. It is informational only; every decision still happens by
  signing in to the tool, never from a notification action button.

If an expiry rule has an escalation interval, each stage gets its own
reminder, sent to the stage's own approvers. For administrators, the Chains
page shows how many people can decide each stage, names the Access group
behind a role, and says what to fix when nobody can decide.

Every chain decision appears in the audit trail: `chain-matched` when a
request is routed into a chain, `stage-approved` or `stage-rejected` for each
stage before the last with its settings and message, `stage-timed-out` when a
stage ran out of time, and the final stage's decision recorded like any other
approval or rejection.

![](assets/approval-chains.png)

*Figure 13: the Chains page. A chain is named and scoped by application-name
pattern and/or Access group; its stages are then added in order, each
requiring a role, an Access group, or one named person. Each saved stage shows
how many people can decide it, the last one is marked as the final decision,
and the time limit declines a request waiting too long at one stage. At least
one match criterion is required, because a chain with neither would match
nothing.*

![](assets/chain-review.png){width="3.6in"}

*What the final approver sees: every earlier choice with its settings and
message, who holds the stage, and when the request is declined.*

**An example, from first review to official decision.** Stage 1 approves for 5
minutes. Stage 2 opens the review with the earlier choice already filled in.

![](assets/chain-walkthrough-1.png)

*Stage 1 opening the review, and stage 2 starting from what stage 1 chose. The
names and the application are made up.*

Stage 2 rejects it instead, and the request goes on. The final approver sees
both choices and approves for 5 minutes. Only the final approver's decision
reaches Omnissa Access.

![](assets/chain-walkthrough-2.png)

*Stage 2 rejecting, and the final approver overruling it. Each message was sent
to the requester as its stage was decided.*

**When nobody can decide a stage, the Chains page says so.** The usual cause is
an empty Access group behind the Approver role. Add people to the group it
names, and ask them to sign out and in again.

![](assets/chain-check.png)

*Stage 2 needs an Approver, and the group behind the Approver role is empty.
Until somebody is added, only admins and local accounts with the role can
decide it.*

![](assets/chain-check-fixed.png)

*The same chain after two people were added to the group.*

Add somebody who is not an admin. Admins can already decide every stage, so the
count leaves them out, and a group holding only admins still shows "Admins
can decide this stage".

![](assets/chains-unsaved.png)

*Figure 14: the stage editor tracks unsaved work. Adding, removing or
reordering a stage marks the chain **Unsaved** and the button says so; saving
replaces the chain's stages in one transaction and confirms with ✓ Stages
saved. A stage list edited but not saved changes nothing about matching.*

### 2.8 Ownership and Escalation

A request nobody attends to previously had exactly one outcome: the expiry rule
auto-rejected it after N days and the requester found out by being denied.

**Ownership.** An approver can **Claim** a pending request, **Assign** it to a
named approver, or **Release** it back to the pool; the owner shows as a badge
in the queue. Outside an approval chain, ownership is
**advisory and never authorization**: any approver can decide any request no matter who holds it. A claim able to block a
decision would make a request undecidable the moment its owner went on leave,
so the Review control stays available to everyone entitled to use it. Claiming
does not steal somebody else's claim, but any approver may release any claim,
so a request is never welded to somebody who has left. The Assign picker is
resolved live from the Access groups already mapped to the Approver and Admin
roles, so there is no second approver list to maintain.

An approval chain is the exception, since 1.26.0. There, only the owner of the
current stage can submit its decision, and anyone who may decide the stage can
take it over at once.

![](assets/ownership-claimed.png)

*Figure 15: the Ownership panel on a claimed request. The owner badge, how
long they have held it, and the escalation chip sit together; the note under
them is the point of the whole feature: a claim makes work visible, it never
blocks a decision.*

![](assets/queue-ownership.png)

*Figure 16: the same information in the queue. The owner badge and the amber
Escalated chip are readable without opening a request, which is what makes an
unattended request findable.*

![](assets/assign-picker.png)

*Figure 17: the Assign picker. Nobody typed these names anywhere: they are the
members of the Access groups already mapped to Approver and Admin, read live
through SCIM every time the picker opens. Remove somebody from the group and
they are gone from the list on the next open, with nothing stale in between.*

**Escalation** is configured on an expiry rule, in an optional section, so one
rule reads *"nudge after 4 hours, then auto-reject after 3 days"*. A request
pending past the threshold notifies the chat channel and pushes a Hub
Notification to the approvers themselves, honoring the rule's own
application-name pattern and group. Each request escalates once; one decided
mid-sweep is skipped rather than nudged; and the audit entry states what was
actually reached, including when nothing was configured to receive it. A total
delivery failure leaves the request un-escalated so the next sweep retries.

![](assets/escalation-rule.png)

*Figure 18: escalation rides on the expiry rule rather than living in its own
form, because the nudge and the rejection are two points on one timeline. The
nudge must be shorter than the rejection window or it could never fire.*

![](assets/rules-escalation-policy.png)

*Figure 19: the rules list states the whole policy in the row, as "Nudge after
4 hours, then auto-reject requests pending longer than 3 days". A scoped rule
rejects far less than an unscoped one, and the row is the only place where the
scope is visible.*

**Escalate now** skips the remaining timer. Escalation is otherwise
unobservable until it fires, so this is the only way to confirm a rule is
configured correctly without waiting; it is audited under the name of the person
who pressed it, not as the timer.

**Claim TTL.** An unactioned claim is released automatically. An abandoned
claim reads as "handled" to every other approver, which is a worse signal than
no claim at all.

Escalation runs on its own thread pool. Since 1.22.0 the update check has one too. Every other job shares one scheduler thread. Escalation was the first scheduled job needing answer-bearing network calls *and* a
synchronous result, and on the shared scheduler thread a slow tenant would
stall JIT expiry, which fails silently: time-bound access would never expire
while every health check stayed green.

### 2.9 Chat Approvals: Slack and Teams

New requests can post to Slack or Microsoft Teams with **Approve**, **Reject**
and **Open request** buttons. On both platforms those buttons are **deep links**:
they open the request in the tool with the decision pre-selected, the approver
signs in, and the ordinary role rules apply.

![](assets/chat-slack.png)

*Figure 20: a new request in Slack, with its three buttons. Lifecycle events
(auto-approval, decisions, expiry, exclusions lifting) post as follow-up
messages stating the consequence.*

![](assets/chat-teams.png)

*Figure 21: the same request in Microsoft Teams, sent through a Power Automate
workflow.*

**Why deep links rather than deciding in chat.** A Slack interaction callback
arrives at an endpoint where no signed-in user exists. The signature proves
the workspace, not the person. Authority therefore had to come from a separate
approver list, which drifted from Access group membership and failed *open*:
removing someone in Access revoked their web access immediately but left their
Slack buttons working. Deep links remove the divergence by construction, and
with it an inbound endpoint, a signing secret and a replay window. Teams works
the same way, additionally because Office 365 connectors are retired and a
Power Automate callback would require the premium HTTP connector.

**Setup is four values** in the env file for either platform: `WEBHOOK_URL`,
`WEBHOOK_FORMAT` (`slack` or `teams`), the matching `SLACK_ACTIONABLE` /
`TEAMS_ACTIONABLE` flag, and `APP_BASE_URL`. `APP_BASE_URL` is mandatory:
notifications are sent from a background thread with no HTTP request, so the
public URL cannot be derived from forwarded headers. If it is blank the tool
sends plain text rather than emitting broken links.

> **Channel membership is not authorization.** The message is posted to a
> channel, so **every member of the channel can read the request details**
> (application, requester and timing) regardless of role, or of whether they
> have an account at all. Roles govern who may *act*, never who may *see*.
> Treat an approvals channel as having the same audience as the request queue
> itself.

**A Teams caveat.** Power Automate returns `202 Accepted`, meaning the trigger
was queued. It does not mean the message reached the channel. A successful
send proves the endpoint accepted the request and nothing more.

### 2.10 Webhook Notifications

Outbound webhooks fire on new requests, decisions, expiry, revocation,
re-opening and escalation, in a format chosen by `WEBHOOK_FORMAT` (`generic`, `slack`,
`teams`).

Decisions state their **consequence**, not just their direction:

- *Permanent access*
- *5 minutes, then requestable again*
- *1 hour, then gone for good (one-time grant)*
- *Temporary: the user may request again*
- *Permanent: the user is blocked from re-requesting*

The detail is derived from what was **persisted**, so a block which could not
be applied in Access is never announced as though it took effect. The
`generic` format additionally carries `permanent`, `accessTtlMinutes` and
`reRequestable` as structured fields.

Delivery is asynchronous with five-second timeouts; a failure logs a warning and
never blocks request ingestion or decisions.

### 2.11 Administrator Sign-In

- **Local account:** created on first startup from container environment
  values.
- **Sign in with Omnissa Access:** OIDC authorization-code flow with PKCE.
  Roles are resolved from the group claim (2.4).
- **OAuth-only mode:** `OMNISSA_AUTH_LOCAL_LOGIN_DISABLED=true` disables local
  username/password sign-in entirely.
- **Consent auto-disable:** after confirming OIDC login works, the tool can
  disable the Access consent prompt on its own client through the tenant admin
  API.
- **Access sign-in is genuinely optional.** Leave the admin OAuth client-id
  unset and the tool starts on local sign-in alone, with no OAuth button
  advertised. This is the supported first-run state: stand the container up,
  confirm it serves, then add the tenant. A client-id set without an issuer
  also starts, logging an error naming the missing property. Failing to start
  is not recoverable, running with one sign-in method is.

The foot of the login page carries the legal & non-production disclaimer.
`OMNISSA_UI_LOGIN_NOTICE` (with `OMNISSA_UI_LOGIN_NOTICE_TITLE`) replaces it
with an operator's own text (a logging-and-monitoring notice, say) rendered as
plain text in a neutral style; `OMNISSA_UI_DISCLAIMER_DISABLED=true` removes
it and shows nothing, and wins if both are set (§6.1).

![](assets/login-notice.png)

*Figure 22: the login page with a custom notice under its own title, where the
legal disclaimer normally sits. Plain text in a neutral gray; red stays
reserved for the legal warning.*

**Sign-in throttling.** Repeated failed local sign-ins are progressively delayed,
and an address making sustained attempts is refused with HTTP 429. Counters
expire on their own and clear on success.

> **There is deliberately no account lockout.** Locking an account after N
> failures would let anyone able to reach the login page disable the one
> credential kept for emergencies, precisely when Access is unavailable and
> local sign-in is the only way in. The per-address counter may refuse; the
> per-username counter only ever delays, because it is shared with the
> account's real owner and an attacker distributed across addresses could
> otherwise lock them out.

### 2.12 Local Account Management

Administrators manage local accounts on the **Users** page: create, reset
password, enable/disable, change roles, delete. Any locally signed-in user can
change their own password from the top bar, without needing an administrator.
All of these are audited.

![](assets/users.png)

*Figure 23: the Users page. New accounts always start as Viewer; raising the
role is a separate, deliberate step.*

> **The bootstrap variables cannot rotate a password.**
> `OMNISSA_BOOTSTRAP_ADMIN_PASSWORD` is read only when the user table is empty,
> so changing it on an existing install does nothing, silently. Use **Reset
> password** on the Users page.

**The last enabled local administrator cannot be disabled, deleted or
demoted.** Local sign-in is the break-glass route, and an Access user holding
Admin through a group does not satisfy this guard. The situations break-glass
exists for are exactly those where Access sign-in is unavailable.

**Password policy** (all configurable, see Section 6): at least 12 characters,
a minimum number of distinct characters, not a well-known password, not a
plain sequence, and not containing the username. There is deliberately **no
uppercase/digit/symbol requirement** by default. Such rules push people toward
predictable shapes like `Password1!` while adding little entropy and rejecting
strong passphrases. They can be enabled for a compliance requirement.

### 2.13 Health and Monitoring

Two health signals, deliberately separate, because "the container is down" and
"something it depends on is unhealthy" need different responses.

| Endpoint | Auth | Answers |
|---|---|---|
| `/actuator/health` | public | **Liveness only:** is the container running? |
| `/api/health/deps` | public | Aggregate dependency status: `UP` / `DEGRADED` / `DOWN` |
| `/api/health/dependencies` | session | Full per-component detail |

`/actuator/health` deliberately ignores dependencies. Docker, the deployment
script, the host updater and the UAG all consume it. If it failed, the updater
would roll back a good release and the UAG would de-pool the backend. Letting a
tenant outage turn it red would take down a healthy service in response to
someone else's problem.

Components checked:

| Component | Degraded when |
|---|---|
| `omnissaAccess` | Configured but a token fetch fails |
| `scheduler` | A JIT sweep has not completed for ~5 minutes, or the hourly rule sweep for ~3 hours |
| `approvalDrift` | Access holds approval requests the queue has no pending record of |
| `notifications` | Three consecutive webhook delivery failures |

The **scheduler** check is the most valuable: the JIT sweeps share one thread
with the expiry-rule sweep and the callout-auth reminder, so one job blocked on
a network call stops the rest. If the sweeps stall, **time-bound access silently
never expires** while the container, the UI and every other check stay green.
Escalation is the exception. Since 1.21.0 it runs on its own pool, reported
under the same component with a 20-minute tolerance of its own. The daily update
check also has its own thread, since 1.22.0. It is not part of this check.

The **drift** check catches requests Access is waiting on which never reached
the tool: a lost callout, a proxy misconfiguration, an outage. Access holds an
approval open until it receives a decision, so those requesters wait
indefinitely and the app never provisions. The queue shows a banner and **Pull
from Access** recovers them.

**Uptime Kuma:** an HTTP monitor on `/actuator/health` for outages, and a
Keyword monitor on `/api/health/deps` matching `"status":"UP"` for warnings,
routed to different notifications. **UAG:** point the health monitor at
`/actuator/health`, never at the dependency endpoint, because UAG stops
routing to a backend it considers unhealthy.

### 2.14 Deleting Requests

Administrators can delete a local request record, for cleanup after testing.
This is two-step confirmed, fully audited, and **never touches Omnissa
Access**.

![](assets/delete-confirm.png)

*Figure 24: deletion is two-step. Acknowledge the consequence, then type
DELETE. Both steps repeat the warning: Access is not contacted.*

**Deleting a request which is still pending is refused** (HTTP 409). Access
holds the approval open until it receives a decision, so deleting the local
record would leave the requester waiting permanently on a decision which could
never be given. Decline it first; a decided record deletes harmlessly.

### 2.15 API Hardening

- **Basic authentication** on the inbound callout endpoint. Since 1.19.5 it is
  required once a tenant is configured. Since 1.25.2 a tenant stored in the
  application counts as well as one named in `OMNISSA_BOOTSTRAP_URL`, and
  saving a tenant through `POST /api/config/server` without the credentials is
  refused, unless `OMNISSA_API_ALLOW_UNAUTHENTICATED=true`. It uses the
  Username/Password fields in the Access approvals settings. Access's OPTIONS
  probe is challenged like the POST once credentials are set (since 1.19.9;
  `OMNISSA_API_CHALLENGE_OPTIONS=false` restores the exemption). A body over
  256 KB is refused with 413 before it is read (1.23.5).
- **Per-caller rate limiting** on the callout endpoint (default 60 requests
  per minute), returning HTTP 429 on excess. The address is taken from the
  *right* of `X-Forwarded-For` under `OMNISSA_SECURITY_TRUSTED_PROXY_HOPS`,
  because proxies append to the header and the leftmost entry is written by
  the caller. Believing it let anyone pick their own bucket. The default of
  `0` believes nothing in the header and uses the socket peer.
- Apart from the few paths §8 lists, every endpoint requires an authenticated
  session **and a sufficient role**. `/api/**` returns a JSON 401 rather than
  redirecting, so an expired session is distinguishable from an empty
  successful response.
- **Paged endpoints return a declared shape**, not whatever the persistence
  layer happens to serialize. The queue and the audit trail both answer with
  `content`, `number`, `size`, `totalElements`, `totalPages` and the usual
  boolean flags. Anything integrating against these can rely on those field
  names; previously they were an implementation detail which could have moved
  under a framework upgrade.

### 2.16 Expired-Request Handling

When a decision reaches Access for a request the tenant no longer knows, the tool
marks the local request **Expired**, moves it into the Deactivated tab, records a
`decision-undeliverable` audit event, fires a webhook, and tells the reviewer
what happened. Transient failures (Access unreachable) keep the request pending
and prompt a retry instead.

### 2.17 Logs, Syslog and Backup

- **Log bundle:** Help > *Download Log Bundle* produces a ZIP of the
  last hour of application log lines, `AUDIT` entries included. Admin only.
- **Syslog forwarding:** point `SYSLOG_HOST` at your collector. UDP (default),
  TCP, or TLS with optional mutual-TLS client certificates.
- **Backup and restore:** `deploy/zimacube/backup.sh` archives the H2 database
  and the env file with verification, retention, and a manifest recording the
  running image digest. Archives contain secrets and are written `0600` inside
  a `0700` directory; treat a copy as equivalent to the env file. `restore.sh`
  and `backup.sh --quiesce` stop the container by name and refuse to go on if
  it is still running (1.25.2). In earlier releases they could leave the app
  running on a CasaOS install.

### 2.18 Built-In Help

The Help page documents everything in this section from inside the app, with a
contents list for navigation: tenant setup, roles, the access lifecycle,
configuration reference, webhook examples, monitoring, update paths. It is
readable by every role, including Auditor.

![](assets/help-contents.png)

*Figure 25: the Help page and its contents list, which is built from the
sections actually rendered rather than kept by hand. Each entry jumps to its
section, and each section offers a back-to-top link.*

---

### 2.19 Updates

The tool watches its own container registry for newer releases and shows the
result on the Dashboard: *Update available* with the version (1.26.1, running
1.26.0), or *You're up to date* with when it last checked. The check runs
daily on its own scheduler thread, so a slow registry can never delay the
sweep revoking expired access. It compares versions numerically, and fails
soft: a registry outage shows as *last check failed* with the previous answer
still visible.

![](assets/update-available.png)

*Figure 26: the Dashboard with a newer release detected. Check now asks the
registry immediately; Approve… opens the picker.*

Nothing installs on its own. An administrator approves a version (the newest,
or any published release for rollback) and the tool writes a one-line request
to its `/app/control` mount. A host-side updater (§4.4) pins the compose file
to the exact version approved, pulls, recreates, and proves the result by
image digest and reported version. Below **1.19.5** the picker refuses until
the version is typed again, and names what the rollback would reopen.

![](assets/update-rollback-floor.png)

*Figure 27: a rollback below the security floor. The console names what it
reopens and asks for the version to be typed. The floor is a constant, not a
setting, and the host enforces it too.*

The approval is audited as `update-approved` before the request is written.
The host's verdict comes back to the Dashboard (a green line after a verified
deploy, a red box after a rollback) and an administrator can dismiss it, which
is audited as `update-result-dismissed`.

![](assets/update-rolled-back.png)

*Figure 28: the host's verdict after a deploy which did not stick. The
container now running is the old one; this is the only place which says
anything happened.*

![](assets/update-audit.png)

*Figure 29: the audit trail carries the approval and the dismissal, and by
whom.*

## 3. Requirements

| Requirement | Detail |
|---|---|
| Omnissa Access tenant | Administrator access to create OAuth clients and enable approvals |
| Container host | Any Docker/Compose host on `linux/amd64` or `linux/arm64` (each has a native image); ~1 GB RAM is comfortable |
| Inbound HTTPS | One path, `/api/approvals/new`, must be reachable from the internet with valid public TLS and public DNS, because the Access cloud POSTs callouts to it. The admin UI may remain LAN-only |
| Reverse proxy | TLS termination with X-Forwarded headers passed through. For live queue updates behind nginx, disable proxy buffering on `/api/approvals/stream`. If your gateway allow-lists paths, see 4.2. It is the only place valid paths are enumerated |
| SMTP | **Optional.** Without `SPRING_MAIL_HOST` the tool runs normally and logs a warning when a decision would have e-mailed the requester |
| Omnissa Access OAuth clients | **Optional at first run.** The tool starts without them, on local sign-in, so you can verify the deployment before configuring the tenant |

---

## 4. Deployment

### 4.1 Quick Start (any Docker host)

```bash
docker pull ghcr.io/squidlyman/omnissa-access-approvals:latest

sudo mkdir -p /srv/omnissa-approvals/data
sudo chown 10001:10001 /srv/omnissa-approvals/data

docker run -d --name omnissa-approvals --restart unless-stopped \
  -p 8081:8081 \
  --env-file ./omnissa-approvals.env \
  -v /srv/omnissa-approvals/data:/app/data \
  --stop-timeout 15 \
  --cap-drop ALL --security-opt no-new-privileges:true \
  ghcr.io/squidlyman/omnissa-access-approvals:latest
```

`--stop-timeout 15` is margin: since 1.23.5 the application closes its
live-update streams the moment shutdown begins, so a stop takes about a
second even with Dashboard tabs open. The compose files carry the same
`stop_grace_period`, drop every capability (`cap_drop: [ALL]`,
`no-new-privileges`), and the standalone mode's plain port 80 redirects to
HTTPS.

Since 1.24.0 the container runs as an unprivileged user (uid `10001`), not
root. A new named volume needs nothing. A bind-mounted data directory has to
belong to this uid (`chown 10001:10001`), which `deploy.sh` and the updater do
on the ZimaCube. A volume created by an earlier release belongs to root: the
container says so, prints the one-line fix and exits without changing
anything. `user: "0:0"` on the service keeps the old behavior.

Copy the environment template from the repository
(`deploy/zimacube/omnissa-approvals.env.example` is the complete annotated
reference) and place a TLS reverse proxy in front. All persistent state lives
under `/app/data`.

What the env file needs depends on what you are setting up. Each stage adds to
the one before it, and the template's header carries the same list:

| Stage | Fill in | Notes |
|---|---|---|
| **A. No tenant yet** (local sign-in; how the template ships) | `OMNISSA_BOOTSTRAP_ADMIN_PASSWORD` | The one value. Leave the `OMNISSA_BOOTSTRAP_*` tenant lines and the `OMNISSA_ADMIN_OAUTH_*` block commented; the container starts and you sign in as the bootstrap admin. Nothing contacts a tenant. |
| **B. Connect a tenant** | A, plus **all five together**: `OMNISSA_BOOTSTRAP_URL`, `OMNISSA_BOOTSTRAP_CLIENT_ID`, `OMNISSA_BOOTSTRAP_CLIENT_SECRET`, `OMNISSA_API_USERNAME`, `OMNISSA_API_PASSWORD` | Hostname only, no `https://`. The service client (§5.1) needs scope **Admin** and Admin Roles **Super Admin**. The API pair is any username and password you choose, entered again in Access under **Settings > Approvals**. Naming a tenant without the pair is refused at startup (§8), and the message says so. |
| **C. Sign in with Omnissa Access** | B, plus the four `OMNISSA_ADMIN_OAUTH_*` values and `OMNISSA_ROLE_MAP` | The OIDC client (§5.2). Uncomment the four lines together; placeholders left active put a live sign-in button pointing nowhere on the login page. Without the role map (§6.2) every OIDC user is a Viewer, so keep local sign-in on until a mapping is confirmed. |

Everything else is optional (Section 6). Each key appears once in the template
on purpose: an env file's last assignment wins, so a duplicate lower down,
even a blank one, silently overrides the value you filled in.

### 4.2 Reverse Proxy Notes

- Terminate TLS at the proxy and set `X-Forwarded-Proto/Host/Port` from the
  proxy's own view of the request (overwrite, never pass a client's copy
  through); without them, OAuth redirect URIs generate as `http://` and login
  fails. Once the proxy is the only way in, set
  `SERVER_SERVLET_SESSION_COOKIE_SECURE=true` so the session cookie carries
  the Secure flag. The container itself sees plain HTTP.
- Server-Sent Events power the live queue: on nginx, add a location for
  `/api/approvals/stream` with `proxy_buffering off`.
- **Allow-list the paths which exist.** A gateway matching a pattern (the
  Unified Access Gateway's `proxyPattern` is the common one) should be
  default-deny. It decides what reaches an internal system at all, and it is
  the only control still standing if the container is misconfigured or a later
  release exposes something unnoticed. The current valid set:

```
(/|/login(/.*)?|/logout|/oauth2(/.*)?|/dashboard|/queue|/rules|/chains|/users(/.*)?|/help|/requests(/.*)?|/assets(/.*)?|/favicon\.ico|/api(/.*)?)
```

  `/requests(/.*)?` must accept a child path, because chat approval buttons
  are deep links of the form `/requests/{id}?action=approve`. `/login(/.*)?`
  and `/oauth2(/.*)?` carry the OAuth redirect and callback.
  `/actuator/health` is deliberately absent: a UAG health monitor connects
  directly to the internal resource and does not traverse the pattern.

  Keeping the list accurate is the real work, and the failure is quiet: a page
  added to the application but not the gateway works when clicked, because the
  browser never asks the proxy, and 404s on refresh or from a chat link. The
  build verifies the published pattern against the routes the application
  declares, so it cannot silently fall behind.

### 4.3 Opinionated NAS Deployment (ZimaCube)

The repository ships a complete, idempotent deployment under `deploy/zimacube/`:
a bootstrap script handling checkout, environment scaffolding, image pull, LAN-IP
auto-detection, a LAN-only firewall rule with systemd persistence, and health
verification. The same folder holds the Compose file, firewall unit template, and
the backup/restore scripts.

### 4.4 Updates

The console side is described in §2.19; this is the host side.

- **From the console:** the Dashboard polls the registry daily and shows the
  newest published release. An administrator approves a version (newer, or an
  older one to roll back) and the tool writes a one-line request to its
  `/app/control` mount. A host-side updater (systemd path unit + script,
  installed by `deploy.sh` on the ZimaCube or `deploy/updater/install.sh` on
  any other systemd host) pins the compose file to the exact version approved,
  pulls, recreates, and verifies by image digest and the version the
  application reports; on any failure it restores the previous pin and the
  Dashboard says so. The approval is audited as `update-approved` before
  anything is written. Rolling back below **1.19.5** requires the version to
  be typed again, because it reopens fixed security issues on the callout
  endpoint.
- **From the host:** `sudo sh deploy.sh 1.22.0`. The image is pinned to an
  immutable full version, so a bare `docker compose pull` re-pulls the same
  digest and changes nothing. Name the version.
- **Never automatic.** The container is never given the Docker socket, and
  nothing upgrades without a named administrator choosing it.

> **Template changes do not reach an adopted app on their own.** Once CasaOS
> has adopted the app, its own copy of the compose file is in charge and the
> updater only rewrites the image tag in it. The 1.23.5 additions
> (`stop_grace_period`, `cap_drop`, `no-new-privileges`, the commented
> Secure-cookie variable) are added to the adopted copy once, by hand,
> followed by `docker compose up -d`.

> **The CasaOS "Check and then update" button does not work for this
> container, and no image tag changes this.** ZimaOS decides whether an update
> exists by looking the app up in a CasaOS AppStore; an externally-managed
> Compose app is never found there, so the check reports "latest version"
> **without ever contacting the registry**. Use the paths above, and trust the
> version shown on the dashboard.

---

## 5. Omnissa Access Tenant Setup

### 5.1 Service Client (decision delivery)

1. In the Access console, open **Settings > OAuth 2.0 Management** and create
   a client: type **Service Client Token**, grant **Client Credentials**,
   scope **Admin**, admin role **Super Admin** (required: it reads pending
   approvals, posts decisions and rewrites entitlements; a lesser role gets
   403 and an *Unreachable* tile), suggested name `ApprovalService`.
2. Copy Client ID and Secret into `OMNISSA_BOOTSTRAP_CLIENT_ID` /
   `OMNISSA_BOOTSTRAP_CLIENT_SECRET`, and the tenant hostname (no scheme) into
   `OMNISSA_BOOTSTRAP_URL`.

![](assets/access-service-client.png)

*Figure 30: service client in Omnissa Access (Service Client Token, scope Admin, admin role Super Admin).*

### 5.2 OIDC Admin Login Client

1. Create a second client: type **User Access Token** (confidential), grant
   **authorization_code** (PKCE enforced is fully supported), scopes
   **`openid email profile group`**, redirect URI
   `https://<your-host>/login/oauth2/code/omnissa`.
2. Set `OMNISSA_ADMIN_OAUTH_ISSUER_URI` to `https://<tenant>/SAAS/auth`, the
   issuer advertised in the tenant's OIDC discovery document, **not** `/acs`.
3. Create the groups which will drive roles (dedicated groups such as *App
   Approval Admins* / *Approvers* / *Auditors*, not existing operational
   groups) and map them with `OMNISSA_ROLE_MAP`.

> **The `group` scope is required for roles.** Without it Access emits no
> `group_names` / `group_ids` claim, no group matches, and every signed-in user
> silently becomes a Viewer. Confirm your tenant advertises it in
> `scopes_supported` at `https://<tenant>/SAAS/auth/.well-known/openid-configuration`.

![](assets/access-oidc-client.png)

*Figure 31: OIDC admin login client (authorization code + PKCE). Note: the scope
list must also include `group` for role resolution.*

### 5.3 Approvals Settings

**Resources > Web Apps > Settings > Approvals:** Enable Approvals = Yes,
Approval Engine = **REST API**, URI = `https://<your-host>/api/approvals/new`.
Username/Password = the values of `OMNISSA_API_USERNAME` and
`OMNISSA_API_PASSWORD`. They are required once a tenant is configured. Press
Save after entering them. Access only decides whether to send credentials when
this page is saved. Saving triggers an OPTIONS probe against the URI. A
failure here usually means DNS, TLS, or reachability problems (Section 9).

![](assets/access-approvals-settings.png)

*Figure 32: Settings > Approvals, with the REST API engine pointed at the
callout URI.*

### 5.4 Putting Applications Behind Approval

Edit each application and enable **License Approval Required** (pricing fields
are optional). The assignment deployment type then drives the flow:
**User-Activated** shows a REQUEST button in the catalog and a PENDING state
while admins decide; **Automatic** sends the approval request without user
action; **Excluded** deactivates and hides the application, with the deactivation
recorded in the tool.

![](assets/access-license-approval.png)

*Figure 33: License Approval Required on an application.*

![](assets/access-assignment.png)

*Figure 34: assignment deployment type selection (User-Activated / Automatic).*

---

## 6. Configuration Reference

All settings are container environment values. Rows marked ● are required to
connect a tenant. With none of them set, the tool starts on local sign-in.

### 6.1 Tenant and Sign-In

| Variable | Default | Purpose |
|---|---|---|
| ● `OMNISSA_BOOTSTRAP_URL` | none | Tenant hostname, no scheme |
| ● `OMNISSA_BOOTSTRAP_CLIENT_ID` | none | Service client ID |
| ● `OMNISSA_BOOTSTRAP_CLIENT_SECRET` | none | Service client secret |
| `OMNISSA_BOOTSTRAP_ADMIN_USERNAME` | none | First-run local admin username (created **only** when the user table is empty) |
| `OMNISSA_BOOTSTRAP_ADMIN_PASSWORD` | none | First-run local admin password. **Cannot rotate an existing password**: use the Users page |
| `OMNISSA_BOOTSTRAP_ADMIN_EMAIL` | none | First-run local admin email |
| `OMNISSA_ADMIN_OAUTH_CLIENT_ID` | none | OIDC admin login client ID (blank disables OIDC login) |
| `OMNISSA_ADMIN_OAUTH_CLIENT_SECRET` | none | OIDC client secret |
| `OMNISSA_ADMIN_OAUTH_REDIRECT_URI` | `http://localhost:8081/login/oauth2/code/omnissa` | Must exactly match the URI registered in Access. Set it to `https://<your-host>/login/oauth2/code/omnissa` |
| `OMNISSA_ADMIN_OAUTH_ISSUER_URI` | none | `https://<tenant>/SAAS/auth` (never `/acs`) |
| `OMNISSA_ADMIN_OAUTH_SCOPE` | `openid,email,profile,group` | Requested scopes. **`group` is what makes roles work** |
| `OMNISSA_ADMIN_OAUTH_DISABLE_CONSENT` | `false` | Disable the Access consent prompt at startup |
| `OMNISSA_AUTH_LOCAL_LOGIN_DISABLED` | `false` | `true` = OAuth-only sign-in. Consider leaving local login enabled as break-glass |
| `OMNISSA_UI_DISCLAIMER_DISABLED` | `false` | `true` removes the legal & non-production disclaimer from the login page and shows nothing there (wins over a custom notice; logged at startup) |
| `OMNISSA_UI_LOGIN_NOTICE` | none | Your own login-page notice in the disclaimer's place (plain text; `\n` is a line break) |
| `OMNISSA_UI_LOGIN_NOTICE_TITLE` | `Notice` | Heading above the custom notice |

### 6.2 Roles

| Variable | Default | Purpose |
|---|---|---|
| `OMNISSA_ROLE_MAP` | none | Comma-separated `<groupId>:<ROLE>` pairs. Roles: `ADMIN`, `APPROVER`, `VIEWER`, `AUDITOR`. **Blank = every user is a Viewer** |

### 6.3 Password Policy

| Variable | Default | Purpose |
|---|---|---|
| `OMNISSA_PASSWORD_MIN_LENGTH` | `12` | Minimum length, **clamped to a floor of 8** |
| `OMNISSA_PASSWORD_MIN_DISTINCT` | `5` | Distinct characters required |
| `OMNISSA_PASSWORD_BLOCK_USERNAME` | `true` | Reject a password containing the username |
| `OMNISSA_PASSWORD_BLOCKLIST_FILE` | none | Extra wordlist merged with the bundled list |
| `OMNISSA_PASSWORD_REQUIRE_MIXED_CASE` | `false` | Composition rule, not recommended |
| `OMNISSA_PASSWORD_REQUIRE_DIGIT` | `false` | Composition rule, not recommended |
| `OMNISSA_PASSWORD_REQUIRE_SYMBOL` | `false` | Composition rule, not recommended |

> **Why the bundled blocklist is small.** Of the 10,000 most common passwords,
> only 10 reach 12 characters. The length rule alone rejects the other 9,990.
> The bundled list therefore targets values long enough to pass the minimum yet
> still trivially guessable: doubled words, keyboard walks, digit runs. Those
> also defeat composition rules, since `Passwordpassword1!` satisfies every
> character-class requirement. If you **lower** the minimum length, point
> `OMNISSA_PASSWORD_BLOCKLIST_FILE` at a real wordlist.

### 6.4 API Security, Notifications and Logging

| Variable | Default | Purpose |
|---|---|---|
| ● `OMNISSA_API_USERNAME` / `_PASSWORD` | none | HTTP Basic auth on the callout endpoint. **Required once a tenant is configured**; the application refuses to start without these or `OMNISSA_API_ALLOW_UNAUTHENTICATED` |
| `OMNISSA_API_ALLOW_UNAUTHENTICATED` | `false` | Accept anonymous callouts anyway. Warns hourly while set |
| `OMNISSA_API_CHALLENGE_OPTIONS` | `true` | Challenge the `OPTIONS` probe Access uses to decide whether credentials are required. Turning it off stops Access authenticating at all |
| `OMNISSA_SECURITY_TRUSTED_PROXY_HOPS` | `0` | Reverse proxies in front of the container; decides which `X-Forwarded-For` entry is believed |
| `OMNISSA_API_RATE_LIMIT` | `60` | Callout requests/minute per source IP; `0` disables |
| `OMNISSA_UPDATE_CHECK_ENABLED` | `true` | Poll the container registry for newer releases |
| `OMNISSA_UPDATE_CHECK_INTERVAL` | `P1D` | How often, ISO-8601 duration |
| `OMNISSA_UPDATE_REGISTRY_REPO` | `squidlyman/omnissa-access-approvals` | The GHCR repository to watch |
| `OMNISSA_UPDATE_NOTIFY_WEBHOOK` | `false` | Announce a newer release to the chat channel (`WEBHOOK_URL`), once per version |
| `OMNISSA_UPDATE_NOTIFY_EMAIL` | `false` | Announce by e-mail, once per version |
| `OMNISSA_UPDATE_NOTIFY_EMAIL_TO` | none | Recipient for the e-mail announcement |
| `OMNISSA_UPDATE_CONTROL_DIR` | `/app/control` | Where an approved deployment is written for the host-side updater |
| `SERVER_PORT` | `8081` | HTTP listen port |
| `APP_BASE_URL` | none | Public URL. **Required** for Slack/Teams deep links |
| `WEBHOOK_URL` | none | Notification destination; blank disables |
| `WEBHOOK_FORMAT` | `generic` | `generic`, `slack`, or `teams` |
| `WEBHOOK_NOTIFY_LIFECYCLE` | `true` | Also notify on revoke/re-open events |
| `SLACK_ACTIONABLE` | `false` | Add deep-link decision buttons to Slack messages |
| `TEAMS_ACTIONABLE` | `false` | Post an Adaptive Card with deep-link buttons |
| `SPRING_MAIL_HOST` / `_PORT` / `_USERNAME` / `_PASSWORD` / `SPRING_MAIL_FROM` | none | Optional SMTP for requester notifications. Connect, read and write timeouts default to 10s. Jakarta Mail's own default is infinite, and mail is sent synchronously |
| `SYSLOG_HOST` / `_PORT` / `_PROTOCOL` | none/514/udp | Syslog forwarding; `udp`, `tcp`, or `tls` |
| `SYSLOG_CLIENT_CERT_FILE` / `_KEY_FILE` / `CA_FILE` | none | Mutual-TLS syslog (file paths preferred; PEM-inline variants also exist) |

---

## 7. Proof-of-Concept Walkthrough

A complete demonstration takes roughly thirty minutes on a fresh tenant.

1. **Deploy the container** (4.1) at stage A: a local admin password and no
   tenant values. Confirm `/actuator/health` reports `"status":"UP"`.
2. **Publish it** behind your TLS reverse proxy and confirm the login page loads.
3. **Create the two OAuth clients** (5.1–5.2), including the **`group`** scope.
   Add the stage B values from 4.1, including the API username and password,
   and the four `OMNISSA_ADMIN_OAUTH_*` values. Recreate the container so it
   reads them. Sign in with Omnissa Access; the
   dashboard tile should read **Connected**.
4. **Create the role groups** in Access, read their ids from `/api/auth/claims`,
   and set `OMNISSA_ROLE_MAP`. Sign out and in; confirm your role badge.
5. **Enable approvals** (5.3), enter the API username and password, and save.
   A successful save proves Access can reach your endpoint.
6. **Gate a test application**: enable License Approval Required and assign it
   User-Activated to a test user.
7. **Request it** from the user's catalog. The app shows PENDING; within
   seconds the request appears in the queue, live, with no refresh.
8. **Approve it for five minutes.** The catalog entry becomes launchable, the
   Audit tab records the decision with the requester's name, and your chat
   channel receives the notification stating *"5 minutes, then requestable
   again"*.
9. **Wait for expiry.** Within a minute of the TTL elapsing the app is revoked in
   Access and disappears from the user's catalog; shortly after, the exclusion
   lifts and the app becomes requestable again.
10. **Reject and block** a second request, then use **Allow re-request** to
    demonstrate the recovery path.
11. **Add a match rule** (e.g. auto-approve `*Demo*` for group "IT Admins") and
    request a matching app: the decision lands instantly, attributed to the rule.
12. **Finish with the exports:** download the audit CSV and the log bundle, and
    show the AUDIT lines in your syslog collector.

![](assets/hub-pending.png)

*Figure 35: the user side, PENDING until somebody, or a rule, says yes.*

---

## 8. Security Posture

- **One intentionally internet-facing inbound path:**
  `POST /api/approvals/new`, rate-limited, and requiring Basic authentication once a
  tenant is configured. The Access cloud itself POSTs there, so it cannot sit
  behind a session; Access sends the credentials from its own approvals
  settings. Running it open is possible but has to be declared, because a
  request placed by anyone who finds the URL is indistinguishable from a real
  one in the queue.

  Two behaviors of Access matter when configuring this, and neither is
  documented by the vendor. **Access decides whether the endpoint needs
  credentials by probing it with `OPTIONS`**, and re-decides only when its
  approvals settings are saved, so after setting the credentials you must
  press Save there, or Access keeps posting unauthenticated. And **Access does
  not send credentials up front**: every callout starts unauthenticated,
  collects the `401`, and is retried with them, frequently from a different
  address because **Access delivers each callout from more than one node**.
  Delivery from several nodes makes duplicate deliveries normal, so ingest is
  idempotent: a callout whose request id is already stored is acknowledged and
  discarded rather than stored twice. Plus `GET /api/health/deps`, which
  returns only a status word: no tenant name, no error strings, and
  deliberately no counts, since a drift number would leak request volume.
- **Everything else requires an authenticated session and a sufficient role**,
  apart from the liveness and version probes (`/actuator/health`,
  `/actuator/info`), the login page with its sign-in options
  (`/api/config/auth`) and OAuth2 sign-in flow, and static assets. The API
  reference (`/swagger-ui/**`, `/v3/api-docs/**`) has needed a session, of any
  role, since 1.24.0: it returns no data, but it maps every endpoint. Rules are enforced centrally rather than
  scattered across annotations, so the whole policy is reviewable in one place.
- **Chat approvals add no inbound endpoint.** Both Slack and Teams use deep
  links.
- **Callout payloads include user directory attributes** from Access. Treat the
  H2 database as containing personal data and keep the volume protected.
- **Backup archives contain secrets** (OAuth client secrets, the chat webhook
  URL, SMTP credentials). Treat a copy as equivalent to the env file. No
  endpoint returns a stored secret: the tenant service-client secret is
  accepted on `POST`/`PUT /api/config/server` and never written back out
  (1.23.5).
- **Sign-out is a `POST /logout` with the CSRF token** (1.23.5); a `GET` does
  nothing, so a third-party page cannot end a session. The session cookie is
  `SameSite=Lax`.
- **What reaches a requester or a spreadsheet is data, not markup.** The mail
  templates HTML-escape every field (the requester's name and the application's
  name come from the callout, the note from the approver), and CSV exports
  neutralize a cell which would start a spreadsheet formula (1.23.5).
- **Secrets arrive exclusively through environment values;** nothing sensitive is
  written to the repository, the image, or the logs.
- **Privileged operations** (permanent decline, revoke and block, allow
  re-request) change entitlements in your tenant, are confirmation-gated, and
  are recorded with the acting identity. The bootstrap admin password must
  meet the password rules (1.23.5): a first run with a weak
  `OMNISSA_BOOTSTRAP_ADMIN_PASSWORD` stops with the reason.
- **The container runs as an unprivileged user** (uid 10001, since 1.24.0),
  with every capability dropped and no way to gain one, so a flaw in the
  application does not become root inside the container.
- **The callout password is checked for strength** (1.24.0). One which is
  blank, equal to the username or shorter than 16 characters is reported in
  the log at startup and hourly, without the password; it is not refused.
- **Updates never hand the container the Docker socket.** Approving a
  deployment writes one line to a dedicated control mount; pulling, recreating
  and verifying happen on the host, where this privilege already lives.
  Approval is admin-only, audited before the request is written, and a
  rollback below the 1.19.5 security floor must be typed to confirm.
- **Vulnerability reports:** GitHub > Security > "Report a vulnerability"
  (private advisories).

---

## 9. Troubleshooting Quick Reference

| Symptom | Likely cause / fix |
|---|---|
| "Unable to connect to the URI" when saving approvals settings | Public DNS, TLS validity, or reachability of the callout path. The `OPTIONS` probe is challenged with 401 by design and Access answers it with the credentials on the approvals settings page, so a 401 from an unauthenticated test is expected |
| Requests never appear in the queue | Confirm the URI ends in `/api/approvals/new` and Basic-auth values match both sides. Behind a UAG, keep Identity Bridging **off** for this path, because the callout carries no user identity |
| Requests missing, Access thinks they are pending | Use **Pull from Access** on the queue. `/api/health/deps` reports `DEGRADED` for this automatically |
| Every user is a Viewer | The OIDC client is missing the **`group`** scope, or `OMNISSA_ROLE_MAP` uses group *names* instead of ids |
| The Chains page says nobody is an Approver | The Access group `OMNISSA_ROLE_MAP` links to `APPROVER` is empty, is missing, or was never linked. Add people to the group in Omnissa Access. They sign out and in again before they can decide |
| Role change had no effect | Roles come from the token, so the user must sign out and back in |
| OIDC login fails | Issuer must be `https://<tenant>/SAAS/auth` exactly; redirect URI must match exactly |
| Sign-in ends on a *Whitelabel Error Page* at `/apple-touch-icon-precomposed.png?continue` | Fixed in 1.23.3: a browser's own icon probe had been saved as the post-login destination. On an older version, sign in again; the replay consumed it |
| Time-bound access never expires | A scheduled sweep has stalled. Check the `scheduler` component at `/api/health/dependencies`; restarting the container clears it and nothing is lost |
| App returns immediately after a revoke | Deployment Type is *Automatic*, so Access re-provisions with no request involved. Use **Revoke and block** |
| Deleting a request returns 409 | It is still pending and Access is waiting on a decision. Decline it first |
| Teams receives nothing | Confirm the workflow URL is on `*.environment.api.powerplatform.com`; a `webhook.office.com` URL is the retired connector |
| Live updates stall behind nginx | `proxy_buffering off` on `/api/approvals/stream` |
| HTTP 429 on the callout endpoint | Raise `OMNISSA_API_RATE_LIMIT` or identify the flooding source |

---

## 10. Known Limitations

- **Single-tenant:** one Access tenant per deployment.
- **H2 file database:** perfect for POC scale; no clustering or external-database
  option.
- **Not a full ITSM system:** multi-stage approval chains (§2.7) and
  ownership/escalation (§2.8) exist. A chain stage has its own reminder and time
  limit, but there is no second reminder and no email escalation.
- **Slack and Teams are notification channels, not decision surfaces.** Every
  decision is made in the tool's own UI after sign-in.
- **Teams delivery cannot be confirmed:** Power Automate returns `202 Accepted`,
  meaning queued.
- **The updater needs systemd.** `deploy/updater/install.sh` installs it on
  any systemd host running the container from Docker Compose; a host without
  systemd needs its own watcher for the two-file contract in the control
  directory (`update.sh` itself runs anywhere with `docker compose`, `curl`
  and `flock`).
- **The entitlements API is not guaranteed to be a complete view** of what Access
  uses for authorization. A divergence has been observed once, resolved by
  recreating the application in Access.

---

## 11. Additional Resources

- **Repository & README:** https://github.com/SquidlyMan/Omnissa-Access-Approvals
- **The write-up (Omnissa Community):** https://community.omnissa.com/forums/topic/73044-approvals-for-omnissa-access-without-the-guesswork/
- **Documentation site:** https://squidlyman.github.io/Omnissa-Access-Approvals/
- **Deployment:** `.../deployment.html` • **Configuration:** `.../configuration.html`
- **Monitoring:** `.../monitoring.html` • **Troubleshooting:** `.../troubleshooting.html`
- **Access lifecycle:** `.../access-lifecycle.html`
- **Slack approvals:** `.../slack-approvals.html` • **Teams approvals:** `.../teams-approvals.html`
- **Tenant setup with screenshots:** `.../omnissa-access-setup.html`
- **Container images:** `ghcr.io/squidlyman/omnissa-access-approvals`
- **Changelog:** `/CHANGELOG.md` • **Issues:** repository Issues tab

> ### ⚠️ REMINDER
>
> **Unsupported. As-is. No warranty. Not an Omnissa product.**
> **Testing and demonstration use only. Never production, never production data.**
> **Entirely at your own risk.**
