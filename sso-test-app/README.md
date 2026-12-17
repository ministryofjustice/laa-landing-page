# SiLAS SSO Test Application

A diagnostic Entra OIDC client for **DEV and TEST only**. A tester signs in with Entra and the page shows the ID token and access token Entra issued, whether each part is valid, and which SiLAS claims were added by enrichment. Nothing is stored and there is no database.

It is a separate Gradle subproject of this repository, with its own jar and Dockerfile. It must never be deployed to production.

**Synthetic data only.** The page displays real claims for whoever signs in. Do not deploy it to an environment that holds real user data.

## How it fits together

```
User ──► SSO test app (Entra OIDC client, authorization code)
              │ redirect
              ▼
         Entra ID ──(token issuance start, per-environment extension)──► SiLAS (same environment)
              │                                                          POST /api/v1/claims/enrich
              ▼
         Token issued (standard + enriched claims) ──► SSO test app displays and checks it
```

The app is an Entra client. SiLAS is not an OIDC provider: Entra calls SiLAS during sign-in through a custom authentication extension, and SiLAS returns the `LAA_*` claims. So the app only shows SiLAS claims if:

1. It has its **own Entra app registration** in each environment, with the custom authentication extension attached.
2. The registration's `appId` exists in SiLAS' `app` table, is **enabled**, and has at least one role.
3. The tester has a SiLAS profile with a role on that app (and a firm and legacy user ID, if external).

DEV and TEST use separate Entra tenants, so each has its own registration and extension. Each extension must point at that environment's SiLAS.

## What the page shows

- **Validation checks** per token: signature (against Entra's published keys), issuer, audience, expiry (`exp`, `nbf`, `iat`, with clock skew), nonce, tenant, and whether SiLAS enrichment is present. When enrichment is missing it lists the likely causes.
- **Standard claims**, **SiLAS claims** and **other claims** tables, and the raw header, payload and signature.
- **Sign in again** (`prompt=login`, `max_age=0`) and **Sign out**.

The access token for `openid profile email` is a Microsoft Graph token. This app cannot verify it and SiLAS does not enrich it, so it is shown as **NOT VALIDATED**. To get an access token for this app (and see whether enrichment adds claims to it), set `AZURE_CLIENT_SCOPES` to include a scope for the app's own API, for example `openid,profile,email,api://<client id>/<scope>`. Access tokens are only validated when `aud` is this app.

The issuer check accepts the v2 issuer (`https://login.microsoftonline.com/<tenant>/v2.0`) for `ver 2.0` tokens and the v1 issuer (`https://sts.windows.net/<tenant>/`) for `ver 1.0` tokens. The landing page validates ID tokens against v2, and the SiLAS enrich endpoint validates access tokens against v1.

## Access control

- **Named-OID allowlist** (`ALLOWED_OIDS`). Only signed-in users whose `oid` claim is on the list can see tokens. It does not depend on enrichment, so testers can still see why enrichment failed. An empty list denies everyone. Setting `ALLOWED_OIDS=*` is an explicit opt-in that lets any user who can sign in to the app's Entra tenant view their own tokens. Use it only where that is acceptable (synthetic data, restricted tenant). A user who is not on the list sees their own `oid` so they can ask to be added.
- Owner-only: a user sees only the tokens in their own session.
- Response headers: `Cache-Control: no-store`, a strict `Content-Security-Policy` (no inline script or style, no third-party origins), `X-Content-Type-Options: nosniff`, `Referrer-Policy: no-referrer`.
- Tokens and claim values are never logged (a test enforces this). `LOG_LEVEL` applies to this app's own packages only. Spring Security and Spring Web stay at `INFO` because they can log request and OAuth2 details at `DEBUG`.
- Only `/actuator/health` is exposed, for probes.
- The ingress should use the Cloud Platform internal ingress class as defence in depth.

## Configuration

| Variable | Purpose |
|---|---|
| `AZURE_CLIENT_ID`, `AZURE_CLIENT_SECRET`, `AZURE_TENANT_ID` | This app's Entra registration. Required. |
| `BASE_URL` | Full public URL of the app, including any context path, with no trailing slash. The redirect URI is `<BASE_URL>/login/oauth2/code/azure`. Required. |
| `ALLOWED_OIDS` | Comma-separated Entra object IDs allowed to view tokens. Empty means nobody. `*` means any signed-in user. |
| `AZURE_CLIENT_SCOPES` | Scopes to request. Default `openid,profile,email`. |
| `CONTEXT_PATH` | Servlet context path, for when the app is served under a path. Default empty. Must match the path in `BASE_URL`. |
| `ENV_NAME` | Label shown in the page header. Default `LOCAL`. |
| `LOG_LEVEL` | Log level for this app's own packages. Default `INFO`. |

## Running locally

Register an Entra app in a test tenant (web platform, redirect URI `http://localhost:8080/login/oauth2/code/azure`), then:

```
export AZURE_CLIENT_ID=... AZURE_CLIENT_SECRET=... AZURE_TENANT_ID=...
export BASE_URL=http://localhost:8080 ALLOWED_OIDS=<your oid>
./gradlew :sso-test-app:bootRun
```

Locally the session cookie is marked `Secure`, which Chrome and Firefox accept on `localhost` (Safari does not). Other hostnames need HTTPS.

Tests and checkstyle: `./gradlew :sso-test-app:build`. The jar is `sso-test-app/build/libs/sso-test-app.jar`.

## Deployment

This repository no longer contains deployment workflows or Kubernetes manifests for the app. Provide the app's configuration (see above) through whatever deployment mechanism is used elsewhere. Sessions are in memory, so run a single replica; a restart signs testers out. Do not add a shared session store, and do not give the pod access to landing page secrets.

## Setup checklist per environment

Most of this is owned outside the dev team.

1. **Entra (DEV: Entra team, with the dev team as owners. TEST: Terraform).** Create the app registration (web platform, redirect URI `https://<host>/login/oauth2/code/azure`, permissions `openid`, `profile`, `email` only), attach the custom authentication extension pointing at that environment's SiLAS `/api/v1/claims/enrich`, and configure custom claims or claims mapping as for other LAA apps. Confirm `requestedAccessTokenVersion`. Check the enrich request reaches the intended SiLAS.
2. **SiLAS.** Register the app's `appId`, enable it, add at least one role, and create synthetic test users with an active profile and role (plus a firm and legacy user ID for external users). A new app synced from Tech Services is created disabled.
3. **Hosting.** Image registry, hostname, certificate and ingress for the app.
4. **Verify.** Sign in as an allowed tester, and confirm the SiLAS claims appear. If they do not, the page lists the likely causes.

## Secret rotation

The Entra client secret is currently a secret, not a certificate (certificates are planned). Name an owner, set an expiry reminder 30 days ahead, and rotate by creating the new secret in Entra, updating the app's `AZURE_CLIENT_SECRET`, and restarting the app.

## Not included

Snyk dependency and container scanning for this app: the existing `snyk.yml` is tied to the landing page's Dockerfile and jar. The existing CodeQL, Dependabot, secret scanning and checkstyle workflows cover the repository.
