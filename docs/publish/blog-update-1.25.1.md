---
title: "Access Approval Tool for Omnissa: December 2026 Update, 1.26.0"
author: "Dean Flaming"
date: "December 2026 • Omnissa Access, Workspace ONE, Lab Projects"
# Second follow-up in the Omnissa Community topic of 2026-09-29:
# https://community.omnissa.com/forums/topic/73044-approvals-for-omnissa-access-without-the-guesswork/
# Posted 2026-12-23 as https://community.omnissa.com/forums/topic/73044-approvals-for-omnissa-access-without-the-guesswork/#findComment-320648
# Covers 1.23.5 to 1.26.0, everything since the October update (blog-update.md),
# and carries the two corrections drafted in blog-update-correction.md.
title-page: false
section-breaks: false
---

![](assets/logo.png){.logo width="0.52in"}

> ### ⚠️ STILL UNSUPPORTED, STILL NON-PRODUCTION
>
> **This is not an Omnissa product.** It remains a personal lab project,
> provided **as-is with no warranty and no support of any kind**. Testing,
> labs and demonstrations only. **Never production, never production data.**
> It changes real entitlements in whatever tenant you point it at.
> **All use is entirely at your own risk.** "Omnissa" and "Workspace ONE" are
> trademarks of Omnissa, LLC, used here only to describe interoperability.

**1.26.0**, released on December 21, is the current release. Eleven releases
have shipped since the October update, starting with 1.23.5 on November 3.
Everything on the October list of what 1.23.5 would bring was delivered. The
stop window came in a better form than promised. Several things not on the
list turned out to matter more.

The short version:

- **1.23.5** came out of a code review of the whole repository. It fixed real
  security problems, two of which had gone unnoticed for months.
- **1.23.6** fixed what the 1.23.5 deployment itself showed.
- **1.24.0** hardens the tool against automated attack tooling, and needs a
  step when you upgrade.
- **1.24.1** was routine maintenance.
- **1.24.2 and 1.24.3** dealt with "Java4Shell" and moved the image to the
  patched Java runtime.
- **1.25.0 and 1.25.1** move the platform to Spring Boot 4.2 with no change
  in behavior.
- **1.25.2** closes a gap in the callout check and fixes backup, restore and
  Teams. One kind of install needs a check before upgrading.
- **1.25.3** brings the newest Tomcat security fixes and fixes the updater and
  the password sign-in page.
- **1.26.0** reworks approval chains. If you use them, a rejection now works
  differently.

First, though, two things I got wrong in October.

## Two corrections

**`@dependabot unignore` does work on closed pull requests.** I wrote it
is only honored from an open one. In fact my comments on the closed July pull
requests did clear the ignore conditions. Dependabot confirmed each one between
seven and seventeen minutes later, and I missed the replies. So: unignore on
the pull request where you gave the ignore, even a closed one, and give it a
quarter of an hour. Grouping minor and patch updates is still worth doing.

**The force-stop at the ZimaOS reboot was not the database.** Spring Boot's
default shutdown is graceful. It waits up to 30 seconds for open requests to
finish. An open Dashboard or Queue tab holds a live-update stream which never
finishes on its own, so one open tab held the stop for the full 30 seconds,
and Docker's 10-second limit ran out first. I measured 32 seconds with one tab
open and under a second with none. The 30-second stop window I promised would
not have been enough. 1.23.5 fixes the cause instead: the tool closes its
live-update streams as soon as shutdown begins, and a stop with a tab open now
takes about 1.3 seconds. Browsers reconnect by themselves when the new
container answers. The compose files carry a 15-second stop window purely as
margin.

## 1.23.5: what a full code review found

Before this release I had the whole repository reviewed, line by line. These
findings matter most if you run the tool:

- **The local sign-in throttle had never worked.** It shipped in 1.19.0 to slow
  down guessing against the break-glass password form. Two later calls in the
  sign-in configuration quietly replaced its handlers, so no sign-in attempt
  ever reached it. It works now, and a test proves it through the real security
  filter chain.
- **The standalone HTTPS mode served the whole application over plain HTTP on
  port 80.** Port 80 was meant only to redirect to HTTPS. It now
  redirects every request. The Caddy and reverse-proxy modes were not affected.
