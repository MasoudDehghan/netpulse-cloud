# Week 4 — OAuth 2.0, OpenID Connect, PKCE & Role-Based Access

**Time budget:** 8–10 hours. **Objective:** explain and practice the sign-in flow and resource-server security using a development-only Keycloak realm. Keep any Week 1–3 work you completed locally: sync and merge your changes before copying files from this workspace.

## What is implemented

- `docker/keycloak/netpulse-realm.json` contains the local `netpulse` realm, `netpulse-ui` public client (Authorization Code + **S256 PKCE**), `netpulse-api` audience and two demo realm roles/users.
- The Angular SPA uses `angular-oauth2-oidc` to sign in and stores tokens in **sessionStorage**. An interceptor attaches the access token **only** to same-origin `/api/` requests. The Angular dev server proxies these to `localhost:8080`. There is no UI for creating devices yet.
- `SecurityConfiguration` configures a stateless Spring OAuth2 resource server: JWT signatures are checked against Keycloak's JWK set, and issuer, expiry and `netpulse-api` audience are validated. Only `OPERATOR` and `ADMIN` realm roles are mapped. Operators/admins can read devices; only admins can modify them. Unmatched routes are denied; GET health probes are public.
- OpenAPI documents the bearer scheme and 401/403 responses. The authorization policy lives in Spring Security's **request rules**, not `@PreAuthorize` method annotations.
- `DeviceAuthorizationTest` covers request authorization with a mocked decoder. `JwtValidationTest` separately exercises real signed RSA JWT validation, including wrong signature, issuer, audience and expiry. `DeviceInventoryWiringTest` guards the service's Spring constructor wiring.

**Security boundary:** This is a local training setup, not production-ready. It uses predictable public demo passwords, HTTP, development-mode Keycloak and browser-accessible tokens. Bind it locally, never reuse credentials, never expose this realm to the internet, and never put tokens or screenshots containing tokens in Git, chat or logs. Browser JavaScript can read sessionStorage, so XSS can expose tokens. Production requires HTTPS, proper secrets and identity configuration, tighter CORS/redirects, supported upgrades and a deliberate XSS/token-storage strategy. Do not treat browser-side checks as authorization: the backend enforces roles.

## 1. Start the local stack (1 hour)

Requirements: JDK 21, Node 20 compatible with Angular 20, Docker Desktop/Engine running, and access to Maven Central, npm and the configured container registries. From the repo root:

```cmd
docker compose up -d postgres redis keycloak
docker compose logs -f keycloak
```

Wait for Keycloak to say it has started; exit log-following with Ctrl+C. In separate terminals:

```cmd
cd backend
mvnw spring-boot:run
```

```cmd
cd frontend
npm ci
npm start
```

On Linux/macOS use `./mvnw` instead of `mvnw` (and `chmod +x mvnw` if needed). Open **http://localhost:4200/** exactly: the realm's redirect and browser-origin allowlists use `localhost`, not `127.0.0.1`, another hostname or a remote preview URL.

### Local demo accounts (never use elsewhere)

| User | Password | Role | Expected behavior |
|---|---|---|---|
| `operator` | `operator-dev-only` | OPERATOR | Read devices; writes denied |
| `admin` | `admin-dev-only` | ADMIN | Read and write devices |

The separate Keycloak administration account is `local-admin` / `local-admin-dev-only` at `http://localhost:8180/admin/`. These are intentionally insecure public examples.

Realm import is performed when the realm does not already exist. Changes to the JSON will not automatically replace an existing realm. For a **disposable local test realm only**, you can stop and remove the Keycloak container with `docker compose rm -sf keycloak`, then `docker compose up -d keycloak` to recreate it. This destroys identity changes stored in that container; do not use the command on any environment with data you need. It does not remove the PostgreSQL volume.

## 2. Follow a sign-in (1.5 hours)

1. With all three processes running, open the UI and select **Sign in with Keycloak**. Log in as `operator`.
2. The UI redirects to Keycloak and then back to Angular; the device grid loads. A new database may have zero devices.
3. In browser developer tools, inspect the authorization request's **parameter names**, not its secret values: `response_type=code` and `code_challenge_method=S256`. Explain why the browser application is a public client and does not contain a client secret.
4. Explain: an authorization code is exchanged using the PKCE verifier; the SPA sends an **access token**, not its ID token, to the API. The API validates the signature and claims and converts realm roles to authorities. JWT validation is performed by the API, not by trusting a decoded string from the browser.
5. Sign out, then sign in as `admin`. Do not share authorization codes, cookies, access or refresh tokens.

## 3. Check backend policy (1–1.5 hours)

From `backend`:

```cmd
mvnw -Dtest=DeviceAuthorizationTest,JwtValidationTest test
mvnw clean test
```

With Docker available, also run `mvnw clean verify` for Week 2 Testcontainers tests. A no-token GET to `http://localhost:8080/api/v1/devices` should return **401**. The test suite demonstrates operator GET = 200, operator POST = 403, admin authorization passes, and an unrecognized role = 403. `JwtValidationTest` uses generated RSA keys, so it doesn't need a running Keycloak. These tests are complementary: mock-decoder request tests do not prove signature validation; the signed-JWT tests do not start the full realm.

For a manual write, sign in as admin and use the browser devtools console on `http://localhost:4200/` (this sends the token only to the local API):

```js
fetch('/api/v1/devices', {
  method: 'POST',
  headers: {
    'Content-Type': 'application/json',
    'Authorization': 'Bearer ' + sessionStorage.getItem('access_token')
  },
  body: JSON.stringify({
    hostname: 'lab-router-01.local', managementIp: '10.66.1.1',
    vendor: 'CISCO_IOS_XE', region: 'NL', firmwareVersion: '17.1'
  })
}).then(r => console.log('HTTP status:', r.status));
```

Expected: **201** the first time (or **409** if the hostname/IP already exists). Sign out, sign in as `operator`, repeat with a different hostname and IP: expected **403**. This example is for local practice only; never print, copy or transmit the token to a third party. Use unique dummy values rather than real device information.

## 4. Your coding missions (3–4 hours)

1. **Denied by default (1 h):** Add an authorization test whose decoded JWT has *no* `realm_access` claim. Assert the user receives 403 on a device GET. Then add one with an unrecognized role. Explain the difference between 401 and 403.
2. **Validate audience (1–1.5 h):** Extend `JwtValidationTest` so a correctly signed token with **no `aud` claim** is rejected. You will need a helper that can omit the claim rather than always setting a list. Keep the test for wrong audience too. Explain why signature validation alone isn't enough.
3. **Document the flow (1–1.5 h):** Draw a sequence diagram in `docs/` showing browser → Keycloak → browser → API → JWK endpoint, including code challenge/verifier and the token-validation step. Don't put actual tokens or passwords in the diagram. Describe one production hardening step for each component.

## Interview rehearsal (1–2 hours)

Explain OAuth 2.0 vs OIDC, authorization code vs access token vs ID token, why PKCE matters to a public SPA, issuer and audience checks, signature verification with rotating public keys, `401` vs `403`, how roles are mapped, and the limitations of sessionStorage and local HTTP.

**Exit criteria:** all coding missions completed, tests pass, both roles demonstrated locally, and you can explain the flow without claiming this demo is production-ready. Share your test output or questions before moving to Week 5.
