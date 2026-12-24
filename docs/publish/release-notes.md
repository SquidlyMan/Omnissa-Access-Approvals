---
title: "Access Approval Tool for Omnissa"
subtitle: "Release Notes: v1.26.1 and complete version history"
author: "Dean Flaming (SquidlyMan)"
date: "MIT License"
---

![](assets/logo.png){.logo width="0.52in"}

**Repository:** <https://github.com/SquidlyMan/Omnissa-Access-Approvals>
**Container:** `ghcr.io/squidlyman/omnissa-access-approvals`

> ### ⚠️ UNSUPPORTED, NON-PRODUCTION USE ONLY
>
> **This is not an Omnissa product and is not supported by Omnissa.** It is
> provided **as-is, without warranty of any kind**, for testing and
> demonstration of Omnissa Access application approvals.
>
> **Do not use in production or with production data.** The tool modifies real
> application entitlements in whichever tenant it is configured against.
>
> **All use is entirely at your own risk.** "Omnissa" and "Workspace ONE" are
> trademarks of Omnissa, LLC, used here only to describe interoperability.

---

## How to read these notes

Each release lists **Key Capabilities**, **Fixes** and **Known Issues**.

*Known Issues* are recorded honestly rather than retrospectively invented. For
current releases they are live limitations. For historical releases they name
a defect present in the build and say which release resolved it, so a reader
on an older version can tell what they are exposed to and what upgrading buys
them. Where nothing was recorded, the entry says so rather than implying a
clean bill of health.

Entries marked **Upgrade note** change configuration or remove an endpoint,
and need action beyond pulling a new image.

### Versions and container tags are not the same thing

A **version** is a unit of change. A **tag** is a published container image.
Several versions often ship inside one image, so the tag list is shorter than
the version list.

The right-hand column below gives the release each version first shipped in.
The image tag is the same release without the leading `v`; pull it to get
everything at or below it. Images 1.5.7 to 1.13.0 were removed from the
registry on December 11, 2026, so the rows pointing at `v1.9.1` and `v1.9.5`
name images which can no longer be pulled; `1.14.0` and every later image
contain the same work. The mapping is stated explicitly because it cannot be
reconstructed from the repository history: the changelog was backfilled, so
versions 1.5.0 through 1.9.1 were written up only after `v1.9.5` was already
published.

---

## Release summary

| Version | Theme | First shipped in |
|---|---|---|
| **1.26.1** | Wording: plain American English on every screen and in every e-mail, chat message, error and new audit entry; Help corrected on who can decide a chain stage | `v1.26.1` |
| **1.26.0** | Approval chains reworked: each approver sees and can overrule the last, the final approver decides, every approver writes to the requester, one owner per stage, a time limit per stage, Access groups by name | `v1.26.0` |
| **1.25.3** | Security and fixes: Tomcat 11.0.30 and Spring Boot 4.2.1; a Dashboard upgrade survives a `git reset` on a ZimaCube; a wrong password says so; springdoc 3.3.0, React Router 7.18.8 | `v1.25.3` |
| **1.25.2** | Security and fixes: the callout check counts a tenant saved in the application (upgrade note); `restore.sh` and `backup.sh --quiesce` stop the real container; Teams gets the expiry card; the bundled Compose files pass all of `.env` | `v1.25.2` |
| **1.25.1** | Maintenance: swagger-ui 5.36.0 for the API reference page; Maven 3.10.2 for the build; no change in behavior | `v1.25.1` |
| **1.25.0** | Platform: Spring Boot 4.2.0 (Spring Framework 7.1.0, Spring Security 7.2.0), springdoc 3.2.1, swagger-ui 5.35.1, React Router 7.18.6, Tailwind CSS 4.3.5; no change in behavior | `v1.25.0` |
| **1.24.3** | Security: image rebuilt on Temurin 25.0.5.1, which fixes CVE-2026-114938, CVE-2026-114940 and CVE-2026-114941; the 1.24.2 stopgap flag removed | `v1.24.3` |
| **1.24.2** | Security: CVE-2026-114938 ("Java4Shell") mitigated in the image; Spring Boot 4.1.3 with Spring Security 7.1.3; Tomcat 11.0.29 | `v1.24.2` |
| **1.24.1** | Maintenance: swagger-ui 5.35.0, Vite 8.3.8, Tailwind CSS 4.3.5, Maven wrapper 3.10.1; no change in behavior | `v1.24.1` |
| **1.24.0** | Hardening against automated attack tooling: the container runs as an unprivileged user; the API reference needs a session; a weak callout password is reported; GitHub Actions pinned to commit hashes | `v1.24.0` |
| **1.23.6** | The API reference page is back (springdoc names the webjar folder by its own pinned version); the appliance updater probes the address the container is published on | `v1.23.6` |
| **1.23.5** | Stops cleanly with tabs open; the review's fixes: standalone port 80 redirects, secrets never returned, escaped mail, POST sign-out, the throttle live again; swagger-ui 5.34.1 | `v1.23.5` |
| **1.23.4** | Spring Boot 4.1.1 and springdoc 3.1.1; the documentation site's favicon and links | `v1.23.4` |
| **1.23.3** | Sign-in can no longer land on a browser's icon probe | `v1.23.3` |
| **1.23.2** | The env file spelled out by stage; the callout pair defined once; deploy figures; React 19.3 | `v1.23.2` |
| **1.23.1** | A first run from the README works; native arm64 images; `latest` means the newest release | `v1.23.1` |
| **1.23.0** | Configurable login-page notice; the update feature pictured | `v1.23.0` |
| **1.22.1** | The update feature after an adversarial review: 28 fixes | `v1.22.1` |
| **1.22.0** | Update detection, approved deployment, and the host-side updater | `v1.22.0` |
| **1.21.1** | Corrected chain-stage wording; v1.21 interface documented | `v1.21.1` |
| **1.21.0** | Ownership and escalation; named-person chain stages | `v1.21.0` |
| **1.20.0** | Multi-stage approval chains, Hub Notifications | `v1.20.0` |
| **1.19.12** | Help documents the credential-save step which makes callout auth take effect | `v1.19.12` |
| **1.19.11** | A challenge is not a failure: callout logging corrected | `v1.19.11` |
| **1.19.10** | Idempotent callout ingest, because Access delivers from multiple nodes | `v1.19.10` |
| **1.19.9** | Callout authentication engages: the OPTIONS probe is challenged | `v1.19.9` |
| **1.19.8** | Diagnostic switch for the OPTIONS probe | `v1.19.8` |
| **1.19.7** | A rejected callout reports what the caller sent | `v1.19.7` |
| **1.19.6** | Documentation accuracy for mandatory callout authentication | `v1.19.6` |
| **1.19.5** | Callout endpoint hardening: forgeable rate-limit key, anonymous ingest | `v1.19.5` |
| **1.19.4** | Bounded SMTP timeouts | `v1.19.4` |
| **1.19.3** | Expiry rules honor their own criteria | `v1.19.3` |
| **1.19.2** | SPA route fallback, declared paged contract | `v1.19.2` |
| **1.19.1** | Log-noise and routing fixes | `v1.19.1` |
| **1.19.0** | Sign-in throttling, configurable password policy | `v1.19.1` |
| **1.18.0** | Operability: health, drift detection, account management | `v1.18.0` |
| **1.16.1** | Access governance: RBAC from Access groups | `v1.16.1` |
| **1.9.5** | ZimaCube tile fix, corrected CasaOS update guidance | `v1.9.5` |
| **1.9.1** | Webhook URL encoding fix | `v1.9.1` |
| **1.9.0** | Actionable Microsoft Teams approvals | `v1.9.1` |
| **1.8.0** | On-demand revoke, deployment-type preservation | `v1.9.1` |
| **1.7.2** | Slack rendering fixes | `v1.9.1` |
| **1.7.1** | Slack reject-and-block | `v1.9.1` |
| **1.7.0** | Permanent vs temporary decline | `v1.9.1` |
| **1.6.0** | JIT lifecycle notifications | `v1.9.1` |
| **1.5.7** | Actionable Slack approvals | `v1.9.1` |
| **1.5.0** | JIT / time-bound access, backup and restore | `v1.5.6` |
| **1.4.0** | Platform upgrade: Spring Boot 4, React 19, Tailwind 4 | `v1.5.6` |
| **1.3.0** | Pull from Access | `v1.5.6` |
| **1.2.1** | Configurable email sender | `v1.5.6` |
| **1.2.0** | Expired-request handling | `v1.5.6` |
| **1.1.1** | Optional Watchtower auto-update | `v1.5.6` |
| **1.1.0** | Decision webhooks, named attribution | `v1.5.6` |
| **1.0.0** | Initial public release | `v1.0.0` |

Published images are tagged with the bare version, such as `1.26.1`, not with the git tag's `v` prefix. The package page lists every tag. The moving `latest` tag has pointed at the newest release since 1.23.1. Moving `major.minor` tags stopped with `1.22`, which 1.22.0 published. The updater pins the immutable full version.

For everything added since v1.2 grouped by capability rather than by release,
see the companion **Feature Summary** document.

---

# What's New in Access Approval Tool v1.26.1

A wording release. Decisions, settings and dependencies are unchanged. The
suite is 563 tests.

> **Upgrade note: if you match on message text.** A syslog filter or a chat
> workflow looking for the old wording needs a check. A period or a comma now
> stands where a dash was, as in "Approved by jdoe: Example App (Jane Doe).
> Permanent access." Event names, JSON field names and server log lines are
> unchanged. Audit entries already written stay as they are.

- **Every screen reads more easily**, the Help page included: shorter sentences,
  no em-dashes and American spelling. An empty field says "None" instead of
  showing a dash.
- **E-mails, Slack and Teams messages, error messages and new audit trail
  entries** follow the same style.
- **Fixed:** Help described ownership as advisory everywhere. On an approval
  chain only the owner of the stage can submit its decision, and Help now says
  so.

---

# What's New in Access Approval Tool v1.26.0

Approval chains, reworked. A request matching no chain is decided as before.
The suite is 563 tests.

> **Upgrade note: if you use approval chains.** A rejection before the last
> stage no longer ends a request; it goes to the next approver. Every chain
> approver has to write a message. Open the **Chains** page after upgrading:
> it shows whether each stage has someone who can decide it, and it is where
> you set a time limit, because existing chains have none. Requests already on
> a chain keep their place. A script which posts chain decisions to
> `POST /api/approvals/response` now needs a `message`.

![](assets/chain-review.png){width="3.6in"}

- **Each approver overrules the one before, and the final approver decides.**
  The review dialog shows every earlier choice, with the access duration, whether
  the user may request again, and the message. It starts from those settings, and
  any of them can be changed. Only the last stage's choice reaches Omnissa Access.
- **Every approver in a chain writes to the requester.** The message is
  required, up to 255 characters. It goes out as each stage is decided, by e-mail
  and Hub Notification, marked as not final and without naming the approver.
- **One owner per stage.** Opening the review claims the stage, and only the
  owner can submit. Anyone who may decide it can take it over, so an absent owner
  never blocks a request.
- **One person, one stage.** Nobody but an admin can decide two stages of the
  same request.
- **A time limit for each stage.** When a stage waits longer, the whole request
  is declined. The requester is told why and may request again. The reason is on
  the request page and in the audit trail. New chains start at 3 days.
- **Reminders per stage**, sent to the stage's own approvers.
- **Access groups by name.** A stage accepts a group's exact name as well as its
  ID and checks it when you save. Until now a name was accepted without an error
  and then matched nobody, so only admins could decide the stage.
- **The Chains page explains roles and groups.** An **i** beside each stage says
  who can decide it. A stage set to the Approver role names the Access group the
  role comes from and how many people are in it, so an empty one is visible at
  once. An Access group stage says how many members cannot decide because they
  are not Approvers. Help has a worked example.

![](assets/chain-check.png)

