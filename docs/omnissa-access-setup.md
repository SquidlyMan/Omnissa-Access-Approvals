# Omnissa Access Tenant Setup

This walkthrough configures an Omnissa Access tenant to send approval
callouts to the Access Approval Tool for Omnissa and (optionally) to act as
the OIDC identity provider for admin login.

You need administrator access to the Omnissa Access console, and the tool
must already be deployed with a publicly reachable HTTPS endpoint for
`/api/approvals/new` — see [deployment](deployment.md).

## 1. Create the Service Client (approvals API)

This client lets the tool post approval decisions back to Omnissa Access and
powers the dashboard connectivity check.

1. In the Omnissa Access console, create a new OAuth client under
   **Settings > OAuth 2.0 Management**:
   - **Access type:** Service Client Token
   - **Grant type:** Client Credentials
   - **Scope:** `Admin`
   - **Admin Roles:** `Super Admin` — required. This client reads pending
     approvals, posts decisions and rewrites entitlements; with a lesser role
     the tenant answers 403 and the Dashboard tile reads *Unreachable*
   - Suggested name: `ApprovalService`
   - Refresh token off; token TTLs at their defaults (the tool caches the token
     and re-requests it on its own)
2. Copy the **Client ID** and **Client Secret** into:
   - `OMNISSA_BOOTSTRAP_CLIENT_ID`
   - `OMNISSA_BOOTSTRAP_CLIENT_SECRET`
3. Set `OMNISSA_BOOTSTRAP_URL` to the tenant hostname (no scheme), e.g.
   `tenant.us1.wss.workspaceone.com`.

![Add Client in Omnissa Access: Service Client Token, scope Admin, Admin Roles Super Admin](images/access-oauth-service-client.png)

> `OMNISSA_ADMIN_OAUTH_DISABLE_CONSENT=true` (step 5) uses this same client to
> edit the OIDC client's consent setting — another reason it carries Super Admin.

## 2. Create the OIDC Admin Login Client (optional)

Lets administrators sign in to the tool with their Omnissa Access
credentials.

