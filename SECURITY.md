# Security Policy

## Supported Versions

This is a best-effort community project. Security fixes are applied to the
`main` branch and included in the latest release only. Older releases are not
patched — always run the latest version.

| Version | Supported |
|---|---|
| `main` / latest release | Yes |
| Older releases | No |

## Reporting a Vulnerability

Please report vulnerabilities privately using **GitHub private vulnerability
reporting**: open the repository's **Security** tab and click
**"Report a vulnerability"**.

Please do **not** open a public issue for security problems, and do not
include exploit details in public discussions until a fix is available.

### What to expect

This project is maintained on a best-effort basis by a community maintainer.
There is no security team and no guaranteed response SLA. Reports are
typically acknowledged within a couple of weeks; fixes depend on severity and
maintainer availability. Coordinated disclosure is appreciated.

## Scope Notes

The application is an admin-facing web UI plus a small public callout API.
The **only endpoints served without a session** are:

- `POST /api/approvals/new` and `OPTIONS /api/approvals/new`, the Omnissa
  Access callout endpoint. It uses HTTP Basic auth instead of a session. Once
  a tenant is configured, Basic auth is required. Since 1.19.5 the application
  refuses to start without `OMNISSA_API_USERNAME` set, unless
  `OMNISSA_API_ALLOW_UNAUTHENTICATED=true` is set. Since 1.25.2 a tenant
  stored in the application counts as well as one named in
  `OMNISSA_BOOTSTRAP_URL`, and saving a tenant through
  `POST /api/config/server` is refused under the same condition. Before a
  tenant is configured nothing is demanded, because there is no entitlement
  to reach.
  The endpoint is per-IP rate-limited, with HTTP 429 on excess. A body over
  256 KB is refused with 413 before it is read. The `OPTIONS` probe is
  challenged like the POST by default, since 1.19.9.
  `OMNISSA_API_CHALLENGE_OPTIONS=false` restores the exemption. Only the rate
  limiter leaves the probe alone.
- `/actuator/health` — liveness probe.
- `/actuator/info` — the build version, which the host-side updater reads to
  confirm a deploy; liveness alone cannot show which version is running.
- `GET /api/health/deps` — dependency status for an external monitor. Returns
  **only** an aggregate word (`{"status":"UP"}` / `DEGRADED` / `DOWN`): no tenant
  hostname, no error strings, and deliberately **no counts** — a pending or
  drift number would leak request volume to anyone able to reach the URL. The
  detailed per-component view at `/api/health/dependencies` requires a session.
- `/api/config/auth` — advertises which login methods are enabled (needed to
  render the login page).
- `/login`, the OAuth2 sign-in flow (`/login/**`, `/oauth2/**`) and static
  frontend assets.

**Everything else requires an authenticated session**, and — since roles landed
— an authenticated session with a sufficient **role**. An unauthenticated
request reaching any other `/api/**` endpoint would be a vulnerability, as
would a request succeeding for a role that should not be permitted it. Please
report either.

The API reference (`/swagger-ui/**`) and the OpenAPI description it renders
(`/v3/api-docs/**`) were public until 1.23.6. Since 1.24.0 they require a
session, of any role: they return no data, but together they are a complete
map of the API, and automated attack tooling reads such a map before anything
else. An anonymous request is redirected to `/login`.

## Roles

Authorization is driven by Omnissa Access group membership (`OMNISSA_ROLE_MAP`,
matched against the OIDC `group_ids` claim):

| Role | Permitted |
|---|---|
| `ROLE_ADMIN` | Users, auto-approval rule and approval chain writes, tenant config, log bundle, update approvals, request deletion, remote purge — plus everything below |
| `ROLE_APPROVER` | Decisions: approve, reject, revoke, revoke-and-block, allow re-request, pull. Ownership: claim, take over, assign, release, escalate |
| `ROLE_VIEWER` | Read-only *on screen*: queue, catalog, statistics, rules, audit. No CSV export |
| `ROLE_AUDITOR` | Audit trail only, including its CSV export — no live queue, no decisions |