- **Fixed:** settings chosen before the last stage were lost, so 5 minutes at
  stage 1 became permanent at the end unless the final approver changed it. A
  claim on stage 1 also carried over to the later stages.

---

# What's New in Access Approval Tool v1.25.3

A security and fix release. Nothing in the configuration changes. Coming from
a release before 1.25.2, read the 1.25.2 upgrade note below first. The suite is
530 tests.

- **Tomcat 11.0.30** (was 11.0.29) fixes 18 issues. Most need clustering,
  HTTP/2, AJP, WebSocket or WebDAV, and the application uses none of them.
  Three are in parts it does use: CVE-2026-137115 and CVE-2026-137599, two
  denial-of-service issues in asynchronous requests which need a sign-in here,
  and CVE-2026-136767, rated low, request smuggling through a bare line feed.
  None was tested against the application, so treat the update as recommended.
- **Spring Boot 4.2.1** (was 4.2.0), with Spring Framework 7.1.1 and Spring
  Security 7.2.1.
- **A Dashboard upgrade now survives a `git reset` on a ZimaCube.** The
  updater wrote the new version only into the compose file. On a ZimaCube
  which CasaOS has not adopted, a later reset of `src` could bring back an
  older version at the next recreate. The updater now writes the version to
  `.env` as well. It is a script on the host, so approving 1.25.3 does not
  bring it. On a ZimaCube, run
  `sudo sh /media/ZIMARAID/omnissa-approvals/src/deploy/zimacube/deploy.sh <version>`
  with the version the Dashboard shows as running. Elsewhere, update the
  checkout and re-run `sudo sh deploy/updater/install.sh`.
- **A wrong password on the local sign-in form now says so.** The page went to
  the Dashboard and came back to an empty form without a message. After too
  many attempts it now shows the wait message.
- **Check now and Approve say when your session has ended** and ask you to sign
  in again. Check now showed "Server error 401".
- **springdoc 3.3.0** (was 3.2.1) serves the same swagger-ui 5.36.0.
- **Build and CI:** React Router 7.18.8, TypeScript 7.1.2, Vite 8.4.4,
  `@types/react` 19.3.4, `docx` 9.18.0, `github/codeql-action` 4.39.7, and an
  image build which retries the Maven download.
- Java stays at Temurin 25.0.5.1.

---

# What's New in Access Approval Tool v1.25.2

A security and fix release. Spring Boot stays at 4.2.0 and Tomcat at 11.0.29;
Spring Boot 4.2.1 follows in 1.25.3. The suite is 530 tests.

> **Upgrade note: a tenant stored in the application needs callout
> credentials.** If your tenant is stored in the application's database rather
> than named in `OMNISSA_BOOTSTRAP_URL` (saved through
> `POST /api/config/server`, seeded by the variable on an earlier start and
> the variable since removed, or restored from a backup), you have not set
> `OMNISSA_API_USERNAME` and `OMNISSA_API_PASSWORD`, and
> `OMNISSA_API_ALLOW_UNAUTHENTICATED` is not `true`, 1.25.2 will not start.
> The host updater then rolls back. Without it, a container with
> `restart: unless-stopped`, as in every shipped Compose file, restarts in a
> loop until it is fixed. Set the pair in the env file and under **Settings >
> Approvals** in the Access console first, or set
> `OMNISSA_API_ALLOW_UNAUTHENTICATED=true` for a closed lab. An install which
> names its tenant in `OMNISSA_BOOTSTRAP_URL` already needed the pair and is
> not affected.
>
> Check the Compose file too. Copies of the repository's root Compose files
> from before 1.25.2 pass a fixed list of variables which leaves out
> `OMNISSA_API_USERNAME` and `OMNISSA_API_PASSWORD`, so values set in `.env`
> never reach the app. Before upgrading, add the two under the service's
> `environment:`, or add the `env_file` block the 1.25.2 files use:
>
> ```yaml
>     env_file:
>       - .env
> ```

- **The callout check counts a tenant saved in the application.** It read only
  `OMNISSA_BOOTSTRAP_URL`, so an install which saved its tenant through the
  API started with `POST /api/approvals/new` open and no warning. Saving a
  tenant is now refused until the callout credentials are set, and a start
  with a stored tenant and none is refused.
- **`restore.sh` stops the running container before it replaces the
  database.** Once CasaOS owns the app, the repository's Compose file governs
  nothing, so the old stop did nothing and the database was swapped under the
  running app. It now stops the container itself and refuses to continue if
  it is still running. `backup.sh --quiesce` had the same flaw and is fixed
  the same way. With no container at all, `restore.sh` restores the files and
  says to run `deploy.sh`. Both are scripts on the host, so approving the
  update on the Dashboard does not bring them. On a ZimaCube, run
  `sudo sh /media/ZIMARAID/omnissa-approvals/src/deploy/zimacube/deploy.sh <version>`
  with the version the Dashboard shows as running to get them.
- **Teams receives the "decision could not be delivered" message** as an
  Adaptive Card. It was the one lifecycle message still sent as bare text,
  which a Power Automate workflow drops without error.
- **The bundled Compose files pass all of `.env` to the app.** They passed a
  fixed list which left out the callout credentials, the role map and every
  optional setting, so an install naming a tenant refused to start.
- **The product name is consistent:** the decision e-mail footer, the image
  labels and the ZimaCube script headers say "Access Approval Tool for
  Omnissa", and the Intelligent Hub button reads "Open in Access Approval
  Tool" (it said "Open in Approval Tool").
- **Every document was checked against the code**, with about 180 corrections.
  The Quick Start now creates the data directory and gives it to uid 10001;
  without this step, a first `docker run` on Linux stops at the permission
  check. The proof-of-concept walkthrough no longer stops at startup. The
  callout credentials are described as required once a tenant is named, and
  approvers as able to decide, revoke, lift blocks, escalate and export. The
  changelog lists the rest.
- **Build and CI:** React Router 7.18.7, Vite 8.4.1, `@vitejs/plugin-react`
  6.3.1, `@types/react` 19.3.3, Maven 3.10.3, retried apt downloads in the
  image build, and `github/codeql-action` 4.39.5.
- **The repository's git history was rewritten on December 11, 2026.** A clone
  made before then cannot `git pull`; the changelog gives the two commands
  which bring it across. On a ZimaCube, run `deploy.sh` with the version the
  Dashboard shows as running instead: a bare reset can drop the version a
  Dashboard upgrade wrote, and `deploy.sh` writes it back into the compose
  file and its `.env`. Images 1.5.7 to 1.13.0 were removed from the registry.

---

# What's New in Access Approval Tool v1.25.1

A maintenance release. The application behaves as before and there is nothing
to do on upgrade. The suite is 523 tests.

- **swagger-ui 5.36.0** (was 5.35.1) serves the API reference page. springdoc
  3.2.1 ships 5.35.1, so this runs ahead of the version springdoc was tested
  with; the tests which load the page and its scripts pass with it.
- **Maven 3.10.2** (was 3.10.1) builds the project. It is not part of the
  running application.
- Spring Boot stays at 4.2.0, Tomcat at 11.0.29 and Java at Temurin 25.0.5.1.

---

# What's New in Access Approval Tool v1.25.0

A platform release. Every dependency moves to its newest version. The
application behaves as before and there is nothing to do on upgrade unless you
override the forwarded-header setting yourself. The suite is 523 tests.

- **Spring Boot 4.2.0** (was 4.1.3), which brings Spring Framework 7.1.0 and
  Spring Security 7.2.0.
- **springdoc 3.2.1** (was 3.2.0), built for the Spring Boot 4.2 line, with
  swagger-ui 5.35.1.
- **React Router 7.18.6 and Tailwind CSS 4.3.5** in the frontend.
- **The forwarded-header setting has a new name.** Spring Boot 4.2 renamed
  `server.forward-headers-strategy` to
  `server.request.header.forwarded.strategy`. The application sets the new name
  itself. If you set the old one in your own configuration it still works, and
  Spring Boot plans to remove it in 4.4.
- **Redirects are unchanged.** Spring Boot 4.2 made Tomcat's redirects
  relative by default; the application sets
  `server.tomcat.servlet.use-relative-redirects=false` so a proxy still sees
  `302` with the full public address.
- **`X-Forwarded-Prefix` is ignored**, which is Spring Boot 4.2's default. The
  application is served at the root of its hostname and never used it.
- Tomcat stays at 11.0.29 and Java at Temurin 25.0.5.1.

---

# What's New in Access Approval Tool v1.24.3

A rebuild on the patched Java runtime. No application code changed and there
is nothing to do on upgrade. The suite is 523 tests.

- **The image is built on Temurin 25.0.5.1.** This Temurin release fixes
  CVE-2026-114938 ("Java4Shell"), CVE-2026-114940 and CVE-2026-114941 from
  Oracle's November 2026 advisory.
- **The `-XX:-UseBASE64Intrinsics` stopgap from 1.24.2 is removed**, since the
  runtime now carries the fix. If you run the jar outside the image, move to
  Java 25.0.5.1, 21.0.13.1 or 17.0.21.1 or later before dropping the flag.
- Tomcat stays at 11.0.29.

---

# What's New in Access Approval Tool v1.24.2

A security release. There is nothing to do on upgrade. The suite is 523 tests.

- **CVE-2026-114938 ("Java4Shell") is mitigated in the image.** The flaw is in
  the JVM's hardware-accelerated Base64 decoder, is reachable before sign-in,
  and affects x86-64 hosts with AVX-512 VBMI (recent Intel Xeon, AMD Zen 4 or
  newer). The container now starts Java with `-XX:-UseBASE64Intrinsics`, the
  mitigation documented by the finders and by Omnissa KB 6001932. If you run
  the jar outside the image, add the flag to your own `java` command.
- **Spring Boot 4.1.3**, with Spring Security 7.1.3 (fixes CVE-2026-59333) and
  Spring Framework 7.0.11.
- **Tomcat 11.0.29**, closing the issues Apache published on 2026-11-19
  against 11.0.27. CVE-2026-133325 needs Tomcat clustering and does not apply.

The Java runtime itself is still Temurin 25.0.5. CVE-2026-114940 and
CVE-2026-114941 from the same advisory are fixed in Java 25.0.5.1; a rebuild
will follow when the Temurin 25.0.5.1 container image is published, and will
drop the flag.

---

# What's New in Access Approval Tool v1.24.1

A maintenance release. It updates the API reference page's swagger-ui to
5.35.0, the frontend build tools (Vite 8.3.8, `@vitejs/plugin-react` 6.3.0,
Tailwind CSS 4.3.5) and the Maven wrapper (3.10.1). Nothing changes in
behavior and there is nothing to do on upgrade. The suite is 523 tests.

The Java runtime is unchanged. Oracle's November 2026 advisory lists
CVE-2026-114938, CVE-2026-114940 and CVE-2026-114941 against the Java 25.0.5
line the image is built on; no patched Temurin 25 had been published when this
release was built, and a rebuild will follow when it is.

---

# What's New in Access Approval Tool v1.24.0

A hardening release. The FBI's FLASH-20261113-001 describes automated,
AI-driven intrusion tooling which maps and attacks small internet-facing
applications at machine speed. It does not name this project; it describes the
kind of target this tool is. The suite is 523 tests (8 new).

## Before you upgrade

The container no longer runs as root, and a data directory created by an
earlier release belongs to root.

- **ZimaCube, or any host with the bundled updater:** update the host's
  checkout first, then approve 1.24.0 in the console. On a ZimaCube, run
  `sudo sh /media/ZIMARAID/omnissa-approvals/src/deploy/zimacube/deploy.sh <version>`
  with the version the Dashboard shows as running. This refreshes `src` and
  the updater without changing the version. A bare `git reset` in `src` can
  drop the version a Dashboard upgrade wrote, and `deploy.sh` writes it back
  into the compose file and its `.env`. On another host, run
  `git fetch --tags --force origin` and `git reset --hard origin/main` as the
  user who owns the checkout, with `git stash` before and `git stash pop`
  after if `git status` lists modified files, then re-run
  `sudo sh deploy/updater/install.sh`. If `git stash pop` reports a conflict
  in a compose file, keep your own `image:`, `container_name:` and `ports:`
  lines, take the new `env_file:` block, then run `git reset` and
  `git stash drop`. This `git reset` keeps your edits and only clears the
  conflict. The new updater hands the directories to the image's user before
  starting it, and back again on a rollback. Approving with the old updater is
  safe but does not upgrade: the container refuses to start and the updater
  rolls back.
