# SiLAS SSO Test Application

A diagnostic Entra OIDC client for **DEV and TEST only**. A tester signs in with Entra and the page shows the ID token and access token Entra issued, whether each part is valid, and which SiLAS claims were added by enrichment. Nothing is stored and there is no database.

It is a separate Gradle subproject of this repository, with its own jar, Dockerfile, manifests and workflows. It must never be deployed to production: a PR check (`sso_test_prod_guard.yml`) fails if a production workflow references it.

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

- **Named-OID allowlist** (`ALLOWED_OIDS`). Only signed-in users whose `oid` claim is on the list can see tokens. It does not depend on enrichment, so testers can still see why enrichment failed. An empty list denies everyone. A user who is not on the list sees their own `oid` so they can ask to be added.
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
| `ALLOWED_OIDS` | Comma-separated Entra object IDs allowed to view tokens. Empty means nobody. |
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

Workflows: [`deploy_sso_test_dev.yml`](../.github/workflows/deploy_sso_test_dev.yml) (`main` to DEV) and [`deploy_sso_test_test.yml`](../.github/workflows/deploy_sso_test_test.yml) (`test` to TEST). They reuse the existing GitHub Environments (`development`, `test`) and their `ECR_ROLE_TO_ASSUME`, `ECR_REGION`, `KUBE_*` and `ENV_NAME` settings.

- Triggered by a push with a path filter on `sso-test-app/**`, `deployments-sso-test/**` and the root Gradle files. `promote_to_test.yml` pushes to `test`, but the filter only matches if the promotion touched those paths. After one that did not, or for the first deploy, run the TEST workflow manually with `workflow_dispatch` on the `test` branch.
- The image is tagged `sso-test-<commit sha>` only, so it cannot clash with landing page tags in a shared ECR repository. Nothing deploys by a moving tag.
- The workflows render `deployments-sso-test/templates/` into a temporary folder and apply that. Do not reuse `deployments/`: the landing page workflows apply and delete everything in it.
- One replica with `Recreate` strategy. Sessions are in memory, so a restart signs testers out. Do not add a shared session store.
- Dedicated ServiceAccount with no IRSA annotation and no mounted token. The pod does not use the RDS secret or any other landing page secret.

### GitHub Environment settings (per environment)

| Name | Kind | Purpose |
|---|---|---|
| `SSO_TEST_HOST` | secret | Hostname for the ingress. |
| `SSO_TEST_INGRESS_CLASS_NAME` | variable | Ingress class. Use the Cloud Platform internal class. |
| `SSO_TEST_ALLOWED_OIDS` | variable | Comma-separated OIDs for `ALLOWED_OIDS`. |
| `SSO_TEST_ECR_REPOSITORY` | variable, optional | Defaults to `ECR_REPOSITORY`. |
| `SSO_TEST_LOG_LEVEL` | variable, optional | Defaults to `INFO`. `DEBUG` is acceptable in DEV. |
| `SSO_TEST_AZURE_CLIENT_SCOPES` | variable, optional | Defaults to `openid,profile,email`. |
| `SSO_TEST_PATH`, `SSO_TEST_CONTEXT_PATH`, `SSO_TEST_ALLOWED_SOURCE_RANGES` | variables, path mode only | See below. |

### Kubernetes secrets (per namespace, created by hand)

```
kubectl -n <namespace> create secret generic sso-test-app-entra \
  --from-literal=AZURE_CLIENT_ID=... \
  --from-literal=AZURE_CLIENT_SECRET=... \
  --from-literal=AZURE_TENANT_ID=... \
  --from-literal=BASE_URL=https://<host>
```

The ingress also expects a TLS secret named `sso-test-app-tls` for the host.

### Hostname: subdomain or path

**Default: its own host** (for example a subdomain of the SiLAS host) on the internal ingress class. This needs a certificate for the host, and keeps token display off the admin app's origin.

**Fallback: a path on a host another ingress already owns** (for example `https://<silas host>/sso-test`). Set `SSO_TEST_PATH=/sso-test`, `SSO_TEST_CONTEXT_PATH=/sso-test`, make `BASE_URL` include the path, and set `SSO_TEST_ALLOWED_SOURCE_RANGES`. The workflow then uses `ingress-path.yml`, which has no TLS block or DNS annotations. Be aware that this shares an origin with the other app. The host's DNS points at the other ingress' load balancer, so an ingress under a different class is unlikely to be reachable. Treat the source-range allowlist as the only network control, and get sign-off for the shared origin.

## Setup checklist per environment

Most of this is owned outside the dev team.

1. **Entra (DEV: Entra team, with the dev team as owners. TEST: Terraform).** Create the app registration (web platform, redirect URI `https://<host>/login/oauth2/code/azure`, permissions `openid`, `profile`, `email` only), attach the custom authentication extension pointing at that environment's SiLAS `/api/v1/claims/enrich`, and configure custom claims or claims mapping as for other LAA apps. Confirm `requestedAccessTokenVersion`. Check the enrich request reaches the intended SiLAS.
2. **SiLAS.** Register the app's `appId`, enable it, add at least one role, and create synthetic test users with an active profile and role (plus a firm and legacy user ID for external users). A new app synced from Tech Services is created disabled.
3. **Cloud Platform.** ECR repository or tag convention, hostname, certificate, internal ingress class name, namespace quota for one more pod, and confirmation that the `KUBE_TOKEN` ServiceAccount can create the resources.
4. **GitHub and Kubernetes.** Set the settings and secret above.
5. **Verify.** Run the workflow, sign in as an allowed tester, and confirm the SiLAS claims appear. If they do not, the page lists the likely causes.

## Secret rotation

The Entra client secret is currently a secret, not a certificate (certificates are planned). Name an owner, set an expiry reminder 30 days ahead, and rotate by creating the new secret in Entra, updating `sso-test-app-entra`, and restarting the deployment: `kubectl -n <namespace> rollout restart deployment sso-test-app`.

## Not included

Snyk dependency and container scanning for this app: the existing `snyk.yml` is tied to the landing page's Dockerfile and jar. The existing CodeQL, Dependabot, secret scanning and checkstyle workflows cover the repository.