`ROLE_USER` predates the model and is treated as `ROLE_VIEWER`.

Rules are enforced centrally in `SecurityConfig` rather than scattered across
`@PreAuthorize` annotations, so the whole policy is reviewable in one place.

`ROLE_VIEWER` is a **fallback, not a floor**: a user whose groups match nothing
gets Viewer, but once any group matches, the matched roles are exactly what
they hold. Matched roles are additive among themselves. With no role map
configured every user is a Viewer — absence of configuration is restrictive,
not permissive.

`ROLE_AUDITOR` must not be combined with another role. Resolution is additive
and every rule admits any one of its listed roles, so the most permissive role
wins: an auditor who also holds Approver keeps full access to the live queue and
the auditor restriction has no effect. Alongside `ROLE_ADMIN` or
`ROLE_APPROVER` it is additionally a separation-of-duties conflict — one
identity deciding requests and auditing those decisions. The combination is
reported at each sign-in with a `WARN` naming the user and roles, rather than
silently corrected: a group membership that *removed* access would be
surprising in its own way, and the defect worth fixing was that the conflict
was invisible.

The distinction matters for `ROLE_AUDITOR`, which grants *less* than Viewer.
Granting Viewer unconditionally would make every role additive on top of it,
and since Viewer already includes reading the audit trail, an auditor would
hold Viewer's access to the live queue plus nothing extra — the opposite of the
role's purpose. A role that restricts cannot exist in a model where everyone
starts as a Viewer.

Bulk export is gated separately from reading, because an export is an
extraction rather than a read: it produces a file that leaves the application's
controls entirely and can be retained or shared without trace, whereas reading
the trail on screen is page-by-page and stays inside the session. So a Viewer
may read the audit trail but not download it. `/api/audit/export.csv` is
restricted to `ROLE_ADMIN` and `ROLE_AUDITOR`; `/api/approvals/export.csv` to
`ROLE_ADMIN`, `ROLE_APPROVER` and `ROLE_AUDITOR`.

Two properties are load-bearing and easy to break:

- Role mapping keys on group **ids**, not names, so renaming a group in Access
  cannot silently drop everyone to Viewer.
- The group claim is served by Omnissa Access as an **overflow claim** once a
  user is in roughly twenty or more groups: the ID token then carries `ovc` /
  `ovl` pointing at the userinfo endpoint instead of the values. Roles resolve
  correctly only because Spring's `OidcUserService` fetches and merges
  userinfo. Any change that reads the ID token alone would fail *open to
  Viewer* for exactly the users most likely to be administrators.

The UI hides controls a role cannot use, but that is convenience only — the
server is the boundary, and every rule is enforced there regardless of what the
SPA renders.

### Chat approvals and roles

**Both Slack and Teams decisions are subject to roles.** Neither posts a
callback: the buttons are deep links, so the approver opens the request in the
tool, signs in, and every authorization rule applies exactly as it does in the
web UI.

Slack approvals were previously interactive, and decided inside an inbound
callback where no signed-in principal existed — a Slack signature proves the
workspace, not the person. Authorization therefore came from a separate
`SLACK_APPROVER_MAP`, a second source of truth that failed **open**: removing
someone from an approver group in Omnissa Access revoked their access to the
web UI immediately but left their Slack buttons working, silently. Deep links
remove that divergence by construction, and with it the inbound endpoint, its
signing secret, its replay window and the approver list.

### Chat notifications are readable by the whole channel

Notifications are posted to a Slack or Teams channel, so **every member of that
channel can read the request details** — application name, requester and timing
— regardless of role, and regardless of whether they have an account at all.
Roles govern who may *act*, never who may *see*. If a channel is broader than
the set of people who should know who is requesting what, that is settled
through channel membership; the tool cannot enforce it. Treat an approvals
channel as having the same audience as the request queue itself.

## Sign-in Throttling

Repeated failed local sign-ins are delayed progressively and, from a single
address making sustained attempts, eventually refused with HTTP 429. Counters
expire on their own and clear on success.