- **Any other Compose install:** run the `chown` line the container prints,
  once.
- **To keep running as root:** add `user: "0:0"` to the service.

## The container runs as an unprivileged user

The image declares uid 10001 and starts through an entrypoint which checks the
mounts are writable, prints the fix when they are not, and then hands over to
Java as PID 1. A flaw in the application no longer means root inside the
container. `deploy.sh`, `update.sh` and `restore.sh` keep the directories
matched to whichever image is about to start.

## The API reference needs a session

`/swagger-ui/**` and `/v3/api-docs/**` were public. They return no data, but
the OpenAPI description maps every endpoint, parameter and role, which is what
automated tooling reads first. Any signed-in role can read it; an anonymous
request goes to the login page.

## A weak callout password is reported

`OMNISSA_API_PASSWORD` protects the one endpoint facing the internet and had
no strength check. Blank, equal to the username, under 16 characters or a few
repeated characters is logged as weak at startup and hourly, never with the
password itself. It is reported and not refused.

## The build pipeline

Every GitHub Action is pinned to a commit hash with its version in a comment,
and Dependabot proposes the updates as one grouped pull request. Secret
scanning, push protection and Dependabot alerts are enabled on the repository.

---

# What's New in Access Approval Tool v1.23.6

Two fixes for what the 1.23.5 deployment showed. No behavior changes beyond
them. The suite is 515 tests (2 new).

## The API reference page is back

`/swagger-ui/index.html` answered 404 in 1.23.5 while `/v3/api-docs` kept
working. springdoc serves the page from the swagger-ui webjar folder named by
`springdoc.swagger-ui.version`, and springdoc 3.2.0's own defaults pin this
property to the version it was built with, 5.34.0, rather than reading the jar
on the classpath. 1.23.5 pinned the webjar to 5.34.1 for the DOMPurify fixes,
so the page's files sat under a folder springdoc never looked in. The property
now matches the pin, and a test serves the page through the real filter chain
and fails if the two ever drift apart.

## The appliance updater probes the right address

`update.sh` and `deploy.sh` took the health-probe address from the host's
default route. A host with two LAN addresses can route out of one while
publishing the container on the other, and a probe at the wrong one is refused
outright, so a perfectly good start, and then the rollback, looked like "never
became healthy" and the Dashboard reported `rollback-failed` with the
application up the whole time. Both scripts now prefer the address the
container is actually published on, with the route as the fallback.
`OMNISSA_UPDATE_HEALTH_URL` and `deploy.conf`'s `LAN_IP` still override, and
the troubleshooting guide now names the symptom.

The scripts run from the host's checkout, so a ZimaCube picks the change up
the next time `src` is updated, which `deploy.sh` does whenever it is run,
not on the image update.

---

# What's New in Access Approval Tool v1.23.5

A dependency, hardening and shutdown release, shaped by a code review of the
whole repository. Nothing about the approval workflow changes; what changes is
how the container stops, what the edges of the application let through, and a
handful of things which were never quite true.

### Changes in this release

- **A stop no longer waits on open tabs.** Spring Boot's shutdown is graceful:
  it waits, up to thirty seconds, for in-flight requests to finish, and a
  Dashboard or Queue tab holds a live-update stream which never finishes on
  its own. One open tab took the container to 32 seconds, and Docker's default
  ten killed it at every reboot (the ZimaOS 1.8.0 upgrade did exactly this).
  The tool now closes every stream the moment shutdown begins, so a stop takes
  about a second with tabs open, and the browser reopens its stream when the
  new container answers. The compose files carry a 15-second stop window as
  margin only.
- **Spring Boot 4.1.2, springdoc 3.2.0 and swagger-ui 5.34.1.** Boot 4.1.2
  brings Spring Security 7.1.2, Tomcat 11.0.27, Jackson 3.1.7 and Hibernate
  7.4.13. The Tomcat update closes the thirty Tomcat advisories affecting
  1.23.4, nearly all in features the tool does not use. springdoc 3.2.0 pins
  swagger-ui 5.34.0; the project overrides it to 5.34.1 for the DOMPurify
  3.4.17 inside, because the API reference is served without a session. Vite
  8.3.5, react-router-dom 7.18.5 and Tailwind 4.3.4 on the front end. The
  suite is 513 tests.
- **Hardened containers.** Every compose file drops all capabilities and
  forbids gaining new ones; the image no longer ships `pebble`, a Go binary
  the Ubuntu base includes and nothing here runs. It was the source of every
  scanner finding against the 1.23.4 image. The session cookie is
  `SameSite=Lax`, and `Secure` in the Caddy mode (the other modes say when to
  turn it on). The reverse-proxy guidance now says *set* the forwarded
  headers, not *pass* them.

### Fixes in this release

- **The local sign-in throttle, shipped in 1.19.0, never ran.** Two stock
  calls written after the custom handlers replaced them, because this is how
  Spring Security implements them. So no failed or successful local sign-in
  ever reached the throttle, and the break-glass password form was never
  slowed down. The handlers are live now, and a test proves it through the
  real filter chain. The same change puts the custom post-login redirect in
  effect, which closes the one open CodeQL finding: only a path on this site
  is honored, anything else lands on the Dashboard.
- **The standalone HTTPS mode's plain port served the application in the
  clear.** Port 80 was documented as a redirect; it was a second copy of the
  application. It answers every request with a redirect to HTTPS now.
- **The tenant service-client secret was returned to administrators** by the
  configuration API. It is write-only now; a save which leaves it blank keeps
  the stored one.
- **Requester e-mails rendered the application name and the approver's note as
  HTML.** Every field is escaped; a note is delivered as the text typed.
- **Sign-out answered a GET**, so any web page could end a session. It is a
  POST with the CSRF token.
- **Bulk "approve all" and "reject all" skipped the grant and decline
  logic**, so a bulk approval of a default-excluded app showed "approved"
  while the user still could not see it. Each request now goes through the
  same path as a single decision.
- **Smaller edges closed:** callout bodies over 256 KB are refused before they
  are read; CSV exports neutralize cells a spreadsheet would run as a formula;
  a quote in a callout user name can no longer reach the SCIM filter; request
  bodies to Access are serialized rather than concatenated; the bootstrap
  admin password must meet the password rules; the host updater ignores a
  rollback target which is not a full version.
- **Documentation which had drifted:** SECURITY.md and the published
  documentation now list every path served without a session; the OPTIONS
  probe, the Approver role on privileged operations, the long-gone "Slack
  signing secret", the OIDC example's scopes and issuer, and the 1.23.4
  account of Dependabot's `unignore` are all corrected. The October community
  update and the reply correcting it are in `docs/publish`.

### Known Issues

- The updater needs systemd. A host without it needs its own watcher for the
  two-file contract in the control directory.
- Escalation is a single stage. There is no second stage, no email escalation,
  and no per-stage SLA inside an approval chain.
- A CasaOS-adopted app keeps its own copy of the compose file; the 1.23.5
  template additions (stop window, dropped capabilities, the Secure-cookie
  variable) have to be added to the app's own copy once by hand.

---

# What's New in Access Approval Tool v1.23.4

A dependency release, carrying the documentation fixes which accumulated after
the blog post shipped.

### Changes in this release

- **Spring Boot 4.1.1 and springdoc-openapi 3.1.1.** Boot 4.1.1 is a patch
  release: Spring Security 7.1.1, Spring Framework 7.0.9, Tomcat 11.0.24,
  Jackson 3.1.5, Hibernate 7.4.5. springdoc 3.1.1 is the line built for Boot
  4.1 and carries the swagger-ui fix for CVE-2026-75838, a DOMPurify
  cross-site scripting weakness. It is worth having here because the API
  reference at `/swagger-ui/` is served without a session. React 19.3.1 and
  Vite 8.3.4 on the front end. No behavior change; the suite is 472 tests.
- **Dependabot could not see these updates.** The *ignore this major version*
  replies given in July, when the project was on Boot 3, springdoc 2, Vite 5
  and Tailwind 3, left standing ignore conditions covering the majors the
  project now lives on. *unignore*, posted on the original closed pull
  requests, cleared all four conditions before the release, and minor and
  patch updates are now grouped per ecosystem.

### Fixes in this release

- **The documentation site's favicon 404'd on every page.** The site now ships
  the app's icon, the one request still failing after a full link check.
- **NOTICE.md and the other repository files were unreachable from the
  documentation site.** Twenty parent-relative links across nine guides
  escaped the GitHub Pages site, which serves only `docs/`; they point at the
  files on GitHub now. Reported by a reader of the published post.
- **The configuration and setup guides said every user who signs in with
  Omnissa Access "receives full admin access".** This has been wrong since
  roles arrived in 1.16.1: a successful sign-in grants Viewer and nothing more
  until a group in `OMNISSA_ROLE_MAP` matches. Both guides say so now, and the
  README's architecture table names Spring Boot 4.1 rather than 3.2.5.

### Known Issues

- The updater needs systemd. A host without it needs its own watcher for the
  two-file contract in the control directory.
- Escalation is a single stage. There is no second stage, no email escalation,
  and no per-stage SLA inside an approval chain.

---

# What's New in Access Approval Tool v1.23.3

One fix, found on the appliance the evening 1.23.2 shipped.

### Fixes in this release

- **Sign in with Omnissa Access could end on a Whitelabel 404.** The browser
  landed on `/apple-touch-icon-precomposed.png?continue`. Safari fetches this
  icon on its own for its Favorites and Start pages, the unauthenticated probe
  was saved as the post-login destination, and the successful sign-in replayed
  it onto a file which did not exist. The next sign-in worked, because the
  replay had consumed the saved request. A request is now saved only when it
  is a page navigation: a GET outside `/api` whose Accept header asks for HTML
  and whose path has no file extension. A deep link from Slack or Teams still
  survives the login round-trip; an icon, a script or an API call never
  becomes where a user lands. Both apple-touch-icon names are served without a
  session. Six tests pin the behavior from both sides.

### Known Issues

- The updater needs systemd. A host without it needs its own watcher for the
  two-file contract in the control directory.
- Escalation is a single stage. There is no second stage, no email escalation,
  and no per-stage SLA inside an approval chain.

---

# What's New in Access Approval Tool v1.23.2

Three new-tester runs, each from a clean machine and each stalling on a
different line of the env file, shaped this release. It changes nothing about
how the running tool behaves; it changes what a first run has to get right,
and the material explaining it.

### Fixes in this release

- **The ZimaCube env template defined the callout credential pair twice.**
  `OMNISSA_API_USERNAME` / `OMNISSA_API_PASSWORD` appeared commented in an
  older block and again, blank, in the block which says they are required. An
  env file's last assignment wins, so a tester who filled in the first pair
  was refused at startup, on a loop once the tenant lines were set. The pair
  appears once now, and the troubleshooting guide says how to spot a
  duplicate.
- **The admin OAuth2 block shipped uncommented with placeholder values,** so a
  fresh install showed a live *Sign in with Omnissa Access* button pointing at
  a tenant which does not exist. It ships commented, beside the tenant block.
- **The service client's required role is stated:** scope **Admin** and the
  **Super Admin** admin role. Without the role the tenant tile reads
  *Unreachable* and decisions are refused with 403. The setup guide's figure is
  now the Add Client form, which shows the role as required.

### Changed

- **The env templates say what to fill in, by stage.** Both open with the same
  three-stage list: no tenant (the admin password alone), connect a tenant
  (the three bootstrap lines and the callout pair, all five together), sign in
  with Omnissa Access (the four OIDC values and the role map). The same table
  is in the deployment guide, in this documentation set (§4.1) and in the
  README's quick start.
