---
title: "Access Approval Tool for Omnissa: December 2026 Update, 1.25.1"
author: "Dean Flaming"
date: "December 2026 • Omnissa Access, Workspace ONE, Lab Projects"
# Second follow-up in the Omnissa Community topic of 2026-09-29:
# https://community.omnissa.com/forums/topic/73044-approvals-for-omnissa-access-without-the-guesswork/
# Covers 1.23.5 to 1.25.1, everything since the October update (blog-update.md),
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

**1.25.1**, released on 1 December, is the current release. Eight releases
have shipped since the October update, starting with 1.23.5 on 3 November.
Everything on the October list of what 1.23.5 would bring was delivered. The
stop window came in a better form than promised. Several things that were not
on the list turned out to matter more.

The short version:

- **1.23.5** came out of a code review of the whole repository. It fixed real
  security problems, two of which had gone unnoticed for months.
- **1.23.6** fixed what the 1.23.5 deployment itself showed.
- **1.24.0** hardens the tool against automated attack tooling, and is the one
  release in this batch that needs a step when you upgrade.
- **1.24.1** was routine maintenance.
- **1.24.2 and 1.24.3** dealt with "Java4Shell" and moved the image to the
  patched Java runtime.
- **1.25.0 and 1.25.1** move the platform to Spring Boot 4.2 with no change in
  behaviour.

First, though, two things I got wrong in October.

## Two corrections

**`@dependabot unignore` does work on closed pull requests.** I wrote that it
is only honoured from an open one. In fact my comments on the closed July pull
requests did clear the ignore conditions. Dependabot confirmed each one between
seven and seventeen minutes later, and I missed the replies. So: unignore on
the pull request where you gave the ignore, even a closed one, and give it a
quarter of an hour. Grouping minor and patch updates is still worth doing.

**The force-stop at the ZimaOS reboot was not the database.** Spring Boot's
default shutdown is graceful. It waits up to 30 seconds for open requests to
finish. An open Dashboard or Queue tab holds a live-update stream that never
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
are the findings that matter most if you run the tool:

- **The local sign-in throttle had never worked.** It shipped in 1.19.2 to slow
  down guessing against the break-glass password form. Two later calls in the
  sign-in configuration quietly replaced its handlers, so no sign-in attempt
  ever reached it. It works now, and a test proves it through the real security
  filter chain.
- **The standalone HTTPS mode served the whole application over plain HTTP on
  port 80.** Port 80 was meant only to redirect to HTTPS. It now does exactly
  that for every request. The Caddy and reverse-proxy modes were not affected.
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
  It has already caught that mismatch on later swagger-ui updates.
- **The updater reported "rollback-failed" while the application was running
  fine.** A second network interface had come up on the ZimaCube. The
  updater worked out its health-check address from the default route, which
  now pointed at the other interface, so every check was refused. The updater
  now probes the address the container is actually published on. If you run
  two NICs on any Docker host, this is worth knowing.

## 1.24.0: hardened against automated attack tooling

In mid-November the FBI published FLASH-20261113-001, on AI-driven tooling
that finds and attacks small internet-facing applications at machine speed. It
does not name this project, but it describes exactly the kind of target this
tool is. 1.24.0 is my response:

- **The container no longer runs as root.** It runs as uid 10001, so a flaw in
  the application no longer hands over root inside the container.
- **The API reference needs a sign-in.** It never returned data, but it is a
  complete map of every endpoint, and it is the first thing such tooling
  fetches. Any signed-in role can still read it.
- **A weak callout password is reported** at startup and hourly. That password
  is all that protects the one endpoint facing the internet. It is reported,
  not refused, so an upgrade never stops a working install.
- **Every GitHub Action is pinned to a commit hash**, so nobody can move a tag
  under the workflow that publishes the image.
- **Secret scanning and push protection are on** for the repository.

**If you are upgrading from any release before 1.24.0, read this.** Data directories created by
earlier releases belong to root, and the new user cannot write to them:

- **ZimaCube, or any host with the bundled updater:** update the host's copy
  of the repository first, then approve the update on the Dashboard as usual.
  The updater hands the directories over, and back again if it rolls back. To
  update the copy on a ZimaCube, run this in its `src` directory:

  ```bash
  sudo git fetch --tags --force origin
  sudo git reset --hard origin/main
  ```

  On another host, run the same two commands without `sudo`, as the user who
  owns the checkout, then re-run `sudo sh deploy/updater/install.sh` so the
  host gets the new updater. If `git status` lists modified files there, run
  `git stash` first and `git stash pop` afterwards. A plain `git pull` no
  longer works on a copy made before 11 December 2026, because the
  repository's history was rewritten that day.
- **Any other Compose install:** run the one-line `chown` the container prints,
  once. It is also in the deployment guide.
- **To stay on root:** add `user: "0:0"` to the service.

## 1.24.1 to 1.24.3: Java4Shell

Oracle's November advisory included CVE-2026-114938, nicknamed "Java4Shell": a
memory-corruption flaw in the JVM's hardware-accelerated Base64 decoder,
reachable before sign-in, on x86-64 CPUs with AVX-512 VBMI. That means recent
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
4.2 changes that would otherwise have changed behaviour behind a reverse proxy:

- **Tomcat now sends relative redirects by default.** The tool keeps them
  absolute, so the sign-in redirect behind your proxy looks the same as
  always.
- **`X-Forwarded-Prefix` is no longer honoured.** The tool is served at the
  root of its hostname and never used it.
- **The forwarded-header setting has a new name.** The tool uses it, and the
  old name keeps working if you set it yourself.

1.25.1 is a maintenance release: swagger-ui 5.36.0 and a newer Maven wrapper.

Across all eight releases the test suite grew from 472 to 523, and each release
is built for amd64 and arm64.

## Updating

From the Dashboard, an administrator clicks **Approve…** on the update banner.
The host-side updater pins the exact version, pulls it and recreates the
container. It then checks the image digest and the reported version, and rolls
back if either check fails. Coming from a release before 1.24.0, do the 1.24.0
step above first.

With plain `docker run`, pull 1.25.1, remove the old container and give the
data directory to uid 10001. The path below is the one from the deployment
guide.

```bash
docker pull ghcr.io/squidlyman/omnissa-access-approvals:1.25.1
docker rm -f omnissa-approvals
sudo chown -R 10001:10001 /srv/omnissa-approvals/data
```

Then start it again with your usual `docker run` command. Use the `1.25.1`
tag, or pull `latest` first, since it is the same image. Add
`--stop-timeout 15` if your command does not have it yet.

## If you use Nginx Proxy Manager

Re-pull `jc21/nginx-proxy-manager:2.17.1` and recreate its container. The
image was rebuilt on 10 December on OpenResty 1.31.9.1. That fixes
CVE-2026-118899, a denial of service: nginx could loop forever reading a
request body over TLS 1.3. The proxy carries the callout endpoint, so a proxy
that hangs stops approvals arriving. The tag did not change, so nothing
updates by itself.

```bash
docker pull jc21/nginx-proxy-manager:2.17.1
```

This is about the proxy, not the tool. An audit on 10 December found no
vulnerability in the 1.25.1 image that is reachable in a deployment like mine.

## What's Coming

- **Configuring a ZimaCube deployment from the CasaOS app settings**, instead
  of an environment file over SSH. This is still the next real capability.
- **Spring Boot 4.2.1**, due from the Spring team on 17 December. It manages
  Tomcat 11.0.30, so the tool can drop its own Tomcat pin.
- **A 1.25.2 maintenance release** after it. It also carries what is already
  merged: the image build retries package downloads, and the front end takes
  patch updates to React Router and Vite. Neither changes what the tool does.

No dates for my own releases, as usual.

## Resources

- **Changelog (1.23.5 to 1.25.1):** <https://github.com/SquidlyMan/Omnissa-Access-Approvals/blob/main/CHANGELOG.md>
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