- **The tenant's service-client secret was shown to administrators** in the
  server settings API. It is now write-only: you can set or replace it, but it
  is never sent back.
- **E-mails to requesters rendered names and approver notes as HTML.** A note
  could have put a convincing link in a mail from the tool's own address. Every
  value is now escaped.
- **Bulk "approve all" skipped part of the approval logic.** It answered Access
  but did not lift a default exclusion, so a user could be shown "approved" and
  still not see the app. Bulk decisions now go through the same path as single
  ones.
- **Smaller hardening:**
  - sign-out needs a POST;
  - callout bodies over 256 KB are refused;
  - CSV exports can no longer carry spreadsheet formulas;
  - a crafted user name can no longer redirect an entitlement change to
    someone else;
  - the first-run admin password must meet the password policy.
- **The one open CodeQL finding is closed.** After signing in, the tool now
  returns you only to a page on the same site.
- **Dependencies:** Spring Boot 4.1.2, springdoc 3.2.0 with swagger-ui 5.34.1
  for the DOMPurify fixes, and Tomcat 11.0.27, which closed thirty Tomcat
  advisories. Almost all of them are in features the tool does not use.

## 1.23.6: what the 1.23.5 deployment showed

Two problems surfaced the moment 1.23.5 reached the appliance:

- **The API reference page returned 404.** springdoc looks for swagger-ui files
  in a folder named after the version it was built with, not the one actually
  on the classpath, and my 5.34.1 override moved them. A setting now names the
  right version, and a test fails the build if the two ever drift apart again.
  It has already caught this mismatch on later swagger-ui updates.
- **The updater reported "rollback-failed" while the application was running
  fine.** A second network interface had come up on the ZimaCube. The
  updater worked out its health-check address from the default route, which
  now pointed at the other interface, so every check was refused. The updater
  now probes the address the container is actually published on. If you run
  two NICs on any Docker host, this is worth knowing.

## 1.24.0: hardened against automated attack tooling

In mid-November the FBI published FLASH-20261113-001, on AI-driven tooling
which finds and attacks small internet-facing applications at machine speed. It
does not name this project, but it describes exactly the kind of target this
tool is. 1.24.0 is my response:

- **The container no longer runs as root.** It runs as uid 10001, so a flaw in
  the application no longer hands over root inside the container.
- **The API reference needs a sign-in.** It never returned data, but it is a
  complete map of every endpoint, and it is the first thing such tooling
  fetches. Any signed-in role can still read it.
- **A weak callout password is reported** at startup and hourly. This password
  is the only protection on the one endpoint facing the internet. It is reported,
  not refused, so an upgrade never stops a working install.
- **Every GitHub Action is pinned to a commit hash**, so nobody can move a tag
  under the workflow publishing the image.
- **Secret scanning and push protection are on** for the repository.

**If you are upgrading from any release before 1.24.0, read this.** Data
directories created by earlier releases belong to root, and the new user
cannot write to them:

- **ZimaCube, or any host with the bundled updater:** update the host's copy
  of the repository first, then approve the update on the Dashboard as usual.
  The new updater hands the directories to uid 10001, and back again if it
  rolls back. On a ZimaCube, run `deploy.sh` with the version you run now,
  as the Dashboard shows it:

  ```bash
  sudo sh /media/ZIMARAID/omnissa-approvals/src/deploy/zimacube/deploy.sh <version>
  ```

  This refreshes the scripts without changing the version. Do not use a bare
  `git reset` there: it can drop the version a Dashboard upgrade wrote, and
  `deploy.sh` writes it back into the compose file and its `.env`.

  On another host, if `git status` lists modified files, run `git stash`
  first. Then run these two commands as the user who owns the checkout, and
  `git stash pop` if you stashed:

  ```bash
  git fetch --tags --force origin
  git reset --hard origin/main
  ```

  If `git stash pop` reports a conflict in a compose file, keep your own
  `image:`, `container_name:` and `ports:` lines, take the new `env_file:`
  block, then run `git reset` and `git stash drop`. This `git reset` keeps
  your edits and only clears the conflict. Then re-run
  `sudo sh deploy/updater/install.sh` so the host gets the new updater. A
  plain `git pull` no longer works on a copy made before December 11, 2026,
  because the repository's history was rewritten on the same day.