- **Frontend dependencies:** React and react-dom 19.3.0 with matching types,
  react-router-dom 7.18.4. No behavior change.
- **Publishing:** the workflow's artifact actions moved to upload-artifact v7
  and download-artifact v8, which fails the run on a digest mismatch when the
  build matrix hands its image digests to the merge job.

### Documentation

- The one-page product brief is generated by the publish pipeline and
  version-stamped, alongside the four documents.
- The blog post's *Deploying It* section has figures: the install as a
  terminal session on macOS and on Windows PowerShell, the login page of a
  fresh install, and the Dashboard's tenant tile reading *Connected*.
- Two published figures caught up with their sources: the login-page notice
  figure had never been committed, and the service-client figure was stale.

### Known Issues

- The updater needs systemd. A host without it needs its own watcher for the
  two-file contract in the control directory.
- Escalation is a single stage. There is no second stage, no email escalation,
  and no per-stage SLA inside an approval chain.

---

# What's New in Access Approval Tool v1.23.1

A new-tester install on a clean Apple Silicon Mac, following the README word
for word, found the two things this release fixes.

### Fixes in this release

- **A first run from the README crash-looped.** Both env-file templates
  shipped the tenant block uncommented with a placeholder hostname. A new
  install which followed "use the template" therefore told the application it
  had a tenant; the callout-authentication guard found no credentials and
  refused startup, on a loop under `--restart unless-stopped`. The templates
  now ship the tenant block commented, with the reason beside it; the README's
  quick start says to leave it so until there is a tenant; the refusal message
  itself names the third way out (*no tenant yet? remove
  `OMNISSA_BOOTSTRAP_URL`*); Help and the guides say the same.

### Changed

- **The image is published for `linux/arm64` as well as `linux/amd64`.** The
  amd64-only image ran on Apple Silicon under emulation with a platform
  warning. Each architecture is now built natively on a runner of its own kind
  and merged into one multi-platform manifest per tag; the updater's digest
  check compares the index digest and is unaffected.
- **`latest` means the newest release.** It used to be re-pointed by every
  merge to `main`, so a first-time install from `:latest` could land on an
  unreleased build. It now moves only when a `v*` tag is published; a push to
  `main` publishes the commit sha and nothing else. This is the first release
  under this rule.

### Known Issues

- The updater needs systemd. A host without it needs its own watcher for the
  two-file contract in the control directory.
- Escalation is a single stage. There is no second stage, no email escalation,
  and no per-stage SLA inside an approval chain.

---

# What's New in Access Approval Tool v1.23.0

### Key Capabilities in this release

- **The login-page notice is configurable.** The legal & non-production
  disclaimer at the foot of the login page can be replaced with an operator's
  own notice: `OMNISSA_UI_LOGIN_NOTICE` under `OMNISSA_UI_LOGIN_NOTICE_TITLE`
  (default *Notice*), rendered as plain text in a neutral style, a literal
  `\n` as a line break. Or it can be removed with
  `OMNISSA_UI_DISCLAIMER_DISABLED=true`, which shows nothing there and wins if
  both are set. One rule on the server decides, so the page and the
  documentation cannot disagree, and the startup log records the choice: a
  disabled disclaimer is a warning, and a custom notice which the disable flag
  renders moot is a warning naming it. The Help page, README and these
  documents keep the legal text in their own right.

### Documentation

- **The update feature is pictured.** Eight figures from a seeded instance
  show the Dashboard with a release detected, the approve dialog, a rollback
  below the security floor with its typed confirmation, the applying and
  unanswered notices, the host's verdict, and the audit rows. They are in the
  deployment, configuration and troubleshooting guides, the README, this
  documentation (§2.19) and the blog post.

### Known Issues

- The updater needs systemd. A host without it needs its own watcher for the
  two-file contract in the control directory.
- Escalation is a single stage. There is no second stage, no email escalation,
  and no per-stage SLA inside an approval chain.

---

# What's New in Access Approval Tool v1.22.1

An adversarial review of 1.22.0's update feature produced twenty-eight fixes.
It covered code, host scripts and documentation, by three independent
reviewers plus a hands-on pass. None changes what the feature is; several
change whether it can be trusted.

### Fixes in this release

- **A confirmed rollback below the floor was refused by the host anyway.** The
  console asked for the version to be typed, then the updater refused the
  request unless its unit had been hand-edited. The confirmation now travels
  with the request and the host honors exactly this confirmation; a request
  without it (dropped in by hand) is still refused.
- **A second approval made while the host was working was silently deleted.**
  The request is now consumed the moment a run starts (the Dashboard shows
  *the host is applying it now*), a second approval is refused while one is
  pending or applying, and a request nobody has picked up in ten minutes may
  be replaced, so a missing updater cannot lock the console out.
- **The update check could still take the console down.** A registry error
  longer than the status row's column failed the save outside the fail-soft
  guard: the button returned 500, the scheduler failed identically forever,
  and the Dashboard kept a green, stale *up to date*. An empty tag list wiped
  every known version, with every rollback refused until the registry
  recovered. Two checks could race on the singleton row and re-announce a
  version. All three closed: truncated and guarded, previous list kept, one
  check at a time.
- **The registry answer was read without a cap**, redirects were followed
  with the token, pagination was ignored, and a malformed repository name
  produced confusing failures. Now: a 1 MB limit, redirects refused,
  `Link: rel="next"` followed, `owner/name` validated with a warning and a
  fallback.
- **A bad `OMNISSA_UPDATE_CHECK_INTERVAL` stopped the application from
  starting.** It falls back to `P1D` with a warning; anything under `PT5M` is
  raised to `PT5M`.
- **The updater's rollback could report a clean revert over an outage**, its
  rollback target was whatever the compose file said rather than the last
  version the host had *proved*, its pin rewrite used a line number captured
  minutes earlier, its health probe fell back to loopback, and a rollback whose
  re-pull failed left the container down. Each fixed: `rollback-failed` is its
  own verdict, `last-known-good` is the target, the pin is rewritten by pattern,
  the probe fails fast, the recreate runs from the local image.
- **`deploy.sh 1.99.0` rewrote the pin before finding out the version does not
  exist.** It proves the manifest first, and writes the same verdict the
  updater does, so a hand deploy clears a stale *rolled back* on the Dashboard.
- **Nothing consumed an approval on a host which was not the ZimaCube.** The
  mount was there, the console approved, and the request was never read.
  `deploy/updater/install.sh` installs the same updater on any systemd host;
  the Dashboard says *nothing has picked it up* after ten minutes either way.
- **Dashboard:** the pending notice no longer hides the controls; the host's
  verdict can be dismissed by an administrator (audited); turning the daily
  check off hides only the detection, never a pending request or a rollback;
  an approval whose request could not be written leaves a compensating
  `update-approval-failed` audit row.
- No more moving `major.minor` image tag; the updater and `deploy.sh` share a
  lock; no host-wide `docker image prune`; the seven `OMNISSA_UPDATE_*`
  settings are in both `.env.example` files; Troubleshooting gains *A
  deployment was refused, failed, or rolled back*.

### Known Issues

- The updater needs systemd. A host without it needs its own watcher for the
  two-file contract in the control directory.
- Escalation is a single stage. There is no second stage, no email escalation,
  and no per-stage SLA inside an approval chain.

---

# What's New in Access Approval Tool v1.22.0

### Key Capabilities in this release

