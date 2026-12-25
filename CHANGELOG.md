# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Documentation

- **The pictures of the tool show the 1.26.1 wording.** They come from the real
  web interface with made-up names. The Slack and Teams pictures show only the
  new-request card.
- The Audit tab caption names the Actor column. It still said Admin.
- Commands in the code blocks of the Word files are readable. They were dark
  blue on a dark blue panel.

## [1.26.1] - 2026-12-24

A wording release: plain American English on every screen and in every message.
Decisions, settings and dependencies are unchanged, and there is nothing to do
on upgrade unless you match on message text. The suite is 563 tests.

### Changed

- **The in-app Help page is easier to read**: shorter sentences, no em-dashes and
  American spelling. Settings and paths are unchanged.
- **The other screens, e-mails, Slack and Teams messages, error messages and
  audit trail entries follow the same style.** If you match on this text, for
  example in a syslog filter or a chat workflow, check your rules. A period
  or a comma now stands where a dash was, as in "Approved by jdoe: Example App
  (Jane Doe). Permanent access." Event names, JSON field names and server log
  lines are unchanged. Audit entries already written stay as they are.

### Fixed

- **Help described ownership as advisory everywhere.** On an approval chain only
  the owner of the stage can submit its decision, and Help now says so.

### Documentation

- **Approval chains have a worked example with pictures**: one request approved,
  rejected and approved again across three stages, and the Chains page warning
  about an empty Approver group. All names in the pictures are made up.
- The blog post describes chains as they work since 1.26.0, and the December
  community update covers 1.26.0.