- **Any other Compose install:** run the one-line `chown` the container prints,
  once. It is also in the deployment guide.
- **To stay on root:** add `user: "0:0"` to the service.

## 1.24.1 to 1.24.3: Java4Shell

Oracle's November advisory included CVE-2026-114938, nicknamed "Java4Shell": a
memory-corruption flaw in the JVM's hardware-accelerated Base64 decoder,
reachable before sign-in, on x86-64 CPUs with AVX-512 VBMI. This means recent
Intel Xeon and AMD Zen 4 or newer. ARM64 hosts are not affected.

- **1.24.1** came first: swagger-ui 5.35.0 and newer build tools. No patched
  Temurin 25 had been published yet.
- **1.24.2** mitigated it straight away with the JVM flag the finders documented,
  the same mitigation Omnissa published for Horizon. It also brought Spring
  Boot 4.1.3 and Tomcat 11.0.29.
- **1.24.3** rebuilt the image on Temurin 25.0.5.1, which fixes it and the two
  other issues in the same advisory, and removed the flag.

If you run the jar outside the image, use Java 25.0.5.1, 21.0.13.1 or 17.0.21.1
or later. The changelog has a one-line check for whether a host's CPU is
exposed.

## 1.25.0 and 1.25.1: Spring Boot 4.2

1.25.0 moves to Spring Boot 4.2.0, Spring Security 7.2 and springdoc 3.2.1. The
tool behaves exactly as before. Getting there meant catching three Spring Boot
4.2 changes which would otherwise have changed behavior behind a reverse proxy:

- **Tomcat now sends relative redirects by default.** The tool keeps them
  absolute, so the sign-in redirect behind your proxy looks the same as
  always.
- **`X-Forwarded-Prefix` is no longer honored.** The tool is served at the
  root of its hostname and never used it.
- **The forwarded-header setting has a new name.** The tool uses it, and the
  old name keeps working if you set it yourself.

1.25.1 is a maintenance release: swagger-ui 5.36.0 and a newer Maven wrapper.

## 1.25.2: the callout check, and fixes

Since 1.19.5 the tool refuses to start once a tenant is named and the callout
endpoint, the one path facing the internet, has no username and password.
The check looked only at `OMNISSA_BOOTSTRAP_URL`. A tenant saved in the
application was missed, so such an install started with
`POST /api/approvals/new` open to anyone and no warning. 1.25.2 counts a
stored tenant too. Saving a tenant is refused until the credentials are set,
and a start with a stored tenant and no credentials is refused.

**Check this before you upgrade.** 1.25.2 will not start if all three are
true:

- your tenant is stored in the application rather than named in
  `OMNISSA_BOOTSTRAP_URL`: saved through `POST /api/config/server`, seeded by
  the variable on an earlier start and the variable since removed, or
  restored from a backup;
- `OMNISSA_API_USERNAME` is not set, which is the variable the check reads;
- `OMNISSA_API_ALLOW_UNAUTHENTICATED` is not `true`.

The host updater then rolls back. Without it, a container with
`restart: unless-stopped`, as in every shipped Compose file, restarts in a
loop until it is fixed. Set the pair in the env file first, and the same
values under **Settings > Approvals** in the Access console. For a closed lab,
`OMNISSA_API_ALLOW_UNAUTHENTICATED=true` also works. An install naming its
tenant in `OMNISSA_BOOTSTRAP_URL` already needed the pair and is not affected.

Check your Compose file too. Copies of the repository's root Compose files
from before 1.25.2 pass the app a fixed list of variables which leaves out
`OMNISSA_API_USERNAME` and `OMNISSA_API_PASSWORD`. This includes a copy you
edited to name the image for the host updater. With such a file, values set
in `.env` never reach the app. If you keep a clone of the repository, bring
it across first, as described below: the 1.25.2 files already have the
block, so check the service ends up with only one `env_file:`, since
Compose refuses a file with two. Otherwise, before you upgrade, add the two
under the service's `environment:`, or add the block the 1.25.2 files use:

```yaml
    env_file:
      - .env
```

The rest are fixes:

- **`restore.sh` and `backup.sh --quiesce` stop the real container.** Once
  CasaOS owns the app, the repository's Compose file governs nothing, so their
  old stop did nothing. `restore.sh` swapped the database under the running
  app, and `--quiesce` labeled a live copy as quiesced. Both now stop the
  container itself and refuse to go on if it is still running. Both are
  scripts on the host, so approving the update on the Dashboard does not
  bring them. On a ZimaCube, run `deploy.sh` with the version the Dashboard
  shows as running, as shown below, to get them.
- **Teams gets the "decision could not be delivered" message** as an Adaptive
  Card. It was the one lifecycle message still sent as bare text, which a
  Power Automate workflow drops without error.
- **The bundled Compose files pass all of `.env` to the app.** They passed a
  fixed list which left out the callout credentials, the role map and every
  optional setting.
- **The product name is consistent.** The decision e-mails, the image labels
  and the ZimaCube scripts say "Access Approval Tool for Omnissa", and the
  Intelligent Hub button reads "Open in Access Approval Tool".
- **About 180 documentation corrections**, from checking every document
  against the code.
- **Build updates:** React Router 7.18.7, Vite 8.4.1, Maven 3.10.3, and an
  image build which retries package downloads.

**If you keep a clone of the repository, read this whatever version you
run.** Its history was rewritten on December 11 to remove personal details
from old commits, so a clone made before then cannot `git pull`. If a
`git pull` already started a merge or a rebase, run `git merge --abort` or
`git rebase --abort` first. If you committed changes of your own, run
`git branch before-rewrite` so they stay reachable. If `git status` lists
modified files, run `git stash`. Then bring the clone across, and run
`git stash pop` afterwards if you stashed:

```bash
git fetch --tags --force origin
git reset --hard origin/main
```

If `git stash pop` reports a conflict in a compose file, keep your own
`image:`, `container_name:` and `ports:` lines, take the new `env_file:`
block, then run `git reset` and `git stash drop`. This `git reset` keeps your
edits and only clears the conflict.

On a ZimaCube, do not run these by hand. Run `deploy.sh` with the version the
Dashboard shows as running instead:

```bash
sudo sh /media/ZIMARAID/omnissa-approvals/src/deploy/zimacube/deploy.sh <version>
```

It brings `src` across itself, then pins the same version again. A bare reset can
drop the version a Dashboard upgrade wrote, and `deploy.sh` writes it back
into the compose file and its `.env`. The changelog has the details. Images
1.5.7 to 1.13.0, all from July, were also removed from the registry.

## 1.25.3: Tomcat fixes, and an updater which keeps its version

- **Tomcat 11.0.30 fixes 18 security issues** in the version 1.25.2 ships. Most
  need clustering, HTTP/2, AJP, WebSocket or WebDAV, and the tool uses none of
  them. Three are in parts it does use: two denial-of-service issues which need
  a sign-in here, and one rated low in how malformed requests are read. I have
  not tested any of them against the tool, so I recommend the update.
- **Spring Boot 4.2.1** and Spring Security 7.2.1 come with it.
- **A Dashboard upgrade now survives a `git reset` on a ZimaCube.** The updater
  wrote the new version in one place and not the other, which is why I warn
  against the bare reset above. It now writes both. The updater is a script on
  the host, so run `deploy.sh` as shown above to get it. On another host with
  the updater, bring the clone across and re-run
  `sudo sh deploy/updater/install.sh`.
- **A wrong password on the local sign-in form now says so.** The page used to
  go to the Dashboard and come back to an empty form without a word.
- **Check now tells you when your session has ended** instead of showing
  "Server error 401".

## 1.26.0: approval chains, reworked

A request matching no chain is decided as before. If you use chains, three
things change when you upgrade:

- **A rejection before the last stage no longer ends the request.** It goes to
  the next approver.
- **Every approver on a chain has to write a message.** The requester gets each
  one by e-mail and Intelligent Hub as it happens, without the approver's name.
- **Existing chains have no time limit** until you set one on the Chains page.
  New ones start at 3 days.

What you get for it:

- **Each approver overrules the one before, and the final approver decides.**
  Everyone sees the earlier choices, settings and messages, and the review
  starts from them.