**There is deliberately no account lockout.** Locking an account after N
failures would let anyone able to reach the login page disable the break-glass
credential at will — precisely when Omnissa Access is unavailable and local
sign-in is the only way in. The per-address counter may refuse; the
per-username counter only ever delays, so an attacker distributed across many
addresses cannot lock out the real administrator.

Before this, the local login form was the only credential-accepting endpoint
with no rate limiting of any kind.

## Hardening Options

- `OMNISSA_API_USERNAME` / `OMNISSA_API_PASSWORD` — the HTTP Basic pair for
  the callout endpoint. Required once a tenant is named, in
  `OMNISSA_BOOTSTRAP_URL` or saved through `/api/config/server`.
  Enter the same pair under **Settings > Approvals** in Omnissa Access, then
  save there. Use a long random password. One under 16 characters is reported
  as weak in the log at startup and every hour.
- `OMNISSA_API_ALLOW_UNAUTHENTICATED=true` accepts anonymous callouts on a
  tenant-configured install. Set it only when nothing untrusted can reach the
  endpoint. A warning is logged every hour while it is set.
- `OMNISSA_API_RATE_LIMIT` — per-IP requests/minute limit on the callout
  endpoint (default 60; `0` disables).
- `OMNISSA_AUTH_LOCAL_LOGIN_DISABLED=true` — disable local
  username/password login entirely (OAuth2-only admin login).

  Consider leaving local login **enabled** instead, as a deliberate
  break-glass: roles are resolved from Omnissa Access group membership, so an
  unreachable tenant, a misconfigured OIDC client or a wrong role map otherwise
  locks every administrator out, recoverable only by editing the container's
  environment and recreating it. If you keep it, treat the local admin as a
  standing credential — give it a long random password and **rotate it from the
  Users page**, since `OMNISSA_BOOTSTRAP_ADMIN_PASSWORD` only applies on first
  run and silently does nothing afterwards.

  The tool refuses to disable, delete or demote the last enabled local
  administrator, so the break-glass cannot be removed by accident.
- Terminate TLS at a reverse proxy (Caddy/nginx) and keep the plain-HTTP
  port 8081 off the public internet. **Only `POST /api/approvals/new` needs to
  be internet-reachable.** Chat approvals add no inbound endpoint at all — both
  Slack and Teams use deep links, so only the approver's browser reaches the
  tool. See [docs/deployment.md](docs/deployment.md).
- The container runs as an unprivileged user, uid 10001, since 1.24.0. A flaw
  in the application does not hand over root inside the container. The
  compose files also drop all capabilities and set `no-new-privileges`.

### Privileged operations

Some admin actions change entitlements in your Omnissa Access tenant, not just
local state — a permanent decline, *Revoke*, *Revoke and block*, and *Allow re-request*
add or remove a per-user exclusion on the app. They require an authenticated
session with the Approver or Admin role, are confirmation-gated in the UI, and
are recorded in the audit trail with the acting identity. See
[docs/access-lifecycle.md](docs/access-lifecycle.md).

**Backup archives contain secrets**: OAuth client secrets, the callout
Basic auth password, the chat webhook URL and SMTP credentials. They are
written `0600` inside a `0700` directory; treat a copy of one as equivalent to
the env file.

**No endpoint returns a stored secret.** The tenant service-client secret is
accepted on `POST`/`PUT /api/config/server` and never written back out (since
1.23.5; a `PUT` that leaves it blank keeps the stored one). Backup archives,
above, are the only copy outside the env file.

**Sign-out is a `POST /logout` with the CSRF token** (since 1.23.5). A `GET`
does nothing, so a third-party page cannot end a session.

**The bootstrap admin password meets the password rules** (since 1.23.5). A
first run whose `OMNISSA_BOOTSTRAP_ADMIN_PASSWORD` fails them stops with the
reason, rather than creating a break-glass account the UI would have refused.

Also see the non-production disclaimer in [NOTICE.md](NOTICE.md).