- The December community update is
  [on the Omnissa Community forums](https://community.omnissa.com/forums/topic/73044-approvals-for-omnissa-access-without-the-guesswork/#findComment-320648).
- All documents, slides and posts follow one style: plain American English, short
  sentences and no em-dashes. Wording only, no instruction changed. Older
  changelog entries stay as they were written.
- Commands in the PDFs are readable again: `sudo` printed dark blue on the dark
  code box.

## [1.26.0] - 2026-12-20

Approval chains, reworked: every approver sees and can overrule the earlier
ones, the final approver decides, and a stage cannot wait forever. A request
matching no chain is decided as before. The suite is 563 tests (33 new).

**Upgrading with chains in use.** A rejection before the last stage no longer
ends a request. Every chain approver has to write a message. Open the Chains page
afterwards to see whether each stage has someone who can decide it, and to set a
time limit, because existing chains have none. Requests already on a chain keep
their place.

### Changed

- **In an approval chain, each approver now overrules the one before, and the
  final approver makes the official decision.** Rejecting at an earlier stage
  used to end the request at once. It now goes to the next approver, and only
  the last stage's choice is sent to Omnissa Access. A request matching no
  chain is decided exactly as before.
- The message box stops at 255 characters for every decision. A longer one was
  sent to Omnissa Access and then failed to save in the tool.
- **Every approver in a chain must write a message to the requester**, up to
  255 characters. It is sent as each stage is decided, by e-mail and as a Hub
  Notification where the tenant supports it. It shows the stage and whether it
  was approved or rejected, says it is not final, and does not name the
  approver. When neither can be delivered, the approver is told. Outside a
  chain the message stays optional.
- **Only the owner of a chain stage can submit its decision.** Opening the
  review claims the stage, and Cancel gives it back. Anyone who may decide the
  stage can take it over, so an absent owner never blocks a request. A stage can
  only be claimed by, or assigned to, someone who may decide it. Outside a chain
  ownership stays advisory.
- **One person cannot decide two stages of the same request**, except an admin.
- **Reminders are per stage.** Each stage of a chain gets its own, counted from
  when it started and sent to the stage's approvers. There was one per request,
  sent to every approver and admin.
- `POST /api/approvals/response` answers `400` for a chained request without a
  `message`. It accepts an optional `stage` and answers `409` when the request
  has moved on since, or when someone else holds the stage.

### Added

- **Every approver in a chain sees what the earlier ones decided**: approve or
  reject, the access duration, whether the user may request again, and their
  message. The review dialog starts from those settings, and any of them can be
  changed. The request page lists every stage, the queue marks chained
  requests, and the Chains page marks the last stage as the final decision.
- **A time limit for each stage of a chain.** When a stage waits longer, the
  whole request is declined. The requester is told why and may request again. The
  reason is kept on the request page and in the audit trail as
  `stage-timed-out`. New chains start at 3 days. Existing chains have no limit
  until you set one on the Chains page.
- **A chain stage accepts an Access group by name**, not only by ID, and checks
  it when you save. The Chains page shows admins how many people can decide each
  stage, and warns when nobody can.
- **The Chains page explains roles and groups.** An **i** beside each stage, and
  beside the fields for a new one, says who can decide and where the role comes
  from. It opens on hover, with the keyboard or on tap. For a role stage the page
  names the Access group behind the role and how many people are in it, so an
  empty Approver group is visible at once. For an Access group stage it says how
  many members cannot decide because they lack the role. Roles read as Approver
  and Admin, not `ROLE_APPROVER` and `ROLE_ADMIN`, and Viewer and Auditor are
  marked as unable to decide on their own. Help and the documents have a worked
  example.
- `GET /api/chains/{id}/check` returns the same check, and
  `POST /api/approvals/requests/{requestId}/take-over` takes over a stage.
- `GET /api/approvals/requests/{requestId}/chain` returns the same history.
- The audit trail records `stage-rejected`, and each stage's settings.

### Fixed

- **Settings chosen before the last stage of a chain were lost.** An approver
  who picked 5 minutes at stage 1 saw it accepted, but it was never stored, and
  the final approver's dialog started at Permanent.
- **A group stage holding the group's name now works.** The field only worked
  with the group's ID, and gave no error. Access answered 404, so only admins
  could decide the stage and nobody was notified. Stages saved with a name start
  to work after the upgrade. When nobody can be found for a stage, admins are
  notified instead.
- **A claim no longer carries over to the next stage of a chain.** Whoever
  claimed stage 1 was still shown as the owner at stage 2 and later. The claim
  now ends when its stage is decided, and the review dialog and request page
  show who holds the current stage.
- **Two people deciding the same stage together no longer skip a stage.** The
  second decision counted as the next stage's. It is now refused.

## [1.25.3] - 2026-12-20

A security and fix release. It moves Tomcat to 11.0.30, which fixes 18 issues
in the 11.0.29 that 1.25.2 ships. Nothing in the configuration changes. The
callout credentials check from 1.25.2 still applies to an install coming from
an earlier release. The suite is 530 tests.

### Security

- **Tomcat 11.0.30** (was 11.0.29). Most of the 18 issues need clustering,
  HTTP/2, AJP, WebSocket or WebDAV, and the application uses none of them.
  Three are in parts it does use. CVE-2026-137115 and CVE-2026-137599 are
  denial-of-service issues in asynchronous requests, which the live-update
  stream and the log download use; both need a sign-in. CVE-2026-136767, rated
  low, is request smuggling through a bare line feed. None was tested against
  the application, so treat the update as recommended.

### Changed

- **Spring Boot 4.2.1** (was 4.2.0), with Spring Framework 7.1.1 and Spring
  Security 7.2.1. It manages Tomcat 11.0.30 itself, so the `tomcat.version`
  override is gone.
- **springdoc 3.3.0** (was 3.2.1). It ships swagger-ui 5.36.0, the version the
  API reference page already used, so the separate swagger-ui pin and the
  `springdoc.swagger-ui.version` setting are gone.
- **React Router 7.18.8** (was 7.18.7). The frontend build also moves to
  TypeScript 7.1.2 (was 7.0.2), Vite 8.4.4 (was 8.4.1) and `@types/react`
  19.3.4 (was 19.3.3).
- **The image build retries the Maven download.** The Maven wrapper tries once,
  so one refusal from Maven Central ended the build. On 12 December that
  happened twice, and a plain rerun passed. The image content is unchanged.
- `docx` 9.18.0 (was 9.16.0), used only to generate the product brief, and
  `github/codeql-action` 4.39.7 (was 4.39.5). CI and documents only.

### Fixed

- **A Dashboard upgrade now survives a `git reset` on a ZimaCube.** The updater
  wrote the new version only into the compose file. On a ZimaCube that CasaOS
  has not adopted, a later reset of `src` put that line back, and the next
  recreate could start the older version named in `.env`. The updater now
  writes the version to the `.env` beside the compose file as well, and puts it
  back on a rollback. It touches only an existing `.env` and keeps its
  permissions. The updater is a script on the host, so approving 1.25.3 does
  not bring it. On a ZimaCube, run `deploy.sh` with the version the Dashboard
  shows as running. Elsewhere, update the checkout and re-run
  `sudo sh deploy/updater/install.sh`.
- **A wrong password on the local sign-in form now says so.** The page treated
  every answer as a success, went to the Dashboard and came back to an empty
  form. After too many attempts, it now shows the wait message instead.
- **Check now and Approve say when your session has ended** and ask you to sign
  in again. Check now showed "Server error 401".

### Documentation

- **A ZimaCube refreshes `src` with `deploy.sh <version>`**, using the version
  the Dashboard shows as running, not with a bare `git reset`. On a ZimaCube
  that CasaOS has not adopted, a reset can drop the version a Dashboard
  upgrade wrote, and the next recreate then starts an older one. `deploy.sh`
  writes the version back into the compose file and its `.env`. A ZimaCube
  that already ran the bare reset should run it now. The changelog, release
  notes, troubleshooting guide and community update say so.
- **The 1.25.2 upgrade note covers older Compose files.** Copies of the root
  Compose files from before 1.25.2 do not pass the callout credentials from
  `.env`. The note says how to add them, and that without the updater a
  refused start restarts in a loop.
- **The restore and backup docs describe the 1.25.2 scripts**, including that
  they are host scripts that arrive with `src`, not with a Dashboard
  approval.
- **The December community update now covers 1.25.3.**

## [1.25.2] - 2026-12-12

A security and fix release. One change needs action before upgrading: an
install whose tenant is stored in the application, rather than named in
`OMNISSA_BOOTSTRAP_URL`, and that has no callout credentials will not start
on this release, and the updater rolls back. See Security below. Spring Boot
stays at 4.2.0; 4.2.1 follows in 1.25.3. The suite is 530 tests (7 new).

### Changed

- **The repository's git history was rewritten on 11 December 2026** to
  remove personal details from old commits. Commits and tags have new IDs,
  tag names are unchanged, and a fresh clone needs nothing. A clone made
  before that date cannot be updated with `git pull`. With default settings,
  recent Git stops with "Need to specify how to reconcile divergent
  branches"; other settings or an older Git may start a merge or a rebase
  instead, so run `git merge --abort` or `git rebase --abort` first if one
  started. Bring the clone across with:

  ```bash
  git fetch --tags --force origin
  git reset --hard origin/main
  ```

  `reset --hard` discards changes to tracked files. If `git status` lists
  modified files, such as a compose file prepared for the updater, run
  `git stash` first and, unless it reported no local changes, `git stash pop`
  afterwards. If `git stash pop` reports a conflict in a compose file, keep
  your own `image:`, `container_name:` and `ports:` lines, take the new
  `env_file:` block, then run `git reset` and `git stash drop`. That
  `git reset` keeps your edits and only clears the conflict. If you committed
  changes of your own, run `git branch before-rewrite` first so they stay
  reachable.
  Run the commands as the user who owns the checkout.

  On a ZimaCube on 1.22.0 or later, do not run them by hand. Run `deploy.sh`
  instead, with the version the Dashboard shows as running:

  ```bash
  sudo sh /media/ZIMARAID/omnissa-approvals/src/deploy/zimacube/deploy.sh <version>
  ```

  It fetches and resets `src` itself, then pins that version in the compose
  file and in the `.env` beside it. A bare reset can drop the version a
  Dashboard upgrade wrote, and `deploy.sh` writes it back in both places. On
  a ZimaCube that CasaOS has not adopted, the container runs from the compose
  file in `src`, and approving an update in the console rewrites that file's
  `image:` line but not `.env`. A reset puts back a line that takes the
  version from `.env`, which can be older, so the next recreate would start
  that older version. If you already ran the bare reset on a ZimaCube, run
  `deploy.sh` this way now, before anything recreates the container.

  A ZimaCube older than 1.22.0 has no updater, and its `deploy.sh` ignores a
  version. There, run the two commands with `sudo` in
  `/media/ZIMARAID/omnissa-approvals/src`, then run `deploy.sh` with the
  version to move to. The refreshed `deploy.sh` hands the data directories to
  the user the image runs as.
- **The image build retries apt downloads.** Both `apt-get` calls in the
  Dockerfile's runtime stage now pass `-o Acquire::Retries=5`. On 1 December
  the Ubuntu mirrors timed out from GitHub's runners and both architecture
  builds failed until a rerun. The image content is unchanged.
- **React Router 7.18.7** (was 7.18.6). The frontend build also moves to Vite
  8.4.1 (was 8.3.8), `@vitejs/plugin-react` 6.3.1 (was 6.3.0) and
  `@types/react` 19.3.3 (was 19.3.0).
- **Maven wrapper 3.10.3** (was 3.10.2). Build only.
- The CodeQL workflow uses `github/codeql-action` 4.39.5 (was 4.39.4). CI only.

### Removed

- **Images 1.5.7 to 1.13.0 are no longer in the registry**, together with the
  moving `1.5` to `1.13` minor tags and the `sha-` tags built from the same
  commits, all from July 2026. Images 1.5.0 to 1.5.6 remain. A host still
  running one of the removed versions keeps running, but cannot pull it
  again. Those versions predate the updater, which arrived in 1.22.0: change
  the image tag to a current release by hand and follow the upgrade notes on
  the way, 1.24.0's in particular.

### Security

- **The callout check now counts a tenant saved in the application.** It read
  only `OMNISSA_BOOTSTRAP_URL`, so an install that named its tenant through
  `POST /api/config/server` started with `POST /api/approvals/new` open and no
  warning. Now that save is refused until `OMNISSA_API_USERNAME` is set, with
  its password, or `OMNISSA_API_ALLOW_UNAUTHENTICATED=true`. A start with a
  stored tenant and no credentials is refused, as it already was with the
  variable set.
  **Upgrading:** an install in that state will not start on this release, and
  the updater rolls back. Without the updater, a container with
  `restart: unless-stopped`, as in every shipped Compose file, restarts in a
  loop until it is fixed. Set the pair in the env file and under
  **Settings > Approvals** in the Access console first, or set
  `OMNISSA_API_ALLOW_UNAUTHENTICATED=true` for a closed lab. Check the Compose
  file too. Copies of the repository's root Compose files from before 1.25.2
  pass a fixed list of variables that leaves out `OMNISSA_API_USERNAME` and
  `OMNISSA_API_PASSWORD`, so values set in `.env` never reach the app. Before
  upgrading, add the two under the service's `environment:`, or add the
  `env_file` block the 1.25.2 files use:

  ```yaml
      env_file:
        - .env
  ```

### Fixed

- **`restore.sh` stops the running container before it replaces the
  database.** It pointed Compose at the repository's file. Once CasaOS owns the
  app, that file governs nothing: the stop succeeded without stopping
  anything, so the database was swapped under the running app. It now stops
  the container itself, refuses to continue if it is still running, and
  recreates from the Compose file that owns the container when it restored the
  env file. `backup.sh --quiesce` had the same flaw and labelled a live copy as
  quiesced; it now stops the container itself and refuses if that fails.
  With no container at all, `restore.sh` restores the files and says to run
  `deploy.sh`, instead of waiting two minutes on a health check. Both are
  scripts on the host, so approving the update on the Dashboard does not
  bring them. On a ZimaCube on 1.22.0 or later, run `deploy.sh` with the version the Dashboard
  shows as running, as under Changed above, to get them.
- **Teams receives the "decision could not be delivered" message.** The
  `request.expired` notification was the one lifecycle message still sent as
  bare text, which a Power Automate workflow drops without error. It is now an
  Adaptive Card like the others.
- **The decision e-mails name the product correctly.** Their footer said
  "Omnissa Access Approval Tool"; it now says "Access Approval Tool for
  Omnissa". The image's title and description labels, the ZimaCube script
  headers and the development certificate now use the same name, and the
  Intelligent Hub button reads "Open in Access Approval Tool" (it said "Open
  in Approval Tool").
- **The bundled Compose files now pass all of `.env` to the app.** The three
  root Compose files passed a fixed list of variables. That list left out
  `OMNISSA_API_USERNAME` and `OMNISSA_API_PASSWORD`, so an install that named
  a tenant, as the setup steps say, refused to start. `OMNISSA_ROLE_MAP`,
  `OMNISSA_SECURITY_TRUSTED_PROXY_HOPS` and every optional setting were dropped
  the same way. Each app service now reads `.env` with `env_file`. The Caddy
  file treats it as optional, so `APPROVAL_DOMAIN=... docker compose up` still
  works without one.

### Documentation

- **Every document was checked against the code.** About 180 corrections
  across the README, `SECURITY.md`, every page under `docs/`, the published
  documents, the in-app Help page and the configuration templates. The ones
  that matter most:
  - The Quick Start now creates the data directory and gives it to uid 10001.
    Without that, a first `docker run` on Linux stops at the permission check.
  - The callout credentials are described as required once a tenant is named,
    which they have been since 1.19.5, and the `OPTIONS` probe as challenged by
    default, as it has been since 1.19.9. Several pages still said optional and
    exempt.
  - The proof-of-concept walkthrough starts with no tenant and adds the
    tenant, callout and sign-in values together, so it no longer stops at
    startup.
  - Approvers are shown deciding, revoking, lifting blocks, escalating and
    exporting, as the code allows. Several pages said only admins could.
  - Slack approvals are described as deep links everywhere. Three pages still
    described the in-chat flow removed in 1.16.1.
  - Escalation and the update check are described as having their own
    schedulers. Several pages said every job shared one thread.
  - `/actuator/health` is described as watched by the host updater, not by
    CasaOS, which probes `/`.
  - The webhook payload examples show the fields and wording the tool sends.
  - Notes for Nginx Proxy Manager users on CVE-2026-118899, the README fix
    for the firewall bridge rule as a drop-in that survives a redeploy, and
    the `LAN_SUBNET` override for networks larger than a /24.
  - Two internal addresses in an example log line are replaced.

- **The December community update is in the repository** as
  `docs/publish/blog-update-1.25.1.md`, built by `build.sh` with the other
  documents. It covers 1.23.5 to 1.25.1 and carries the two corrections to the
  October update.
- **The deck check no longer flags the 1-pager for naming shipped features.**
  `check-slides.py` warned when a deck mentioned an item from the release
  notes' "Recently shipped" list without the word "shipped". That guards a
  roadmap, and the 1-pager has none, so the check now runs only on a deck that
  talks about future work. The formatting baseline is re-recorded for the
  1.25.1 decks, and the script and `build.sh` no longer say the decks are
  edited by hand: both are generated.

## [1.25.1] - 2026-12-01

A maintenance release. The application behaves as before and there is nothing
to do on upgrade. The suite is 523 tests (none new).

### Changed

- **swagger-ui 5.36.0** (was 5.35.1), with `springdoc.swagger-ui.version` moved
  to match. springdoc 3.2.1 ships 5.35.1, so the pin now runs ahead of it.
- **Maven wrapper 3.10.2** (was 3.10.1). Build only.
- The CodeQL workflow uses `github/codeql-action` 4.39.4 (was 4.39.3). CI only.

## [1.25.0] - 2026-11-21

A platform release: every dependency moves to its newest version. The
application behaves as before. There is nothing to do on upgrade unless you set
the forwarded-header strategy in your own configuration. The suite is 523 tests
(none new).

### Changed

- **Spring Boot 4.2.0** (was 4.1.3). It manages Spring Framework 7.1.0 (was
  7.0.11) and Spring Security 7.2.0 (was 7.1.3).
- **springdoc 3.2.1** (was 3.2.0). This is its Spring Boot 4.2 line and moves to
  swagger-core 3.0 on Jackson 3.
- **swagger-ui 5.35.1** (was 5.35.0), with `springdoc.swagger-ui.version` moved
  to match.
- **React Router 7.18.6** (was 7.18.5) and **Tailwind CSS 4.3.5** (was 4.3.4).
- **`server.forward-headers-strategy` is now
  `server.request.header.forwarded.strategy`**, following the rename in Spring
  Boot 4.2. The value is still `framework`. The old name keeps working if you
  set it yourself; Spring Boot plans to remove it in 4.4.
- **`X-Forwarded-Prefix` is no longer honoured**, the Spring Boot 4.2 default.
  The application is served at the root of its hostname and never relied on it.
  `X-Forwarded-Proto`, `X-Forwarded-Host` and `X-Forwarded-For` are handled as
  before.
- **Redirects stay absolute.** Spring Boot 4.2 switched Tomcat to relative
  redirects by default, which would have changed the sign-in redirect behind a
  proxy from `302 Location: https://<host>/login` to `303 Location: /login`.
  `server.tomcat.servlet.use-relative-redirects=false` keeps the earlier form.
- **Jackson 2 is declared as a direct dependency.** The application's own JSON
  handling has always used it, but the jar arrived only through swagger-core
  2.x, which springdoc 3.2.1 no longer brings. Spring Boot manages the version
  (2.21.8, unchanged).
- The document generator under `docs/publish` uses docx 9.16.0 (was 9.15.1).

### Unchanged

- Tomcat stays at 11.0.29 through the explicit `tomcat.version` setting. Spring
  Boot 4.2.0 still manages 11.0.27, and Tomcat 11.0.30 has not been released.
- The image is still built on Temurin 25.0.5.1.

## [1.24.3] - 2026-11-20

A rebuild on the patched Java runtime. No application code changed and there
is nothing to do on upgrade. The suite is 523 tests (none new).

### Security

- **The image is now built on Temurin 25.0.5.1** (was 25.0.5). This is the
  Java release that fixes the three issues in Oracle's November 2026 advisory:
  CVE-2026-114938 ("Java4Shell"), CVE-2026-114940 (TLS) and CVE-2026-114941
  (compiler). The image for each architecture reports `25.0.5.1`.

### Changed

- **The `-XX:-UseBASE64Intrinsics` flag added in 1.24.2 is removed.** It was a
  stopgap for CVE-2026-114938 until a fixed runtime was available.
- **If you run the jar outside the image**, move to a Java runtime at 25.0.5.1,
  21.0.13.1 or 17.0.21.1 or later, then drop the flag from your own command.

### Unchanged

- Tomcat stays at 11.0.29 through the explicit `tomcat.version` setting. Spring
  Boot 4.1.3 still manages 11.0.27, and Tomcat 11.0.30 had not been released
  when this release was built.

## [1.24.2] - 2026-11-19

A security release. It mitigates CVE-2026-114938 in the image and moves the
web stack forward. Nothing to do on upgrade. The suite is 523 tests (none new).

### Security

- **CVE-2026-114938 ("Java4Shell") is mitigated in the image.** The flaw is a
  memory corruption in the JVM's hardware-accelerated Base64 decoder. It is
  reachable before sign-in, and it affects OpenJDK 17.0.6 and later on x86-64
  processors that have AVX-512 VBMI: recent Intel Xeon, and AMD Zen 4 or
  newer. The container now starts Java with `-XX:-UseBASE64Intrinsics`, which
  turns that code off. This is the mitigation documented by the finders and by
  Omnissa for Horizon (KB 6001932). The cost is slightly slower Base64.
  - To check a Linux host: `grep -m1 '^flags' /proc/cpuinfo | tr ' ' '\n' |
    grep -E '^(avx512f|avx512bw|avx512vbmi|bmi2)$'`. A host is exposed only if
    all four are listed. arm64 hosts are not affected.
  - **If you run the jar outside the image**, add the flag to your own `java`
    command, or use a Java runtime that carries the fix (25.0.5.1 or later).
- **Spring Boot 4.1.3**, which brings Spring Security 7.1.3 and Spring
  Framework 7.0.11. Spring Security 7.1.3 fixes CVE-2026-59333; its details
  had not been published when this release was built.
- **Tomcat 11.0.29** (was 11.0.27), set explicitly because Boot 4.1.3 still
  manages 11.0.27. It closes the ten issues Apache published on 2026-11-19.
  Most are in features this application does not use (HTTP/2, RewriteValve,
  ExpiresFilter, the CGI servlet, clustering). CVE-2026-133325, which Apache
  lists against 11.0.29 itself, needs Tomcat clustering and does not apply.

### Not in this release

- **The Java runtime itself is unchanged**, still Temurin 25.0.5. The
  mitigation above covers CVE-2026-114938 only. CVE-2026-114940 (TLS) and
  CVE-2026-114941 (compiler) from the same Oracle advisory have no published
  workaround; they are fixed in Java 25.0.5.1. Temurin 25.0.5.1 was released
  on 2026-11-18 but its container image had not been published when this
  release was built. A rebuild will follow, and will drop the flag.

## [1.24.1] - 2026-11-18

A maintenance release: build and API-reference dependencies only. No change in
behaviour and nothing to do on upgrade. The suite is 523 tests (none new).

### Changed

- **swagger-ui 5.35.0** (was 5.34.1). The webjar pin in `pom.xml` and
  `springdoc.swagger-ui.version` in `application.properties` moved together;
  `SwaggerUiServedTest` failed the Dependabot pull request until they did,
  which is what it is for.
- **Frontend build tools:** Vite 8.3.8, `@vitejs/plugin-react` 6.3.0,
  Tailwind CSS and `@tailwindcss/vite` 4.3.5.
- **Maven wrapper 3.10.1.**

### Not in this release

- **The Java runtime is unchanged.** Oracle's November 2026 advisory lists
  CVE-2026-114938 (JIT compiler), CVE-2026-114940 (TLS) and CVE-2026-114941
  against the Java 25.0.5 line, which is what the image's Temurin base
  provides. No patched Temurin 25 had been published when this release was
  built; a rebuild will follow when it is.

## [1.24.0] - 2026-11-17

A hardening release, prompted by the FBI's FLASH-20261113-001 on automated,
AI-driven intrusion tooling that maps and attacks small internet-facing
applications at machine speed. Nothing in that advisory names this project; it
describes the kind of target this tool is. Five changes, one of which needs a
step on hosts that are upgrading. The suite is 523 tests (8 new).

### Upgrading — read this first

**The container no longer runs as root.** A data directory created by an
earlier release belongs to root, and the new user (uid 10001) cannot write to
it. What to do depends on how the tool is run:

- **ZimaCube, or any host with the bundled updater:** update the host's
  checkout first, then approve 1.24.0 in the console as usual. On a ZimaCube,
  run `sudo sh /media/ZIMARAID/omnissa-approvals/src/deploy/zimacube/deploy.sh <version>`
  with the version the Dashboard shows as running. That refreshes `src` and
  the updater without changing the version. A bare `git reset` in `src` can
  drop the version a Dashboard upgrade wrote, and `deploy.sh` writes it back
  into the compose file and its `.env`. If you already ran the bare reset,
  run `deploy.sh` this way now. A ZimaCube older than 1.22.0 has no updater:
  follow the steps in the 1.25.2 entry. On another host, run
  `git fetch --tags --force origin` and `git reset --hard origin/main` as the
  user who owns the checkout, with `git stash` before and `git stash pop`
  after if `git status` lists modified files, then re-run
  `sudo sh deploy/updater/install.sh`. If `git stash pop` reports a conflict
  in a compose file, keep your own `image:`, `container_name:` and `ports:`
  lines, take the new `env_file:` block, then run `git reset` and
  `git stash drop`. That `git reset` keeps your edits and only clears the
  conflict. The new `update.sh` hands the directories to the image's user before it starts the
  container, and hands them back if it has to roll back. Approving
  1.24.0 with the OLD `update.sh` is safe but does not upgrade: the container
  refuses to start, and the updater rolls back to the version that was running.
- **Any other Compose install:** run the one-line `chown` printed by the
  container (also in `docs/deployment.md`) once, then start it.
- **To keep running as root:** add `user: "0:0"` to the service. Nothing else
  changes.

### Security

- **The container runs as an unprivileged user.** The image declares
  `USER 10001:10001` and starts through a small entrypoint that checks the
  mounted directories are writable, prints the fix when they are not, and then
  `exec`s Java, which is still PID 1 and still receives `SIGTERM` directly. A
  flaw in the application no longer hands over root inside the container. New
  named volumes are created with the right owner; `deploy.sh`, `update.sh` and
  `restore.sh` keep bind-mounted directories matched to whichever image is
  about to start, including across a rollback to a root-running release.
- **The API reference needs a session.** `/swagger-ui/**` and `/v3/api-docs/**`
  were public. They return no data, but the OpenAPI description is a complete
  map of every endpoint, parameter and role, and it is the first thing
  automated tooling fetches. Any signed-in role can still read it; an
  anonymous request is redirected to `/login`.
- **A weak callout password is reported.** `OMNISSA_API_PASSWORD` is all that
  protects `POST /api/approvals/new`, the one endpoint that faces the internet,
  and it had no strength check. One that is blank, equal to the username,
  shorter than 16 characters or made of a few repeated characters is now logged
  as weak at startup and hourly, without the password itself. It is reported
  and not refused, so an upgrade never stops a working installation. (The
  bootstrap admin password has gone through the password policy since 1.23.5.)
- **Every GitHub Action is pinned to a commit hash**, with the exact version in
  a trailing comment. A tag can be moved to different code by whoever controls
  or compromises an action's repository; a hash cannot, and the publish
  workflow holds a token that can push the image. Dependabot now proposes
  minor and patch action updates as one grouped pull request, since a pinned
  hash no longer picks them up by itself.
- **Secret scanning, push protection and Dependabot alerts are enabled on the
  repository.** A setting, not a code change, recorded here because it changes
  what a contributor sees: a push containing a recognised credential is
  refused. The first scan raised one alert, the all-zeros Slack webhook
  placeholder in the documentation, which was closed as a false positive.

### Changed

- `docker run` with a bind-mounted data directory needs that directory owned
  by uid 10001 before the first start; `docs/deployment.md` shows the two
  commands.

## [1.23.6] - 2026-11-07

Two fixes for what the 1.23.5 deployment showed: the API reference page was
missing, and the appliance updater probed the wrong address. The suite is
515 tests (2 new).

### Fixed

- **The API reference (`/swagger-ui/index.html`) answered 404 since 1.23.5.**
  springdoc serves the page from the swagger-ui webjar folder named by
  `springdoc.swagger-ui.version`, and springdoc 3.2.0's own defaults pin that to
  the version it was built with, 5.34.0, rather than reading the jar on the
  classpath. 1.23.5 pinned the webjar to 5.34.1 for the DOMPurify fixes, so the
  page's files sat under a folder springdoc never looked in; `/v3/api-docs`
  was unaffected. `application.properties` now sets the version to match the
  pin, and `SwaggerUiServedTest` serves the page and its scripts through the
  real filter chain and fails if the property and the webjar ever drift apart.
- **The appliance updater could probe the wrong LAN address.** `update.sh`
  and `deploy.sh` derived the health-probe address from the host's default
  route. A host with two LAN addresses — a second NIC came up with ZimaOS
  1.8.0 — can route out of one while publishing the container on the other,
  and a probe at the wrong one is refused outright. That looked like two
  starts in a row that "never became healthy" while the application was up
  the whole time, and the Dashboard reported `rollback-failed`. Both scripts
  now prefer the address the container is actually published on
  (`docker port`), with the route as the fallback for a port published on
  every address. `OMNISSA_UPDATE_HEALTH_URL` and `deploy.conf`'s `LAN_IP`
  still override. The scripts run from the host's checkout, so a ZimaCube
  picks this up the next time `src` is updated, which `deploy.sh` does
  whenever it is run, not on the image update.

### Documentation

- `docs/troubleshooting.md` describes the "rollback-failed while the
  application answers" symptom, how to tell it from a failed start, and the
  two overrides.

## [1.23.5] - 2026-11-03

A dependency, hardening and shutdown release, shaped by a code review of the
whole repository. The suite is 513 tests (41 new).

### Security
- **The local sign-in throttle has been inert since it shipped in 1.19.0, and so has the custom post-login redirect.** The form-login block set its success and failure handlers and then called `defaultSuccessUrl("/")` and `failureUrl("/login?error=true")` after them — and each of those *replaces* the handler with a stock one; that is how Spring Security's configurer implements the two calls. So no failed or successful local sign-in ever reached `LoginThrottle`, the break-glass password form was never slowed down, and the redirect after sign-in was Spring's absolute-URL one. The two calls are gone; the handlers carry both URLs themselves. A test spies on the throttle through the real filter chain and checks that a failure and a success both reach it.
- **The standalone HTTPS mode's plain port served the whole application in the clear.** `docker-compose-standalone.yml` publishes port 80 as "redirects to HTTPS", but the HTTP connector only carried a redirect port; nothing told Tomcat that any request had to be confidential, so `http://host/` served the login form and every API call unencrypted. A `CONFIDENTIAL` transport constraint on `/*` now makes port 80 answer every request with a 302 to the same path over HTTPS, and a test starts the real connector to prove it. Not relevant to the Caddy or reverse-proxy modes, where the container never serves the public port.
- **The tenant service-client secret was returned to administrators.** `GET /api/config/server`, and the echo from `POST` and `PUT`, included `clientSecret` — a Super Admin credential for the tenant — in clear. The field is write-only now: accepted on `POST` (required) and `PUT` (blank keeps the stored one), never written out. The OpenAPI document marks it `writeOnly`.
- **Requester e-mails rendered callout fields and the decision note as HTML.** The requester's name and the application's name come from the callout, the note is whatever the approver typed, and the templates interpolated all of them raw into a `text/html` message, so a note of `<a href="…">Re-enter your password</a>` reached the requester as a link from the tool's own sender address. The mail configuration now HTML-escapes every `${…}`; a request without directory attributes no longer breaks the template (it rendered an empty mail before).
- **Sign-out answered any method.** `GET /logout` ended the session, so a third-party page could sign an approver out mid-decision with an image tag. Sign-out is a `POST` with the CSRF token, Spring Security's default; the SPA posts a form.
- **A callout body of any size was read into memory.** `POST /api/approvals/new` is the one public POST; its rate limit counts requests, not bytes. A body over 256 KB is refused with 413 before it is read, the log line for an unparseable body is cut to 500 characters (the whole body used to be logged, so junk posts could rotate the log and take the hour's history with them), the bundled Caddyfile caps bodies at 1 MB and the nginx example sets `client_max_body_size`.
- **CSV exports could carry spreadsheet formulas.** A cell beginning with `=`, `+`, `-` or `@` runs as a formula in Excel or LibreOffice, and the exports include the application name, the requester and the approver's note. Such text values are prefixed with an apostrophe; numbers are left alone.
- **A quote in a callout `userName` reached the SCIM filter.** The fallback lookup built `userName eq "…"` from the callout's attributes, so a value of `x" or userName eq "someone.else` would have resolved someone else's SCIM id and sent every later entitlement change for that request to them. A candidate containing a quote or backslash is skipped and logged.
- **Bodies sent to Access were concatenated strings.** The catalog search (from a path variable any viewer can supply) and the entitlement PUT (from the callout's `resourceUuid` and values read back from Access) are serialised with Jackson now.
- **The bootstrap admin password bypassed the password rules.** It was the one credential the policy never saw: a first run with `OMNISSA_BOOTSTRAP_ADMIN_PASSWORD=admin` went through while the UI refused the same value from a user. The first run now stops with the rule it failed and the variable to fix. An existing install is unaffected (the bootstrap runs only while the user table is empty).
- **swagger-ui 5.34.1, overriding springdoc 3.2.0's 5.34.0.** Its bundled DOMPurify moves from 3.4.16 to 3.4.17, which closes GHSA-cg2g-xh64-v4q7 (critical), GHSA-mrv2-3pqr-j5jr (high) and GHSA-c6gr-qvv4-5v3f (low); the 3.4.13 → 3.4.16 step inside springdoc 3.2.0 had closed two low ones. Relevant because `/swagger-ui/**` is served without a session, although swagger-ui's one `sanitize()` call uses none of the affected modes. The override goes when springdoc manages 5.34.1 or newer.
- **Tomcat 11.0.27 (via Spring Boot 4.1.2) closes the thirty Tomcat advisories that affected 1.23.4's 11.0.24.** Nearly all are in features the tool does not use, such as AJP, HTTP/2, WebSocket endpoints, JSP and Tomcat's own authentication. The one on its request path is CVE-2026-77756 (low): an HTTP/1.0 request that carries `Transfer-Encoding` is now rejected with 400. In the standalone HTTPS mode, CVE-2026-93446 (low, intermittent TLS 1.3 failures) may apply as well.
- **Container hardening.** The four compose files drop every capability (`cap_drop: [ALL]`, `no-new-privileges`; the image runs healthy that way) and carry `stop_grace_period: 15s` (see Fixed). The image removes `/usr/bin/pebble`, a loose Go binary the Ubuntu base ships and nothing here runs: every one of the thirteen scanner findings against the 1.23.4 image (four high) was a Go advisory in it; the Java libraries and OS packages were clean, and the current base is clean too. The session cookie is `SameSite=Lax`; the Caddy compose file marks it `Secure`, and the other templates and the deployment guide say when to. The CI workflow's token is read-only. The host updater ignores a `last-known-good` that is not a full version (the file lives on a mount the container writes to). `deploy.sh` makes the data directory `0700`. The Basic-auth diagnostic strips control characters from the presented username before logging it. The catalog-icon fetch has connect and read timeouts and logs through the logger. The front-end build uses Node 22.23.4, the 2026-10-21 security release (build time only; Node is not in the image).

### Fixed
- **A stop with a Dashboard or Queue tab open took over thirty seconds and was force-killed.** Spring Boot's default shutdown is graceful: Tomcat stops accepting connections and waits, up to 30 s, for in-flight requests to finish. A live-update stream never finishes on its own — `SseController` hands out an emitter with no timeout, held for as long as a tab is — so one open tab held the whole phase (measured on 1.23.4: 32 s from SIGTERM to exit, under a second with no tab) and Docker's default 10 s stop timeout killed the container at every reboot, which is what ZimaOS 1.8.0's upgrade did on 2026-10-24. The controller now completes every stream the moment `ContextClosedEvent` is published, which is before the graceful-shutdown phase begins, and finishes a stream opened after that at once — measured on this build: 1.3 s from SIGTERM to exit with a stream open; the browser's `EventSource` reopens the stream on its own when the new container answers. The compose files add `stop_grace_period: 15s` and the `docker run` examples `--stop-timeout 15` as margin, not as a requirement. Two tests pin it: an open stream completes through the real servlet async path, and a real context close reaches the controller.
- **The post-login redirect depended on a user-provided value** (CodeQL `java/unvalidated-url-redirection`, open since 2026-07-26). The saved request's redirect URL is rebuilt from the interrupted request, which the scanner cannot tell from one an attacker chose. `PostLoginDestination` now uses only its path and query, only when the URL names this site and the path is a plain absolute path — never another host, never a scheme-relative `//host`, never a character outside RFC 3986's — and sends anything else to the Dashboard. Tests cover both sides, end to end through the real filter chain, and the alert closes with this release.
- **Bulk "approve all" and "reject all" skipped the grant and decline logic.** They posted the response to Access and recorded the audit entry, but not through `DecisionService`: no default exclusion lifted, no SCIM id captured, no re-request policy. A bulk approval of a default-excluded app showed "approved" while the user still could not see it. Each unchained request now goes through the same `decide()` a single decision does; chained requests are still skipped, as documented.
- **SECURITY.md and the published documentation left out the paths served without a session for the API reference and the build version.** Both said everything else needs a session, but `/swagger-ui/**`, `/v3/api-docs/**` and `/actuator/info` are served without one. Both list them now, and so does the deck's security slide. The API reference describes the endpoints and returns no data, and the default-deny reverse-proxy pattern in the deployment guide leaves it out.
- **The 1.23.4 notes said a grouped pull request is the only place Dependabot honours `@dependabot unignore`.** It is not. The unignore comments on the original, closed pull requests from July cleared all four ignore conditions on 21 October, before the release, and the same command on the first grouped pull request found nothing left to clear. The 1.23.4 entry, its release notes and the comment in `.github/dependabot.yml` say so now.
- **Documentation that had drifted from the code**, found by the review: SECURITY.md said the callout `OPTIONS` probe "always remains unauthenticated" (it is challenged like the POST since 1.19.9), that privileged entitlement operations need an admin session (an Approver suffices), and — with the deployment guide and `backup.sh` — that backups carry a "Slack signing secret" (removed in 1.16.1; it is the chat webhook URL). `config/application-local.properties.example` listed the OIDC scopes without `group` and the `/acs` issuer the properties file warns against. A startup log line pointed at a setup wizard that does not exist. The ZimaCube compose header now says what its `latest` fallback does.

### Changed
- **Dependencies.** Spring Boot 4.1.2 (Spring Security 7.1.2, Spring Framework 7.0.10, Tomcat 11.0.27, Jackson 3.1.7, Hibernate 7.4.13) and springdoc-openapi 3.2.0, which moves swagger-ui from 5.32.14 to 5.34.0 — overridden to 5.34.1 above. Vite 8.3.5, react-router-dom 7.18.5, Tailwind 4.3.4, `@vitejs/plugin-react` 6.2.1; `docx` 9.15.1 for the product brief. Apart from the newer Swagger UI page and the Tomcat change under Security, the framework bumps on their own changed nothing observable — checked before this release's own changes, the generated OpenAPI document and the built front end were identical to 1.23.4's — and the H2 schema, fresh or upgraded, is unchanged.
- **The reverse-proxy guidance says *set*, not *pass*.** The app trusts `X-Forwarded-Proto` and `X-Forwarded-Host` from whoever sends them, so the proxy must overwrite them from its own view of the request, never forward a client's copy, and port 8081 should be reachable only through it. The deployment guide, README and published documentation say so, and the guide explains that template changes do not reach a CasaOS-adopted app on their own.

### Documentation
- **The October community update is in the repository** as `docs/publish/blog-update.md`, kept as posted, with the reply that corrects it as `blog-update-correction.md`: `@dependabot unignore` does work on closed pull requests, and the force-stop at the ZimaOS reboot was the graceful-shutdown phase held by an open live-update stream, not the database — which this release fixes instead of lengthening the stop window. Both build with `build.sh` alongside the other documents.
- The configuration guide covers the bootstrap password rule, the write-only tenant secret, the Secure-cookie variable and the escaped mail templates; the troubleshooting guide gains the two new startup and sign-in symptoms; the approval-chains guide notes the bulk-decision path; the decks' version stamps and security slide are updated and `slides-fingerprint.json` re-recorded.

## [1.23.4] - 2026-10-21

### Changed
- **Dependencies.** Spring Boot 4.1.1 (Spring Security 7.1.1, Spring Framework 7.0.9, Tomcat 11.0.24, Jackson 3.1.5, Hibernate 7.4.5) and springdoc-openapi 3.1.1, the line built for Boot 4.1, which carries the swagger-ui DOMPurify fix for CVE-2026-75838 — relevant here because `/swagger-ui/**` is served without a session. React and react-dom 19.3.1, Vite 8.3.4. No behaviour change; the suite is 472 tests.
- **Dependabot groups minor and patch updates per ecosystem** (`maven-minor-patch`, `npm-minor-patch`; majors stay individual). The `@dependabot ignore this major version` replies from July, given when the project was on Boot 3, springdoc 2, Vite 5 and Tailwind 3, had left standing ignore conditions covering the majors the project now lives on, so Boot 4.1.1, springdoc 3.1.1 and Vite 8.3 never got a pull request. `@dependabot unignore`, posted on the original closed pull requests, cleared all four conditions before the release.

### Fixed
- **The documentation site's favicon 404'd on every page.** The theme's layout asks for `/favicon.ico` and the site never shipped one — the one request on the site that still failed after a full link check (87 links across the 11 pages; the only other non-200 is the community forum's bot check, which a browser passes). The app's icon is now `docs/favicon.ico`.
- **NOTICE.md and the other repository files were unreachable from the documentation site.** Every guide linked them with a parent-relative path (`../NOTICE.md`, `../SECURITY.md`, `../README.md#roles`, the ZimaCube scripts and env template), which GitHub renders correctly but which escapes the GitHub Pages site — it serves only `docs/`, so the links resolved to `squidlyman.github.io/NOTICE.md` and 404d. Twenty links across nine guides now point at the files on GitHub. Reported by a reader of the published post.
- **The configuration and setup guides said every user who signs in with Omnissa Access "receives full admin access".** Stale since roles arrived in 1.16.1: a successful sign-in grants Viewer and nothing more until a group in `OMNISSA_ROLE_MAP` matches. Both guides say so now.

### Documentation
- **The blog post is published** — *Approvals for Omnissa Access, Without the Guesswork*, on the Omnissa Community forums (2026-09-29). Linked from the README's documentation list, the documentation site's project links, the published documentation's resources and the deck's resources slide; the blog source is dated September 2026.
- The README's architecture table named Spring Boot 3.2.5; it names Spring Boot 4.1.

## [1.23.3] - 2026-09-28

### Fixed
- **Sign in with Omnissa Access could end on a Whitelabel 404 at `/apple-touch-icon-precomposed.png?continue`.** Safari fetches that icon on its own for its Favorites and Start pages. The unauthenticated probe was saved as the post-login destination — the request cache excluded only `/api/**` — and the login success handler replayed it onto a file that did not exist. A request is now saved only when it is a page navigation: a GET outside `/api` whose Accept header asks for HTML and whose path has no file extension, so a chat deep link still survives the round-trip while an icon, script or API call never becomes where a user lands. Both apple-touch-icon names are served without a session. Six tests pin the line from both sides; the suite is 472 tests.

## [1.23.2] - 2026-09-28

### Changed
- **Dependencies.** React and react-dom 19.3.0 with matching `@types`, react-router-dom 7.18.4 — no behaviour change. The publish workflow's artifact actions moved to upload-artifact v7 and download-artifact v8; v8 fails the run on a digest mismatch when the build matrix hands its image digests to the merge job, which is the behaviour wanted for the file that decides what gets tagged.

### Fixed
- **The ZimaCube env template defined the callout credential pair twice.** `OMNISSA_API_USERNAME` / `OMNISSA_API_PASSWORD` appeared commented in an older *Callout endpoint security* block and again, blank and uncommented, in the later block that explains they are required. A tester who filled in the first pair kept the blank second one, and because an env file's last assignment wins the guard saw empty credentials and refused to start — with the tenant lines set, on a loop. Found on the third new-tester run, connecting to a tenant from Docker Desktop. The template now carries the pair once, with the rate limit and the unauthenticated acknowledgement beside it, and the troubleshooting guide says how to spot a duplicate.
- **The service client's required role is stated.** The setup guide said the `ApprovalService` client "needs admin rights" only in the consent-auto-disable note; a new tester creating it with scope Admin and no admin role gets 403s and an *Unreachable* tile. Setup guide, published documentation, Help and the deck now say: scope **Admin**, admin role **Super Admin**, required. The figure is now the Add Client form itself, which shows Admin Roles as a required field.
- **The env template also shipped the admin OAuth2 block uncommented with placeholder values** — `ApprovalAdmin`, `approvals.example.com`, a `tenant.us1…` issuer — so a fresh install showed a live *Sign in with Omnissa Access* button pointing at a tenant that does not exist. Found by the second new-tester run, in Docker Desktop. The block ships commented now, beside the tenant block fixed in 1.23.1, and the template's header says the bootstrap admin password is the one value to fill in.

### Documentation
- **The blog post's *Deploying It* section has figures.** The install as a terminal session on macOS and on Windows PowerShell (pull, template, run, and the two requests that prove readiness and version), the login page of a fresh install, and the Dashboard's tenant tile reading *Connected* once the service client is in — the last taken on a real second tenant, hostname replaced.
- **Two published-documentation figures catch up with their sources.** `docs/publish/assets/login-notice.png` (Figure 25, added with the login-page notice) was referenced but never committed, so the page rendered a broken image on GitHub; and `access-service-client.png` still showed the old *Client Configuration* view after the setup guide's figure became the Add Client form. Both are the copies `build.sh` derives from `docs/images/`.
- **The env templates say what to fill in, by stage.** Both templates open with the same three-stage list — no tenant (the admin password alone), connect a tenant (the three bootstrap lines and the callout pair, all five together, with what the service client must be), sign in with Omnissa Access (the four OIDC values and the role map) — and the same table is in the deployment guide under *What to fill in*, the published documentation §4.1, and the README quick start, with the configuration reference pointing at it. Written after three new-tester runs each stalled on a different one of these.
- **The product brief is generated now.** The one-page brief was a Claude Design page printed to PDF on 3 August with no source in the repository, so it silently fell three releases behind. `docs/publish/brief.js` (docx-js) reproduces its layout and is built by `build.sh` with the release version stamped, alongside the four markdown documents; its *Monitoring & troubleshooting* card became *Approved updates*, and the Deploy strip names both image architectures.
- A figure of the login page with a custom notice, in the configuration guide and the published documentation (§2.11, Figure 25; later figures renumbered).

## [1.23.1] - 2026-09-22

### Changed
- **The image is published for `linux/arm64` as well as `linux/amd64`.** A new-tester install on an Apple Silicon Mac ran the amd64 image under emulation with a platform-mismatch warning. Each architecture is now built natively on a runner of its own kind and merged into one multi-platform manifest per tag; tags are created only once both builds exist, so a tag never points at half an image. The updater's digest check compares the index digest and is unaffected.

### Fixed
- **A first run from the README crash-looped.** Both env-file templates shipped the tenant block uncommented with a placeholder hostname, so a new install that followed "use the template" told the application it had a tenant, the callout-authentication guard found no credentials, and startup was refused — on a loop, under `--restart unless-stopped`. Found by installing on a clean Mac exactly as the README says. The templates now ship the tenant block commented and say why; the README's quick start says to leave it so until there is a tenant; and the refusal message itself names the third way out (no tenant yet → remove `OMNISSA_BOOTSTRAP_URL`).

### Changed
- **`latest` now means the newest release.** It used to be re-pointed by every merge to `main`, so a first-time install from the README's `:latest` could land on an unreleased build. It now moves only when a `v*` tag is published, alongside the immutable `N.N.N` tag; a push to `main` publishes the commit sha and nothing else. Nothing changes for a pinned install — the Dashboard approval still sets the exact version.

## [1.23.0] - 2026-09-20

### Added
- **The login-page notice is configurable.** The legal & non-production disclaimer at the foot of the login page can be replaced with an operator's own notice — `OMNISSA_UI_LOGIN_NOTICE` under `OMNISSA_UI_LOGIN_NOTICE_TITLE` (default *Notice*), rendered as plain text in a neutral style, with a literal `\n` as a line break — or removed with `OMNISSA_UI_DISCLAIMER_DISABLED=true`, which shows nothing there and wins if both are set. The choice is resolved in one place on the server and logged at startup: a disabled disclaimer is a warning, and a custom notice that the disable flag renders moot is a warning naming it. The Help page, README and published documents keep the legal text.

### Documentation
- **The update feature is pictured.** Eight figures captured from a seeded local instance — the Dashboard with a release detected, the approve dialog, a rollback below the security floor with its typed confirmation, the applying and unanswered notices, the host's verdict (deployed and rolled back), and the audit rows — placed in the deployment, configuration and troubleshooting guides, the README, the published documentation (new §2.19 *Updates*; later figures renumbered) and the blog post.

## [1.22.1] - 2026-09-04

### Fixed
- **A confirmed rollback below the floor was refused by the host anyway.** The console made the administrator type the version, then the updater refused the request unless its unit had been hand-edited to allow it — the override existed in one place and was enforced in another. The confirmation now travels with the request (`confirmed=below-floor` on a second line) and the host honours exactly that; a request without it, dropped in by hand, is still refused.
- **A second approval made while the host was working was silently deleted** by the first run's clean-up, because the request was consumed at the end. The updater now renames it to `update-applying` the moment it starts — the Dashboard shows *the host is applying it now*, the path unit cannot re-fire, and a new request survives. The console also allows one deployment at a time (a second is refused while one is pending or applying), but replaces a request the host has not touched in ten minutes, so a missing updater cannot lock the console out.
- **Rollback could leave the container down** if the registry went away between the pull and the failure: the re-pull of the previous tag failed and the recreate behind it never ran. The previous image is local; the updater now recreates from it regardless.
- **`deploy.sh 1.99.0` rewrote the pin before finding out the version does not exist**, leaving the compose file pointing at nothing for the next CasaOS recreate. It now proves the manifest exists first, and writes the same `update-result` the updater does, so a deploy made from the host clears a stale *rolled back* verdict on the Dashboard — which otherwise stayed there for good.
- **A bad `OMNISSA_UPDATE_CHECK_INTERVAL` stopped the application from starting** — `@Scheduled` parses the property itself, and an approval tool that will not boot over an update-check typo is the wrong trade. An unreadable value now falls back to `P1D` with a warning; anything under `PT5M` is raised to `PT5M` so a typo cannot hammer the registry from every install that made it.
- Two approvals racing past the pending check shared one temp filename; the intent is now written through a uniquely named temp file. A `reason` in `update-result` is forced onto one line and the reader takes the first occurrence of each key, so a host error message can never redefine the verdict.
- The updater and `deploy.sh` share a lock, so a console approval and a hand-run deploy cannot interleave edits to the same compose file. The updater no longer runs `docker image prune` — that pruned every dangling image on a shared host, and the previous tag is wanted in cache for rollback.
- **The update check could throw after all.** A registry error message longer than the status row's column (a captive portal's HTML in a Jackson parse error will do it) failed the save, which sat outside the fail-soft block — the button returned 500, the scheduler failed identically for ever, and the Dashboard kept showing a green, stale *up to date*. The message is truncated and the save is inside the guard; nothing escapes `check()`.
- **An empty tag list wiped every known version.** A registry incident, or a wrong repository, answered with no `N.N.N` tags; the list was overwritten with nothing and no error recorded, so every approval — rollback included — was refused until the registry recovered. The previous list is kept and *no release versions* is recorded as the error.
- **"Check now" raced the scheduler.** Two checks interleaving load→save on the singleton row could lose the once-only announcement stamp and re-announce the same version. One check runs at a time; a second caller gets the last-known result.
- **One notifier throwing discarded the other's delivery.** The e-mail path called a tenant precondition outside its guard; with both channels on, a webhook that delivered was forgotten and the chat channel got the same announcement on every check. Channels are isolated, and the e-mail no longer requires a tenant.
- **The registry answer was read without a cap** and redirects were followed with the token. The body is read through a 1 MB limit, a redirect is refused, `Link: rel="next"` pages are followed (up to ten), and a repository that is not `owner/name` falls back to the default with a warning instead of producing confusing failures.
- **A host-written timestamp outside `Date`'s range** made `GET /api/updates/status` throw for every user; any malformed verdict now reads as *nothing to report*.
- **The Dashboard hid its own controls while a request was pending**, so after the ten-minute window there was still no button to press, and `OMNISSA_UPDATE_CHECK_ENABLED=false` hid a pending request and the host's verdict along with the detection. The pending notice now sits alongside the controls (amber, with the reason, once stale); the verdict has a **Dismiss** for administrators, audited as `update-result-dismissed`; and turning off the daily check hides only the detection. An approval whose request could not be written leaves a compensating `update-approval-failed` audit row rather than a lone approval.
- **The updater's rollback could report a clean revert over an outage.** If the previous version did not come back up either, the verdict was still *rolled back*; it is now *rollback-failed*, and the Dashboard says so. The rollback target is the last version the host *proved* (`last-known-good`), not whatever the compose file says — a run killed between pinning and verifying no longer poisons the next one. The pin is rewritten by pattern at write time rather than by a line number captured earlier, and a health probe that cannot find the LAN address fails the run instead of silently trying loopback.
- **Nothing consumed an approval on a host that was not the ZimaCube.** The mount was there, the console approved, and the request was never read. `deploy/updater/install.sh` installs the same updater on any systemd host; the Dashboard now says *nothing has picked it up* after ten minutes either way.

### Changed
- **No more moving `major.minor` image tag.** `publish.yml` publishes `N.N.N` once from a `v*` tag, and `latest` plus a commit sha from `main`; nothing else. The only reason to publish `1.22` was so that someone could pin to it, and a moving pin is what the updater exists to end.
- The seven `OMNISSA_UPDATE_*` settings are listed in both `.env.example` files; Troubleshooting gains *A deployment was refused, failed, or rolled back*.

## [1.22.0] - 2026-09-04

### Added
- **Update detection (#83, part 1 of 3).** The tool now polls the public container registry for newer release tags and shows the result on the Dashboard: *Update available — 1.22.0 (running 1.21.1)*, or *You're up to date · last checked …*, with a **Check now** button for administrators. **Detection only** — nothing installs without an explicit approval, which is the next part; the container never restarts itself, because that would need the Docker socket, the privilege trade already rejected for Watchtower. ZimaOS v1.7 has no "check for updates" for an externally-managed container, so this is the only place a newer release can appear.
  - Runs on **its own scheduler thread**, following escalation's 1.21.0 precedent: every other job shares one, and a registry that hangs must not be able to stall JIT expiry.
  - **Asks the registry for a 1000-tag page.** `tags/list` truncates at 100 with no indication; the repository has 197 tags, and on the default page the newest minor line was simply absent while `GET /manifests/` resolved it fine. A checker that misses this under-reports forever.
  - **Compares versions numerically.** Sorted as strings, the registry's published tags put `1.9.5` above `1.21.1` — twelve minors behind. A string comparator would report `1.9.5` as newest today and never fire again.
  - **Fails soft.** A registry outage is recorded on the persisted status and shown as *last check failed*; the previous answer stays visible with its timestamp.
  - **Announces a version once.** The announced version is persisted, so a container restart — which this feature will cause — does not repeat it. Until a real channel exists, the only notifier is the log.
  - `/actuator/info` is exposed unauthenticated with the build version, so a deploy can be verified against what actually came up. Liveness cannot prove that; it is `UP` on any version.
  - New: `OMNISSA_UPDATE_CHECK_ENABLED`, `OMNISSA_UPDATE_CHECK_INTERVAL` (ISO-8601), `OMNISSA_UPDATE_REGISTRY_REPO`.
- **Update approval (#83, part 2 of 3).** An administrator picks a version — the newest, or any published release for rollback — and the tool writes a one-line request to a control directory for a host-side updater. That is the whole of what the application does; pulling, recreating and verifying stay on the host, where the Docker privilege already is.
  - **Admin-only.** Deploying an image is the most privileged act in the tool. Approver, Viewer and Auditor see the banner and get 403 on the rest.
  - **Rollback floor at 1.19.5.** Below it the picker refuses until the version is typed again, and the refusal names what the rollback reopens — unauthenticated callout ingest, the exempt `OPTIONS` probe, the fail-open Slack approver map. Between 1.19.5 and 1.19.8 it warns instead: callouts are refused with 401 there, a break rather than a hole. The floor is a constant, not a setting.
  - **Audited first, or not at all.** A new `update-approved` event carries target, previous version and administrator, and is written through a variant of the audit service that *does not* swallow a persistence failure — the approval aborts if the row cannot be committed, because a restart follows within seconds and a deploy with no trace of who asked is the worse outcome.
  - **Validated before anything is touched.** The target must be a release the registry actually listed; `1.99.0` matches the version regex and would otherwise leave the host with a rewritten compose and a stopped container.
  - **The control directory is its own mount** (`/app/control`), added to every shipped compose file. `/app/data` is what backup archives, and a stale request restored from an archive must never trigger a deploy.
  - **Announcements are opt-in per channel** — webhook, reusing `WEBHOOK_URL` and its format, and e-mail through the existing relay — and fire once per version, remembered across restarts.
  - Help's *Updates* section is rewritten around detection and approval.
  - New: `OMNISSA_UPDATE_NOTIFY_WEBHOOK`, `OMNISSA_UPDATE_NOTIFY_EMAIL`, `OMNISSA_UPDATE_NOTIFY_EMAIL_TO`, `OMNISSA_UPDATE_CONTROL_DIR`.
- **The updater (#83, part 3 of 3).** The host side of an approval: `deploy/zimacube/update.sh` with a systemd path unit that fires when `update-requested` appears in the control mount. It resolves the compose file that actually owns the container from the container's labels — after CasaOS adoption that is its copy under a random app id, and this repository's file governs nothing — validates the version against the registry, rewrites the pin, pulls, recreates, and **proves the result**: the running image's digest must equal the registry's for that tag *and* `/actuator/info` must report the target. `/actuator/health` is `UP` on any version and would have passed a deploy that changed nothing. Any failure restores the previous pin and recreates; the verdict is written to `update-result` and the Dashboard shows it, because the container that comes back after a rollback is the old one and nothing in its own state says anything happened.
  - `deploy.sh <version>` pins and deploys by hand, in whichever compose file is in charge, and installs the updater units. Its summary now prints the digest and reported version.
  - The image is pinned to the **immutable full version**. A moving `major.minor` pin let any pull — a CasaOS tile click, a settings save — upgrade with nobody approving; that path is closed. A bare `docker compose pull` now changes nothing.
  - The host refuses a version below the rollback floor unless the unit opts in (`OMNISSA_UPDATE_ALLOW_BELOW_FLOOR=yes`), so a file dropped into the directory by hand does not inherit the console's typed override.

### Changed
- **Version tags are published once, from a `v*` git tag.** CI used to re-publish the pom version on every push to `main`, so an "immutable" tag like `1.21.1` moved onto different content with every merge and pinning to it pinned nothing. A push to `main` now publishes `latest` and the commit sha only.

### Removed
- **The Watchtower profile.** It needed the Docker socket inside a container and upgraded on its own schedule with nobody approving. Both objections are what the updater exists to answer. The `autoupdate` profile, the `com.centurylinklabs.watchtower.enable` label, and every reference in the docs, README, Help page and blog post are gone; the 1.1.1 changelog entry stays as history.
- The running version comes from Maven `build-info` rather than the jar manifest, so it is present when running from an IDE too. The dashboard tile used to read `dev` there.

### Tests
- 395 → 427.

## [1.21.1] - 2026-08-03

### Fixed
- **The Chains page and the Help page both said a stage requires "either a role or an Access group".** Named-person stages shipped in 1.21.0, so the sentence had been wrong since the moment it was published — in the two places somebody reads to find out what a stage can be. Both now say a stage requires anyone holding a role, anyone in a specific Access group, **or one named person**. The 1.20.0 release notes keep the old wording, which was accurate for that release.

### Documentation
- **Screenshots retaken for the v1.21.0 interface.** The Help contents list still showed 19 entries where there are now 21, the Chains figure predated named-person stages, and the audit figure was a full-page capture too tall to read as a figure. Ownership, escalation and the chain stage editor had no figures at all — §2.8 Ownership and Escalation had none, and now has four. Every capture comes from a locally-seeded instance carrying fabricated data, so nothing is masked and the states shown are states the tool actually produced.
- **The published audit figure had grown a black band across its bottom quarter.** `build.sh` crops that capture to a fixed 2760px before scaling, a height chosen when the source was 5400px tall; shortening the source took it under that, and Pillow *pads* a crop that runs past the edge instead of clipping it. The crop is clamped to the source height, so the step no longer depends on how tall the next capture happens to be.

## [1.21.0] - 2026-08-03

### Added
- **Ownership: claim, assign and release (#51).** An approver can take visible ownership of a pending request, hand it to a named approver, or release it back to the pool; the owner shows as a badge in the queue. **Ownership is advisory and never authorization** — any approver can decide any request no matter who holds it, because a claim that could block a decision would make a request undecidable the moment its owner went on leave. Claiming does not steal somebody else's claim, but any approver may release any claim, so a request is never welded to somebody who has left. The Assign picker is resolved live from the Access groups already mapped to the Approver and Admin roles — there is no separate approver list to maintain.
- **Escalation (#51).** Configured on an expiry rule, so one rule reads "nudge after 4 hours, then auto-reject after 3 days". A request pending past the threshold notifies the chat channel *and* pushes a Hub Notification to the approvers themselves. It honours the rule's own application-name pattern and group, so Finance apps can escalate without escalating everything. **Escalate now** skips the remaining timer — the only way to confirm a rule is wired up correctly without waiting — and is audited as the administrator rather than as the timer. An unactioned claim is auto-released, because an abandoned claim reads as "handled" to everyone else, which is worse than no claim at all.
- **Approval chain stages can name one individual.** `approverType` gains `USER` alongside `ROLE` and `GROUP`, matched against the acting session's own identity (username or email as they sign in). Unlike a group stage this works for local accounts. It is also the narrowest option and so the only one that becomes undecidable when that person leaves — the existing administrator override is what keeps that from being a dead end.

### Fixed
- **Saving a chain's stages worked once and failed every time after.** `deleteByChainId` is a derived delete, which needs an active transaction to issue its DELETE, and nothing supplied one — so the outcome depended entirely on whether there was anything to delete. The first save found no existing stages, issued no DELETE and appeared to work; every save after it hit rows and returned `Internal Server Error`. **Deleting a chain that had stages failed identically**, having only ever been exercised on empty chains. The delete and re-insert are now also one unit of work: a failure between them would have left a chain with its old stages gone and its new ones missing, and a chain with no stages silently matches nothing.
- **The Chains editor gave no feedback at all.** Unsaved edits, a successful save and a failed save were indistinguishable — all three looked like nothing happening. It now shows *Unsaved changes* against what the server last confirmed, *✓ Stages saved* on success, disables Save when there is nothing to save, and carries an Unsaved badge on the chain header so collapsing the editor cannot hide pending edits.
- **Five audit actions rendered grey** for want of a registered style: `request-claimed`, `request-released` and `request-escalated` from this release, plus `chain-matched` and `stage-approved`, which 1.20.0 added to the backend without adding to the interface.
- **A duration of zero rendered as "0 days".** Zero became reachable once escalation started reporting how long a request had been pending — a request escalated manually on arrival is zero minutes old.

### Changed
- **Escalation runs on its own thread pool**, the only job in the tool that has one. It is the first scheduled job that must make answer-bearing network calls while needing the result synchronously, so a failed delivery can be retried rather than recorded as a summons that never happened. On the shared scheduler thread those requirements conflict: a slow tenant would stall JIT expiry, and that fails silently — time-bound access would never expire while every health check stayed green. Its liveness is reported alongside the other jobs with a 20-minute tolerance; reusing the hourly one would hide a 35-cycle stall.

## [1.20.0] - 2026-08-02

### Added
- **Multi-stage approval chains (#53).** A chain requires sequential approval by different stages — matched by application-name pattern and/or Access group — before a request reaches Omnissa Access, instead of any one approver deciding it outright. Each stage requires either anyone holding a role or anyone in a specific Access group; approving a non-final stage never contacts Access, while rejecting at any stage rejects the whole request immediately. Admins may always decide any stage, the same break-glass precedent used elsewhere in the tool. Managed on the new **Chains** page; auto-approval rules never decide a chain-matched request. Not yet included: a per-stage timeout independent of the whole-request expiry rule, and stages that require one specific named individual rather than a role or group.
- **Hub Notifications, as an additional (notify-only) delivery channel.** Whoever is eligible for an approval chain's current stage is pushed a Hub Notification when a request enters a chain and after every stage advance, if the tenant has Hub Notifications enabled. Deliberately never carries an action button — every decision still happens by signing in to the tool, the same reasoning that keeps Slack/Teams approvals as deep links rather than inline callbacks.
- **Directory profile capture at OIDC login.** Email, name, and (where the tenant sends them) phone/UPN are captured for a signed-in OIDC user and kept keyed on the same identity string the audit trail already uses — laying groundwork for resolving a notification recipient without a live Access lookup.
- **SCIM group-member resolution.** A tested capability for resolving an Access group's members, live, with their contact attributes — the basis for the role-stage and group-stage recipient resolution above.

### Changed
- **The Access API client now caches its OAuth token instead of fetching one on every single call.** Every call site constructs a fresh client per call, so the cache is keyed by tenant and shared across all of them. The reachability tile's probe deliberately still bypasses the cache — it has to stay a live call, or a healthy cached token could report a dead tenant as reachable for its whole token lifetime.

### Fixed
- **Changing a local account's roles always failed with a 500.** The fix that replaced an account's role list handed the database layer an immutable list; saving then tried to clear it in place and threw. Deterministic — every attempt to change a local account's roles failed, silently, since local account management shipped. Nothing exercised the endpoint through its real save path before, which is how it went unnoticed.

## [1.19.12] - 2026-07-31

### Changed
- **The in-app Help now says how to configure the callout credentials so they actually take effect.** The previous text was accurate and still incomplete: it named the two variables and said they were required, but omitted the step that matters most — **press Save in the Access approvals settings afterwards, even if nothing on that screen changed**. Access decides whether an endpoint requires authentication by probing it, and only re-decides when those settings are saved. Following the old instructions exactly produced the failure this release series spent its length diagnosing: correct credentials on both sides, every callout rejected, no requests arriving.
- Help also records the two Access behaviours that make the log readable: credentials are never sent up front, so a single unauthenticated attempt is the normal first half of the exchange rather than a fault; and each callout is delivered from more than one node, so the same request arriving twice is expected and the second copy is discarded.

### Documentation
- Published release notes gained the six releases that had shipped without them (1.19.6 → 1.19.11), plus the release summary and image list.
- The feature summary gained a section covering the one internet-facing endpoint: mandatory ingest authentication, the probe that has to be challenged, the unforgeable rate-limit key, idempotent ingest, and diagnosable rejections.
- The complete documentation records the three undocumented Access behaviours discovered while making authentication work.
- No screenshots changed. Every change in 1.19.5 through 1.19.12 was backend, configuration or logging; the only interface edit was Help text inside an existing section, so the contents list is still nineteen entries and the figure remains accurate.

## [1.19.11] - 2026-07-31

### Fixed
- **A challenge was being logged as a failure.** Omnissa Access does not send credentials preemptively: every callout starts with an unauthenticated attempt, collects the `401`, and is retried with credentials — often from a different egress address, since Access delivers from several nodes. The bare first attempt is half of a working handshake, and it was being reported as `Rejected callout request … its approvals settings have no credentials saved`.

  That message was **false on a correctly configured tenant**, emitted on every single callout, and shipped to syslog. It was also the direct cause of hours spent investigating the reverse proxy, HTTP Digest and console field-length limits — none of which were ever the problem. A log line that asserts a cause it has not established is worse than one that says nothing.

  The first leg is now logged at INFO and described as what it is. The warning is earned rather than assumed: it appears when credentials are presented and are **wrong**, when nothing has **ever** authenticated, or when challenges go **unanswered repeatedly** — the three cases that actually mean something is broken. A success resets the count, so ordinary traffic never accumulates toward a warning.

## [1.19.10] - 2026-07-31

### Fixed
- **A duplicate callout took the whole request out.** Omnissa Access delivers each callout from more than one node: two POSTs carrying the same `requestId` arrived 25ms apart from different egress addresses and both were ingested. `findByRequestId` returned a single entity, so two matching rows threw `IncorrectResultSizeDataAccessException` — and all **sixteen** of its call sites started returning 500. The request could not be opened, decided, swept or pulled; the queue showed two rows and both answered "Request not found".

  Ingest is now idempotent: a callout whose `requestId` is already stored is acknowledged with `200` and not stored again. `200` is deliberate — from the sender's point of view delivery *did* succeed, and answering anything else invites an at-least-once sender to retry harder.

  Lookups also tolerate duplicates already in the database, returning the earliest row and warning. Without that, a deployment which already had a duplicate stayed broken until someone edited the database by hand.

### Notes
- **This defect was created by fixing another one.** While callout authentication was broken, one delivery leg was always rejected with a 401, so only one copy ever reached the database — a failing handshake was accidentally deduplicating the queue. 1.19.9 made authentication work, both legs landed, and the latent bug surfaced immediately.
- At-least-once delivery is the sender behaving correctly. Guaranteeing delivery and guaranteeing no duplicates cannot both be had across a network, so the receiver is required to be idempotent. That was our omission, not Access's.

## [1.19.9] - 2026-07-31

### Fixed
- **The OPTIONS exemption was the reason callout authentication never engaged.** Omnissa Access decides whether this endpoint requires credentials by probing it with `OPTIONS`, and only re-decides when its approvals settings are saved. Answering that probe unauthenticated told Access none were needed, so every callout arrived with no `Authorization` header while the tenant held a valid username and password.

  Observed on a live tenant rather than reasoned about: with the probe exempt, callouts arrived bare indefinitely. Challenging it and re-saving the approvals settings produced an **authenticated probe within seconds** and an **accepted callout immediately after**. `OMNISSA_API_CHALLENGE_OPTIONS` now defaults to `true`; setting it to `false` re-creates the defect and logs a warning saying so.

  The exemption existed so the approvals settings could be saved at all. That turned out to be unnecessary — Access answers the challenge.

### Added
- An authenticated callout is now logged with its **content type**, so the two message types Access posts to this path (`approval.message+json` and `messaging.message+json`) can be told apart. This matters: the messaging variant has been observed arriving unauthenticated *after* the fix, and knowing which type authenticates is the difference between solved and solved-for-one-case.

### Notes
- Two tests asserted the old behaviour and were rewritten: `optionsPassesEvenWhenAuthConfigured` required the exemption that turned out to be the defect. That is the second time in this release series a passing test held a defect in place.
- **Upgrading:** after setting `OMNISSA_API_USERNAME` / `OMNISSA_API_PASSWORD`, you must **press Save in the Access approvals settings**. That save is what makes Access re-probe and learn credentials are required. Without it Access keeps posting unauthenticated no matter what either side is configured with.

## [1.19.8] - 2026-07-31

### Added
- **`OMNISSA_API_CHALLENGE_OPTIONS`** (default `false`) — challenge the Omnissa Access `OPTIONS` probe instead of exempting it.

  The exemption exists because Access sends an unauthenticated `OPTIONS` when its approvals settings are saved, and without it those settings cannot be saved. It is also the **only** place this endpoint departs from the original `vidm-approval` reference implementation, which ran **Spring Boot 1.4.2** with `spring-boot-starter-security` on the classpath and no security configuration. In Boot 1.x that means `SecurityAutoConfiguration` secures *every* request with HTTP Basic — the probe included.

  If Access uses the probe to decide whether an endpoint requires credentials, exempting it teaches Access that none are needed. That is consistent with everything observed: the tenant holds a username and password, the probe succeeds, and callouts arrive with no `Authorization` header while a later 401 challenge is ignored.

  A hypothesis under test, so it is a flag, it is off by default, and enabling it may stop Access saving its approvals settings — the known cost, and immediately reversible.

### Notes
- This corrects a conclusion recorded during 1.19.7's investigation. The original project's `application.properties` contains no authentication settings, which was read as "the reference implementation ran unauthenticated". Its `pom.xml` shows otherwise: with Boot 1.x, the *absence* of security configuration **is** the authentication. Access can evidently send Basic credentials, and the question is what makes it decide to.

## [1.19.7] - 2026-07-31

### Added
- **A rejected callout now lists everything the caller sent** — every header name, any query-parameter names, the content type, and the length of anything credential-shaped. Names and lengths only; no value is ever logged, and tests assert their absence, because these lines ship to syslog over UDP.

  1.19.6 reported whether the *Basic* credentials were right, which silently assumes the caller uses `Authorization` at all. Omnissa Access stores a username and password for this callout and demonstrably sends neither there. With only the previous message, "sends its credentials under another name" and "sends no credentials" are indistinguishable — and the log stated the second as though it were established fact. It was not.

  Established by testing rather than assumed: Basic credentials sent by an ordinary client survive the full external path — F5, UAG Identity Bridging reverse proxy, nginx — and authenticate correctly. Every hop is exonerated. What Access itself puts on the request is the one thing still unobserved, and this is the instrument for observing it.

## [1.19.6] - 2026-07-31

### Fixed
- **Four places still described the callout endpoint as optionally authenticated**, after 1.19.5 made authentication mandatory on a tenant-configured install. The worst was the **in-app Help page**, which told operators the Username and Password fields in the Access console "are only required if API Basic authentication is enabled" — advice that now contradicts an application which refuses to start without them. Also corrected in `README.md`, `docs/deployment.md` and `docs/troubleshooting.md`.

  Documentation drift is the same defect as any other here: the previous release's own notes record that "the configuration reference documented a blank client-id as the way to run local-only and that configuration failed to start". Shipping a security change while the help text still describes the old posture recreates exactly that.

- The Help page now records what a mismatch actually looks like: **Access does not verify the credentials when you save them**, so a wrong value is not rejected at the console. It surfaces later as callouts returning 401 and new requests never reaching the queue — which is indistinguishable from an outage unless you read the log.

### Changed
- `docs/deployment.md` points at the trusted-proxy guidance, since a default-deny proxy is precisely the deployment where `OMNISSA_SECURITY_TRUSTED_PROXY_HOPS` needs setting.

### Added
- **A rejected callout now says why.** Every 401 logged the same sentence, so "Omnissa Access sent no credentials because its approvals settings were never saved with them" and "Access sent the wrong ones" were indistinguishable — and they need opposite fixes. The log now names what the caller presented: whether an `Authorization` header arrived at all, which scheme it used, the username it presented, and the *length* of the secret it presented against the length expected. A shorter length is what a console field with a lower limit produces, so truncation is now visible rather than inferred.

  Only caller-supplied values are logged. Neither the configured password nor the presented one appears, at any length — these logs ship to syslog, and a test asserts their absence rather than trusting the implementation.

## [1.19.5] - 2026-07-30

### Security
- **The client address used for rate limiting could be chosen by the caller.** Three copies of the same helper — in `RateLimitFilter`, `LoginThrottleFilter` and `SecurityConfig` — took the **first** `X-Forwarded-For` entry. Proxies *append* to that header, so the leftmost value is supplied by whoever sent the request. Varying it produced a fresh bucket every time, which bypassed the callout rate limit and, more seriously, **the brute-force throttle protecting the break-glass local admin password**. Addresses are now counted from the right, controlled by `OMNISSA_SECURITY_TRUSTED_PROXY_HOPS` (default `0`: believe nothing in the header, use the socket peer).
- **`getRemoteAddr()` was not a safe fallback either.** `server.forward-headers-strategy=framework` puts Spring's `ForwardedHeaderFilter` in the chain, which rewrites the remote address from that same first `X-Forwarded-For` entry and then strips the header. The socket peer is now captured by a `ServletRequestListener`, which runs before any filter — a filter would have depended on an ordering tie with Boot's own registration, and ties are unspecified.
- **The callout endpoint accepted anonymous requests by default.** Basic auth on `POST /api/approvals/new` existed but was blank out of the box, so the shipped configuration was the open one and nothing said so. An injected request is indistinguishable from a real one in the queue, and approving it grants a real entitlement. On a tenant-configured install the application now refuses to start without either `OMNISSA_API_USERNAME` or `OMNISSA_API_ALLOW_UNAUTHENTICATED=true`.

### Added
- `OMNISSA_SECURITY_TRUSTED_PROXY_HOPS` (default `0`) and `OMNISSA_API_ALLOW_UNAUTHENTICATED` (default `false`).
- The first request carrying `X-Forwarded-For` is logged with the chain received and the address selected, so the hop count is counted from a real request rather than guessed.

### Notes
- **Upgrading requires an environment change** on any install with `OMNISSA_BOOTSTRAP_URL` set: add API credentials — entering the same values under **Settings → Approvals** in the Access console — or set the acknowledgement. Without one the container will not start.
- A first run still needs no configuration at all. The requirement begins only once a tenant is configured, because until then there is no entitlement an injected request could reach; 1.19.2's "it starts before you configure anything" is unchanged.

## [1.19.4] - 2026-07-28

### Fixed
- **SMTP operations were unbounded.** `MailNotification` sends synchronously and `application.properties` set none of `mail.smtp.connectiontimeout`, `mail.smtp.timeout` or `mail.smtp.writetimeout` — Jakarta Mail defaults all three to **infinite**. A relay that silently drops packets rather than refusing the connection, which is what a firewalled port 25 does and is ordinary rather than exotic, parked the sending thread with no recovery short of a restart. A refused connection fails fast and was never the problem; a blackholed one is.

  All three are now 10 seconds. Today the affected thread belongs to the request that made a decision, so the damage was one stuck response — bad but survivable, and visible to the person waiting. The reason this is worth fixing ahead of the feature that prompted it: every `@Scheduled` job shares a single thread, so the same hang reached from a sweep would also stop JIT expiry, and time-bound access would silently never expire while every health check stayed green.

  Asserted against the configured `JavaMailSender` rather than against the properties file, because those are different claims — a misspelled key, a move to a profile-specific file, or a hand-built sender bean would each leave the properties present and the sender unbounded.

### Tests
- 267 → 269.

## [1.19.3] - 2026-07-28

### Fixed
- **Expiry rules ignored `appPattern` and `groupName` entirely.** `RuleScheduler.runApplyExpiryRules()` selected requests by age alone, so a rule reading *"auto-reject Finance\* pending over 3 days"* rejected **every** pending request past three days, whatever the application or group. An unadvertised auto-reject, acting on real entitlement decisions, on an hourly schedule. The sweep now applies the rule's criteria.

  **The obvious fix would have been worse than the bug.** Reusing the arrival-path matcher looked right and is wrong: `RuleEngine` returns *no match* for a rule carrying neither criterion, and a rule carrying neither criterion is the ordinary expiry rule — the form creates it and `RulesController.validate` explicitly permits it. Every such rule would have silently stopped rejecting anything while sitting enabled and green, and requesters would have waited indefinitely on approvals Access holds open until it receives a decision. 1.18.0 already recorded that failure shape: *"five requests sat stuck this way and presented as an Access provisioning fault."*

  So the two paths now state opposite meanings for an empty rule, deliberately and in their javadoc: `matchesMatchRule` treats it as matching **nothing** (an unfinished rule must not auto-decide everything on arrival), `matchesExpiryRule` as matching **everything** (that is what a criteria-less expiry rule means). Both readings are tested, and each was verified to fail against the opposite implementation rather than merely to pass against this one.

### Changed
- **The expiry rule form gained App name pattern and Group name fields.** They existed on the entity but `RulesPage` hard-coded both to `null` on every expiry rule it created, so the scoping this release fixes was unreachable from the interface. The rules list now states the scope too — a scoped rule rejects far less than an unscoped one, and the rule row is the only place that is visible.
- **On first sweep after upgrade, any expiry rule carrying criteria is logged at WARN**, naming the rule and what it now matches. Correcting this narrows what a rule rejects, and that direction is silent: requests that were being auto-cleared simply start accumulating, with the rule still enabled and every health check green. A changelog entry is documentation; this is detection.

### Tests
- 259 → 267.

## [1.19.2] - 2026-07-27

### Changed
- **The SPA is served as a fallback rather than from a list of routes.** `SpaController` hand-listed client routes and `App.tsx` declared the same routes independently; adding a page to one and not the other produced a route that worked in-app and 404'd on refresh or a direct link. 1.19.1 fixed the `/users` instance of this but only made the two files cross-reference each other in comments, so the duplication survived — and had already drifted again in the other direction, with `SpaController` forwarding a `/settings/**` that has no route in the router. This matters beyond refresh: Slack and Teams buttons are deep links of the form `/requests/{id}?action=approve`.

  Implemented as a **fallback, not a catch-all**. A catch-all `@RequestMapping` runs at order 0, ahead of static resource handling, so it would swallow `/assets/**` and `/favicon.ico` and require a second enumeration to exclude them — trading one list for another. `SpaController` instead handles `NoResourceFoundException`, thrown by the lowest-precedence mapping: reaching it *means* every controller, the actuator and the resource handler already declined, so `/api/**`, `/actuator/**`, `/oauth2/**`, `/logout`, `/assets/**` and `/error` are excluded by construction rather than by list. Backend prefixes keep their real 404, and a path whose last segment contains a `.` is treated as a file so a missing bundle fails loudly instead of returning HTML. `App.tsx` gains a `path="*"` route, since mistyped URLs now reach the client.

  **Deployment note:** the server no longer enforces a route list, which makes a default-deny reverse-proxy pattern the only place valid paths are enumerated. `docs/deployment.md` publishes the current valid path set — **add `/users(/.*)?`, which was missing, and remove `/settings(/.*)?`, which matches no route.** The proxy pattern is a security control: it decides what reaches an internal system at all, and it is the only control still standing if the container is misconfigured or a later release exposes something unnoticed. An earlier draft of this guidance recommended widening the pattern to `(/.*)` to avoid maintenance; that was wrong, because it delegates the decision entirely to the application and assumes the application is correct. The maintenance problem it was trying to solve is instead answered by verification: `ProxyPatternCoverageTest` checks the published pattern against the routes the application declares and fails the build when they diverge.
- **Paged API responses are declared instead of inferred.** `ApprovalController` and `AuditController` returned Spring Data's `Page<T>` straight out of a `@RestController`, so the wire format was whatever `PageImpl` happened to serialize to — an implementation detail acting as a public contract, and one Spring Boot warns about at runtime on every response (`Serializing PageImpl instances as-is is not supported`). A new generic `PagedResponse<T>` record carries the same fields; **the wire format is unchanged, field for field**, captured from the running controllers before the change and re-confirmed after. `spring.data.web.pageable.serialization-mode=VIA_DTO` was rejected as the fix because it nests the counts under a `page` object, moving `totalElements` and `totalPages` and breaking the queue's paging controls. On the frontend, `types.ts` declared the paged shape twice; `Page<T>` is now the single shared generic.

### Fixed
- **A first-run install could not start.** `application.properties` documented "set client-id and client-secret to empty strings to disable OAuth2 login", shipped exactly that as the default, and then failed to boot with `Client id of registration 'omnissa' must not be empty`. The claim was unachievable as written: a placeholder with an empty default *defines* the property key, so Boot saw a registration and rejected it as invalid. The keys have to be **absent**, which a properties file cannot express conditionally. An `EnvironmentPostProcessor` now contributes the same registration properties, with the same defaults, only when a client-id is present and a provider is resolvable — Boot's own mapping, including issuer discovery and the manual-provider fallback, is untouched, and an explicitly-set value still overrides the generated one. The claim is now honoured rather than deleted.

  `SecurityConfig` keys off the presence of the `ClientRegistrationRepository` bean rather than a property, so `oauth2Login` is wired only when a registration exists and the long-standing comment — "only wired when an admin OAuth2 client-id is configured" — is finally true. `/api/config/auth` asks the same bean, so it can no longer advertise a sign-in button the filter chain will not service.

  Half-configuration (a client-id with no issuer and no manual endpoints) previously died with `issuer cannot be empty`. It now starts on local sign-in and logs an ERROR naming the property to set: failing to start is not recoverable, running with one sign-in method is.
- **Mail is genuinely optional.** `MailNotification` injected `JavaMailSender` as a required dependency, so an install without `spring.mail.host` failed to start — despite mail health being disabled by default. It is now resolved per call, and a decision that would have sent mail logs a warning naming the property instead of throwing.

### Tests
- 220 → 255. The routing test requests a route that exists nowhere, and was confirmed to fail against the old controller rather than pass vacuously; companion tests prove `/api/**` and `/actuator/health` are still not forwarded to the SPA. The paged tests assert the serialized JSON — exact key set at every nesting level, every value for a known page, and the empty-result case — plus a classpath scan that fails if any `@RestController` returns `Page` or `Slice` again. A first-run test boots the whole context with neither OAuth nor mail configured — the condition nobody exercises — and `ProxyPatternCoverageTest` verifies the reverse-proxy allow-list published in the deployment guide against the routes the application actually declares.

## [1.19.1] - 2026-07-26

### Fixed
- **ERROR-level log noise on an expected condition.** Spring Security authorizes every dispatch type, not just the original request. `/api/approvals/stream` is an `SseEmitter`, so its response is committed as soon as streaming begins — when the **ASYNC** dispatch was re-authorized and denied, Spring Security could not write a 403 into an open stream and the wrapped failure reached Tomcat as an `ERROR`. `FORWARD` and `ERROR` dispatches were already exempted for the same reason ("authorization already happened on the original request"); `ASYNC` was missed, and only became reachable when role rules replaced `anyRequest().authenticated()`. Reproduced and confirmed fixed: an open queue tab plus a sign-out elsewhere previously produced a burst of errors at the same millisecond, one per open emitter.
- **The Users page 404'd on refresh or a direct link.** `SpaController` forwards a hand-listed set of client routes to the SPA shell and `/users` was added to the router without being added there, so the page worked when navigated to in-app but not on reload. Both files now cross-reference each other.

## [1.19.0] - 2026-07-26

### Added
- **Sign-in throttling on the local login form** — previously the only credential-accepting endpoint with no rate limiting of any kind, so the break-glass admin password could be guessed at full LAN speed. Three free attempts, then a doubling delay capped so a request thread is never held long; an address making sustained attempts is refused with HTTP 429. Counters expire on their own and clear on success.

  **Deliberately no account lockout.** Locking an account after N failures would let anyone able to reach the login page disable the one credential that exists for emergencies — precisely when Omnissa Access is unavailable and local sign-in is the only way in. The per-address counter may refuse; the **per-username counter only ever delays**, because it is shared with the account's real owner and an attacker distributed across addresses could otherwise lock them out. The delay applies to correct attempts too, or response timing would reveal a valid password.
- **Configurable password policy** — `OMNISSA_PASSWORD_MIN_LENGTH`, `_MIN_DISTINCT`, `_BLOCK_USERNAME`, `_BLOCKLIST_FILE`, and opt-in `_REQUIRE_MIXED_CASE` / `_REQUIRE_DIGIT` / `_REQUIRE_SYMBOL`. Minimum length is **clamped to a floor of 8** with a warning: configuration may tighten the policy, never remove it, or `min-length=1` would silently make the break-glass credential worthless.

### Changed
- The bundled weak-password list targets **long-but-weak** values rather than a general corpus. Of the 10,000 most common passwords **only 10 reach 12 characters** — the length rule alone rejects the other 9,990 — so bundling a common-password list would add weight while implying protection it does not give. The bundled list instead catches doubled words, keyboard walks and digit runs, which also defeat composition rules (`Passwordpassword1!` satisfies every character-class requirement). Point `OMNISSA_PASSWORD_BLOCKLIST_FILE` at a real wordlist if you lower the minimum length, at which point the whole corpus is back in scope.
- Composition rules are documented as **not recommended** (NIST SP 800-63B): people decorate rather than abandon a weak password, turning `password` into `Password1!` — exactly what a cracking toolchain generates first — while strong passphrases such as `correct horse battery staple` are rejected. Provided for compliance requirements.

## [1.18.0] - 2026-07-26

Operability: knowing when something is wrong, and being able to get back in.

### Added
- **Dependency health API** for external monitoring, separating *"this container is down"* from *"something it depends on is unhealthy"*. `/actuator/health` is unchanged and remains **liveness only** — Docker, `deploy.sh`, CasaOS and the UAG all consume it, and CasaOS *recreates the container* when it fails, so a third-party outage must never reach it. New `GET /api/health/deps` (public, aggregate word only — no tenant name, no error strings, no counts) and `GET /api/health/dependencies` (authenticated, per-component detail). Checks Omnissa Access reachability, scheduler liveness, approval drift and webhook delivery. See [Monitoring](docs/monitoring.md).
- **Scheduler liveness check** — the one failure with no other symptom. Every `@Scheduled` job shares Spring's single-threaded scheduler, so if the JIT sweeps wedge, time-bound access silently never expires while the container, the UI and every other check stay green.
- **Approval drift detection** — requests Omnissa Access is holding that the queue has no pending record of. Those requesters wait indefinitely and the app never provisions, with nothing to indicate why. The queue shows a banner and **Pull from Access** recovers them.
- **Local account management** — add, reset password, enable/disable, change roles and delete, all audited, plus **self-service password change** in the top bar for any locally signed-in account. Local sign-in is the deliberate break-glass route: roles come from Access group membership, so a local admin is the only way in when the tenant is unreachable or the role map is wrong.
- **Password policy** — 12 characters minimum, rejecting repeated characters, well-known passwords, plain sequences, and anything containing the username. Deliberately **no uppercase/digit/symbol requirement**: composition rules push people towards `Password1!` while adding little entropy and rejecting strong passphrases.

### Fixed
- **`OmnissaRestClient` had no connect or read timeout**, so a hung tenant pinned the calling thread indefinitely. Tolerable at one call per dashboard load; fatal once polled every minute, where hung probes accumulate until the pool starves — the monitoring would have caused the outage it exists to detect. Now 5s/5s.
- **Deleting a pending request is refused** (HTTP 409). Omnissa Access holds an approval open until it receives a decision, so deleting the local record left the requester waiting permanently on a decision that could never be given — five requests sat stuck this way and presented as an Access provisioning fault. Decline it first; deleting a decided record is unchanged.
- **Account creation accepted a 4-character password** while password *change* required 12 — so a weak password could be set at creation and then not be replaceable with an equally weak one.
- The connectivity probe is now shared between the dashboard tile and health, rather than each polling the tenant independently.

### Security
- The tool **refuses to disable, delete or demote the last enabled local administrator**, explaining why rather than failing bare. An Access user holding Admin through a group does not satisfy the guard — the situations break-glass exists for are exactly those where Access sign-in is unavailable.
- Documented that `OMNISSA_BOOTSTRAP_ADMIN_PASSWORD` **cannot rotate a password**: the bootstrap runs only when the user table is empty, so changing it on an existing install does nothing, silently.

### Documentation
- New [Monitoring](docs/monitoring.md) reference: both endpoints and why they are separate, the Uptime Kuma and UAG recipes, and a per-component runbook.
- Recorded that the **UAG health monitor connects directly to the internal resource** and does not traverse the edge service's proxy pattern, so `/actuator/health` needs no whitelisting there.
- Recorded that a healthy `notifications` status means the endpoint **accepted** the request, not that the message arrived — Power Automate returns `202 Accepted`, which is exactly how the Teams payload-shape bug hid.
- `troubleshooting.md` corrected: *"Health endpoint shows DOWN"* claimed `/actuator/health` aggregates component health including mail; it is liveness-only and mail health has long been disabled.
- `OMNISSA_ROLE_MAP` and `OMNISSA_ADMIN_OAUTH_SCOPE` added to the configuration reference and env template, and the Access setup guide now registers the **`group`** scope — without it no group claim is emitted and every user silently becomes a Viewer.

## [1.16.1] - 2026-07-26

Access governance: the tool now decides **who may act**, not just what happens.

### Added
- **Role-based access control**, resolved from **Omnissa Access group membership** — `ADMIN`, `APPROVER`, `VIEWER`, `AUDITOR`. Configure with `OMNISSA_ROLE_MAP` as `<groupId>:<ROLE>` pairs; `GET /api/auth/claims` shows your tenant's group ids paired with their names. Matched on **ids, not names**, so renaming a group in Access cannot silently drop everyone to Viewer. Viewer is a **fallback, not a floor**: with no map configured every user is a Viewer, so enabling the map is the deliberate act that grants privilege. Requires the `group` scope, now requested by default.
- **Audit-trail CSV export** (`/api/audit/export.csv`). The audit tab's export previously downloaded the *request* table — a different dataset — so the trail itself had no export at all. Bulk export is gated separately from reading: a Viewer may read the record on screen but not take a copy of it.
- **The requester is recorded on every audit event.** The trail stored who *acted* but never who the access was *for*; combined with **Delete request**, that made the subject of an entry unrecoverable. 176 historical events were backfilled, and the count that could not be recovered is logged rather than left blank.
- **Decisions state their consequence** in Slack and Teams — *permanent access*, *5 minutes, then requestable again*, *1 hour, then gone for good*, *temporary: the user may request again*, *permanent: the user is blocked from re-requesting*. The `generic` format gains `permanent`, `accessTtlMinutes` and `reRequestable` as structured fields.
- **Warning when `ROLE_AUDITOR` is combined with another role.** Auditor is the only restrictive role, so pairing it with any other silently defeats it; alongside Admin or Approver it is also a separation-of-duties conflict. Reported at sign-in rather than corrected.

### Changed
- **Slack approvals are now deep links**, matching Teams. Decisions previously happened inside an interaction callback where no signed-in user exists — a Slack signature proves the *workspace*, not the *person* — so authority came from `SLACK_APPROVER_MAP`, a second source of truth that failed **open**: revoking someone in Access left their Slack buttons working. This removes `POST /api/slack/interactions` (an internet-facing unauthenticated endpoint), its signing secret and replay window, and `SLACK_APPROVER_MAP`. `SLACK_ACTIONABLE` now requires `APP_BASE_URL`. Setup drops from six steps to four.
- `/api/**` returns a **JSON 401** instead of redirecting to the login page, and **403** returns JSON instead of Boot's Whitelabel HTML. An expired session previously looked like a successful empty response to the SPA.
- The SPA hides controls a role cannot use; auditors route to the audit view rather than an empty queue.

### Fixed
- **Teams never received decision, expiry, revoke or reopen notifications.** Those payloads used Slack's bare `{"text": …}`, which the retired Office 365 connector accepted but a Power Automate workflow silently drops. Only the new-request card worked, because it alone was built as a card. Two tests were asserting the broken shape.
- **Chat deep links lost their decision and their destination.** The review dialog opened with nothing selected — the `?action=` parameter was cleared in the same render that opened it — and signing in discarded the saved destination, landing approvers on the dashboard. Approve and Reject were therefore no different from Open request, on both platforms, since #55.
- **The Auditor role granted nothing.** `ROLE_VIEWER` was added as a floor, so an auditor was also a viewer — and since Viewer already includes reading the audit trail, the role was a guaranteed no-op.
- **`GET /api/users` returned bcrypt password hashes**, and **`POST /api/users` accepted an `authorities` array**, letting any authenticated caller mint themselves an admin.
- **Delete request** was rendered for every role but is admin-only, so an approver clicking it got a 403.

### Documentation
- A **Roles** section in the README, `SECURITY.md` and the in-app Help (which had no role documentation at all), including the traps: ids not names, additive matching, changes applying only at next sign-in, and not mapping an existing operational group.
- Both chat guides now state that **channel membership is not authorization** — roles govern who may *act*, never who may *see*.
- The re-request note now separates the two **Deployment Type** paths: *Automatic* re-provisions immediately with no request involved, while *User-Activated* makes the app requestable again and an auto-approval rule acts only on the next request.

## [1.9.5] - 2026-07-25

### Fixed
- **Clicking the app's tile in ZimaOS recreated the container instead of opening it.** Before opening an app, CasaOS probes it at `<scheme>://<hostname>:<port_map>/` (`ComposeApp.HealthCheck`); with the port published only on the LAN IP that probe resolved to `http://127.0.0.1:8081/` and was refused, so CasaOS concluded the app was down and fell into its start/repair path — a silent `pull` + `up -d`. Port 8081 is now published on loopback as well (host-only; network exposure and the `DOCKER-USER` LAN-only rule are unchanged).
- `deploy.sh` wrote the compose `.env` with a `>` redirect, so every run discarded `OMNISSA_IMAGE_TAG` and the new `WEBUI_*` settings — silently unpinning the image tag and reverting the CasaOS tile. `LAN_IP` is now rewritten in place.

### Added
- `WEBUI_SCHEME` / `WEBUI_HOSTNAME` / `WEBUI_PORT` in the ZimaCube compose `.env` point the CasaOS tile at the public URL instead of `http://<nas>:8081`. CasaOS builds the link as `scheme://hostname:port_map/index` and **always appends the port**, so the three must be set together. Worth setting: admin OAuth2 login only works on the registered redirect URI, and a plain-`http` link is blocked as mixed content from an HTTPS dashboard. Left unset, behavior is unchanged.

### Changed
- **Corrected the CasaOS update guidance, which was wrong in both directions.** The *"Check and then update"* button does not work for this container and no image tag changes that: ZimaOS resolves *"is an update available?"* by looking the app up in a CasaOS **AppStore**, and an externally-managed Compose app is never found there, so the check reports "latest version" without ever contacting the registry. Verified against the live NAS with the container pinned to `1.9` while the registry `1.9` tag pointed at a newer digest. `OMNISSA_IMAGE_TAG` is retained and re-scoped as deterministic pinning rather than a CasaOS workaround.
- In-app Help gained condensed **6-step Slack** and **4-step Teams** setup walkthroughs, so chat approvals can be configured without leaving the app.
- Documentation now names the **env file** wherever it tells an admin to set a variable, and the Teams setup steps match the current Power Automate UI (*"Send Webhook Alerts to a Channel"*, *"Copy webhook link"*).

## [1.9.1] - 2026-07-25

### Fixed
- Webhook posts rejected with **401 Unauthorized**, so Teams notifications silently never arrived. `RestTemplate` was given the URL as a `String`, which it treats as a URI *template* and re-encodes — a Power Automate workflow URL carries an already-encoded, signature-protected query (`sp=%2Ftriggers%2Fmanual%2Frun&sig=…`), so `%2F` became `%252F` and the signature no longer matched. The URL is now passed as a `URI`. Applied to the Slack `response_url` post as well.

## [1.9.0] - 2026-07-25

### Added
- **Actionable Microsoft Teams approvals** (`TEAMS_ACTIONABLE`) — new requests post an **Adaptive Card** through a Power Automate workflow, with buttons that open the request in the tool with the decision pre-selected. Buttons are deep links rather than callbacks: Office 365 connectors (which supported `Action.Http`) are retired, and a Power Automate callback requires the **premium** HTTP connector. This also means no inbound endpoint, no shared secret, and approvers authenticate with the tool's own OIDC login. Requires `APP_BASE_URL`. See [docs/teams-approvals.md](docs/teams-approvals.md).

## [1.8.0] - 2026-07-25

### Added
- **Revoke an active grant on demand**, without waiting for a TTL: *Revoke access* (the app returns to a requestable state after a short hold) or *Revoke and block* (the user stays excluded until an admin lifts it). Both confirmation-gated.
- **Allow re-request** now also covers revoked-and-blocked requests, so a permanent revoke has a recovery path in the UI.

### Changed
- The user's **Deployment Type** (`activationPolicy`) is captured at grant time and written back on restore — previously a restore always forced `USER_ACTIVATED`, silently converting an *Automatic* assignment.

## [1.7.2] - 2026-07-24

### Fixed
- Slack block button rendered as `Reject &amp; Block` (Slack HTML-escapes `&`) and the confirm dialog showed literal `*asterisks*` (a confirm object does not render mrkdwn).

## [1.7.1] - 2026-07-24

### Added
- Slack **⛔ Reject and Block** button — a confirmation-gated permanent decline.

### Fixed
- Clicking a Slack button after the request was already decided reported *"Omnissa Access is unreachable"*. The card is simply stale; it now says so plainly.

## [1.7.0] - 2026-07-24

### Added
- **Permanent vs temporary decline.** A temporary decline (default) rejects only that request; a permanent decline excludes the user so the app does not reappear. A permanent decline that cannot be enforced is **not** recorded as permanent (`access-block-failed` is audited instead). New **Allow re-request** action reverses a block.

## [1.6.0] - 2026-07-24

### Added
- **JIT lifecycle notifications** — `access.revoked` when a timed grant expires and `access.reopened` when the app becomes requestable again, so an approver who granted from chat learns that it ended. Toggle with `WEBHOOK_NOTIFY_LIFECYCLE`.

## [1.5.7] - 2026-07-23

### Added
- **Actionable Slack approvals** (`SLACK_ACTIONABLE`) — an interactive message with an access-duration menu and Approve/Reject buttons; the message updates in place with the outcome. The inbound endpoint `POST /api/slack/interactions` verifies the **Slack signature** (HMAC-SHA256, 5-minute replay window) before any state change, and requires the clicking user to appear in `SLACK_APPROVER_MAP` — a valid signature proves the workspace, not that the clicker may approve. See [docs/slack-approvals.md](docs/slack-approvals.md).

### Changed
- Decisions from every channel now run through a shared `DecisionService`, so a chat decision and a UI decision behave identically and carry a resolved approver identity.

## [1.5.0] - 2026-07-23

### Added
- **JIT / time-bound access.** Approve for 5 minutes to 30 days; access is automatically revoked at expiry, which genuinely deprovisions the app in Omnissa Access. Choose what happens afterwards: **re-requestable** (the app returns after a short hold) or **one-time** (it stays gone). Auto-approval rules can grant timed access via `grantTtlMinutes`. See [docs/access-lifecycle.md](docs/access-lifecycle.md).
- Revocation works for **group-provisioned and directly-assigned** apps alike, using a per-user **exclusion** that overrides group access without touching the group entitlement.
- **Delete request** — admin cleanup for stale local records (two-step confirmation, fully audited, never touches Omnissa Access).
- **Backup and restore** for the H2 database and env file: verified archives, retention, a manifest recording the running image digest, and a nightly systemd timer. See [docs/deployment.md](docs/deployment.md#backup-and-restore).
- Version-tagged container images (moving `major.minor` plus the exact version) so the CasaOS update check detects new builds.

### Fixed
- Decision delivery reported a false *"Could not reach Omnissa Access"* when the decision had in fact been delivered — the unused response body was parsed into a strict type and the failure was misclassified.
- SCIM `userName` lookups matched nobody because the filter was double-encoded.
- Notifications named the requester by a numeric id instead of their name/email, and chat decisions were audited as `system` rather than the real approver.

## [1.4.0] - 2026-07-22

### Changed
- Upgraded the backend from Spring Boot 3.5.16 to Spring Boot 4.1.0 (Spring Framework 7, Spring Security 7, Jakarta EE 11) and springdoc-openapi from 2.8.17 to 3.0.3 (the Spring Boot 4 / Framework 7 compatible line). Security 7 migration: replaced the removed `AntPathRequestMatcher` with `PathPatternRequestMatcher` for the logout and authentication-entry-point matchers; the Tomcat SSL-redirect connector now uses the relocated `org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory` and its renamed `addAdditionalConnectors` method. No runtime behavior change.
- Upgraded the frontend major dependencies together: React 18 → 19 (`react`/`react-dom`/`@types/react`/`@types/react-dom`), Vite 5 → 8 with `@vitejs/plugin-react` 4 → 6, Tailwind CSS 3 → 4, and TypeScript 5 → 6. Tailwind 4 moved to CSS-first configuration: the PostCSS setup was replaced with the official `@tailwindcss/vite` plugin, the CSS entry now uses `@import "tailwindcss"`, and the custom `omnissa` navy palette (`#132250` / dark `#0c1636` / light `#e9ecf5`) migrated to a CSS `@theme` block — the `bg-omnissa` / `text-omnissa` / `-dark` / `-light` / `ring` / `border` / `accent` utility classes and the navy banner are unchanged. The `frontend-maven-plugin` Node pin was bumped from v20.14.0 (npm 10.7.0) to v22.23.1 (npm 10.9.8) to satisfy Vite 8's Node requirement. No UI behavior or visual change.

## [1.3.0] - 2026-07-04

### Added
- **Pull from Access** button on the Awaiting Review tab — manually ingests any requests Omnissa Access is holding but never pushed (a callout that hit a container restart or transient network gap; Access does not auto-retry). Endpoint `POST /api/approvals/pull`.

### Fixed
- Custom decision message now reaches the requester's email. The review dialog sent the note under the wrong field name (`responseMessage` vs the API's `message`), so it was dropped before being saved or templated.

## [1.2.1] - 2026-07-04

### Added
- Configurable sender address for requester email notifications via `SPRING_MAIL_FROM` (previously hardcoded to `no-reply@example.com`, which most relays — including Office 365 — reject).

## [1.2.0] - 2026-07-03

### Added

- **Expired-request handling** — when an admin (or auto-rule) decides a
  request that Omnissa Access no longer knows about (the decision PUT is
  answered 4xx), the request is no longer left stuck in Awaiting Review: it
  is automatically moved to the Deactivated tab with an **Expired** badge,
  a `decision-undeliverable` event is recorded in the audit trail, and the
  webhook (if configured) emits `request.expired`. The decision endpoint
  now returns a real outcome (`delivered`, `expired`, or `unreachable`)
  and the review dialog shows matching notices: an amber "moved to
  Deactivated" notice for expired requests and a red "could not reach
  Omnissa Access — try again" error for transient outages (which leave the
  request pending for retry).

## [1.1.1] - 2026-07-03

### Added

- **Optional Watchtower auto-update** for the ZimaCube/Docker deployment —
  a `watchtower` service in `deploy/zimacube/docker-compose.yml` behind the
  `autoupdate` compose profile. **Disabled by default**; when explicitly
  enabled (`docker compose --profile autoupdate up -d`) it checks GHCR
  daily and recreates only the label-scoped approvals container. Documented
  in `docs/deployment.md` and the in-app Help page, including the
  Docker-socket security trade-off and the note that CasaOS "Check and
  then update" does not reliably detect new registry images.

### Fixed

- **`curl` restored in the runtime image** — Temurin dropped `curl` after
  the 21-jre base image, which silently broke the container healthcheck;
  it is now installed explicitly in the runtime stage.

## [1.1.0] - 2026-07-03

### Added

- **Decision webhook notifications** — the webhook now fires on every
  approval/rejection (`request.decided` in `generic` format; attribution
  text in `slack`/`teams` formats), naming the deciding admin or, for
  auto-decisions, the auto-approval rule number.

### Changed

- **Named attribution in audit/syslog decision messages** — decision lines
  in the audit trail, application log, and syslog export now read
  "Approved by \<admin\>" / "Rejected by \<admin\>" (with the reviewer's
  note when present), "… (bulk action)" for bulk decisions, and
  "Auto-approved/Auto-rejected by rule #N" for rule decisions.
- **ZimaCube deployment pulls the published GHCR image**
  (`ghcr.io/squidlyman/omnissa-access-approvals`) instead of building
  locally on the NAS — first-run bootstrap is unchanged, and updates now
  also work via CasaOS "Check and then update".

### Fixed

- **Corrected declined-request documentation** (Help page and docs): a
  declined request is listed as Rejected in the tool, the user's Pending
  state is dropped, and the application returns to a locked option in the
  Access catalog — the user can request it again. (Previously documented
  incorrectly as deactivating the application.)

## [1.0.0] - 2026-07-03

Initial public release.

### Added

- **Approval queue** with live updates via Server-Sent Events (SSE) —
  incoming requests appear in the admin UI without refreshing.
- **Omnissa Access callout integration** — receives approval callouts on
  `POST /api/approvals/new`, natively parses the Omnissa Access messaging
  envelope (including the
  `application/vnd.vmware.horizon.manager.messaging.message+json` content
  type), and posts decisions back through the service client API.
- **Admin login**: local username/password (first-run bootstrap account) and
  "Sign in with Omnissa Access" via OIDC (authorization code + PKCE), with
  optional OAuth-only mode (`OMNISSA_AUTH_LOCAL_LOGIN_DISABLED`).
- **Consent screen auto-disable** — optional startup call to the Omnissa
  Access admin API to turn off the user-consent prompt on the OIDC admin
  login client (`OMNISSA_ADMIN_OAUTH_DISABLE_CONSENT`).
- **Audit trail** recording every incoming request, decision (with the
  deciding admin's identity), and auto-rule action; also written to the
  application log under the `AUDIT` logger.
- **Auto-approval rules** — match rules (app-name wildcard pattern and/or
  Access group) that auto-approve/reject on arrival, and expiry rules that
  auto-reject requests pending longer than N days (checked hourly); first
  matching enabled rule wins.
- **Webhook notifications** for new requests, in `generic`, `slack`, or
  `teams` payload formats; fire-and-forget delivery.
- **Email notifications** to requestors via SMTP.
- **CSV export** of the full request history including decision makers.
- **Connectivity status tile** showing whether the service client can obtain
  a token from the Omnissa Access tenant.
- **Log bundle download** (last hour) from the admin UI.
- **Syslog export** over UDP, TCP, or TLS, including mutual-TLS client
  certificates and private CA bundles (inline PEM or file paths).
- **API security** — optional HTTP Basic auth on the callout endpoint and
  per-IP rate limiting (HTTP 429).
- **In-app Help page** documenting setup and the full configuration
  reference.
- **Deployment options** — Docker Compose with Caddy (automatic TLS),
  standalone TLS, behind-your-own-reverse-proxy mode, and a one-script
  ZimaCube/CasaOS deployment.

[1.4.0]: https://github.com/SquidlyMan/Omnissa-Access-Approvals/compare/v1.3.0...v1.4.0
[1.3.0]: https://github.com/SquidlyMan/Omnissa-Access-Approvals/compare/v1.2.1...v1.3.0
[1.2.1]: https://github.com/SquidlyMan/Omnissa-Access-Approvals/compare/v1.2.0...v1.2.1
[1.2.0]: https://github.com/SquidlyMan/Omnissa-Access-Approvals/compare/v1.1.1...v1.2.0
[1.1.1]: https://github.com/SquidlyMan/Omnissa-Access-Approvals/compare/v1.1.0...v1.1.1
[1.1.0]: https://github.com/SquidlyMan/Omnissa-Access-Approvals/compare/v1.0.0...v1.1.0
[1.0.0]: https://github.com/SquidlyMan/Omnissa-Access-Approvals/releases/tag/v1.0.0
