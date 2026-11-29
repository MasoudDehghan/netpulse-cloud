# NetPulse Keycloak Realm Configuration Explained

`netpulse-realm.json` is the initial configuration Keycloak imports for the local NetPulse identity environment.

It answers four questions:

1. **Where do users and applications belong?** → Realm
2. **What permissions exist?** → Roles
3. **Which applications use Keycloak?** → Clients
4. **Who can sign in?** → Users

**Configuration file:** `docker/keycloak/netpulse-realm.json`

> **Local development only:** This configuration uses HTTP and publicly documented demo passwords. Do not expose it to the internet or reuse its credentials elsewhere.

## 1. Realm settings

```json
{
  "realm": "netpulse",
  "enabled": true,
  "registrationAllowed": false
}
```

A **realm** is an isolated space in Keycloak containing its own users, roles, clients and authentication settings.

Our realm is named `netpulse`. Its local issuer URL is:

```text
http://localhost:8180/realms/netpulse
```

The backend checks this issuer in every access token. A token issued by another realm should not be accepted.

| Property | Meaning |
|---|---|
| `realm: netpulse` | Names our realm. |
| `enabled: true` | Allows the realm to be used. |
| `registrationAllowed: false` | Users cannot create accounts through a public registration page. |

The two demo users in the file are created by the import instead.

## 2. Realm roles

```json
"roles": {
  "realm": [
    { "name": "OPERATOR", "description": "Read device inventory" },
    { "name": "ADMIN", "description": "Read and modify device inventory" }
  ]
}
```

These define two **realm-level roles**:

| Role | Intended permission |
|---|---|
| `OPERATOR` | Read the device inventory. |
| `ADMIN` | Read and modify the device inventory. |

The descriptions explain our intention, but **Keycloak does not enforce those API permissions just because the descriptions say so**. The actual rules are enforced in Spring Security:

```text
GET /api/v1/devices/**  → OPERATOR or ADMIN
Other device requests   → ADMIN
```

Keycloak puts assigned roles in the access token. The backend reads them from the `realm_access.roles` claim and maps them to Spring authorities such as `ROLE_OPERATOR`.

The admin user does not need a separate `OPERATOR` role: the Spring rule explicitly allows either `OPERATOR` **or** `ADMIN` to read.

## 3. The `netpulse-api` client

```json
{
  "clientId": "netpulse-api",
  "name": "NetPulse API audience",
  "enabled": true,
  "protocol": "openid-connect",
  "publicClient": false,
  "standardFlowEnabled": false,
  "directAccessGrantsEnabled": false,
  "serviceAccountsEnabled": false
}
```

A **client** is an application or service represented in Keycloak. Here, `netpulse-api` identifies the backend API as an intended **audience** for access tokens.

### What is an audience?

The `aud` claim says which service a token is intended for. For example, our API access token has an audience containing:

```json
"aud": "netpulse-api"
```

Depending on the token, `aud` may be a string or a list. The backend checks that `netpulse-api` is included. This helps prevent it from accepting a valid Keycloak token issued for a different API.

### Why are the flows disabled?

```json
"standardFlowEnabled": false,
"directAccessGrantsEnabled": false,
"serviceAccountsEnabled": false
```

This client is currently used as an **audience identifier**, not as a user-login application:

- **Standard flow disabled:** It does not initiate browser logins.
- **Direct access grants disabled:** It does not obtain tokens by directly sending a username and password to the token endpoint.
- **Service accounts disabled:** It does not obtain a token as itself using a service account.

`publicClient: false` identifies it as a confidential client in Keycloak, but in this setup the backend is **not using a client secret to validate incoming tokens**. It validates bearer tokens using Keycloak's public signing keys and the required claims.

## 4. The `netpulse-ui` client

This represents the Angular application:

```json
{
  "clientId": "netpulse-ui",
  "name": "NetPulse local Angular UI",
  "enabled": true,
  "protocol": "openid-connect",
  "publicClient": true
}
```

### Why is it a public client?

Angular runs in the user's browser. Any secret embedded in its JavaScript could be viewed by the user or an attacker. Therefore `publicClient: true` means the SPA is **not expected to keep a client secret**. Instead, our login flow uses **PKCE**.

### Enabled and disabled flows

```json
"standardFlowEnabled": true,
"implicitFlowEnabled": false,
"directAccessGrantsEnabled": false
```

| Setting | Meaning |
|---|---|
| `standardFlowEnabled: true` | Allows Authorization Code flow for browser login. |
| `implicitFlowEnabled: false` | Disables the older implicit flow. |
| `directAccessGrantsEnabled: false` | Prevents the UI client from exchanging a username and password directly for tokens. |

In our flow, the user enters their credentials on **Keycloak's login page**, not in an Angular login form.

## 5. Redirect URIs and web origins

```json
"redirectUris": ["http://localhost:4200/"],
"webOrigins": ["http://localhost:4200"]
```

These serve different purposes.

### `redirectUris`

After login, Keycloak redirects the browser back to an approved URI:

```text
http://localhost:4200/
```

This allowlist helps prevent an attacker from telling Keycloak to send an authorization response to an unrelated site.

