# Configuration Reference

All configuration is via environment variables. Unless a page says otherwise,
**every variable in this document is set in the tool's env file**:

- `omnissa-approvals.env`: the ZimaCube/Docker deployment (referenced by
  `env_file:` in the Compose file; on a ZimaCube it lives at
  `/media/ZIMARAID/omnissa-approvals/omnissa-approvals.env`);
- `.env`: the bundled Compose files in this repository;
- or as container environment values, if your platform manages them this way;
- or as properties in `config/application-local.properties` for local
  development.

Changes require a container **recreate**
(`docker compose … up -d --force-recreate`). A plain restart does not re-read
the env file.

A complete, commented env-file template lives at
[`deploy/zimacube/omnissa-approvals.env.example`](https://github.com/SquidlyMan/Omnissa-Access-Approvals/blob/main/deploy/zimacube/omnissa-approvals.env.example).
It ships with the tenant block commented out on purpose: the container starts
without a tenant, and naming one switches on the
[callout-authentication requirement](#callout-api-security). Which variables
you must set depends on what you are setting up: no tenant, a tenant, or a
tenant with Omnissa Access sign-in. The three-stage list is in
[What to fill in](deployment.md#what-to-fill-in) and at the head of the
template.

## Omnissa Access Service Client (required)

The service client is used to post approval decisions back to Omnissa Access
and for the dashboard connectivity check. Create it as a **Service Client**
with the **Client Credentials** grant. See
[Omnissa Access setup](omnissa-access-setup.md).

| Variable | Default | Description |
|---|---|---|
| `OMNISSA_BOOTSTRAP_URL` | none | Tenant hostname, no scheme (e.g. `tenant.us1.wss.workspaceone.com`) |
| `OMNISSA_BOOTSTRAP_CLIENT_ID` | none | Service client ID (e.g. `ApprovalService`) |
| `OMNISSA_BOOTSTRAP_CLIENT_SECRET` | none | Service client secret |

These three seed the tenant record on first start, and only while none is
stored. On an existing install, changing them does not change the stored
tenant or rotate the secret. An Admin changes those with `PUT /api/config/server`.

The callout check counts a tenant either way: named in `OMNISSA_BOOTSTRAP_URL`
or saved through `/api/config/server`. Since 1.25.2, saving one through the API
is refused until `OMNISSA_API_USERNAME` is set, with its password, or
`OMNISSA_API_ALLOW_UNAUTHENTICATED=true`. A start with a stored tenant and no
credentials is refused like one with the variable set. Before 1.25.2 only the
variable was checked.

## First-Run Local Admin (bootstrap)

Creates a local administrator account on first startup, **only when the user
table is empty**. Ignored on subsequent starts.

| Variable | Default | Description |
|---|---|---|
| `OMNISSA_BOOTSTRAP_ADMIN_USERNAME` | none | Username of the initial local admin |
| `OMNISSA_BOOTSTRAP_ADMIN_PASSWORD` | none | Password of the initial local admin. It must meet the [password rules](#password-rules) (since 1.23.5): a first run with a value which fails them stops, and the log says why |
| `OMNISSA_BOOTSTRAP_ADMIN_EMAIL` | none | Email address of the initial local admin (optional) |

> **These variables cannot rotate the password.** The bootstrap runs only when
> the user table is empty, so on an existing install changing
> `OMNISSA_BOOTSTRAP_ADMIN_PASSWORD` has **no effect at all**. It is ignored
> silently. Rotate it in the app instead: **Users** page > *Reset password*,
> or **Change my password** for your own account.

Local sign-in is the **break-glass** route. Roles come from Omnissa Access
group membership, so a local admin is the only way in when the tenant is
unreachable or the role map is wrong. For this reason the tool refuses to
disable, delete or demote the last enabled local administrator. Grant a second
account the Admin role first if you need to remove one.


## Admin OAuth2 Login (optional)

Enables "Sign in with Omnissa Access" (OIDC) for administrators. If omitted,
only local login is available. **A user who signs in through this client holds
Viewer and nothing more** until a group in `OMNISSA_ROLE_MAP` grants a higher
role (see
[Roles](https://github.com/SquidlyMan/Omnissa-Access-Approvals/blob/main/README.md#roles)).
Still restrict who can use the client in the Access console.

| Variable | Default | Description |
|---|---|---|
| `OMNISSA_ADMIN_OAUTH_CLIENT_ID` | none | OIDC client ID from Omnissa Access (e.g. `ApprovalAdmin`) |
| `OMNISSA_ADMIN_OAUTH_CLIENT_SECRET` | none | Secret of the same client |
| `OMNISSA_ADMIN_OAUTH_REDIRECT_URI` | `http://localhost:8081/login/oauth2/code/omnissa` | Must **exactly** match the redirect URI registered on the Access client: `https://<your-host>/login/oauth2/code/omnissa` (public hostname, not the backend host/port) |
| `OMNISSA_ADMIN_OAUTH_ISSUER_URI` | none | Tenant OIDC issuer: `https://<tenant>/SAAS/auth`, the `issuer` value from `/.well-known/openid-configuration`. **Not** `/SAAS/auth/acs` or any other path |
| `OMNISSA_ADMIN_OAUTH_DISABLE_CONSENT` | `false` | `true` = at startup, automatically disable the user-consent prompt on the OIDC client via the Access admin API (requires the service client to have admin rights). Set it after confirming OAuth2 login works |
| `OMNISSA_ADMIN_OAUTH_SCOPE` | `openid,email,profile,group` | Scopes requested at sign-in. The **`group`** scope is what makes Access emit the `group_names` / `group_ids` claims from which [roles](#roles-rbac) are resolved. Override only if your tenant does not advertise it in `scopes_supported`. The tool works without it; users simply have no group claim to map |

> **Issuer warning:** the most common OIDC failure is setting the issuer to
> anything other than `https://<tenant>/SAAS/auth`. If the issuer in the
> tenant's discovery document does not match this value exactly, login fails
> at startup or with an `invalid_id_token` error.

**Optional means optional.** With `OMNISSA_ADMIN_OAUTH_CLIENT_ID` blank (the
shipped default), no OAuth2 client is registered at all: nothing contacts a
tenant at startup, `/oauth2/**` is not in the filter chain, and the sign-in
page offers only the local form.

A client id set *without* either `OMNISSA_ADMIN_OAUTH_ISSUER_URI` or manually
configured `spring.security.oauth2.client.provider.omnissa.*` endpoints is a
half-configuration. The tool starts anyway on local sign-in, logs an **error**
naming which of the two to set, and keeps the OAuth2 button hidden rather than
offering one which leads nowhere. Grep the log for `Admin OAuth2 login` to see
which state you are in.

## Authentication Options

| Variable | Default | Description |
|---|---|---|
| `OMNISSA_AUTH_LOCAL_LOGIN_DISABLED` | `false` | `true` hides the local username/password form entirely, for OAuth2-only admin sign-in. Requires a working `OMNISSA_ADMIN_OAUTH_*` setup |
| `OMNISSA_UI_DISCLAIMER_DISABLED` | `false` | `true` removes the legal & non-production disclaimer from the foot of the login page and shows nothing there, even if a custom notice is set. Logged at startup |
| `OMNISSA_UI_LOGIN_NOTICE` | none | Your own text in the disclaimer's place, e.g. a logging-and-monitoring notice. Plain text; a literal `\n` is a line break. Ignored while the disclaimer is disabled |
| `OMNISSA_UI_LOGIN_NOTICE_TITLE` | `Notice` | Heading above the custom notice |

### The login-page notice

By default the login page ends with the **legal & non-production disclaimer**.
Two switches change this. One rule decides between them, *disable wins*:

| `OMNISSA_UI_DISCLAIMER_DISABLED` | `OMNISSA_UI_LOGIN_NOTICE` | The login page shows |
|---|---|---|
| unset / `false` | unset | the disclaimer |
| unset / `false` | set | your notice, under its title |
| `true` | unset | nothing |
| `true` | set | nothing. The notice is ignored, and startup logs a warning naming it |

The custom notice is rendered as text, never as HTML or Markdown, in a neutral
gray where the red disclaimer sits; the title is bold above it. Neither switch
touches the Help page, the README or the published documents, which carry the
legal text in their own right.

```bash
OMNISSA_UI_LOGIN_NOTICE_TITLE="Authorised use only"
OMNISSA_UI_LOGIN_NOTICE="This system is monitored. All access is logged.\nBy signing in you consent to monitoring."
```

![The login page with a custom notice under its title, in the disclaimer's place](images/tool-login-notice.png)

## Roles (RBAC)

Authorization is driven by **Omnissa Access group membership**. See
[Roles](https://github.com/SquidlyMan/Omnissa-Access-Approvals/blob/main/README.md#roles) for the full model.

| Variable | Default | Description |
|---|---|---|
| `OMNISSA_ROLE_MAP` | none | Comma-separated `<groupId>:<ROLE>` pairs mapping Access groups to roles. Roles: `ADMIN`, `APPROVER`, `VIEWER`, `AUDITOR`. Blank = **every** signed-in user is a Viewer |

```bash
OMNISSA_ROLE_MAP=05eb7969-…:ADMIN,63173f00-…:APPROVER,4378e8f5-…:AUDITOR
```

| Role | Can |
|---|---|
| `ADMIN` | Users, auto-approval rules, tenant config, log bundle, delete requests, plus everything below |
| `APPROVER` | Decide requests: approve, reject, revoke, revoke-and-block, allow re-request |
| `VIEWER` | Read the queue, request details, statistics, rules and the audit trail |
| `AUDITOR` | The audit trail and its CSV export only. No live queue, no decisions |

There is no list of approvers to fill in here. **Everyone in a mapped group
holds its role, and an empty group means nobody does.** To make someone an
Approver, add them to the group mapped to the Approver role in Omnissa Access.
An [approval chain](approval-chains.md#where-the-approver-role-comes-from)
stage set to the Approver role uses the same group.

These points bite in practice:

- **It matches group *ids*, not names.** Renaming a group in Access would
  otherwise silently drop everyone to Viewer with no error anywhere. Sign in
  and open **`/api/auth/claims`** to read the ids. It pairs each id with its
  display name.
- **Requires the `group` scope** (`OMNISSA_ADMIN_OAUTH_SCOPE`, requested by
  default). Without it Access emits no group claim at all.
- **Viewer is a fallback, not a floor.** A user whose groups match nothing
  gets Viewer; once any group matches, the matched roles are exactly what they
  hold. With no map configured every user is a Viewer, so setting the map is
  the deliberate act which grants privilege.
- **Matched roles are additive, and the most permissive wins.**
- **Changes apply at next sign-in.** Roles come from the token, which is a
  snapshot. Adding or removing a group does nothing until the user signs out
  and back in.
- **Do not combine `AUDITOR` with another role.** It is the only restrictive
  role, so pairing it with any other silently defeats it; alongside `ADMIN` or
  `APPROVER` it is also a separation-of-duties conflict. The tool logs a `WARN`
  at sign-in when it sees this.
- **Use groups created for this purpose.** Mapping an existing operational group
  means anyone added to it for unrelated reasons silently gains the ability to
  revoke and block entitlements in your tenant.
- **Keep a way back in.** If the mapping is wrong or Access is unreachable, set
  `OMNISSA_AUTH_LOCAL_LOGIN_DISABLED=false` and sign in with the bootstrap admin.

Bulk export is gated separately from reading, because an export is an
extraction rather than a read: it produces a file which leaves the tool's
controls entirely. `/api/audit/export.csv` is `ADMIN` + `AUDITOR`;
`/api/approvals/export.csv` is `ADMIN` + `APPROVER` + `AUDITOR`. A Viewer may
read the audit trail on screen but not download it.

## Local Accounts

Local sign-in is the **break-glass** route. See the note under
[First-Run Local Admin](#first-run-local-admin-bootstrap). Accounts are
managed in the app rather than by configuration:

| Action | Where | Who |
|---|---|---|
| Change your own password | **Change my password**, top bar | any account signed in locally |
| Add an account | **Users** page | Admin |
| Reset a password | **Users** page | Admin |
| Enable / disable | **Users** page | Admin |
| Change roles | **Users** page | Admin |
| Delete | **Users** page | Admin |

All are recorded in the audit trail. The corresponding endpoints are
`PUT /api/users/me/password` (any local user) and, under `/api/users/{id}`,
`password` / `enabled` / `roles` plus `DELETE` (Admin only).

**Disabling, deleting or demoting the last enabled local administrator is
refused** with HTTP 409 and an explanation. An Omnissa Access user holding the
Admin role through a group does *not* satisfy the guard, because the situations
break-glass exists for are exactly those where Access sign-in is unavailable.

### Password rules

| Variable | Default | Purpose |
|---|---|---|
| `OMNISSA_PASSWORD_MIN_LENGTH` | `12` | Minimum length. **Clamped to a floor of 8**: configuration may tighten this policy, not remove it. A lower value is raised and a warning logged |
| `OMNISSA_PASSWORD_MIN_DISTINCT` | `5` | Distinct characters required, so `aaaaaaaaaaaa` is not merely "long" |
| `OMNISSA_PASSWORD_BLOCK_USERNAME` | `true` | Reject a password containing the username |
| `OMNISSA_PASSWORD_BLOCKLIST_FILE` | none | Extra wordlist, one entry per line, merged with the bundled list |
| `OMNISSA_PASSWORD_REQUIRE_MIXED_CASE` | `false` | Composition rule, see below |
| `OMNISSA_PASSWORD_REQUIRE_DIGIT` | `false` | Composition rule |
| `OMNISSA_PASSWORD_REQUIRE_SYMBOL` | `false` | Composition rule |

The rules apply to every local password, the bootstrap admin's included: since
1.23.5 a first run whose `OMNISSA_BOOTSTRAP_ADMIN_PASSWORD` fails them refuses
to create the account and stops, naming the variable, rather than creating the
break-glass account with a password the UI would have refused.

**Composition rules are off by default and are not recommended.** They are
discouraged (NIST SP 800-63B) because people decorate rather than abandon a
weak password. `password` becomes `Password1!`, which satisfies every rule
while being exactly what a cracking toolchain generates first. They also
reject strong passphrases: `correct horse battery staple` fails a
digit-and-symbol requirement. They are provided for compliance requirements,
not because they help.

#### Why the bundled blocklist is small, and when to replace it

A general common-password corpus is nearly useless at a 12-character minimum:
of the **10,000 most common passwords, only 10 reach 12 characters**. The
length rule alone rejects the other 9,990. Bundling such a list would add
weight while implying protection it does not give.

The bundled list therefore targets the gap which actually exists: values long
enough to pass the minimum yet still trivially guessable. These are doubled
words (`passwordpassword`), keyboard walks (`qwertyuiopasdf`), digit runs and
stock phrases. Note these also defeat composition rules: `Passwordpassword1!`
satisfies every character-class requirement.

**This calculus reverses if you lower `OMNISSA_PASSWORD_MIN_LENGTH`.** At 8
characters the whole corpus is back in scope, and you should point
`OMNISSA_PASSWORD_BLOCKLIST_FILE` at a real wordlist, for example SecLists'
`10k-most-common.txt` mounted into `/app/data`. The entry count is logged at
startup, so a mistyped path is visible rather than silently leaving you with
the bundled list.

### Sign-in throttling

Repeated failed local sign-ins are slowed progressively: roughly a doubling
delay after three failures, capped so a request thread is never held long. An
address making sustained attempts is refused outright with HTTP 429.

**There is deliberately no account lockout.** Locking an account after N
failures would let anyone who can reach the login page disable the break-glass
credential at will, precisely when Omnissa Access is unavailable and it is the
only way in. So the per-address counter may refuse, but the per-username counter
only ever delays: an attacker spread across many addresses cannot lock out the
real administrator. Counters expire on their own and clear on a successful
sign-in; nothing needs resetting by hand.

## Callout API Security

| Variable | Default | Description |
|---|---|---|
| `OMNISSA_API_USERNAME` | none | HTTP Basic auth on `POST /api/approvals/new`. Configure the same username/password in the Access console under **Settings > Approvals**. **Required once a tenant is named**, in `OMNISSA_BOOTSTRAP_URL` or saved through `/api/config/server`. The application refuses to start without either this or `OMNISSA_API_ALLOW_UNAUTHENTICATED`. The `OPTIONS` probe Access sends is challenged too, by default. This challenge is what makes Access send credentials; see `OMNISSA_API_CHALLENGE_OPTIONS` |
| `OMNISSA_API_PASSWORD` | none | Password paired with `OMNISSA_API_USERNAME`. Make it long and random (`openssl rand -base64 32`): nobody types it, and it alone protects the one endpoint facing the internet. Under 16 characters, blank, or equal to the username is logged as weak at startup and hourly (since 1.24.0); it is reported, not refused |
| `OMNISSA_API_ALLOW_UNAUTHENTICATED` | `false` | Accept unauthenticated callouts on a tenant-configured install. Only appropriate where the endpoint genuinely cannot be reached from anywhere untrusted; a warning is logged hourly while it is set |
| `OMNISSA_API_CHALLENGE_OPTIONS` | `true` | Challenge the `OPTIONS` probe Access sends, rather than exempting it. **This is what makes Access authenticate at all**. See [How Access decides to send credentials](#how-access-decides-to-send-credentials). Setting it `false` restores the old exempt behavior and Access stops sending credentials |
| `OMNISSA_API_RATE_LIMIT` | `60` | Maximum callout requests per minute per client address on `/api/approvals/new`; excess requests receive HTTP 429. `0` disables rate limiting |
| `OMNISSA_SECURITY_TRUSTED_PROXY_HOPS` | `0` | How many reverse proxies sit in front of the container. Decides which `X-Forwarded-For` entry is believed when keying rate limits and the login throttle. See [Client addresses behind a proxy](#client-addresses-behind-a-proxy) |

> ### The callout endpoint will not start unauthenticated
>
> Once a tenant is named, in `OMNISSA_BOOTSTRAP_URL` or saved through
> `/api/config/server`, the application refuses to start unless
> `OMNISSA_API_USERNAME` is set or `OMNISSA_API_ALLOW_UNAUTHENTICATED=true`.
>
> `POST /api/approvals/new` is the one path which has to face the internet,
> because the Access cloud does the POSTing. Left open, anything reaching the
> URL can place requests in the queue which look exactly like real ones, and
> approving one grants a real entitlement. Previously the credentials were
> optional and blank by default, so the shipped configuration was the open one
> and nothing said so.
>
> **Before a tenant is configured nothing is demanded**, so a first run still
> needs no configuration at all: stand the container up, confirm it serves, then
> point it at Access. With no tenant there is nothing an injected request could
> reach.

### How Access decides to send credentials

Omnissa Access does not send credentials preemptively, and it does not simply
send whatever is configured. It **probes the endpoint with `OPTIONS`** and
uses the answer to decide whether the endpoint requires authentication. It
then keeps the decision until the approvals settings are saved again.

Three consequences, all of which will otherwise cost an afternoon:

1. **Press Save in Access after setting the credentials, even if nothing on
   the screen changed.** The save is what triggers the re-probe. Without it
   Access carries on posting unauthenticated no matter what either side holds.
2. **A single unauthenticated request is normal.** Every callout starts bare,
   collects the `401`, and is retried with credentials, frequently from a
   different address, because Access delivers from several nodes. One
   unauthenticated attempt followed by an authenticated one is a working
   handshake, not a fault.
3. **The same request arriving twice is expected.** At-least-once delivery from
   multiple nodes is the sender behaving correctly; the second copy is
   acknowledged and discarded rather than queued again.

`OMNISSA_API_CHALLENGE_OPTIONS` defaults to `true` and should stay there. It
exists only in case a tenant behaves differently, and turning it off recreates
the failure it was added to fix: the probe is answered unauthenticated, Access
concludes no credentials are needed, and every callout is then rejected while
the configuration looks perfectly correct on both sides.

### Client addresses behind a proxy

Rate limiting and the login throttle are keyed on the client address. Reverse
proxies **append** to `X-Forwarded-For`, so the header reads
`client, proxy1, proxy2`, and the **leftmost entry is written by the caller**.
Trusting it lets anyone pick their own bucket by varying a header, which
removes both the callout rate limit and the brute-force protection on the
local admin password.

So the count is taken **from the right**:

| `OMNISSA_SECURITY_TRUSTED_PROXY_HOPS` | Which address is used |
|---|---|
| `0` *(default)* | The socket peer. Nothing in the header is believed |
| `1` | The entry your nearest proxy wrote |
| `2` | One hop further out |

The default is safe everywhere and degrades honestly: behind an unconfigured
proxy every request keys to the proxy's own address, so limits are *shared*
rather than forgeable. Shared limits are a nuisance; forgeable limits are not
limits.

**Do not guess the number.** On the first request carrying `X-Forwarded-For`
the application logs the chain it received and the address it selected:

```
First forwarded request seen. X-Forwarded-For carried 2 entries: [203.0.113.9, 192.168.1.7].
With omnissa.security.trusted-proxy-hops=0 the client is recorded as 192.168.1.1.
```

Count the entries in this line. If a request arrives having traversed fewer
proxies than configured (someone reaching the container directly), the header
is ignored for the request and the socket peer is used instead.

## Update Detection

The tool polls the public container registry for newer release tags and shows
the result on the Dashboard. **Detection only:** nothing installs without an
administrator's explicit approval, and the container never restarts itself.
ZimaOS has no "check for updates" for an externally-managed container, so this
is the only place a newer release can appear.

| Variable | Default | Purpose |
|---|---|---|
| `OMNISSA_UPDATE_CHECK_ENABLED` | `true` | `false` stops the poller and hides the banner |
| `OMNISSA_UPDATE_CHECK_INTERVAL` | `P1D` | How often to check, as an ISO-8601 duration (`PT6H`, `P1D`), the same form every other schedule in the tool uses. A value which does not parse falls back to `P1D` with a warning rather than failing startup; anything under `PT5M` is raised to `PT5M` so a typo cannot hammer the registry |
| `OMNISSA_UPDATE_REGISTRY_REPO` | `squidlyman/omnissa-access-approvals` | The GHCR repository to watch. Change only for a fork. Must be `owner/name` in lowercase; anything else is ignored with a warning and the default is watched |
| `OMNISSA_UPDATE_NOTIFY_WEBHOOK` | `false` | Also announce a newer release to the configured webhook (`WEBHOOK_URL` / `WEBHOOK_FORMAT`) |
| `OMNISSA_UPDATE_NOTIFY_EMAIL` | `false` | Also announce it by e-mail through the configured SMTP relay |
| `OMNISSA_UPDATE_NOTIFY_EMAIL_TO` | none | Who receives the e-mail. Required when the toggle above is on |
| `OMNISSA_UPDATE_CONTROL_DIR` | `/app/control` | Where an approved deployment is written for the host-side updater. **Must be a mount the host watches**, and a separate one from `/app/data` |

![The Dashboard with a newer release detected](images/tool-update-available.png)

Three things about the check are worth knowing:

- **It runs on its own scheduler thread.** Every other job except escalation
  shares one, and a hanging registry must not be able to stall the sweep which
  revokes expired access. Connect and read timeouts are 5 s and 10 s.
- **It fails soft.** A registry outage is logged and shown on the banner as
  *last check failed*; the previous answer stays visible with its timestamp.
  It never errors the console.
- **Only immutable `N.N.N` tags count.** The moving `1.21` and `latest` tags
  are ignored, and versions are compared numerically. Sorted as strings, the
  registry's own tags put `1.9.5` above `1.21.1`.

The running version is also exposed unauthenticated at `/actuator/info`. It is
not sensitive (it is on the dashboard and in every document footer), and a
host-side deploy can confirm from it which version actually came up.
`/actuator/health` cannot: it is liveness only and reports `UP` on any
version.

### Approving a deployment

Only an **Admin** can approve. The version picker offers every release the
registry listed on the last check, older ones too for rollback, and:

![Approve a deployment: any published version can be chosen](images/tool-update-approve.png)

- **Below 1.19.5 it refuses** unless the version is typed again, and the
  refusal names what the rollback reopens (unauthenticated callout ingest, the
  exempt `OPTIONS` probe, the fail-open Slack approver map). The floor is a
  constant in the application, not a setting: a floor an operator can lower in
  an environment variable is not a floor.
- **The audit trail gets `update-approved` first** (target, previous version,
  administrator), and the approval aborts if the row cannot be written. A
  restart follows within seconds; a deploy with no trace of who asked is the
  worse outcome.
- **Then the target version is written** to
  `$OMNISSA_UPDATE_CONTROL_DIR/update-requested`. A rollback below the floor
  adds a second line marking it as confirmed. This is all the application ever
  does. Pulling, recreating and verifying happen on the host, which is where
  the Docker privilege already lives. The container is never handed the
  socket.

Notifications, when enabled, fire **once per version** and the announced
version is remembered across restarts, because this feature causes restarts.

Three behaviors worth knowing. A registry answer which lists **no** `N.N.N`
tags keeps the previous list and records *no release versions* as the last
error. An empty answer is an incident, not a registry with nothing in it, and
overwriting the list would refuse every rollback until it recovered. **Check
now** while a check is already running returns the last-known result rather
than a second, racing check. And the check is never allowed to fail the
application: a registry error is recorded (truncated to what the status row
holds) and the next check tries again.

## Server

| Variable | Default | Description |
|---|---|---|
| `SERVER_PORT` | `8081` | HTTP listen port of the application |
| `SERVER_HTTP_PORT` | `8080` | Standalone TLS mode only, when a keystore is set. A plain-HTTP port which redirects every request to HTTPS on `SERVER_PORT` |
| `SERVER_SERVLET_SESSION_COOKIE_SECURE` | unset | Mark the session cookie `Secure`. Behind a TLS proxy the container sees plain HTTP, so Tomcat does not set the flag on its own; set `true` once the proxy is the only way in (the Caddy compose file does). Leave it unset while anything still opens the app over plain `http://…:8081`, or sign-in loops. The cookie is always `SameSite=Lax` |

**The tenant configuration over the API** (`/api/config/server`, Admin only):
the service-client secret is accepted on `POST` and `PUT` and never returned:
`GET` and the echo from a save omit it (since 1.23.5). A `PUT` which leaves
`clientSecret` blank keeps the stored one; `POST` requires it.

## Email Notifications (SMTP)

Outbound mail for approval decision notifications to requestors. Blank host =
disabled: no mail sender is created, health is unaffected, and decisions work
exactly as before. Each one logs a **warning** naming `spring.mail.host`
instead of e-mailing the requester. Nothing fails silently, so a decision
which looks successful never leaves you believing a notification went out when
it did not.

| Variable | Default | Description |
|---|---|---|
| `SPRING_MAIL_HOST` | none | SMTP server hostname |
| `SPRING_MAIL_PORT` | `25` | SMTP port. The Compose files in the repository root default it to `587`; the ZimaCube env file does not, so set it there |
| `SPRING_MAIL_USERNAME` | none | SMTP authentication username |
| `SPRING_MAIL_PASSWORD` | none | SMTP authentication password |
| `SPRING_MAIL_FROM` | `no-reply@example.com` | Sender (From) address for requester emails. It must be an address the relay accepts (Office 365: an accepted-domain address matching the sending account) |
| `SPRING_MAIL_PROPERTIES_MAIL_SMTP_STARTTLS_ENABLE` | `false` | `true` for SMTP servers requiring STARTTLS (e.g. Gmail on 587) |
| `SPRING_MAIL_PROPERTIES_MAIL_SMTP_CONNECTIONTIMEOUT` | `10000` | Connect timeout, milliseconds |
| `SPRING_MAIL_PROPERTIES_MAIL_SMTP_TIMEOUT` | `10000` | Read timeout, milliseconds |
| `SPRING_MAIL_PROPERTIES_MAIL_SMTP_WRITETIMEOUT` | `10000` | Write timeout, milliseconds |

Everything the templates print (the requester's name, the application's name,
the approver's note) is HTML-escaped (since 1.23.5), so a note is delivered as
the text as typed, never as a link or markup.

Mail is sent synchronously, and Jakarta Mail's own default for all three
timeouts is **infinite**, so leave them set. A relay which silently drops
packets rather than refusing the connection, which is what a firewalled port
25 does, would otherwise hold the sending thread until the process restarts.
Raise them if a slow relay is timing out legitimately; do not remove them.

## Webhook Notifications

POSTs a notification whenever a new activation request arrives and whenever
a request is decided. A decision can come from an Admin, an Approver or an
auto-approval rule. The webhook also carries:

- `request.expired` when a decision cannot be delivered because Access no
  longer holds the request;
- `request.escalated` for an escalation nudge;
- `update.available` when it is switched on under
  [Update Detection](#update-detection).

Escalation and update posts wait for the answer, so the tool knows whether
they arrived. Every other post is fire-and-forget: delivery failures are
logged as WARN and never block request ingestion or decisions.

| Variable | Default | Description |
|---|---|---|
| `WEBHOOK_URL` | none | Webhook URL to POST to on each new request and each decision. Blank = disabled |
| `WEBHOOK_FORMAT` | `generic` | Payload format: `generic`, `slack`, or `teams` |
| `WEBHOOK_NOTIFY_LIFECYCLE` | `true` | Also notify on JIT lifecycle events: **`access.revoked`** when a time-bound grant expires, and **`access.reopened`** when a re-requestable app becomes requestable again. `false` = those events stay in the audit trail and web UI only. It also mutes the `request.escalated` nudge to the channel; the escalation stage still advances |

The three formats:

- **`generic`:** a plain JSON event, for n8n, Zapier catch hooks, custom
  scripts, or webhook.site testing. New request (`request.created`):

  ```json
  {"event":"request.created","requestId":"8ab7df4b-...","resourceName":"Example App (SAML)","userId":"123456","requester":"user 123456","operation":"activation","receivedDate":"2026-07-03T08:11:43Z"}
  ```

  Decision (`request.decided`), made by a signed-in Admin or Approver:

  ```json
  {"event":"request.decided","requestId":"8ab7df4b-...","resourceName":"Example App (SAML)","userId":"123456","requester":"user 123456","decision":"approved","permanent":true,"accessTtlMinutes":null,"reRequestable":null,"decidedBy":"approver1","decidedDate":"2026-07-03T18:00:00Z"}
  ```

  and an auto-rule decision (`decidedBy` is the literal
  `auto-approval-rule`, and `rule` carries the rule number):

  ```json
  {"event":"request.decided","requestId":"8ab7df4b-...","resourceName":"Example App (SAML)","userId":"123456","requester":"user 123456","decision":"rejected","permanent":false,"accessTtlMinutes":null,"reRequestable":null,"decidedBy":"auto-approval-rule","rule":"#7","decidedDate":"2026-07-03T18:00:00Z"}
  ```

- **`slack`:** Slack Incoming Webhook payload (create one under your Slack
  app's **Incoming Webhooks**; URL looks like
  `https://hooks.slack.com/services/T…/B…/…`). New request:

  ```json
  {"text":"New access request: Example App (SAML) requested by user 123456 — approve or reject in the Access Approval Tool."}
  ```

  Decisions, by an Admin or Approver and by an auto-rule:

  ```json
  {"text":"Approved by approver1: Example App (SAML) (user 123456) — permanent access"}
  ```

  ```json
  {"text":"Auto-Rejected by rule #5: Example App (SAML) (user 123456) — temporary: the user may request again"}
  ```

- **`teams`:** the same text, wrapped in an Adaptive Card message envelope: a
  `"type":"message"` body with one Adaptive Card attachment. This is the shape
  a Microsoft Teams channel workflow accepts. Create it from the **Workflows**
  app using the *"Send Webhook Alerts to a Channel"* template, then **Copy
  webhook link**. The URL is on `*.environment.api.powerplatform.com`. (The
  older `webhook.office.com` connector URLs belong to Office 365 connectors,
  which Microsoft has retired.)

### Actionable Teams approvals

With `WEBHOOK_FORMAT=teams`, the new-request notification can be an **Adaptive
Card** whose Approve/Reject buttons open the request in this tool with the
matching decision pre-selected. Full walkthrough:
[Actionable Teams Approvals](teams-approvals.md).

| Variable | Default | Purpose |
|---|---|---|
| `TEAMS_ACTIONABLE` | `false` | `true` posts the Adaptive Card instead of plain text (requires `WEBHOOK_FORMAT=teams` **and** `APP_BASE_URL`) |
| `APP_BASE_URL` | none | Public URL of this tool, e.g. `https://approvals.example.com`. Required to build the card's deep links: notifications are sent from a background thread, so the public URL cannot be read from forwarded headers. Blank = fall back to plain text rather than emit broken links |

The buttons are deep links, not callbacks: Office 365 connectors (which
supported `Action.Http`) are retired, and a Power Automate callback would need
the **premium** HTTP connector. Approvers authenticate with this tool's own
login, so no inbound endpoint, shared secret, or approver map is needed.

### Actionable Slack approvals

With `WEBHOOK_FORMAT=slack`, the new-request notification can carry
Approve, Reject and Open buttons. Each one opens the request in this tool.
The approver signs in there, picks the access duration and decides. Full walkthrough:
[Actionable Slack Approvals](slack-approvals.md).

| Variable | Default | Purpose |
|---|---|---|
| `SLACK_ACTIONABLE` | `false` | `true` adds Approve / Reject / Open buttons to the message (requires `WEBHOOK_FORMAT=slack` and `APP_BASE_URL`) |
| `APP_BASE_URL` | none | **Required** for the buttons. The public URL used to build their deep links |

The buttons are **deep links**, not interaction callbacks: they open the request
in this tool, so the approver signs in and their
[role](https://github.com/SquidlyMan/Omnissa-Access-Approvals/blob/main/README.md#roles) decides what they may do. There is **no inbound
endpoint, no signing secret and no separate approver list**.

This last point is the reason for the design. A callback arrives where no
signed-in user exists (a Slack signature proves the workspace, not the
person), so authorization had to come from a separate map, which drifted from
Omnissa Access group membership and failed *open*.

If `APP_BASE_URL` is blank the tool sends the plain-text notification rather
than emitting dead links.

Example:

```bash
WEBHOOK_URL=https://hooks.slack.com/services/T00000000/B00000000/XXXXXXXXXXXXXXXXXXXXXXXX
WEBHOOK_FORMAT=slack
```

## Syslog Export

Forwards all application logs, including the `AUDIT` logger, to a syslog
server. Blank host = disabled. Delivery never blocks the app: on connection
failure, events are dropped and reconnection is attempted on the next event.

| Variable | Default | Description |
|---|---|---|
| `SYSLOG_HOST` | none | Syslog server to forward logs to |
| `SYSLOG_PORT` | `514` | Port **number** only (e.g. `514`, `6514`). The transport is chosen by `SYSLOG_PROTOCOL`, not here |
| `SYSLOG_PROTOCOL` | `udp` | Transport: `udp`, `tcp`, or `tls` (case-insensitive). Unknown values log a warning and fall back to `udp`. TCP/TLS use newline-delimited RFC 3164 framing (accepted by rsyslog and Graylog) |

### Syslog TLS options (only used when `SYSLOG_PROTOCOL=tls`)

Client cert + key enable mutual TLS. Set **both or neither**. The `*_FILE`
variants are container paths and take precedence over the inline `*_PEM`
variants; put the files under `/app/data/certs/` (the persistent volume),
which is easier than pasting multiline PEM into an env value.

| Variable | Default | Description |
|---|---|---|
| `SYSLOG_CA_PEM` | none | Inline PEM CA bundle used to verify the syslog server (private/self-signed CAs). Blank = platform default trust store |
| `SYSLOG_CLIENT_CERT_PEM` | none | Inline PEM client certificate (chain) for mutual TLS |
| `SYSLOG_CLIENT_KEY_PEM` | none | Inline PEM client private key |
| `SYSLOG_CA_FILE` | none | File-path variant of `SYSLOG_CA_PEM`, e.g. `/app/data/certs/syslog-ca.crt` |
| `SYSLOG_CLIENT_CERT_FILE` | none | File-path variant of `SYSLOG_CLIENT_CERT_PEM` |
| `SYSLOG_CLIENT_KEY_FILE` | none | File-path variant of `SYSLOG_CLIENT_KEY_PEM` |

> **PKCS#8 note:** the client private key must be **unencrypted PKCS#8**
> (`-----BEGIN PRIVATE KEY-----`). Convert a legacy PKCS#1/SEC1 key with
> `openssl pkcs8 -topk8 -nocrypt`.

Example:

```bash
SYSLOG_HOST=syslog.example.com
SYSLOG_PORT=6514
SYSLOG_PROTOCOL=tls
SYSLOG_CLIENT_CERT_FILE=/app/data/certs/client.pem
SYSLOG_CLIENT_KEY_FILE=/app/data/certs/client-key.pem
```

## Deployment-Mode Variables

Used only by the bundled Compose files, not by the app itself:

| Variable | Mode | Description |
|---|---|---|
| `APPROVAL_DOMAIN` | Caddy (`docker-compose.yml`) | Public domain name for automatic Let's Encrypt TLS |
| `SSL_KEYSTORE_PASSWORD` | Standalone (`docker-compose-standalone.yml`) | Password for the PKCS12 keystore |