1. Create a second OAuth client:
   - **Client type:** User Access Token (**confidential**)
   - **Grant type:** `authorization_code` — PKCE enforced by Access is
     supported by the tool
   - **Scopes:** `openid`, `email`, `profile`, `group`
     — `group` is what makes Access emit the `group_names` / `group_ids`
     claims that [roles](https://github.com/SquidlyMan/Omnissa-Access-Approvals/blob/main/README.md#roles) are resolved from. Without it
     every signed-in user is a Viewer. Confirm your tenant advertises it in
     `scopes_supported` at `https://<tenant>/SAAS/auth/.well-known/openid-configuration`;
     if it does not, drop it and set `OMNISSA_ADMIN_OAUTH_SCOPE` to match
   - **Redirect URI:** `https://<your-host>/login/oauth2/code/omnissa`
     (the public hostname of the tool — this must match
     `OMNISSA_ADMIN_OAUTH_REDIRECT_URI` exactly)
   - Suggested name: `ApprovalAdmin`
2. Copy the **Client ID** and **Client Secret** into
   `OMNISSA_ADMIN_OAUTH_CLIENT_ID` / `OMNISSA_ADMIN_OAUTH_CLIENT_SECRET`.
3. Set `OMNISSA_ADMIN_OAUTH_ISSUER_URI` to `https://<tenant>/SAAS/auth` —
   the `issuer` value advertised in the tenant's
   `/.well-known/openid-configuration`, **not** `/acs`.
4. **For roles**, create the groups you want to drive them — dedicated groups
   such as *App Approval Admins* / *Approvers* / *Auditors*, not existing
   operational groups — and map them with `OMNISSA_ROLE_MAP`. Sign in once and
   open `/api/auth/claims` to read the group **ids**; the map matches on id, not
   name. Then add people to the groups. An empty Approvers group means nobody is
   an Approver. See [Roles](https://github.com/SquidlyMan/Omnissa-Access-Approvals/blob/main/README.md#roles).
5. **Restrict which users may authenticate through this client** — a user
   who signs in through it holds Viewer until a mapped group grants more, but
   the client is still the front door to the tool.

![OIDC admin login client configuration](images/access-oauth-admin-client.png)

## 3. Configure Settings > Approvals

In the Omnissa Access console, go to **Resources > Web Apps > Settings >
Approvals**:

![Approvals settings in Omnissa Access](images/access-approvals-settings.png)

- **Enable Approvals:** on
- **Approval Engine:** REST API
- **URI:** `https://<your-host>/api/approvals/new`
- **Username / Password:** the values of `OMNISSA_API_USERNAME` and
  `OMNISSA_API_PASSWORD` from the tool. These are **not optional**: once the
  tool is configured against a tenant it refuses to start without them, because
  this endpoint faces the internet and anything reaching it can otherwise place
  requests in the queue that are indistinguishable from real ones.

When you save, Access probes the URI with an `OPTIONS` request, **and that probe
is how Access decides whether this endpoint needs credentials.** The tool
challenges it; Access answers with the Username and Password you entered here,
and from then on its callouts are authenticated.

> **You must press Save after setting the credentials — on both sides.** Access
> only re-evaluates authentication when the approvals settings are saved. Setting
> `OMNISSA_API_USERNAME` / `OMNISSA_API_PASSWORD` on the tool and *not* re-saving
> here leaves Access posting unauthenticated indefinitely, with every callout
> rejected and no requests reaching the queue.

If saving fails with "Unable to connect to the URI", see
[troubleshooting](troubleshooting.md).

## 4. Put Applications Behind Approval

For each application that should require approval:

1. Add or edit the application with **License Approval Required** enabled.
   License Pricing and Type (cost, number of licenses) are optional.

   ![License Approval Required setting](images/access-license-approval.png)
2. Choose the assignment **deployment type** — it determines the flow:

   ![Assignment deployment type selection](images/access-assignment-user-activated.png)
   - **User-Activated** — the user requests the app from the catalog: they
     open the app's details and click **REQUEST**. The app shows
     **PENDING** while admins approve or decline in the tool. Approved →
     the app becomes available to launch. If an application request is
     declined, the request is listed as Rejected in this tool, the Pending
     state for the end user is dropped, and the application returns to a
     locked option in the Access catalog. The user can request the resource
     again.

     ![App pending approval in the user catalog](images/hub-request-pending.png)
   - **Automatic** — the approval request is sent to the tool automatically;
     once approved, the application appears for the user.
   - **Excluded** — the application is deactivated, hidden from the user's
     catalog, and appears in the tool's Deactivated list.

## 5. Consent Screen Auto-Disable (optional)

If **User Consent Prompt** is enabled on the OIDC admin client, admins see a
consent screen on their first OAuth2 login. Harmless, but unnecessary for an
internal tool you control. Once OAuth2 login is confirmed working, set:

```bash
OMNISSA_ADMIN_OAUTH_DISABLE_CONSENT=true
```

and restart — at startup the tool calls the Omnissa Access admin API (via
the service client, which must have admin rights) and disables the prompt
automatically. Until this is set, the startup log reminds you of the option
on every run.

## The End-User Flow, Illustrated

What the requesting user and the reviewing administrator each see:

1. The gated application offers a REQUEST button in the catalog:

   ![App available for request](images/app_available_for_request.png)

2. After requesting, the user sees PENDING while the decision is made:

   ![App request pending](images/app_request_pending.png)

3. The request appears on the administrator's dashboard within seconds:

   ![Pending request on the dashboard](images/review_pending_app_request.png)

4. The request detail view shows the full callout, including the user's directory attributes:

   ![Request details](images/app_request_details.png)

5. The Review dialog delivers the decision — with an optional message emailed to the requester when SMTP is configured:

   ![Approve or reject](images/app_approval_or_rejection.png)

## Verify

- The Dashboard **Omnissa Access Tenant** tile shows a green **Connected** badge when the service
  client can fetch a token (result cached ~60 s).

  ![Dashboard with connected tenant tile](images/tool-dashboard.png)
- Request an app as a test user — it should appear in the tool's queue
  within seconds (live via SSE).

  ![Request awaiting review in the queue](images/tool-queue-review.png)
- Approve it and confirm the app activates for the user in Access.
