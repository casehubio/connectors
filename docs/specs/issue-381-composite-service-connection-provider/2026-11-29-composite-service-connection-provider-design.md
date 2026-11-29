# Composite ServiceConnectionProvider

**Issue:** casehubio/connectors#381
**Date:** 2026-11-29

## Problem

In full-platform deployments, `ServiceConnectionProviderCore` (from `authn-social-core`) wins CDI resolution over `FamilyConnectionProvider` (a `@DefaultBean`). Connector family tokens stored in `ProviderCredentialFacade` become invisible — only platform-managed social login tokens from `OAuthTokenStore` are served. Users who authenticate via Google OAuth consent flow get tokens in the credential facade, but those tokens are never resolved by the `ServiceConnectionProvider` that the rest of the platform uses.

## Design

### CompositeServiceConnectionProvider

New class in `graphql` module: `io.casehub.connectors.graphql.CompositeServiceConnectionProvider implements ServiceConnectionProvider`.

**Strategy:** Try the platform provider first (social login tokens). If it returns `DISCONNECTED` or throws `ServiceConnectionException`, fall back to the family provider (connector consent tokens).

```java
@ApplicationScoped
public class CompositeServiceConnectionProvider implements ServiceConnectionProvider {

    private final ServiceConnectionProvider platform;
    private final FamilyConnectionProvider family;

    @Inject
    public CompositeServiceConnectionProvider(
            Instance<ServiceConnectionProviderCore> coreInstance,
            FamilyConnectionProvider family) {
        this.platform = coreInstance.isResolvable() ? coreInstance.get() : null;
        this.family = family;
    }
}
```

**Method dispatch:**

- `getAccessToken(actorId, provider, tenancyId)` — try platform first; on `ServiceConnectionException`, try family. If family also throws, rethrow the family exception (it has the more specific error — "no family for provider" vs generic "no connection").

- `getConnection(actorId, provider, tenancyId)` — try platform first; if result is `DISCONNECTED`, try family. Return whichever gives `CONNECTED` or `PARTIAL`. If both are `DISCONNECTED`, return the platform result (it has scope information from `ScopeRegistry`).

- `listConnections(actorId, tenancyId)` — merge both lists. For providers that appear in both, prefer the one with `CONNECTED` status. Family-only providers are appended.

- `missingScopes(actorId, provider, tenancyId)` — delegate to whichever provider owns the connected state.

- `disconnect(actorId, provider, tenancyId)` — delegate to platform if resolvable; ignore family (family tokens are managed via credential facade, not disconnect).

### CDI resolution

`FamilyConnectionProvider` keeps `@DefaultBean` — it's the standalone fallback when no platform exists. The composite *replaces* `FamilyConnectionProvider` as the bean that CDI injects when asked for `ServiceConnectionProvider`:

- `CompositeServiceConnectionProvider` is `@ApplicationScoped` (no `@DefaultBean`)
- It injects `FamilyConnectionProvider` directly by type (not by `ServiceConnectionProvider` interface)
- It injects `ServiceConnectionProviderCore` via `Instance<>` (may be absent)
- When `ServiceConnectionProviderCore` is absent (standalone deployments), the composite degrades to pure family provider passthrough — same behaviour as `FamilyConnectionProvider` alone

This avoids circular CDI resolution: the composite doesn't inject `ServiceConnectionProvider` — it injects the two concrete types by name.

### What stays unchanged

- `FamilyConnectionProvider` — unchanged, still `@DefaultBean`
- `ServiceConnectionProviderCore` — unchanged, lives in platform
- `ProviderCredentialFacade` — unchanged
- `OAuthTokenStore` — unchanged

### Testing

- `CompositeServiceConnectionProviderTest` — unit tests with stubbed platform and family providers:
  - Platform connected → returns platform token
  - Platform disconnected, family connected → returns family token
  - Both disconnected → returns disconnected
  - Platform absent (standalone) → returns family result
  - `listConnections` merges both lists without duplicates
  - `disconnect` delegates to platform only

## Out of scope

- Scope reconciliation between platform and family tokens — if the same provider has tokens in both stores, the composite returns whichever is connected, without merging scopes.

## References

- `graphql/.../FamilyConnectionProvider.java:32-34` — `@DefaultBean` annotation and class
- `platform/authn-social-core/.../ServiceConnectionProviderCore.java:17` — platform provider
- `platform-api/.../ServiceConnectionProvider.java:6` — the SPI interface
- `docs/specs/issue-375-google-oauth-family/2026-11-27-google-oauth-family-design.md:94-97` — D1 trade-offs noting this follow-up
- casehubio/connectors#375 — parent decision