- **Each stage has one owner.** Only the owner can submit, and anyone who may
  decide the stage can take it over.
- **A stage left waiting too long declines the request**, with the reason on the
  request and in the audit trail.
- **A stage takes an Access group by name.** Before, it wanted the group's ID, and
  a name was accepted and then matched nobody.

![](assets/chain-walkthrough-2.png)

*Stage 2 rejects what stage 1 approved, and the final approver overrules it. The
names and the application are made up.*

My own first chain had a stage for the Approver role, and nobody was in the
Access group behind it. Nothing told me. The Chains page now does, and names the
group to fix:

![](assets/chain-check.png)

Across all eleven releases the test suite grew from 472 to 563, and each release
is built for amd64 and arm64.

## Updating

Do the 1.25.2 check above first. Coming from a release before 1.24.0, do the
1.24.0 step above as well.

**With the host updater**, on a ZimaCube set up with `deploy.sh` or a host
where `deploy/updater/install.sh` was run, an administrator clicks
**Approve…** on the Dashboard's update banner. The host-side updater pins the
exact version, pulls it and recreates the container. It then checks the image
digest and the reported version, and rolls back if either check fails.

**Without it, approving does nothing.** The banner offers it on every
install, but the request waits for an updater which is not there, and after ten
minutes the banner says nothing has picked it up. Pull the new image and
recreate the container yourself. With a Compose file naming the image, set
its tag to `1.26.0`, then run `docker compose pull` and `docker compose up -d`.
The repository's own Compose files build the image from the checkout instead,
so update the checkout and run `docker compose up -d --build` with the same
`-f` file you started with, for example
`docker compose -f docker-compose-proxy.yml up -d --build`. Leave out `-f`
only for the Caddy setup in `docker-compose.yml`.

With plain `docker run`, pull 1.26.0, stop and remove the old container and
give the data directory to uid 10001. The path below is the one from the
deployment guide.

```bash
docker pull ghcr.io/squidlyman/omnissa-access-approvals:1.26.0
docker stop omnissa-approvals
docker rm omnissa-approvals
sudo chown -R 10001:10001 /srv/omnissa-approvals/data
```

Then start it again with your usual `docker run` command. Use the `1.26.0`
tag, or pull `latest` first, since it is the same image. Add
`--stop-timeout 15` if your command does not have it yet.

## If you use Nginx Proxy Manager

Re-pull `jc21/nginx-proxy-manager:2.17.1` and recreate its container. The
image was rebuilt on December 10 on OpenResty 1.31.9.1. The rebuild fixes
CVE-2026-118899, a denial of service: nginx could loop forever reading a
request body over TLS 1.3. The proxy carries the callout endpoint, so
a hung proxy stops approvals arriving. The tag did not change, so nothing
updates by itself.

```bash
docker pull jc21/nginx-proxy-manager:2.17.1
```

This is about the proxy, not the tool. An audit on December 10
found no vulnerability in the 1.25.1 image reachable in a deployment like mine. It covered 1.25.1 only; the later releases were built after it.

## What's Coming

- **Configuring a ZimaCube deployment from the CasaOS app settings**, instead
  of an environment file over SSH. This is still the next real capability.

No dates for my own releases, as usual.

## Resources

- **Changelog (1.23.5 to 1.26.0):** <https://github.com/SquidlyMan/Omnissa-Access-Approvals/blob/main/CHANGELOG.md>
- **Release notes:** <https://github.com/SquidlyMan/Omnissa-Access-Approvals/blob/main/docs/publish/release-notes.md>
- **Repository (MIT):** <https://github.com/SquidlyMan/Omnissa-Access-Approvals>
- **Documentation site:** <https://squidlyman.github.io/Omnissa-Access-Approvals/>
- **Security policy and private vulnerability reports:** <https://github.com/SquidlyMan/Omnissa-Access-Approvals/blob/main/SECURITY.md>
- **Container images:** `ghcr.io/squidlyman/omnissa-access-approvals`

As before, the repository takes issues.

> ### ⚠️ ONE MORE TIME
>
> **Unsupported. As-is. No warranty. Not an Omnissa product.**
> **Testing and demonstration only. Never production, never production data.**
> **Entirely at your own risk.**