In our local configuration, use **`localhost` exactly**. For example, `http://127.0.0.1:4200/` is not the same redirect URI and is not configured here.

### `webOrigins`

This specifies the browser origin allowed for relevant cross-origin requests to Keycloak, such as requests from the Angular app running on port `4200`.

An **origin** consists of:

```text
scheme + hostname + port
```

So these are different origins:

```text
http://localhost:4200  → Angular
http://localhost:8180  → Keycloak
```

## 6. PKCE and logout settings

```json
"attributes": {
  "pkce.code.challenge.method": "S256",
  "post.logout.redirect.uris": "http://localhost:4200/"
}
```

### PKCE: `S256`

`pkce.code.challenge.method: S256` requires the client to use the **S256 PKCE challenge method**.

Simplified flow:

1. Angular creates a random **code verifier**.
2. It calculates a **code challenge** from the verifier using SHA-256.
3. Angular sends the challenge to Keycloak when starting login.
4. After login, Keycloak returns an **authorization code** to Angular.
5. Angular sends the code **and the original verifier** to Keycloak's token endpoint.
6. Keycloak checks that the verifier matches the earlier challenge.

This makes a stolen authorization code much less useful without the corresponding verifier.

### Logout redirect

```json
"post.logout.redirect.uris": "http://localhost:4200/"
```

After Keycloak logout, the browser may return to this approved local URL.

## 7. Default client scopes

```json
"defaultClientScopes": [
  "profile",
  "email",
  "roles",
  "web-origins"
]
```

These are named Keycloak client scopes associated with `netpulse-ui`. They influence which protocol mappers and claims Keycloak applies when issuing tokens.

| Scope | Purpose in this setup |
|---|---|
| `profile` | Standard user profile information. |
| `email` | Email-related information when applicable. |
| `roles` | Role-related mappings, including the realm roles used by the backend. |
| `web-origins` | Origin-related information used by Keycloak. |

A **scope** and a **role** are different:

- A scope relates to what information or access is requested or included.
- A role describes an assigned permission category, such as `OPERATOR`.

For our API authorization, Spring checks the **roles in the validated access token**.

## 8. Audience protocol mapper

```json
"protocolMappers": [
  {
    "name": "netpulse-api-audience",
    "protocol": "openid-connect",
    "protocolMapper": "oidc-audience-mapper",
    "consentRequired": false,
    "config": {
      "included.client.audience": "netpulse-api",
      "access.token.claim": "true",
      "id.token.claim": "false"
    }
  }
]
```

A **protocol mapper** tells Keycloak how to add or transform information in a token. This mapper adds `netpulse-api` as an audience:

```json
"included.client.audience": "netpulse-api"
```

It adds that audience to the **access token** (`access.token.claim: true`) but not to the **ID token** (`id.token.claim: false`).

### Access token vs. ID token

| Token | Used for |
|---|---|
| **Access token** | Sent by Angular to the backend to access the API. |
| **ID token** | Gives the client information about the authenticated user. |

The API should receive an **access token**, not an ID token.

`consentRequired: false` means this mapper does not itself require a separate user-consent prompt. It does not disable authentication or API authorization.

## 9. Demo users

```json
"users": [
  {
    "username": "operator",
    "enabled": true,
    "email": "operator@example.test",
    "emailVerified": true,
    "firstName": "Local",
    "lastName": "Operator",
    "credentials": [
      {
        "type": "password",
        "value": "operator-dev-only",
        "temporary": false
      }
    ],
    "realmRoles": ["OPERATOR"]
  }
]
```

This creates the local `operator` account and assigns the `OPERATOR` realm role. The second user, `admin`, is structured the same way but has the `ADMIN` role.

| Property | Meaning |
|---|---|
| `username` | Name used to sign in. |
| `enabled` | Whether the account can be used. |
| `email`, `firstName`, `lastName` | Demo profile information. |
| `emailVerified` | Marks the example email as verified in this local realm. |
| `credentials` | Initial password configuration. |
| `temporary: false` | Keycloak does not force a password change on first login. |
| `realmRoles` | Roles assigned to the user. |

These passwords are intentionally visible in the repository. **They are only for this local demo**—never reuse them or deploy this configuration publicly.

## 10. How everything works together

```text
1. User opens Angular
        |
2. Angular redirects to Keycloak using Authorization Code + PKCE
        |
3. User signs in as operator or admin
        |
4. Keycloak returns an authorization code to Angular
        |
5. Angular exchanges the code + PKCE verifier for tokens
        |
6. Angular sends the access token to the Spring API
        |
7. Spring checks signature, issuer, expiry and audience
        |
8. Spring reads realm roles and applies API authorization rules
```

For example, an operator's validated access token contains role information resembling:

```json
{
  "aud": "netpulse-api",
  "realm_access": {
    "roles": ["OPERATOR"]
  }
}
```

Spring then allows that user to read devices but rejects a device-creation request with **403 Forbidden**.

### One practical detail about imports

Keycloak imports this file when the realm does **not already exist**. Editing the JSON later does not automatically overwrite an existing realm. The [Week 4 workbook](WEEK_4_WORKBOOK.md) explains how to recreate the **disposable local** Keycloak container when you need a fresh import.