- **The tool knows when a newer release exists.** It polls its own container
  registry once a day and shows the answer on the Dashboard: *Update available*
  with both versions (1.23.0, running 1.22.0), or *You're up to date* with when it last
  checked. Administrators also get a **Check now** button. ZimaOS has no
  "check for updates" for an externally-managed container, so this is the only
  place a newer release can appear. The check runs on its own scheduler thread
  (a hanging registry must not stall JIT expiry), compares versions
  numerically (the registry's own tag order puts `1.9.5` above `1.21.1`), asks
  for a 1000-tag page (`tags/list` truncates at 100 without saying so), and
  fails soft: an outage shows as *last check failed* with the previous answer
  still visible. A new version can also be announced once to the chat channel
  and by e-mail, each opt-in.
- **An administrator approves a deployment; the host applies it.** Any
  published version can be chosen: the newest, or an older one to roll back.
  The tool validates the target against what the registry actually listed,
  writes an `update-approved` audit event *first* through a path which does
  not swallow persistence failures, and then writes a one-line request to a
  dedicated `/app/control` mount. This is everything the application does. A
  host-side updater (a systemd path unit and `update.sh`, installed by
  `deploy.sh`) resolves the compose file which owns the container from the
  container's own labels, pins it to the exact version, pulls, recreates, and
  **proves the result two ways**: the running image digest equals the
  registry's for the tag, and `/actuator/info` reports the target. Liveness
  cannot prove this, because it is `UP` on any version. Any failure restores
  the previous pin, and the Dashboard shows the verdict: a green line after a
  verified deploy, a red box with the reason after a rollback. The container
  is never given the Docker socket.
- **A rollback floor at 1.19.5.** Below it the picker refuses until the
  version is typed again, and the refusal names what the rollback reopens:
  unauthenticated callout ingest, the exempt `OPTIONS` probe, the fail-open
  Slack approver map. Between 1.19.5 and 1.19.8 it warns instead: callouts are
  refused with 401 there, a break rather than a hole. The floor is a constant,
  not a setting, and the host refuses to be driven below it by anything other
  than the console's confirmed request.
- **The image is pinned to the immutable full version.** A moving
  `major.minor` pin let any pull (a CasaOS tile click, a settings save)
  upgrade the container with nobody approving. This path is closed: a bare
  `docker compose pull` now changes nothing, and `deploy.sh <version>` is the
  manual way to move.
- **`/actuator/info`** is exposed unauthenticated with the build version, so a
  deploy can be verified against what actually came up.

### Fixes

- **Version tags are published once, from a `v*` git tag.** CI used to
  re-publish the pom version on every push to `main`, so an "immutable" tag
  such as `1.21.1` moved onto different content with every merge, and pinning
  to it pinned nothing.

### Removed

- **The Watchtower profile.** It needed the Docker socket inside a container
  and upgraded on its own schedule with nobody approving. Those are the two
  objections the updater exists to answer. The `autoupdate` profile and its
  label are gone.

> **Upgrade note.** Three things, all on the host:
>
> 1. **Add the `/app/control` mount** to the compose file which owns the
>    container (on a CasaOS-adopted install, its copy; edit it in the YAML
>    tab). Without it the console refuses to approve and says why.
> 2. **Pin the image to the full version**, e.g. `:1.22.0`, not `:1.22` or
>    `:latest`.
> 3. **Re-run `deploy.sh`** on the ZimaCube to install the updater units; the
>    first move *to* 1.22.0 is made from the host (`deploy.sh 1.22.0`), since an
>    older console has no Approve button yet.
>
> New settings, all optional: `OMNISSA_UPDATE_CHECK_ENABLED`,
> `OMNISSA_UPDATE_CHECK_INTERVAL`, `OMNISSA_UPDATE_REGISTRY_REPO`,
> `OMNISSA_UPDATE_NOTIFY_WEBHOOK`, `OMNISSA_UPDATE_NOTIFY_EMAIL`,
> `OMNISSA_UPDATE_NOTIFY_EMAIL_TO`, `OMNISSA_UPDATE_CONTROL_DIR`.

### Known Issues

- The updater is packaged for the ZimaCube (a systemd path unit). Another
  Docker host needs its own watcher; the contract is two files in the control
  directory (`update-requested` in, `update-result` out), and `update.sh`
  itself runs anywhere with `docker compose`, `curl` and `sh`.
- A rollback target older than 1.22.0 cannot report its version (`/actuator/info`
  did not exist), so the updater accepts such a target on the digest check
  alone.
- Escalation is a single stage. There is no second stage, no email escalation,
  and no per-stage SLA inside an approval chain.

---

# What's New in Access Approval Tool v1.21.1

### Fixes in this release

- **Two pages described an approval chain stage wrongly.** The Chains page and
  the Help page both said a stage requires *"either a role or an Access
  group"*. Named-person stages shipped in 1.21.0, so the sentence was wrong
  from the moment it was published, and wrong in the two places somebody looks
  to find out what a stage can be. Both now say a stage requires anyone
  holding a role, anyone in a specific Access group, or one named person.

### Documentation

- **The v1.21 interface is now actually pictured.** Ownership, escalation and
  the chain stage editor shipped without a single figure between them; the
  Ownership and Escalation section had none at all and now has four. The Help
  contents list had been showing 19 entries where there are 21, and the Chains
  figure predated named-person stages. Every capture comes from a locally
  seeded instance carrying fabricated data, so nothing is masked and each
  state shown (a claimed request, an escalated one, a chain part-way through)
  is a state the tool genuinely produced rather than a mock-up.
- **The published audit figure had grown a black band across its lower
  quarter**, because the build crops the capture to a fixed height chosen when
  the source was twice as tall, and Pillow pads a crop which overruns the
  image instead of clipping it.

**Upgrading:** no configuration change, no schema change. Pull `1.21` or
`v1.21.1` and recreate.

---

# What's New in Access Approval Tool v1.21.0

### Key Capabilities in this release

- **Ownership: claim, assign, release.** An approver can take visible
  ownership of a pending request, hand it to a named approver, or release it
  back to the pool. **Ownership is advisory and never authorization:** any
  approver can decide any request no matter who holds it, because a claim able
  to block a decision would make a request undecidable the moment its owner
  went on leave. Claiming does not steal somebody else's claim, but any
  approver may release any claim, so a request is never welded to somebody who
  has left. The Assign picker resolves live from the Access groups already
  mapped to the Approver and Admin roles, so there is no second approver list
  to maintain.
- **Escalation.** Configured on an expiry rule, so one rule reads *"nudge
  after 4 hours, then auto-reject after 3 days"*. A request pending past the
  threshold notifies the chat channel **and** pushes a Hub Notification to the
  approvers themselves, honoring the rule's own application-name pattern and
  group. **Escalate now** skips the remaining timer, the only way to confirm a
  rule is wired up correctly without waiting, and is audited as the
  administrator rather than as the timer. An unactioned claim is
  auto-released, because an abandoned claim reads as "handled" to everyone
  else, which is a worse signal than no claim at all.
- **Approval chain stages can name one individual**, alongside a role or an
  Access group. Matched against the acting session's own identity, so unlike a
  group stage it also works for local accounts.

### Fixes

- **Saving a chain's stages worked once and failed every time after.** The
  delete behind the rewrite needed a transaction and did not have one, so the
  outcome depended entirely on whether there was anything to delete: the first
  save found no existing stages and appeared to work, while every save after
  it returned *Internal Server Error*. Deleting a chain which had stages
  failed the same way, having only ever been exercised on empty chains.
- **The Chains editor gave no feedback.** Unsaved edits, a successful save and
  a failed save were indistinguishable: all three looked like nothing
  happening.
- **Five audit actions rendered gray** for want of a registered style, three
  from this release and two which 1.20.0 added to the backend without adding
  to the interface.

### Known Issues

- Escalation is a single stage. There is no second stage, no email escalation,
  and no per-stage SLA inside an approval chain.
- A named-person chain stage becomes undecidable if the named person leaves or
  changes how they sign in. Administrators can always decide any stage, which
  is what stops this being a dead end.

---

# What's New in Access Approval Tool v1.20.0

### Key Capabilities in this release

- **Multi-stage approval chains.** A chain requires sequential approval by
  different stages, matched by application-name pattern and/or Access group,
  before a request reaches Omnissa Access, instead of any one approver
  deciding it outright. Each stage requires either anyone holding a role or
  anyone in a specific Access group. Approving a non-final stage never
  contacts Access; the request stays pending and advances to the next stage.
  Rejecting at any stage rejects the whole request immediately. Administrators
  may always decide any stage, the same break-glass precedent used elsewhere
  in the tool, so a chain whose stage requirement can no longer be satisfied
  is never a dead end. Managed on the new **Chains** page. A chain-matched
  request is exempt from Auto-Approval Rules.
- **Hub Notifications**, as an additional notify-only delivery channel.
  Whoever is eligible for a chain's current stage is pushed a notification
  when a request enters a chain and after every stage advance, if the tenant
  has Hub Notifications enabled. It never carries an action button. Every
  decision still happens by signing in to the tool, the same reasoning which
  keeps Slack/Teams approvals as deep links rather than inline callbacks.

### Fixes

- **Changing a local account's roles always failed with a 500.** The code path
  which replaced an account's role list handed the database layer an immutable
  list; saving then tried to clear it in place and threw. This was
  deterministic: every attempt to change a local account's roles failed,
  silently, since local account management shipped, because nothing exercised
  the endpoint through its real save path before.

### Known Issues

- A chain stage has no independent timeout or escalation. A stuck stage is
  covered only by the whole-request expiry auto-rule, same as an unstaged
  request.
- A chain stage can require a role or an Access group, not one specific named
  individual. **Resolved in 1.21.0.**

---

# What's New in Access Approval Tool v1.19.12

### Key Capabilities in this release

None. Documentation accuracy only.

### Fixes

- **The in-app Help now says how to configure the callout credentials so they
  actually take effect.** The previous text named the two variables and said
  they were required, but omitted the step which matters most: pressing
  **Save** in the Access approvals settings afterwards, even when nothing on
  the screen changed. Access decides whether an endpoint requires
  authentication by probing it, and only re-decides when those settings are
  saved; following the old instructions exactly reproduced the failure the
  1.19.5–1.19.11 series spent its length diagnosing.
- Help also now records the two Access behaviors which make the log readable:
  credentials are never sent up front, so a single unauthenticated attempt is
  the normal first half of the exchange rather than a fault; and each callout
  is delivered from more than one node, so the same request arriving twice is
  expected and the second copy is discarded.

### Known Issues

- None outstanding for this release.

---

# What's New in Access Approval Tool v1.19.11

### Key Capabilities in this release

None. The last correction in a sequence which made callout authentication
actually work.

### Fixes

- **A challenge was being logged as a failure.** Omnissa Access does not send
  credentials up front. Every callout begins with an unauthenticated attempt,
  collects the `401`, and is retried with credentials, often from a different
  address, because Access delivers from several nodes. The bare first attempt
  is half of a working handshake, and it was being reported as *"its approvals
  settings have no credentials saved"*: false on a correctly configured
  tenant, emitted on every callout, and forwarded to syslog. It was also the
  direct cause of hours spent investigating the reverse proxy, HTTP Digest and
  console field limits, none of which were ever the problem.

  The warning is now earned rather than assumed: credentials presented and
  wrong, nothing having ever authenticated, or challenges going unanswered
  repeatedly. A misconfigured install still warns on its very first request.

### Known Issues

- None outstanding for this release.

---

# What's New in Access Approval Tool v1.19.10

### Key Capabilities in this release

None.

### Fixes

- **A duplicate callout took the whole request out.** Access delivers each
  callout from more than one node: two `POST`s carrying the same request id
  arrived 25ms apart from different addresses and both were stored. The lookup
  by request id expected a single row, so two rows made it throw, and all
  sixteen places using it began returning errors. The request could not be
  opened, decided, swept or pulled, and the queue showed two rows which both
  said *"Request not found"*.

  Ingest is now idempotent: a callout whose request id is already stored is
  acknowledged and discarded. Lookups also tolerate duplicates already in the
  database, so an install which already had one recovers on upgrade rather
  than needing the database edited by hand.

  **This defect was created by fixing another one.** While callout
  authentication was broken, one delivery leg was always rejected, so only one
  copy ever reached the database: a failing handshake was accidentally
  de-duplicating the queue. Making authentication work removed the accident
  and exposed the real defect underneath.

### Known Issues

- Rows duplicated *before* this release cannot be decided individually, because
  every path resolves by request id and reaches the earliest row. Delete the
  extra row instead; the decision on the remaining one is what Access receives.

---

# What's New in Access Approval Tool v1.19.9

### Key Capabilities in this release

- **Callout authentication works.** This is the release where Basic
  authentication on the inbound endpoint actually engages.

### Fixes

- **The `OPTIONS` exemption was why authentication never engaged.** Access
  decides whether an endpoint needs credentials by probing it with `OPTIONS`,
  and only re-decides when its approvals settings are saved. The probe was
  exempt from authentication so the settings could be saved at all. This told
  Access no credentials were needed, and every callout then arrived bare while
  the tenant held a perfectly good username and password.

  Observed rather than reasoned about: with the probe exempt, callouts arrived
  unauthenticated indefinitely, with correct credentials on both sides and
  every network hop proven to carry them. Challenging the probe and re-saving
  the settings produced an authenticated probe within seconds and an accepted
  callout immediately after. The exemption was never necessary, because Access
  answers the challenge.

### Known Issues

- **After setting the credentials you must press Save in the Access approvals
  settings.** This save is what makes Access re-probe and learn they are
  required. Without it, Access keeps posting unauthenticated whatever either
  side is configured with.

---

# What's New in Access Approval Tool v1.19.8

### Key Capabilities in this release

None. A diagnostic step on the way to 1.19.9.

### Fixes

- Added a switch to challenge the `OPTIONS` probe rather than exempt it, to test
  whether the exemption was preventing authentication. It was. The switch became
  the default in 1.19.9.

### Known Issues

- Superseded by 1.19.9, where challenging the probe is the shipped behavior.

---

# What's New in Access Approval Tool v1.19.7

### Key Capabilities in this release

None.

### Fixes

- **A rejected callout now lists what the caller actually sent**: every header
  name, any query parameter names, the content type, and the length of
  anything credential-shaped. Names and lengths only; no value is ever logged,
  because these lines ship to syslog.

  The previous message answered *"were the Basic credentials correct"*, which
  assumes the caller uses the `Authorization` header at all. Access holds a
  username and password for this callout and was sending neither there, so
  "sends its credentials under another name" and "sends no credentials" looked
  identical, and the log stated the second as established fact.

### Known Issues

- None outstanding for this release.

---

# What's New in Access Approval Tool v1.19.6

### Key Capabilities in this release

None.

### Fixes

- **Four places still described callout authentication as optional**, after
  1.19.5 made it mandatory on a tenant-configured install. The worst was the
  **in-app Help page**, which told operators the Username and Password fields
  in the Access console were only needed if Basic authentication was enabled.
  This advice contradicted an application refusing to start without them.
- The Help page also now records a further fact: **Access does not verify the
  credentials when you save them**, so a mismatch is not caught at the
  console. It surfaces later as callouts rejected and requests never reaching
  the queue.

### Known Issues

- None outstanding for this release.

---

# What's New in Access Approval Tool v1.19.5

### Key Capabilities in this release

None. Three corrective changes to the security of the one endpoint facing the
internet.

### Fixes

- **The address used for rate limiting could be chosen by the caller.** Rate
  limits and the login throttle keyed on the *first* `X-Forwarded-For` entry.
  Proxies **append** to this header, so the leftmost value is written by
  whoever sent the request. Varying it produced a fresh bucket each time. This
  bypassed the callout rate limit, and it bypassed the brute-force throttle
  protecting the break-glass local admin password, which is the credential
  kept for when Omnissa Access is unavailable. Addresses are now counted from
  the right, under `OMNISSA_SECURITY_TRUSTED_PROXY_HOPS`.
- **The obvious fix would not have worked.** Falling back to the socket
  address looks correct and is not:
  `server.forward-headers-strategy=framework` has Spring rewrite the remote
  address from the same first entry, then strip the header. The peer is now
  captured before any filter runs.
- **The callout endpoint accepted anonymous requests by default.** Basic
  authentication existed but was blank out of the box, so the configuration
  everyone ran was the open one. A request placed by anyone who found the URL is
  indistinguishable from a real one in the queue, and approving it grants a real
  entitlement.

### Known Issues

- On a tenant-configured install this release **will not start** without
  either `OMNISSA_API_USERNAME` / `OMNISSA_API_PASSWORD` or
  `OMNISSA_API_ALLOW_UNAUTHENTICATED=true`. Set one before upgrading. The
  credentials must also be entered in the Access console under **Settings >
  Approvals**, or callouts are rejected and requests stop arriving.
- Behind a reverse proxy with the default
  `OMNISSA_SECURITY_TRUSTED_PROXY_HOPS=0`, every request keys to the proxy's
  own address, so rate limits and login throttling are shared rather than
  per-caller. Set the hop count to restore per-caller behavior; the first
  forwarded request is logged with the chain to count.

---

# What's New in Access Approval Tool v1.19.4

### Key Capabilities in this release

None. A single corrective change.

### Fixes

- **SMTP operations are now bounded.** Mail is sent synchronously and no
  timeouts were configured; Jakarta Mail defaults connect, read and write to
  **infinite**. A relay which silently drops packets rather than refusing the
  connection (what a firewalled port 25 does) held the sending thread until
  the process restarted. All three are now 10 seconds.

  The affected thread belongs to the request which made a decision, so the
  visible damage was one stuck response. It is worth fixing now because every
  scheduled job shares a single thread: the same hang reached from a
  background sweep would also stop time-bound access from expiring, silently,
  while every health check stayed green.

### Known Issues

- None outstanding for this release.
- The limitations listed under **Current Known Limitations** below apply.

---

# What's New in Access Approval Tool v1.19.3

### Key Capabilities in this release

- **Expiry rules can be scoped.** They accept the same optional
  application-name pattern and group as a match rule, so *"reject stale
  Finance requests after 3 days"* is now expressible. Leaving both blank, the
  usual case, still expires every stale request.

### Fixes

- **Expiry rules ignored their own criteria.** The sweep selected requests by
  age alone, so a rule naming an application rejected *every* pending request
  past its age, whatever the application. The criteria are now applied, and
  the rule form finally exposes the fields. It previously discarded them,
  which is why the problem went unnoticed.

  The obvious correction would have been worse than the fault: the
  arrival-path matcher treats a rule with no criteria as matching *nothing*,
  and a rule with no criteria is the ordinary expiry rule. Reusing it would
  have stopped auto-rejection everywhere while every rule stayed enabled and
  every health check stayed green.

### Known Issues

- None outstanding for this release.
- The limitations listed under **Current Known Limitations** below apply.

> **Upgrade note: check any expiry rule which names an application or group.**
> Such a rule was rejecting far more than it said. It now rejects only what it
> names, so requests it was previously clearing will begin to accumulate. On
> the first sweep after upgrade each affected rule is logged at WARN. Rules
> with no criteria, the usual case, are unaffected.

---

# What's New in Access Approval Tool v1.19.2

### Key Capabilities in this release

None. Both changes remove a class of failure rather than add behavior.

### Fixes

- **The SPA is served as a fallback rather than from a list of routes.**
  Client routes were declared twice, once in the backend forwarder and once in
  the router, so adding a page to one and not the other produced a route which
  worked in-app and 404'd on refresh or a direct link. 1.19.1 fixed the
  `/users` instance but left the duplication, which had **already drifted
  again**: the backend forwarded a `/settings/**` which the router does not
  define. The backend now recognizes "nothing else claimed this request"
  rather than enumerating pages, so `/api/**`, `/actuator/**`, `/oauth2/**`,
  `/logout`, `/assets/**` and `/error` are excluded by construction instead of
  by list. A path whose last segment contains a `.` still 404s, so a missing
  asset fails loudly rather than returning HTML.

  This mattered beyond refresh: Slack and Teams buttons are deep links of the
  form `/requests/{id}?action=approve`.
- **Paged API responses are declared instead of inferred.** Two endpoints
  returned Spring Data's internal page type directly, making its JSON an
  accidental public contract, one the framework warns about on every response.
  The shape is now an explicit type. **The wire format is unchanged, field for
  field**, captured from the running endpoints before the change and confirmed
  after.
- **A first-run install could not start.** The configuration reference
  documented a blank client-id as the way to disable OAuth sign-in, shipped a
  blank value as the default, and then refused to boot. The claim was
  unachievable as written: a placeholder with an empty default still *defines*
  the property, so the framework saw an invalid registration. The properties
  are now contributed only when a client-id is present, so the documented
  behavior and the actual behavior agree. Mail is optional in the same way: a
  missing SMTP host no longer prevents start-up.
- **The reverse-proxy guidance was wrong and has been corrected.** An earlier
  draft of the deployment guide recommended widening the gateway pattern to
  `(/.*)`. This treats the application as the only control. The guide now
  publishes an explicit allow-list, and a build-time check verifies it against
  the routes the application declares.

### Known Issues

- None outstanding for this release. The two startup defects found while
  building it are **fixed in this release**, listed under Fixes above: a blank
  OAuth client-id preventing start-up despite being the documented way to run
  local-only, and a missing `spring.mail.host` doing the same.
- The limitations listed under **Current Known Limitations** below apply.

> **Upgrade note: check your reverse proxy.** The server no longer enforces a
> route list, so a default-deny proxy pattern is now the only place valid
> paths are enumerated. Two entries need attention: add **`/users(/.*)?`**,
> which was missing and makes the Users page 404 on refresh or from a direct
> link, and remove **`/settings(/.*)?`**, which matches a route the
> application does not have. The deployment guide publishes the current valid
> path set, and a build-time check now verifies it against the routes the
> application actually declares, so the pattern cannot silently fall behind.

---

# What's New in Access Approval Tool v1.19.1

### Key Capabilities in this release

This is a corrective release. It adds no new capability; both changes remove
failure modes introduced by the role work in 1.16.1.

### Fixes

- **ERROR-level log noise on an expected condition.** Spring Security
  authorizes *every* dispatch type, not only the original request.
  `/api/approvals/stream` is a Server-Sent Events emitter, so its response is
  committed the moment streaming begins. When the **ASYNC** dispatch was
  re-authorized and denied, Spring Security could not write a 403 into an open
  stream and the wrapped failure reached Tomcat as an `ERROR`. `FORWARD` and
  `ERROR` dispatches were already exempted for exactly this reason; `ASYNC`
  was missed, and only became reachable once role rules replaced
  `anyRequest().authenticated()`. Reproduced and confirmed fixed: an open
  queue tab plus a sign-out elsewhere previously produced a burst of errors at
  the same millisecond, one per open emitter.
- **The Users page returned 404 on refresh or a direct link.** `SpaController`
  forwards a hand-listed set of client routes to the single-page shell, and
  `/users` had been added to the router without being added there. The page
  worked when navigated to in-app and failed on reload, the same shape of
  failure which chat deep links depend on not happening.

### Known Issues

- **The route list was still duplicated** between the backend forwarder and
  the client router; 1.19.1 only made the two cross-reference each other.
  **Resolved in 1.19.2.**
- **Paged API responses were not wrapped in an explicit type**, so pagination
  metadata was inferred by callers rather than declared. **Resolved in
  1.19.2.**
- The limitations listed under **Current Known Limitations** below apply.

---

# What's New in Access Approval Tool v1.19.0

### Key Capabilities in this release

- **Sign-in throttling on the local login form.** Previously the only
  credential-accepting endpoint with no rate limiting of any kind, so the
  break-glass admin password could be guessed at full LAN speed. Three free
  attempts, then a doubling delay capped so a request thread is never held
  long; an address making sustained attempts is refused with HTTP 429. Counters
  expire on their own and clear on success.

  **There is deliberately no account lockout.** Locking an account after N
  failures would let anyone able to reach the login page disable the one
  credential kept for emergencies, precisely when Omnissa Access is
  unavailable and local sign-in is the only way in. The per-address counter
  may refuse; the **per-username counter only ever delays**, because it is
  shared with the account's real owner and an attacker distributed across many
  addresses could otherwise lock them out. The delay applies to correct
  attempts too, or response timing would reveal a valid password.
- **Configurable password policy:** `OMNISSA_PASSWORD_MIN_LENGTH`,
  `_MIN_DISTINCT`, `_BLOCK_USERNAME`, `_BLOCKLIST_FILE`, and opt-in
  `_REQUIRE_MIXED_CASE` / `_REQUIRE_DIGIT` / `_REQUIRE_SYMBOL`.

  **Upgrade note:** minimum length is **clamped to a floor of 8** with a
  warning. Configuration may tighten the policy, never remove it, because
  otherwise `min-length=1` would silently make the break-glass credential
  worthless.

### Fixes

- The bundled weak-password list was re-scoped to target **long-but-weak**
  values rather than acting as a general corpus. Of the 10,000 most common
  passwords **only 10 reach twelve characters** (the length rule alone rejects
  the other 9,990), so bundling a common-password list would add weight while
  implying protection it does not give. The bundled list instead catches
  doubled words, keyboard walks and digit runs, which also defeat composition
  rules (`Passwordpassword1!` satisfies every character-class requirement).
- Composition rules are documented as **not recommended** (NIST SP 800-63B):
  people decorate rather than abandon a weak password, turning `password` into
  `Password1!`, exactly what a cracking toolchain generates first, while
  strong passphrases are rejected. They remain available for a compliance
  requirement.

### Known Issues

- ERROR-level log noise from the SSE stream on sign-out, and the `/users` 404
  on reload. **Both resolved in 1.19.1.**
- If `OMNISSA_PASSWORD_MIN_LENGTH` is lowered, the bundled blocklist is no
  longer sufficient on its own. Point `OMNISSA_PASSWORD_BLOCKLIST_FILE` at a
  real wordlist, at which point the full corpus is back in scope.

---

# What's New in Access Approval Tool v1.18.0

*Operability: knowing when something is wrong, and being able to get back in.*

### Key Capabilities in this release

- **Dependency health API** for external monitoring, separating *"this
  container is down"* from *"something it depends on is unhealthy"*.
  `GET /api/health/deps` is public and returns an aggregate word only: no
  tenant name, no error strings, no counts. `GET /api/health/dependencies` is
  authenticated and returns per-component detail. Checks Omnissa Access
  reachability, scheduler liveness, approval drift and webhook delivery.

  **Upgrade note:** `/actuator/health` is unchanged and remains **liveness
  only**. Docker, `deploy.sh`, CasaOS and the UAG all consume it, and CasaOS
  *recreates the container* when it fails, so a third-party outage must never
  reach it. Point dependency monitoring at the new endpoints, not at
  `/actuator/health`.
- **Scheduler liveness check:** the one failure with no other symptom. Every
  scheduled job shares a single-threaded scheduler, so if the JIT sweeps
  wedge, time-bound access silently never expires while the container, the UI
  and every other check stay green.
- **Approval drift detection:** requests Omnissa Access is holding but the
  queue has no pending record of. Those requesters wait indefinitely and the
  app never provisions, with nothing to indicate why. The queue shows a
  banner, and **Pull from Access** recovers them.
- **Local account management:** add, reset password, enable/disable, change
  roles and delete, all audited, plus **self-service password change** in the
  top bar for any locally signed-in account.
- **Password policy:** twelve characters minimum, rejecting repeated
  characters, well-known passwords, plain sequences, and anything containing
  the username.
- **The last enabled local administrator cannot be disabled, deleted or
  demoted.** An Access user holding Admin through a group does not satisfy the
  guard. The situations break-glass exists for are exactly those where Access
  sign-in is unavailable.

### Fixes

- **`OmnissaRestClient` had no connect or read timeout**, so a hung tenant
  pinned the calling thread indefinitely. Tolerable at one call per dashboard
  load; fatal once polled every minute, where hung probes accumulate until the
  pool starves. The monitoring would have caused the outage it exists to
  detect. Now 5s/5s.
- **Deleting a pending request is refused** (HTTP 409). Omnissa Access holds
  an approval open until it receives a decision, so deleting the local record
  left the requester waiting permanently on a decision which could never be
  given. Five requests sat stuck this way and presented as an Access
  provisioning fault. Decline it first; deleting a decided record is
  unchanged.
- **Account creation accepted a 4-character password** while password *change*
  required twelve, so a weak password could be set at creation and then not be
  replaceable with an equally weak one.
- The connectivity probe is now shared between the dashboard tile and health,
  rather than each polling the tenant independently.
- `troubleshooting.md` corrected: *"Health endpoint shows DOWN"* claimed
  `/actuator/health` aggregates component health including mail; it is
  liveness-only and mail health has long been disabled.

### Known Issues

- **`OMNISSA_BOOTSTRAP_ADMIN_PASSWORD` cannot rotate a password.** The
  bootstrap runs only when the user table is empty, so changing it on an
  existing install does nothing, silently. Use **Reset password** on the Users
  page. Documented in this release; behavior unchanged by design.
- **The local login form had no rate limiting**, so the break-glass password
  could be guessed at full speed. **Resolved in 1.19.0.**
- A healthy `notifications` status means the endpoint **accepted** the
  request. It does not mean the message arrived: Power Automate returns
  `202 Accepted`.

---

# What's New in Access Approval Tool v1.16.1

*Access governance: the tool now decides **who may act**, not just what happens.*

### Key Capabilities in this release

- **Role-based access control**, resolved from **Omnissa Access group
  membership**: `ADMIN`, `APPROVER`, `VIEWER`, `AUDITOR`. Configure with
  `OMNISSA_ROLE_MAP` as `<groupId>:<ROLE>` pairs; `GET /api/auth/claims` shows
  your tenant's group ids paired with their names.

  Matched on **ids, not names**, so renaming a group in Access cannot silently
  drop everyone to Viewer. Viewer is a **fallback, not a floor**: with no map
  configured every user is a Viewer, so enabling the map is the deliberate act
  which grants privilege.

  **Upgrade note:** requires the **`group`** scope on the OIDC client. Without
  it Access emits no group claim at all and every user silently becomes a
  Viewer.
- **Audit-trail CSV export.** The audit tab's export previously downloaded the
  *request* table, a different dataset, so the trail itself had no export at
  all. Bulk export is gated separately from reading: a Viewer may read the
  record on screen but not take a copy of it.
- **The requester is recorded on every audit event.** The trail stored who
  *acted* but never who the access was *for*; combined with **Delete
  request**, this made the subject of an entry unrecoverable. 176 historical
  events were backfilled, and the count of those which could not be recovered
  is logged rather than left blank.
- **Decisions state their consequence** in Slack and Teams: *permanent
  access*, *5 minutes, then requestable again*, *1 hour, then gone for good*,
  *temporary: the user may request again*, *permanent: the user is blocked
  from re-requesting*.
- **Warning when Auditor is combined with another role.** Auditor is the only
  restrictive role, so pairing it with any other silently defeats it; alongside
  Admin or Approver it is also a separation-of-duties conflict. Reported at
  sign-in rather than corrected.
- **Slack approvals became deep links**, matching Teams.

  **Upgrade note:** this removes `POST /api/slack/interactions` (an
  internet-facing unauthenticated endpoint), its signing secret and replay
  window, and `SLACK_APPROVER_MAP`. `SLACK_ACTIONABLE` now requires
  `APP_BASE_URL`. Setup drops from six steps to four.

  Decisions previously happened inside an interaction callback where no
  signed-in user exists. A Slack signature proves the *workspace*, not the
  *person*, so authority came from a second source of truth which failed
  **open**: revoking someone in Access left their Slack buttons working.

### Fixes

- **Teams never received decision, expiry, revoke or reopen notifications.**
  Those payloads used Slack's bare `{"text": …}`, which the retired Office 365
  connector accepted but a Power Automate workflow silently drops. Only the
  new-request card worked, because it alone was built as a card. Two tests were
  asserting the broken shape.
- **Chat deep links lost their decision and their destination.** The review
  dialog opened with nothing selected, because the action parameter was
  cleared in the same render which opened it, and signing in discarded the
  saved destination, landing approvers on the dashboard. Approve and Reject
  were therefore no different from Open request, on both platforms.
- **The Auditor role granted nothing.** Viewer was added as a floor, so an
  auditor was also a viewer, and since Viewer already includes reading the
  audit trail, the role was a guaranteed no-op.
- **`GET /api/users` returned bcrypt password hashes**, and **`POST /api/users`
  accepted an `authorities` array**, letting any authenticated caller mint
  themselves an admin.
- **Delete request** was rendered for every role but is admin-only, so an
  approver clicking it received a 403.
- `/api/**` now returns a **JSON 401** instead of redirecting to the login
  page, and **403** returns JSON instead of framework HTML. An expired session
  previously looked like a successful empty response to the client.

### Known Issues

- **Role changes apply only at next sign-in.** Roles come from the token, which
  is a snapshot. By design; documented.
- **Channel membership is not authorization.** A chat message is posted to a
  channel, so every member of it can read the request details regardless of
  role, or of whether they have an account at all. Roles govern who may *act*,
  never who may *see*.
- ERROR-level log noise on the SSE stream, introduced here by replacing
  `anyRequest().authenticated()` with role rules. **Resolved in 1.19.1.**
- The local login form had no rate limiting. **Resolved in 1.19.0.**
- `OmnissaRestClient` had no timeouts. **Resolved in 1.18.0.**

---

# What's New in Access Approval Tool v1.9.5

### Key Capabilities in this release

- **`WEBUI_SCHEME` / `WEBUI_HOSTNAME` / `WEBUI_PORT`** in the ZimaCube compose
  environment point the CasaOS tile at the public URL instead of
  `http://<nas>:8081`.

  **Upgrade note:** CasaOS builds the link as `scheme://hostname:port_map/`
  and **always appends the port**, so all three must be set together. Worth
  setting: admin OAuth2 login only works on the registered redirect URI, and a
  plain-HTTP link is blocked as mixed content from an HTTPS dashboard. Left
  unset, behavior is unchanged.
- In-app Help gained condensed **six-step Slack** and **four-step Teams** setup
  walkthroughs, so chat approvals can be configured without leaving the app.

### Fixes

- **Clicking the app's tile in ZimaOS recreated the container instead of
  opening it.** Before opening an app, CasaOS probes it at
  `<scheme>://<hostname>:<port_map>/`; with the port published only on the LAN
  address, the probe resolved to `http://127.0.0.1:8081/` and was refused, so
  CasaOS concluded the app was down and fell into its start/repair path, a
  silent pull and re-create. Port 8081 is now published on loopback as well;
  network exposure and the LAN-only firewall rule are unchanged.
- `deploy.sh` wrote the compose environment file with a truncating redirect,
  so every run discarded the image-tag pin and the new tile settings, silently
  unpinning the image and reverting the CasaOS tile.
- **Corrected the CasaOS update guidance, which was wrong in both directions.**

### Known Issues

- **CasaOS "Check and then update" does not work for this container, and no
  image tag changes this.** ZimaOS resolves *"is an update available?"* by
  looking the app up in a CasaOS **AppStore**; an externally-managed Compose
  app is never found there, so the check reports "latest version" without ever
  contacting the registry. Verified against a live NAS with the container
  pinned to an older digest than the registry tag. **Resolved in 1.22.0**, not
  by fixing CasaOS, which cannot be fixed from here, but by replacing it: the
  console detects newer releases itself and an approved version is applied by
  a host-side updater. The button remains useless; it is also no longer
  needed.
- Teams received no decision, expiry, revoke or reopen notifications.
  **Resolved in 1.16.1.**

---

# What's New in Access Approval Tool v1.9.1

### Key Capabilities in this release

None. Corrective release.

### Fixes

- **Webhook posts were rejected with 401, so Teams notifications silently never
  arrived.** The HTTP client was given the URL as a string, which it treats as
  a URI *template* and re-encodes. A Power Automate workflow URL carries an
  already-encoded, signature-protected query, so `%2F` became `%252F` and the
  signature no longer matched. The URL is now passed as a URI. Applied to the
  Slack response post as well.

### Known Issues

- Teams received only the new-request card; decision, expiry, revoke and reopen
  notifications were still dropped for a different reason (payload shape).
  **Resolved in 1.16.1.**

---

# What's New in Access Approval Tool v1.9.0

### Key Capabilities in this release

- **Actionable Microsoft Teams approvals** (`TEAMS_ACTIONABLE`): new requests
  post an **Adaptive Card** through a Power Automate workflow, with buttons
  which open the request in the tool with the decision pre-selected.

  Buttons are deep links rather than callbacks: Office 365 connectors (which
  supported inline HTTP actions) are retired, and a Power Automate callback
  requires the **premium** HTTP connector. This also means no inbound endpoint,
  no shared secret, and approvers authenticate with the tool's own OIDC login.

  **Upgrade note:** requires `APP_BASE_URL`.

### Fixes

None recorded.

### Known Issues

- Webhook posts to Power Automate were rejected with 401 because of URL
  re-encoding. **Resolved in 1.9.1.**
- Only the new-request card reached Teams; all lifecycle notifications were
  dropped. **Resolved in 1.16.1.**
- Deep-link buttons did not carry their decision or destination through
  sign-in. **Resolved in 1.16.1.**

---

# What's New in Access Approval Tool v1.8.0

### Key Capabilities in this release

- **Revoke an active grant on demand**, without waiting for a TTL: *Revoke
  access* (the app returns to a requestable state after a short hold) or
  *Revoke and block* (the user stays excluded until an administrator lifts it).
  Both confirmation-gated.
- **Allow re-request** now also covers revoked-and-blocked requests, so a
  permanent revoke has a recovery path in the interface.

### Fixes

- The user's **Deployment Type** is now captured at grant time and written back
  on restore. A restore previously always forced *User-Activated*, silently
  converting an *Automatic* assignment.

### Known Issues

None recorded.

---

# What's New in Access Approval Tool v1.7.2

### Key Capabilities in this release

None. Corrective release.

### Fixes

- The Slack block button rendered as `Reject &amp; Block`, because Slack
  HTML-escapes the ampersand.
- The confirmation dialog showed literal asterisks, because a Slack confirm
  object does not render markup.

### Known Issues

None recorded.

---

# What's New in Access Approval Tool v1.7.1

### Key Capabilities in this release

- Slack **Reject and Block** button, a confirmation-gated permanent decline.

### Fixes

- Clicking a Slack button after the request had already been decided reported
  *"Omnissa Access is unreachable"*. The card is simply stale; it now says so
  plainly.

### Known Issues

- Slack button and confirm-dialog text rendered with escaped markup.
  **Resolved in 1.7.2.**

---

# What's New in Access Approval Tool v1.7.0

### Key Capabilities in this release

- **Permanent vs temporary decline.** A temporary decline (the default)
  rejects only the one request; a permanent decline excludes the user so the
  app does not reappear. New **Allow re-request** action reverses a block.
- **A permanent decline which cannot be enforced is not recorded as
  permanent.** An `access-block-failed` event is audited instead, so the trail
  never claims an exclusion Access did not accept.

### Fixes

None recorded.

### Known Issues

None recorded.

---

# What's New in Access Approval Tool v1.6.0

### Key Capabilities in this release

- **JIT lifecycle notifications:** `access.revoked` when a timed grant expires
  and `access.reopened` when the app becomes requestable again, so an approver
  who granted from chat learns it ended. Toggle with
  `WEBHOOK_NOTIFY_LIFECYCLE`.

### Fixes

None recorded.

### Known Issues

- On Teams, these lifecycle payloads used Slack's message shape and were
  silently dropped. **Resolved in 1.16.1.**

---

# What's New in Access Approval Tool v1.5.7

### Key Capabilities in this release

- **Actionable Slack approvals** (`SLACK_ACTIONABLE`): an interactive message
  with an access-duration menu and Approve/Reject buttons; the message updates
  in place with the outcome. The inbound endpoint verifies the **Slack
  signature** (HMAC-SHA256, five-minute replay window) before any state
  change, and requires the clicking user to appear in `SLACK_APPROVER_MAP`. A
  valid signature proves the workspace, not the clicker's right to approve.
- Decisions from every channel now run through a shared decision service, so a
  chat decision and an interface decision behave identically and carry a
  resolved approver identity.

### Fixes

None recorded.

### Known Issues

- **`SLACK_APPROVER_MAP` is a second source of truth for authority, and it
  fails open.** Revoking someone in Omnissa Access removes their web access
  immediately but leaves their Slack buttons working. **Resolved in 1.16.1** by
  replacing callbacks with deep links, which removed the map, the signing
  secret and the inbound endpoint entirely.

---

# What's New in Access Approval Tool v1.5.0

### Key Capabilities in this release

- **JIT / time-bound access.** Approve for five minutes to thirty days; access
  is automatically revoked at expiry, which genuinely deprovisions the app in
  Omnissa Access. Choose what happens afterwards: **re-requestable** (the app
  returns after a short hold) or **one-time** (it stays gone). Auto-approval
  rules can grant timed access.
- **Revocation works for group-provisioned and directly-assigned apps alike**,
  using a per-user **exclusion** which overrides group access without touching
  the group entitlement.
- **Delete request:** administrator cleanup for stale local records; two-step
  confirmation, fully audited, and never touches Omnissa Access.
- **Backup and restore** for the database and environment file: verified
  archives, retention, a manifest recording the running image digest, and a
  nightly timer.
- **Version-tagged container images** (moving `major.minor` plus the exact
  version).
- **An automated test suite enforced as a CI gate**, so a merge which breaks
  behavior fails before it reaches an image.

*Shipped as container image `v1.5.6`.*

### Fixes

- Decision delivery reported a false *"Could not reach Omnissa Access"* when
  the decision had in fact been delivered. The unused response body was parsed
  into a strict type and the failure was misclassified.
- SCIM `userName` lookups matched nobody because the filter was double-encoded.
- Notifications named the requester by a numeric id instead of their name or
  email, and chat decisions were audited as `system` rather than the real
  approver.

### Known Issues

- **Deleting a pending request orphaned the live approval in Access.** Access
  holds the approval open until it receives a decision, so the requester waited
  permanently. **Resolved in 1.18.0**, which refuses the deletion.
- A restore always forced *User-Activated*, converting *Automatic* assignments.
  **Resolved in 1.8.0.**

---

# What's New in Access Approval Tool v1.4.0

### Key Capabilities in this release

No functional change. Platform upgrade only.

- Backend: Spring Boot 3.5 to **4.1** (Spring Framework 7, Spring Security 7,
  Jakarta EE 11) and springdoc-openapi 2.8 to 3.0.
- Frontend: React 18 to **19**, Vite 5 to **8**, Tailwind CSS 3 to **4**,
  TypeScript 5 to **6**. Tailwind 4 moved to CSS-first configuration; the
  custom navy palette migrated to a CSS theme block with utility class names
  unchanged. The build's pinned Node version moved to 22 to satisfy Vite 8.

### Fixes

- Security 7 migration: the removed `AntPathRequestMatcher` was replaced with
  `PathPatternRequestMatcher` for the logout and authentication-entry-point
  matchers, and the TLS-redirect connector moved to its relocated factory
  class.

### Known Issues

None recorded. No runtime behavior, interface behavior or visual change was
intended or observed.

---

# What's New in Access Approval Tool v1.3.0

### Key Capabilities in this release

- **Pull from Access** on the Awaiting Review tab manually ingests any
  requests Omnissa Access is holding but never pushed, such as a callout which
  hit a container restart or a transient network gap. Access does not retry on
  its own.

### Fixes

- The custom decision message now reaches the requester's email. The review
  dialog sent the note under the wrong field name, so it was dropped before
  being saved or templated.

### Known Issues

- Drift between Access and the queue had to be noticed by a human before **Pull
  from Access** was any use. Automatic detection arrived in **1.18.0**.

---

# What's New in Access Approval Tool v1.2.1

### Key Capabilities in this release

- Configurable sender address for requester email notifications via
  `SPRING_MAIL_FROM`.

  **Upgrade note:** previously hardcoded to `no-reply@example.com`, which most
  relays, including Office 365, reject outright.

### Fixes

None recorded.

### Known Issues

None recorded.

---

# What's New in Access Approval Tool v1.2.0

### Key Capabilities in this release

- **Expired-request handling.** When an administrator or auto-rule decides a
  request Omnissa Access no longer knows about, the request is no longer left
  stuck in Awaiting Review. It moves to the Deactivated tab with an
  **Expired** badge, a `decision-undeliverable` event is recorded in the audit
  trail, and the webhook emits `request.expired`. The decision endpoint now
  returns a real outcome (delivered, expired or unreachable), and the review
  dialog shows matching notices, with transient outages leaving the request
  pending for retry rather than marking it expired.

### Fixes

None recorded.

### Known Issues

None recorded.

---

# What's New in Access Approval Tool v1.1.1

### Key Capabilities in this release

- **Optional Watchtower auto-update** for the ZimaCube/Docker deployment,
  behind a compose profile. **Disabled by default**; when explicitly enabled it
  checks the registry daily and recreates only the label-scoped approvals
  container. Documented including the Docker-socket security trade-off.

### Fixes

- **`curl` restored in the runtime image.** The base image dropped it after the
  21-JRE release, which silently broke the container healthcheck.

### Known Issues

None recorded.

---

# What's New in Access Approval Tool v1.1.0

### Key Capabilities in this release

- **Decision webhook notifications:** the webhook now fires on every approval
  and rejection, naming the deciding administrator or, for auto-decisions, the
  rule number.
- **Named attribution in audit and syslog decision messages:** decision lines
  now read "Approved by *admin*" / "Rejected by *admin*" with the reviewer's
  note when present, "… (bulk action)" for bulk decisions, and
  "Auto-approved/Auto-rejected by rule #N" for rule decisions.
- **The ZimaCube deployment pulls the published registry image** instead of
  building locally on the NAS.

### Fixes

- **Corrected declined-request documentation.** A declined request is listed
  as Rejected in the tool, the user's Pending state is dropped, and the
  application returns to a locked option in the Access catalog. The user may
  request it again. It was previously documented as deactivating the
  application.

### Known Issues

- The audit trail recorded who *acted* but never who the access was *for*, so
  deleting a request made the subject of its history unrecoverable. **Resolved
  in 1.16.1**, with historical events backfilled.

---

# What's New in Access Approval Tool v1.0.0

*Initial public release.*

### Key Capabilities in this release

- **Approval queue** with live updates via Server-Sent Events: incoming
  requests appear without refreshing.
- **Omnissa Access callout integration:** receives approval callouts, natively
  parses the Access messaging envelope, and posts decisions back through the
  service client API.
- **Administrator sign-in:** local username/password with a first-run
  bootstrap account, and *Sign in with Omnissa Access* via OIDC (authorization
  code with PKCE), plus an optional OAuth-only mode.
- **Consent screen auto-disable:** optional startup call to the Access admin
  API to turn off the user-consent prompt on the OIDC client.
- **Audit trail** recording every incoming request, decision and auto-rule
  action, also written to the application log.
- **Auto-approval rules:** match rules on application-name wildcard and/or
  Access group, and expiry rules which auto-reject requests pending longer
  than N days; the first matching enabled rule wins.
- **Webhook notifications** for new requests in generic, Slack or Teams
  formats.
- **Email notifications** to requesters over SMTP.
- **CSV export** of request history including decision makers.
- **Connectivity status tile** showing whether the service client can obtain a
  tenant token.
- **Log bundle download** from the administrator interface.
- **Syslog export** over UDP, TCP or TLS, including mutual-TLS client
  certificates and private CA bundles.
- **API security:** optional HTTP Basic authentication on the callout endpoint
  and per-IP rate limiting.
- **In-app Help page** documenting setup and the full configuration reference.
- **Deployment options:** Docker Compose with automatic TLS, standalone TLS,
  behind-your-own-reverse-proxy, and a one-script ZimaCube/CasaOS deployment.

### Fixes

Not applicable. Initial release.

### Known Issues

- **Every authenticated administrator held full rights.** There were no
  reviewer or read-only roles, so anyone who could sign in could decide, delete
  and reconfigure. **Resolved in 1.16.1.**
- **Approvals were permanent only.** There was no way to grant access for a
  bounded period. **Resolved in 1.5.0.**
- **A decision Access could not accept left the request stuck** in Awaiting
  Review with no indication why. **Resolved in 1.2.0.**

---

# Current Known Limitations

These apply to v1.26.1 and are design boundaries rather than defects.

- **Single tenant:** one Omnissa Access tenant per deployment.
- **Embedded file database:** right for proof-of-concept scale; no clustering
  and no external-database option.
- **Not a full ITSM system:** multi-stage approval chains shipped in 1.20.0
  and ownership/escalation in 1.21.0. A chain stage has its own reminder and
  time limit since 1.26.0, but there is no second reminder and no email
  escalation.
- **Slack and Teams are notification channels, not decision surfaces.** Every
  decision is made in the tool's own interface after sign-in. This is
  deliberate: it is what keeps authority in one place.
- **Channel membership is not authorization.** Everyone in an approvals channel
  can read request details regardless of role. Roles govern who may act, never
  who may see.
- **Teams delivery cannot be confirmed.** Power Automate returns
  `202 Accepted`, meaning queued, not delivered.
- **Role changes apply at next sign-in**, because roles come from the token.
- **The Access entitlements API is not guaranteed to be a complete view** of
  what Access uses for authorization. A divergence has been observed once and
  was resolved by recreating the application in Access.
- **CasaOS "Check and then update" cannot detect updates** for an
  externally-managed Compose application. The tool's own Dashboard shows a
  newer release. Approve it there, or run `deploy.sh <version>` on the host.

---

# What's Coming

Planned work, in the order it is likely to land. No commitment to dates.

## Key Capabilities

- **Full configuration from the CasaOS / ZimaCube application settings**, so a
  ZimaCube deployment can be changed without editing an environment file over
  SSH. This means working *with* the CasaOS adopt-and-recreate behavior rather
  than around it.

## Fixes

- **A short demonstration recording** for the repository landing page.

## Recently shipped from this list

- **Delegation and escalation.** Claim/assign/release plus timed escalation to
  the chat channel and to the approvers themselves, scoped by application and
  group. Shipped in 1.21.0.

- **Multi-stage approvals.** Sequential chains, where a request must clear one
  stage's role or Access group before advancing to the next; rejecting at any
  stage rejects the whole request immediately. Shipped in 1.20.0, ahead of
  delegation/escalation above. This was the reverse of the original plan,
  since the Access-directory groundwork chains needed (SCIM group-member
  resolution) turned out not to require delegation first.
- **Start with OAuth sign-in disabled, and without `spring.mail.host` set.**
  The configuration reference documented a blank client-id as the way to run
  local-only, and such a configuration failed to start; the documented path
  and the code now agree. Shipped in 1.19.2.
- **Remove the duplicated route list** between the backend forwarder and the
  client router, and **wrap paged API responses in an explicit type** so
  pagination metadata is declared rather than inferred. Both shipped in 1.19.2.

## Under consideration, not committed

- **An external-database option** is *not* currently planned. It contradicts
  what the tool is for (one tenant, one container, an embedded database,
  deliberately simple) and would make it harder to stand up for exactly the
  audience it targets. If a real need appears, this will be revisited.

---

> ### ⚠️ ONE MORE TIME
>
> **Unsupported. As-is. No warranty. Not an Omnissa product.**
> **Testing and demonstration only: never production, never production data.**
> **Entirely at your own risk.**
