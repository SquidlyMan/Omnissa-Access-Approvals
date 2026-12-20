# <img src="docs/images/app-icon.svg" alt="" width="40" align="top"/> Access Approval Tool for Omnissa

A self-hosted approval gateway for Omnissa Access (Workspace ONE): users request applications from the catalog, administrators approve or deny them in a live web queue, and decisions flow back to Omnissa Access automatically.

> **NOTICE:** This is an independent community project — **not an Omnissa product** and not affiliated with, endorsed by, or supported by Omnissa, LLC. It is provided **as-is, without warranty**, and is intended for **testing, lab, and demo use only — not production**. See [NOTICE.md](NOTICE.md).

[![CI](https://github.com/SquidlyMan/Omnissa-Access-Approvals/actions/workflows/ci.yml/badge.svg)](https://github.com/SquidlyMan/Omnissa-Access-Approvals/actions/workflows/ci.yml)
[![CodeQL](https://github.com/SquidlyMan/Omnissa-Access-Approvals/actions/workflows/codeql.yml/badge.svg)](https://github.com/SquidlyMan/Omnissa-Access-Approvals/actions/workflows/codeql.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![Container](https://img.shields.io/badge/ghcr.io-omnissa--access--approvals-2496ED?logo=docker&logoColor=white)](https://github.com/SquidlyMan/Omnissa-Access-Approvals/pkgs/container/omnissa-access-approvals)

When a user requests access to an application, Omnissa Access POSTs a callout to this service; administrators approve or deny the request through a web UI, and the decision is sent back via the Omnissa Access service client API.

## Features

- **Approval queue** with live updates (Server-Sent Events) and a Deactivated list
- **Native Omnissa Access callout integration** — messaging-envelope parsing, decision posting, connectivity status tile
- **Admin login**: local account and/or "Sign in with Omnissa Access" (OIDC + PKCE), optional OAuth-only mode, automatic consent-screen disable
- **Local account management** — add, disable, delete and re-role local accounts, self-service password change, and a guard that refuses to remove the last enabled local admin (the break-glass when Access is unreachable)
- **Access lifecycle** — time-bound (JIT) grants that auto-expire, permanent vs temporary decline, on-demand revoke, and a reversible block ([details](docs/access-lifecycle.md))
- **Approve from chat** — [Slack](docs/slack-approvals.md) messages and [Teams](docs/teams-approvals.md) Adaptive Cards with deep-link decision buttons: the approver signs in, so roles apply and no inbound endpoint or shared secret is needed
- **Auto-approval rules** — match rules decide on arrival, expiry rules auto-reject requests left pending too long; both scope by wildcard app-name and/or Access group, first match wins, and approve rules can grant time-bound access
- **Multi-stage approval chains** — sequential approval by different stages (an Access role, a specific Access group, or one named person), matched by wildcard app-name and/or Access group; each approver sees what the earlier ones chose and can overrule it, the final approver makes the official decision, every approver's message goes to the requester, and admins may always decide any stage. Chain-matched requests are exempt from auto-approval rules. Optional Hub Notification on entry and every stage advance — notify-only, never a decision surface ([details](docs/approval-chains.md))
- **Ownership & escalation** — claim, assign or release a pending request (advisory only: any approver can still decide it), and escalate on a timer to the chat channel *and* the approvers themselves, scoped by app/group, with unactioned claims auto-released ([details](docs/delegation-escalation.md))
- **Audit trail** recording both the **acting identity** (including chat approvers) and **who the access was for**, so an entry survives the deletion of the request it describes — plus **CSV export**
- **Notifications** — SMTP email to requestors; webhooks in generic/Slack/Teams formats for new requests, decisions, escalations, decisions that could not be delivered, access-revoked and app-reopened lifecycle events, and new releases
- **Ops** — [backup & restore](docs/deployment.md#backup-and-restore) for the database and secrets, log bundle download, syslog export (UDP/TCP/TLS with client certs), and a [dependency health API](docs/deployment.md#monitoring) that separates "the container is down" from "something it depends on is unhealthy" — including detection of approval requests Omnissa Access is waiting on that never reached the queue
- **Approved updates** — the Dashboard detects newer releases; an administrator approves a version (newer, or older to roll back — below the 1.19.5 security floor only with the version typed again), and a host-side updater pins, pulls, recreates and proves the result by image digest and reported version, rolling back on failure. The container never holds the Docker socket ([details](docs/deployment.md#approved-updates-the-updater))
- **Role-based access control** — Admin / Approver / Viewer / Auditor, resolved from Omnissa Access group membership ([details](#roles))
- **API hardening** — Basic auth (required once a tenant is configured) and per-caller rate limiting on the callout endpoint, the only endpoint that must be internet-reachable. Rate limits and login throttling key on an address the caller cannot forge
- **Sign-in protection** — failed local sign-ins are progressively delayed and a persistent source is refused, with *no* account lockout: locking would let anyone reach the login page and disable the break-glass credential. Password policy is configurable ([details](docs/configuration.md#password-rules))

## Screenshots

| Dashboard | Approval Queue |
|---|---|
| ![Dashboard](docs/images/tool-dashboard.png) | ![Queue](docs/images/tool-queue-review.png) |

| Auto-Approval Rules | Audit Trail |
|---|---|
| ![Rules](docs/images/tool-rules.png) | ![Audit](docs/images/tool-audit.png) |

| Sign-in (local + OIDC) | OAuth-only mode |
|---|---|
| ![Login](docs/images/tool-login-local-admin-enabled.png) | ![OAuth-only login](docs/images/tool-login-local-admin-disabled.png) |

| Update detected | Rolling back below the security floor |
|---|---|
| ![Update available](docs/images/tool-update-available.png) | ![Rollback floor](docs/images/tool-update-rollback-floor.png) |

## Quick Start

Pull the image and run it with an env file and a data directory:

```bash
docker pull ghcr.io/squidlyman/omnissa-access-approvals:latest

# The container runs as uid 10001, so a bind-mounted directory must belong to it.
mkdir -p ./data
sudo chown 10001:10001 ./data

docker run -d --name omnissa-approvals \
  --env-file omnissa-approvals.env \
  -v ./data:/app/data \
  -p 8081:8081 \
  --restart unless-stopped \
  --stop-timeout 15 \
  ghcr.io/squidlyman/omnissa-access-approvals:latest
```

`latest` is always the newest *release* (it moves only when a version is tagged), so a first install lands on something that shipped. Images are published for `linux/amd64` and `linux/arm64`, so Apple Silicon and ARM hosts run natively. Once running, the Dashboard's update banner takes over: approving a version pins the container to that exact release — see [Approved Updates](docs/deployment.md#approved-updates-the-updater).

Or build from source:

```bash
git clone https://github.com/SquidlyMan/Omnissa-Access-Approvals.git
cd Omnissa-Access-Approvals
docker build -t omnissa-access-approvals .
```

Use [`deploy/zimacube/omnissa-approvals.env.example`](deploy/zimacube/omnissa-approvals.env.example) as the env-file template. What it needs depends on what you are setting up, and the template's header spells out each stage:

- **No tenant yet** — set `OMNISSA_BOOTSTRAP_ADMIN_PASSWORD` and nothing else; leave the `OMNISSA_BOOTSTRAP_*` tenant lines and the `OMNISSA_ADMIN_OAUTH_*` block commented. The container starts and you sign in as the bootstrap admin.
- **Connect a tenant** — uncomment the three `OMNISSA_BOOTSTRAP_*` tenant lines (hostname only, no `https://`; the service client needs scope Admin and the Super Admin role) **together with** `OMNISSA_API_USERNAME` / `OMNISSA_API_PASSWORD`, and enter that same pair in Access under **Settings > Approvals**. Naming a tenant without the pair is refused at startup.
- **Sign in with Omnissa Access** — add the four `OMNISSA_ADMIN_OAUTH_*` values and `OMNISSA_ROLE_MAP`.

Then put a TLS reverse proxy in front (only `POST /api/approvals/new` must be internet-reachable). The full three-stage table is under [What to fill in](docs/deployment.md#what-to-fill-in); walkthroughs in the docs:

## Documentation

- [Approvals for Omnissa Access, Without the Guesswork](https://community.omnissa.com/forums/topic/73044-approvals-for-omnissa-access-without-the-guesswork/) — the write-up, on the Omnissa Community forums: what the tool is, the two decisions worth explaining, and how to deploy it
- [Deployment](docs/deployment.md) — Docker/Compose, reverse-proxy requirements, inbound connectivity, ZimaCube
- [Configuration reference](docs/configuration.md) — every environment variable
- [Access lifecycle](docs/access-lifecycle.md) — JIT/time-bound grants, decline modes, revoke, allow re-request
- [Approval chains](docs/approval-chains.md): sequential stages by role, Access group or named person
- [Ownership and escalation](docs/delegation-escalation.md): claim, assign, release and timed escalation
- [Actionable Teams approvals](docs/teams-approvals.md) — Adaptive Card + Power Automate workflow setup
- [Omnissa Access setup](docs/omnissa-access-setup.md) — OAuth clients, Settings > Approvals, per-app approval
- [Actionable Slack approvals](docs/slack-approvals.md) — Slack app setup, deep-link buttons, who can see and who can act
- [Monitoring](docs/monitoring.md) — health endpoints, Uptime Kuma and UAG setup, per-component runbook
- [Troubleshooting](docs/troubleshooting.md) — real failure modes and fixes
- [SECURITY.md](SECURITY.md) — reporting vulnerabilities, endpoint scope, hardening
- [CONTRIBUTING.md](CONTRIBUTING.md) — dev setup and PR guidelines
- [CHANGELOG.md](CHANGELOG.md) — release history

---

## Deployment Modes

Three Compose files are provided; pick one. Details in [docs/deployment.md](docs/deployment.md).

### Docker + Caddy (automatic HTTPS)

Caddy acts as a reverse proxy and obtains a TLS certificate automatically via Let's Encrypt. Requires a publicly reachable domain and open ports 80/443.

```bash
git clone https://github.com/SquidlyMan/Omnissa-Access-Approvals.git
cd Omnissa-Access-Approvals
cp .env.example .env    # fill in values — see docs/configuration.md
docker compose up -d
```

The application will be available at `https://<APPROVAL_DOMAIN>`.

### Standalone TLS Mode

Use this when you have your own certificate and can't use Let's Encrypt:

```bash
# Generate a keystore from PEM files:
bash scripts/import-cert.sh
# Or generate a self-signed cert for testing:
bash scripts/gen-dev-cert.sh

docker compose -f docker-compose-standalone.yml up -d
```

Set `SSL_KEYSTORE_PASSWORD` in `.env` before starting. The container runs as uid 10001, so the keystore must be readable by it: `chown 10001 config/keystore.p12`, or mode `0644`. Port 80 answers every request with a redirect to HTTPS (since 1.23.5; before that it served the application in the clear).

### Behind Your Own Reverse Proxy (nginx / NPM / CasaOS)

Use this mode when another proxy already owns ports 80/443 on the host:

```bash
cp .env.example .env    # APPROVAL_DOMAIN and SSL_KEYSTORE_PASSWORD are unused here
docker compose -f docker-compose-proxy.yml up -d --build
```

The app listens on plain HTTP port `8081`; point your proxy at it. The proxy **must** set `X-Forwarded-Proto`/`X-Forwarded-Host` from its own view of the request — overwriting, never passing a client's copy through — because the app trusts them for `https://` OAuth2 redirect URIs (`server.request.header.forwarded.strategy=framework` is set by default), and the SSE endpoint `/api/approvals/stream` needs `proxy_buffering off`. Once the proxy is the only way in, set `SERVER_SERVLET_SESSION_COOKIE_SECURE=true` so the session cookie carries the Secure flag. A complete nginx server block and Nginx Proxy Manager notes are in [docs/deployment.md](docs/deployment.md).

If nginx runs directly on the host, change the port mapping in `docker-compose-proxy.yml` to `"127.0.0.1:8081:8081"` so the unencrypted port is not reachable from the LAN; keep `"8081:8081"` if your proxy runs in a container.

### ZimaCube one-script deploy

For a ZimaCube specifically, `deploy/zimacube/` contains a complete, idempotent deployment: repo checkout and H2 data on `/media/ZIMARAID/omnissa-approvals/`, env file with `chmod 600`, a CasaOS-adoption-safe compose (image pulled from `ghcr.io/squidlyman/omnissa-access-approvals` — no local build on the NAS, all state bind-mounted), and a systemd unit that keeps port 8081 LAN-only via a `DOCKER-USER` iptables rule. On the NAS:

```bash
git clone https://github.com/SquidlyMan/Omnissa-Access-Approvals.git /media/ZIMARAID/omnissa-approvals/src
sudo sh /media/ZIMARAID/omnissa-approvals/src/deploy/zimacube/deploy.sh
# first run creates the env file and stops — edit it, then re-run
```

Updates are approved in the console: the Dashboard shows the newest published release, an administrator picks a version (newer, or older to roll back), and a host-side updater — installed by `deploy.sh`, never the container — pins the compose file to that exact version, pulls, recreates, and proves the result by image digest and reported version, rolling back if either fails. From the host, `sudo sh deploy.sh <version>` does the same by hand. The image is pinned to an immutable full version, so a bare `docker compose pull` changes nothing. The CasaOS **"Check and then update"** button does **not** work for this container — ZimaOS resolves updates by looking the app up in a CasaOS AppStore, and an externally-managed Compose app is never found there — see [Approved Updates](docs/deployment.md#approved-updates-the-updater) and [CasaOS updates](docs/deployment.md#casaos-check-and-then-update).

Then add the NPM proxy host `approvals.example.com` pointing at `http://<nas-ip>:8081`.

If NPM returns 502 and its access log shows requests from a `172.x` Docker-bridge address, the LAN-only rule is dropping proxy traffic. Allow the bridge network with a drop-in. deploy.sh rewrites the unit file on every run but leaves drop-ins alone.

```bash
sudo mkdir -p /etc/systemd/system/omnissa-approvals-fw.service.d
sudo tee /etc/systemd/system/omnissa-approvals-fw.service.d/bridge.conf <<'EOF'
[Service]
ExecStart=/bin/sh -c 'iptables -C DOCKER-USER -p tcp --dport 8081 -s 172.16.0.0/12 -j ACCEPT 2>/dev/null || iptables -I DOCKER-USER -p tcp --dport 8081 -s 172.16.0.0/12 -j ACCEPT'
EOF
sudo systemctl daemon-reload
sudo systemctl restart omnissa-approvals-fw.service
```

---

## Local Development

Uses an embedded H2 database and runs without Docker. Requires Java 17 (Node/npm are handled by `frontend-maven-plugin`).

```bash
cp config/application-local.properties.example config/application-local.properties
# fill in the required values, then:
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

Open `http://localhost:8081`. To iterate on the frontend without a full Maven build, run the Vite dev server separately after the first Maven build has populated `src/main/resources/static/`:

```bash
cd src/main/frontend
npm install
npm run dev
```

See [CONTRIBUTING.md](CONTRIBUTING.md) for PR guidelines.

---

## Configuration

All variables are set in `.env` for Docker deployments, or in `config/application-local.properties` for local development. The complete reference — service client, bootstrap admin, admin OAuth2 login, API security, mail, webhooks, syslog — lives in **[docs/configuration.md](docs/configuration.md)**, and [`deploy/zimacube/omnissa-approvals.env.example`](deploy/zimacube/omnissa-approvals.env.example) is a fully commented template.

## Omnissa Access Setup

Two OAuth clients are required in your tenant (a Client Credentials service client for the approvals API, and optionally an OIDC client for admin login), plus **Settings > Approvals** pointed at `https://<your-host>/api/approvals/new` and **License Approval Required** on each gated app. The full walkthrough is in **[docs/omnissa-access-setup.md](docs/omnissa-access-setup.md)**.

## First Login

- **Local admin (default)** — on first startup, if `OMNISSA_BOOTSTRAP_ADMIN_USERNAME` and `OMNISSA_BOOTSTRAP_ADMIN_PASSWORD` are set and the user table is empty, a local admin account is created automatically. Sign in with those credentials.
- **Omnissa Access OAuth2** — if the `OMNISSA_ADMIN_OAUTH_*` variables are configured, a **Sign in with Omnissa Access** button appears on the login page. What a user may then *do* is decided by their Omnissa Access group membership — see [Roles](#roles) below. Signing in successfully grants **Viewer** and nothing more until a group is mapped to a higher role.

The foot of the login page carries the legal & non-production disclaimer. `OMNISSA_UI_LOGIN_NOTICE` (with `OMNISSA_UI_LOGIN_NOTICE_TITLE`) replaces it with your own notice; `OMNISSA_UI_DISCLAIMER_DISABLED=true` removes it and shows nothing, and wins if both are set — see [the login-page notice](docs/configuration.md#the-login-page-notice).

## Roles

Authorization is driven by **Omnissa Access group membership**, mapped to four roles:

| Role | Can |
|---|---|
| **Admin** | Manage users, auto-approval rules, approval chains, tenant configuration and the log bundle; approve updates; delete requests; everything below |
| **Approver** | Decide requests: approve, reject, revoke, revoke-and-block, allow re-request. Claim, assign, release and escalate them |
| **Viewer** | Read the queue, request details, statistics, rules and the audit trail *on screen* — no CSV export |
| **Auditor** | The audit trail only, including its CSV export — no live queue, no decisions |

Configure the mapping in the env file with `OMNISSA_ROLE_MAP`, as comma-separated `<groupId>:<ROLE>` pairs:

```bash
OMNISSA_ROLE_MAP=05eb7969-…:ADMIN,63173f00-…:APPROVER,4378e8f5-…:AUDITOR
```

Notes that matter in practice:

- **The mapping keys on group *ids*, not names.** Renaming a group in Access would otherwise silently drop everyone to Viewer with no error anywhere. Sign in and open **`/api/auth/claims`** to read the ids — it pairs each id with its display name.
- **Requires the `group` scope**, which is requested by default. Without it Access emits no group claim at all. Check your tenant advertises it in `scopes_supported` at `<issuer>/.well-known/openid-configuration`.
- **Viewer is a fallback, not a floor.** A user whose groups match nothing gets Viewer; once *any* group matches, the matched roles are exactly what they hold. This is what makes **Auditor** meaningful — it grants *less* than Viewer, which is impossible if everyone starts as a Viewer. With no `OMNISSA_ROLE_MAP` set, every user is a Viewer, so enabling the map is the deliberate act that grants privilege.
- **Matched roles are additive among themselves** — someone in both the approver and auditor groups holds both.
- **The most permissive role wins.** Every rule admits any one of its listed roles, so a user holding several gets the union of their permissions.
- **Changes apply at next sign-in.** Roles are resolved from the token, which is a snapshot — adding or removing a group has no effect until the user signs out and back in.
- **Exporting is gated separately from reading.** A bulk export is an extraction, not a read: it produces a file that leaves the tool's controls entirely. A Viewer may read the audit trail on screen but cannot download it. The audit-trail export (`/api/audit/export.csv`) is Admin and Auditor; the request export (`/api/approvals/export.csv`) is Admin, Approver and Auditor.

> **Auditor is the one *restrictive* role, so never combine it.** Because resolution is additive, pairing Auditor with any other role silently defeats it: the union applies, the user keeps full access to the live queue, and Auditor contributes nothing. Adding an approver to the auditors group *looks* like a restriction and is not one. Paired with Admin or Approver it is also a **separation-of-duties conflict** — the same identity both decides requests and audits those decisions.
>
> The combination is permitted rather than corrected (a group membership that *removed* access would be surprising in its own way, and could strand someone), but it is no longer invisible: a `WARN` is written at each sign-in naming the user and the roles held. Grant Auditor **on its own** when the intent is to restrict.
- **Use groups created for this purpose.** Mapping an existing operational group (an AD *IT Admins*, say) means anyone added to it for unrelated reasons silently gains the ability to revoke and block entitlements in your tenant.
- **Keep a way back in.** If the mapping is wrong or Access is unreachable, `OMNISSA_AUTH_LOCAL_LOGIN_DISABLED=false` plus the bootstrap admin account is the recovery path. Note the bootstrap account is only created when the user table is empty, so its password cannot be rotated by changing the env var on an existing install.

---

## Architecture

| Layer | Technology |
|---|---|
| Backend | Java 17 language level on an Eclipse Temurin 25 runtime, Spring Boot 4.2, Spring Security |
| Database | H2 embedded (file-backed, survives restarts) |
| Frontend | React, TypeScript, Vite, Tailwind CSS |
| Live updates | Server-Sent Events (SSE) |
| Email | Spring Mail + FreeMarker templates |
| Reverse proxy | Caddy (bundled option) or your own (nginx/NPM), or embedded Tomcat TLS |

## License

[MIT](LICENSE) — Copyright (c) 2026 Dean Flaming. Trademark and non-production disclaimers in [NOTICE.md](NOTICE.md).
