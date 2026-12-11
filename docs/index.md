# Access Approval Tool for Omnissa — Documentation

A self-hosted approval gateway for Omnissa Access (Workspace ONE) application requests: live review queue, auto-approval rules, audit trail with attribution, webhooks, and full decision delivery back to your tenant.

> **LEGAL & NON-PRODUCTION DISCLAIMER:** This tool is provided as-is, without warranty of any kind, for testing and demonstration of Omnissa Access application approvals only. It is not an official Omnissa product and is not supported by Omnissa. Do not use in production or with production data.

## Guides

- [Deployment](deployment.md) — container quick start, reverse-proxy requirements, NAS example, approved updates and the host-side updater
- [Omnissa Access Tenant Setup](omnissa-access-setup.md) — OAuth clients, approvals settings, gating applications (with screenshots)
- [Access Lifecycle](access-lifecycle.md) — time-bound (JIT) grants, permanent vs temporary decline, revoking active access, allowing re-requests
- [Multi-Stage Approval Chains](approval-chains.md) — sequential stages by role, Access group or named person; chain-vs-auto-rule precedence, Hub Notifications
- [Ownership and Escalation](delegation-escalation.md) — claim/assign/release, timed escalation to the channel and to approvers, claim TTL
- [Actionable Teams Approvals](teams-approvals.md) — Adaptive Card with deep-link decision buttons via a Power Automate workflow
- [Configuration Reference](configuration.md) — every environment variable with defaults and examples
- [Actionable Slack Approvals](slack-approvals.md) — Approve and Reject buttons that open the request in the tool: app setup, deep links, who can see and who can act
- [Troubleshooting](troubleshooting.md) — real failure modes and their fixes
- [Monitoring](monitoring.md): health endpoints, Uptime Kuma and UAG checks, and a runbook for each component

## Project Links

- [The write-up on the Omnissa Community forums](https://community.omnissa.com/forums/topic/73044-approvals-for-omnissa-access-without-the-guesswork/) — *Approvals for Omnissa Access, Without the Guesswork*
- [Repository & README](https://github.com/SquidlyMan/Omnissa-Access-Approvals)
- [Container images (GHCR)](https://github.com/SquidlyMan/Omnissa-Access-Approvals/pkgs/container/omnissa-access-approvals)
- [Changelog](https://github.com/SquidlyMan/Omnissa-Access-Approvals/blob/main/CHANGELOG.md)
- [Security policy](https://github.com/SquidlyMan/Omnissa-Access-Approvals/blob/main/SECURITY.md)
