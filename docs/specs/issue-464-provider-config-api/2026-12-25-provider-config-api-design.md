# Provider Configuration API — Design Spec

**Issue:** casehubio/connectors#464
**Branch:** issue-464-provider-config-api
**Date:** 2026-12-25

## Summary

Replace the hand-edited `oauth-providers.json` file with a lifecycle-managed provider configuration API. The API operates at the family level (google, microsoft, twilio), exposes MCP tools for headless configuration, and integrates with the platform's existing RBAC for production deployments.

## Motivation

Every deployment needs provider configuration (OAuth app credentials, API keys) before any connector works. Currently this is managed via `~/.casehub/oauth-providers.json` — a hand-edited file with no validation, no API, and no lifecycle integration. The `OAuthProviderBridge` reads this file at startup and seeds credentials into the `ProviderCredentialFacade`. This works for bootstrapping but has no CRUD API, no validation, and no way for MCP tools or admin UIs to manage providers programmatically.

Three consumers need the same API:
1. **MCP tools** — primary path for local dev. Headless, conversational flow.
2. **Pages admin UI** (#465) — visual setup for browser-based workflows.
3. **Production services** — same API, ACL-gated via platform RBAC.

## API Surface

New class: `ProviderConfigOperations` in the `graphql` module.
Annotation: `@McpDomain("connectors/providers")`

### Tools

| Tool | Type | ACL | Description |
|------|------|-----|-------------|
| `providerDiscover` | `@PlatformQuery` | open | List all families with config status, required fields, console metadata, member connectors |
| `providerConfigure` | `@PlatformMutation` | `@RolesAllowed(PlatformRoles.ADMIN)` | Atomic write: validate required fields → store all → update connector statuses → run connectivity checks → return per-connector results |
| `providerStatus` | `@PlatformQuery` | open | Single family: per-field configured/source (no values), member connector statuses, connectivity results |
| `providerUnconfigure` | `@PlatformMutation` | `@RolesAllowed(PlatformRoles.ADMIN)` | Remove all CREDENTIAL_STORE values for a family. Cannot remove env/config sourced values. Updates connector statuses |
| `providerValidate` | `@PlatformQuery` | open | Re-run connectivity checks without changing credentials |

### Method Signatures

```java
@PlatformQuery("List all provider families with configuration status and required fields")
ProviderDiscoverResult providerDiscover();

@PlatformMutation("Configure a provider family — stores all required credentials atomically and verifies connectivity")
@RolesAllowed(PlatformRoles.ADMIN)
ProviderConfigureResult providerConfigure(String familyId, Map<String, String> fields);

@PlatformQuery("Detailed configuration status for a single provider family")
ProviderStatusResult providerStatus(String familyId);

@PlatformMutation("Remove all stored credentials for a provider family")
@RolesAllowed(PlatformRoles.ADMIN)
ProviderConfigureResult providerUnconfigure(String familyId);

@PlatformQuery("Validate connectivity for all connectors in a provider family")
ProviderValidateResult providerValidate(String familyId);
```

### Three-State Provider Status

The API exposes a three-state configuration status in its response model:

| Status | Meaning |
|--------|---------|
| `UNCONFIGURED` | No credentials from any source for one or more required fields |
| `CONFIGURED` | All required fields present but connectivity not verified or verification failed |
| `VERIFIED` | Credentials present AND at least one member connector's connectivity confirmed |

This status lives in the provider config response DTOs (`ProviderConfigStatus` enum), not in `ConnectorStatus`. The connector-level status enum remains unchanged.

**Status derivation logic:**
1. For each required field in the family manifest, check `credentialFacade.resolve(familyId, field)`
2. If any required field is unresolved → `UNCONFIGURED`
3. If all required fields resolved, run connectivity checks on member connectors with health endpoints
4. If any member connector's connectivity check returns `"connected"` → `VERIFIED`
5. Otherwise → `CONFIGURED`

## Response DTOs

New records in `graphql/src/main/java/io/casehub/connectors/graphql/dto/`:

```java
record ProviderDiscoverResult(List<ProviderSummary> providers)

record ProviderSummary(
    String familyId,
    String description,
    String consoleUrl,
    String consoleLabel,
    String instructions,
    ProviderConfigStatus status,
    List<ProviderFieldInfo> fields,
    List<ConnectorMembership> connectors)

record ProviderFieldInfo(
    String name,
    String description,
    boolean required,
    boolean sensitive,
    String help,
    boolean configured,
    String source)

record ConnectorMembership(
    String connectorId,
    String platform,
    String description,
    String status)

record ProviderConfigureResult(
    String familyId,
    ProviderConfigStatus status,
    List<ConnectorConfigureResult> connectors)

record ConnectorConfigureResult(
    String connectorId,
    String status,
    ConnectivityResult connectivity)

record ConnectivityResult(
    String endpoint,
    String status,
    String message,
    boolean retryable)

enum ProviderConfigStatus { UNCONFIGURED, CONFIGURED, VERIFIED }

record ProviderStatusResult(
    String familyId,
    String description,
    ProviderConfigStatus status,
    List<ProviderFieldInfo> fields,
    List<ConnectorConfigureResult> connectors)

record ProviderValidateResult(
    String familyId,
    ProviderConfigStatus status,
    List<ConnectorConfigureResult> connectors)
```

**Key principle:** Field values never appear in any response. `ProviderFieldInfo` shows whether a field is configured and from which source, but never the value. This keeps secrets out of LLM context even on status queries.

## Component Interaction

`ProviderConfigOperations` injects:
- `ConnectorRegistry` — status queries and updates
- `ProviderCredentialFacade` — credential storage and resolution
- `ConnectivityChecker` (static methods) — connectivity verification
- `ConfigAwareCredentialFacade` — config lookup for connectivity endpoint interpolation

Family manifests are discovered via `FamilyManifestLoader.discover()` (static, classpath scan).

### providerConfigure Data Flow

1. Look up family manifest via `FamilyManifestLoader.discover().get(familyId)`
2. Validate: all required fields from `family.fields()` present in input map
3. Store each field: `credentialFacade.store(familyId, fieldName, value)`
4. Fire `CredentialStored` CDI event (triggers existing `SetupAutoTrigger` and `BrowserAuthWaiter`)
5. Update all member connectors: `registry.updateStatusByCredentialKey(familyId)`
6. Run connectivity checks on each member connector that has a health endpoint
7. Derive `ProviderConfigStatus` and build response

The `CredentialStored` CDI event reuses the existing reactive chain — `SetupAutoTrigger` auto-runs setup playbooks on matching connectors.

### Member Connector Discovery

A connector is a "member" of a family when `manifest.connector().credentialKey()` equals the family ID. This is already how `ConnectorRegistry.connectorsByCredentialKey()` works. The operations class uses this method to find all connectors affected by a family credential change.

## Consolidation

### Deleted

- **`OAuthProviderBridge`** — entire class removed. File-based credential seeding replaced by the API. Existing credentials in `~/.casehub/credentials.yaml` continue to work via `PersistentCredentialFacade`.

### Modified — `CredentialFormEndpoint`

- `submitCredentials()` and `submitCredentialsFor()` delegate credential storage to `ProviderConfigOperations.providerConfigure()` instead of calling `credentialFacade.store()` directly
- Retains browser-specific concerns: session tokens, HTML rendering, redirects

### Modified — `FixtureResource`

- Remove `storeCredential()` (`PUT /{id}/credentials/{field}`)
- Remove `deleteCredential()` (`DELETE /{id}/credentials/{field}`)
- Remove `providerInfo()` (`GET /{id}/provider`)
- Admin UI calls the provider config API instead (via its generated REST surface)
- Keep `listConnectors()`, `setupStatus()`, `connectorData()` — connector-level, unaffected

### Unchanged

- `ProviderCredentialFacade` and all implementations
- `ConnectorRegistry`
- `ConnectorLifecycleOperations`
- `DependencyResolver`, `ConnectorBeanCreator`, `FamilyConnectionProvider`
- `ConnectorStatus` enum
- Family manifest files and `FamilyManifestLoader`

## Protocols

Three existing protocols apply:

1. **credential-config-ownership** (PP-20260609-0c3e24) — Shared HTTP clients take credentials at call time, not via `@ConfigProperty`. The new operations class follows this: it stores credentials in the facade, callers resolve and pass them. No credential fields on the operations class itself.

2. **mcp-tool-blocking-annotation** (PP-20260609-0625c9) — Every `@Tool` method calling blocking HTTP needs `@Blocking`. The `providerConfigure` and `providerValidate` tools call `ConnectivityChecker` which does blocking HTTP. Both need `@Blocking`.

3. **spi-id-method-naming** (PP-20260609-e3a2bd) — Any new SPI uses `id()`. No new SPI interfaces are introduced in this design.

## ACL Integration

The platform's existing RBAC is used directly:
- `@RolesAllowed(PlatformRoles.ADMIN)` on `providerConfigure` and `providerUnconfigure`
- Code generators propagate the annotation to REST, GraphQL, and MCP surfaces
- In fixture/MCP dev mode (no OIDC), security annotations are inert — all operations permitted
- No custom authorization SPI, no `AccessControlProvider` usage (provider config is a role check, not a resource-level ACL concern)

## Testing Strategy

### Unit Tests — `ProviderConfigOperationsTest`

- `providerDiscover` returns all families with correct status derivation
- `providerConfigure` with all required fields → stores, fires event, returns CONFIGURED or VERIFIED
- `providerConfigure` with missing required field → rejects, stores nothing
- `providerConfigure` for unknown family → error
- `providerUnconfigure` removes CREDENTIAL_STORE values, leaves env/config values intact
- `providerStatus` returns per-field source without values
- Status derivation: UNCONFIGURED / CONFIGURED / VERIFIED transitions
- Uses `InMemoryCredentialFacade` and test `ConnectorRegistry`

### Integration Tests — `ProviderConfigIT`

- Full CDI wiring: configure → `CredentialStored` event fires → `SetupAutoTrigger` runs → status updates
- `CredentialFormEndpoint` delegation: form submission routes through operations class
- `PersistentCredentialFacade` persists to disk after configure
- Unconfigure doesn't remove env-var-sourced fields

### Consolidation Tests

- `OAuthProviderBridge` class no longer on classpath
- `FixtureResource` credential endpoints return 404

## Scope Boundaries

**In scope:**
- `ProviderConfigOperations` class and DTOs
- Delete `OAuthProviderBridge`
- Modify `CredentialFormEndpoint` delegation
- Modify `FixtureResource` to remove credential endpoints
- Unit and integration tests

**Out of scope:**
- Changing `ConnectorStatus` enum (three-state lives in provider config response only)
- Tenant-scoped provider config (future concern, API shape doesn't prevent it)
- Admin UI changes (#465 is a separate issue)
- Per-family ACL permissions (platform RBAC at role level is sufficient)

## References

- `connectors-api/.../lifecycle/ProviderCredentialFacade.java` — core credential SPI
- `connectors-api/.../lifecycle/PersistentCredentialFacade.java` — YAML-backed implementation
- `connectors-api/.../lifecycle/ConfigAwareCredentialFacade.java` — layered resolution
- `connectors-api/.../lifecycle/ConnectorRegistry.java` — status tracking
- `connectors-api/.../lifecycle/FamilyManifest.java` — family record structure
- `connectors-api/.../lifecycle/FamilyManifestLoader.java` — classpath discovery
- `connectors-api/.../lifecycle/ConnectivityChecker.java` — health checks
- `graphql/.../ConnectorLifecycleOperations.java` — existing MCP lifecycle tools
- `graphql/.../CredentialFormEndpoint.java` — browser credential entry
- `graphql/.../CredentialStored.java` — CDI event for credential changes
- `connector-test-fixture/.../OAuthProviderBridge.java` — file-based seeding (deleted)
- `connector-test-fixture/.../FixtureResource.java` — fixture REST endpoints (modified)
- `platform/.../identity/PlatformRoles.java` — ADMIN role constant
- `docs/protocols/connectors/credential-config-ownership.md` — PP-20260609-0c3e24
- `docs/protocols/connectors/mcp-tool-blocking-annotation.md` — PP-20260609-0625c9
- `docs/protocols/connectors/spi-id-method-naming.md` — PP-20260609-e3a2bd
- casehubio/connectors#464 — parent issue
- casehubio/connectors#465 — follow-on: provider admin UI
