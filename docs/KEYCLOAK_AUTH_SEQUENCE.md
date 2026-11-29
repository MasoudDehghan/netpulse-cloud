# NetPulse Authentication and Authorization Sequence

This diagram describes the current **local development** flow: Angular uses OpenID Connect Authorization Code flow with PKCE, and the Spring API is an OAuth 2.0 resource server. The Angular dev server proxies same-origin `/api/` requests to the backend. The JWK endpoint is part of Keycloak, shown separately to make key retrieval visible.

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant Browser as Browser / Angular SPA
    participant KC as Keycloak authorization server
    participant API as Spring API
    participant JWK as Keycloak JWK endpoint
    
    User->>Browser: Select Sign in
    Note over Browser: Generate random code verifier, state and nonce derive S256 code challenge from verifier
    Browser->>KC: Authorization request: client ID, redirect URI,<br/>state, nonce and code challenge (S256)
    KC->>User: Display sign-in page
    User->>KC: Complete authentication
    KC-->>Browser: Redirect to approved URI with authorization code and state
    Browser->>Browser: Check returned state
    Browser->>KC: Token request: authorization code, redirect URI,<br/>client ID and original code verifier
    KC->>KC: Verify code, redirect URI and PKCE verifier
    KC-->>Browser: Return access token and ID token
    Browser->>Browser: Process login response and verify OIDC nonce
    Browser->>API: Send device request with bearer access token<br/>(via same-origin dev proxy)
    opt Signing key missing from cache or refresh needed
        API->>JWK: Retrieve public signing keys
        JWK-->>API: Return JSON Web Key Set (JWKS)
    end
    API->>API: Validate JWT signature, issuer, expiry,<br/>not-before time and netpulse-api audience
    API->>API: Map trusted realm roles and check endpoint permission
    alt Valid token and sufficient role
        API-->>Browser: Device response
    else Missing or invalid token
        API-->>Browser: 401 Unauthorized
    else Valid token but insufficient role
        API-->>Browser: 403 Forbidden
    end
```

The diagram shows **types of values**, not actual credentials, authorization codes or tokens. The exact signing key is selected using the token's key identifier where applicable. JWK retrieval is generally cached; it is not necessarily a network call for every API request. Keycloak publishes **public** verification keys at its JWK endpoint; its private signing key is not sent to the API.

## Production hardening: one step per component

| Component | Hardening step |
|---|---|
| **Browser / SPA** | Reduce XSS exposure with a restrictive Content Security Policy and safe rendering. Browser JavaScript can read the current `sessionStorage` tokens; for a production design, evaluate a backend-for-frontend with `HttpOnly`, `Secure` cookies and appropriate CSRF protections. |
| **Keycloak** | Use a supported production deployment with HTTPS, managed secrets and a persistent database; remove the demo users and passwords. Do not use `start-dev`. |
| **Spring API** | Trust only the configured issuer and required API audience, enforce authorization server-side, and reject invalid or expired tokens. Use HTTPS to protect bearer tokens in transit. |
| **JWK endpoint / key retrieval** | Fetch keys only from the trusted identity provider over HTTPS; restrict outbound access to the expected endpoint and support safe key rotation and caching. Never accept a key URL supplied by an untrusted token. |

These are starting points, not an exhaustive security review. Production also needs controlled redirect URIs and origins, appropriate token lifetimes, monitoring, dependency updates, incident response and secure deployment configuration.

## Related project files

- `docker/keycloak/netpulse-realm.json` — local realm, clients, roles and demo users.
- `frontend/src/app/core/auth/auth.service.ts` — local OIDC client configuration.
- `frontend/src/app/core/auth/api-auth.interceptor.ts` — bearer token attachment to same-origin API calls.
- `backend/src/main/java/io/netpulse/cloud/infrastructure/security/SecurityConfiguration.java` — JWT validation and endpoint authorization.
- [Week 4 workbook](WEEK_4_WORKBOOK.md) and [realm configuration explanation](KEYCLOAK_REALM_EXPLAINED.md).
