# Fixture Dev Mode Auth + Per-User Credential Store

**Issue:** casehubio/connectors#459
**Parent:** #437 (Connector test fixture showcase)
**Date:** 2026-12-23

## Problem

The connector test fixture uses `MockCurrentPrincipal` which hardcodes `actorId="system"`. This means:

1. All credential operations see the same identity — no per-user partitioning
2. OAuth tokens stored through consent flows are tagged as "system" credentials
3. The fixture can't demonstrate multi-user credential isolation, which is a core platform guarantee

Additionally:
- `StaticCredentialStore` is wired as a no-op that discards everything
- `OAuthTokenStore` has no CDI producer at all
- `OAuthConsentService.storeToken()` hardcodes `actorId="system"` regardless of the calling user

## Solution

### 1. Authentication — pages-auth JWT (D1)

Add `casehub-pages-auth` as a dependency. This provides:

- `DevAuthResource` at `POST /dev/auth/login` — takes a name, returns a JWT with `subject=name`, `groups=[user]`, `tenant_id=<default>`, 24h expiry. Excluded in prod via `@UnlessBuildProfile("prod")`.
- SmallRye JWT integration for token verification

Replace `MockCurrentPrincipal` with a `FixtureCurrentPrincipal` modelled on `ChatAppCurrentPrincipal`:

```java
@ApplicationScoped
public class FixtureCurrentPrincipal implements CurrentPrincipal {
    @Inject Instance<SecurityIdentity> identityInstance;

    @Override public String actorId() {
        // Read from JWT subject via SecurityIdentity
    }
    @Override public String tenancyId() {
        // Read tenant_id claim, default to "fixture"
    }
}
```

**New dependencies:**
- `casehub-pages-auth` (brings `quarkus-smallrye-jwt`, `smallrye-jwt-build`)

**application.properties additions:**
```properties
smallrye.jwt.new-token.issuer=casehub-dev
mp.jwt.verify.issuer=casehub-dev
casehub.pages.auth.default-tenant=fixture
```

### 2. Login UI — pages-ui dev-auth-gate (D4)

Replace the current unauthenticated fixture dashboard with the pages-ui dev-auth-gate pattern:

- Add `pages-dev-auth-gate` web component to `fixture.js` (or as an npm dependency from `@casehubio/pages-ui`)
- Configure with a list of demo identities: `identities="alice,bob,charlie"`
- On login, JWT stored in `sessionStorage` under `pages-dev-auth-token`
- `identity-widget` component for user switching without page reload
- All REST calls from the dashboard attach `Authorization: Bearer <token>`

The existing fixture dashboard JS needs to:
1. Gate on authentication before rendering the connector grid
2. Pass the JWT token with all fetch calls to the fixture REST API
3. Add auth permission config in `application.properties` for `/api/fixture/*` paths

### 3. Credential Stores — file-backed per-user (D2)

#### StaticCredentialStore

Replace the anonymous no-op in `FixtureBeans` with `FileBackedStaticCredentialStore`:

- **Storage location:** `~/.casehub/fixture/credentials/static/<actorId>/<provider>.json`
- Implements the full `StaticCredentialStore` SPI: `store`, `find`, `findAll`, `findAllForProvider`, `findByName`, `delete`, `deleteByName`, `setDefault`, `rotateByName`, `revokeByName`
- JSON serialization of `StaticCredentialRecord` fields
- Thread-safe via `synchronized` blocks (fixture is single-user, low concurrency)
- On `store()`: write/overwrite the JSON file
- On `find(actorId, provider, tenancyId)`: read file, filter by tenancyId
- On `findAll(actorId, tenancyId)`: scan all provider files for actorId

#### OAuthTokenStore

Add a new `FileBackedOAuthTokenStore`:

- **Storage location:** `~/.casehub/fixture/credentials/oauth/<actorId>/<provider>.json`
- Implements the full `OAuthTokenStore` SPI: `store`, `findByActorId`, `findAllByActorId`, `findAllForProvider`, `findByName`, `delete`, `deleteByName`, `setDefault`, `updateTokens`
- Same file-per-provider pattern as StaticCredentialStore
- Validates `name != "app"` per the SPI contract

Both stores share a utility class for JSON file I/O:

```java
class CredentialFileStore {
    static <T> List<T> readAll(Path dir, Class<T> type);
    static <T> void write(Path file, T record);
    static void delete(Path file);
}
```

### 4. OAuthConsentService fix (D3)

`OAuthConsentService.storeToken()` currently hardcodes `actorId="system"`. Fix:

- Inject `CurrentPrincipal` into `OAuthConsentService`
- Replace hardcoded `"system"` with `currentPrincipal.actorId()`
- Replace hardcoded `"default"` tenancyId with `currentPrincipal.tenancyId()`

This is a small change (~5 lines) but essential — without it, OAuth tokens stored through the consent flow won't be partitioned by user even with the new auth wiring.

### 5. Auth permission configuration

Add HTTP auth permissions so the fixture REST API requires authentication:

```properties
quarkus.http.auth.permission.fixture-api.paths=/api/fixture/*
quarkus.http.auth.permission.fixture-api.policy=authenticated
quarkus.http.auth.permission.fixture-static.paths=/fixture.html,/fixture.js,/fixture.css
quarkus.http.auth.permission.fixture-static.policy=permit
quarkus.http.auth.permission.dev-auth.paths=/dev/*
quarkus.http.auth.permission.dev-auth.policy=permit
```

## Architecture

```
Browser (fixture.js)
  ├── pages-dev-auth-gate  → POST /dev/auth/login → JWT
  ├── pages-identity-widget → switch user (re-login)
  └── pages-provider-status-row → REST API calls with Bearer token
        │
        ▼
FixtureResource (JAX-RS)
  ├── @Inject CurrentPrincipal → FixtureCurrentPrincipal (reads JWT)
  ├── @Inject StaticCredentialStore → FileBackedStaticCredentialStore
  └── @Inject OAuthTokenStore → FileBackedOAuthTokenStore
        │
        ▼
~/.casehub/fixture/credentials/
  ├── static/<actorId>/<provider>.json
  └── oauth/<actorId>/<provider>.json
```

## Files Changed

| File | Change |
|------|--------|
| `connector-test-fixture/pom.xml` | Add `casehub-pages-auth` dependency |
| `connector-test-fixture/src/main/resources/application.properties` | JWT config, auth permissions |
| `connector-test-fixture/.../FixtureBeans.java` | Remove MockCurrentPrincipal and no-op StaticCredentialStore producers |
| `connector-test-fixture/.../FixtureCurrentPrincipal.java` | **New** — JWT-backed CurrentPrincipal |
| `connector-test-fixture/.../FileBackedStaticCredentialStore.java` | **New** — file-backed StaticCredentialStore |
| `connector-test-fixture/.../FileBackedOAuthTokenStore.java` | **New** — file-backed OAuthTokenStore |
| `connector-test-fixture/.../CredentialFileStore.java` | **New** — shared JSON file I/O utility |
| `connector-test-fixture/.../FixtureResource.java` | Add auth headers to REST calls, inject real credential stores |
| `connector-test-fixture/src/main/resources/META-INF/resources/fixture.js` | Integrate dev-auth-gate, identity-widget, authenticated fetch |
| `**/OAuthConsentService.java` | Inject CurrentPrincipal, use real actorId/tenancyId |

## Testing

- **Unit:** FileBackedStaticCredentialStore, FileBackedOAuthTokenStore — CRUD operations, multi-user isolation, file persistence
- **Integration:** Login as alice, store credential, login as bob, verify alice's credentials are not visible
- **Manual:** Run fixture, login via overlay, configure a connector with OAuth, verify token persists across restart

## Limitations

- File-based storage has no query indexing — full scan for `findAll` operations. Acceptable for fixture workloads.
- No encryption of stored credentials on disk. This is a dev-only fixture — production credential storage is handled by the platform.
- `@UnlessBuildProfile("prod")` on DevAuthResource means the fixture can't be built with the prod profile. This is intentional — the fixture is dev-only.

## References

- `pages/backend/auth/src/main/java/io/casehub/pages/auth/DevAuthResource.java` — dev auth endpoint
- `chat-app/src/main/java/io/casehub/chat/app/ChatAppCurrentPrincipal.java` — JWT-backed CurrentPrincipal pattern
- `chat-app/src/main/webui/src/auth.ts` — ChatDemoLogin component pattern
- `pages/packages/pages-ui/src/auth/dev-auth-gate.ts` — reusable login gate component
- `pages/packages/pages-ui/src/auth/identity-widget.ts` — reusable identity switcher
- `platform-api/.../authn/StaticCredentialStore.java` — SPI contract
- `platform-api/.../authn/OAuthTokenStore.java` — SPI contract
- `platform/authn/.../PersistentCredentialFacade.java` — file-backed credential pattern
- Protocol PP-20260609-0c3e24 — credential config ownership (credentials passed at call time)
- Protocol PP-20260609-e3a2bd — SPI identifier naming convention (`id()`)
