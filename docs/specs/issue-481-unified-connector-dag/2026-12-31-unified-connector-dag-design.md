# Unified Connector DAG — Merge ProviderManifest into ConnectorManifest

**Issue:** casehubio/connectors#481
**Branch:** issue-481-unified-connector-dag
**Scale:** L / High

## Context

The connector system has two separate manifest types:

- **ConnectorManifest** — 18 connector modules, each with `META-INF/connector-manifest.yaml`. Declares connector identity, auth, CDI bean production (`produces`), capability dependencies (`requires`/`provides`), resources, health, and setup playbooks.
- **ProviderManifest** — 5 YAML files in `META-INF/providers/` within `connectors-api`. Declares credential families (google, twilio, microsoft, github, truelayer) with OAuth config, consent strategy, flows, and shared fields.

Connectors reference providers via `auth.family` (e.g., `calendar-google` has `auth.family: google`). At load time, `ConnectorManifestLoader.resolveFamilies()` merges provider data into connector auth declarations. `DependencyResolver` takes both types as separate parameters.

This split is artificial. Providers are connectors — they're nodes in the same dependency DAG. The two-type split creates:
- Two loaders, two YAML formats, two discovery paths
- `DependencyResolver` taking a separate `Map<String, ProviderManifest> families` parameter
- `OAuthConfigRegistry` referencing `ProviderManifest` inner types directly
- Enrichment that only partially merges provider data (oauth and fields but not flows, consent, etc.)

## Design

### Single manifest type

`ProviderManifest` is deleted. All nodes in the DAG are `ConnectorManifest`. The family relationship (`auth.family`) becomes a DAG edge between two connectors of the same type.

### AuthDeclaration gains provider-specific fields

Provider-specific fields move into `ConnectorManifest.AuthDeclaration`:

```java
public record AuthDeclaration(
        String type,
        String family,
        List<String> flows,
        OAuthDeclaration oauth,
        List<FieldDeclaration> fields,
        @JsonProperty("name-field") String nameField,
        // from ProviderManifest:
        ConsentStrategy consent,
        @JsonProperty("console-url") String consoleUrl,
        @JsonProperty("console-label") String consoleLabel,
        String instructions,
        @JsonProperty("flow-declarations") Map<String, FlowDeclaration> flowDeclarations) {}
```

Inner types move from `ProviderManifest` to `ConnectorManifest`:
- `OAuthDeclaration` (already referenced by `AuthDeclaration`)
- `ConsentStrategy` enum (`AGGREGATED`, `INCREMENTAL`)
- `FlowDeclaration` record (grant type, scopes, token-url, per-user)
- `GrantType` enum (`AUTHORIZATION_CODE`, `CLIENT_CREDENTIALS`)

`ConnectorDeclaration.platform` becomes optional — provider connectors span platforms.

### YAML format migration

Provider YAML files change from `provider:` root to `connector:` root. Example — `google.yaml`:

**Before:**
```yaml
provider:
  id: google
  description: "Google Workspace — shared OAuth2 consent"
  icon-url: "/icons/google.png"
  consent: incremental
  console-url: "https://console.cloud.google.com/apis/credentials"
  console-label: "Google Cloud Console"
  instructions: "Create an OAuth 2.0 Client ID..."
  oauth:
    auth-url: "https://accounts.google.com/o/oauth2/v2/auth"
    token-url: "https://oauth2.googleapis.com/token"
    redirect-uri: "{callback-base-url}/oauth/callback/google"
    scopes: [...]
    access-type: offline
    prompt: consent
  fields:
    - name: client-id
      sensitive: false
      description: "Google OAuth2 client ID"
    - name: client-secret
      description: "Google OAuth2 client secret"
```

**After:**
```yaml
connector:
  id: google
  description: "Google Workspace — shared OAuth2 consent"
  icon-url: "/icons/google.png"
  auth:
    type: oauth2
    consent: incremental
    console-url: "https://console.cloud.google.com/apis/credentials"
    console-label: "Google Cloud Console"
    instructions: "Create an OAuth 2.0 Client ID..."
    oauth:
      auth-url: "https://accounts.google.com/o/oauth2/v2/auth"
      token-url: "https://oauth2.googleapis.com/token"
      redirect-uri: "{callback-base-url}/oauth/callback/google"
      scopes: [...]
      access-type: offline
      prompt: consent
    fields:
      - name: client-id
        sensitive: false
        description: "Google OAuth2 client ID"
      - name: client-secret
        description: "Google OAuth2 client secret"
```

Provider YAML files move from `META-INF/providers/` to `META-INF/connectors/` within `connectors-api`.

### Multi-file discovery

`ConnectorManifestLoader` gains directory scanning:

1. Existing: discover `META-INF/connector-manifest.yaml` across all JARs (unchanged)
2. New: discover `META-INF/connectors/*.yaml` across all JARs (directory scanning, same pattern as the old `ProviderManifestLoader`)

Both paths produce `ConnectorManifest` instances. The merge step deduplicates by connector ID (last-wins, same as today).

### Complete enrichment

`resolveFamilies()` performs complete enrichment — all provider auth data flows into family members:

- `oauth` (already enriched today)
- `fields` (already enriched today, connector-specific fields take precedence)
- `consent` (new)
- `consoleUrl`, `consoleLabel` (new)
- `instructions` (new)
- `flowDeclarations` (new)

**Merge strategy:** connector-specific data takes precedence over provider data. If a family member declares its own `fields`, those are used. If it declares its own `consent`, that's used. Provider data fills gaps only. This matches the existing pattern in `enrichWithFamily`.

### DependencyResolver changes

- Constructor drops the `Map<String, ProviderManifest> families` parameter
- Family data is derived from the enriched `ConnectorManifest` list
- To look up a provider's flows: find the connector with matching ID from `auth.family`, read its `auth.flowDeclarations()`
- All `ProviderManifest.*` type references become `ConnectorManifest.*` (`GrantType`, `FlowDeclaration`, etc.)

The telescoping constructors simplify:
```java
public DependencyResolver(List<ConnectorManifest> manifests)
public DependencyResolver(List<ConnectorManifest> manifests, ProviderCredentialFacade credentialFacade)
public DependencyResolver(List<ConnectorManifest> manifests, ProviderCredentialFacade credentialFacade,
                          Set<String> availableUserResolvers)
```

### OAuthConfigRegistry changes

Type references update:
- `ProviderManifest.OAuthDeclaration` → `ConnectorManifest.OAuthDeclaration`
- `ProviderManifest.ConsentStrategy` → `ConnectorManifest.ConsentStrategy`
- `ProviderManifest.FlowDeclaration` → `ConnectorManifest.FlowDeclaration`

### ID collision: truelayer and twilio

Provider IDs `truelayer` and `twilio` collide with their connector IDs. These are single-connector families where the distinction was always artificial.

**Resolution:** fold the provider data directly into the existing connector manifest. The `bank-truelayer` connector manifest gains the truelayer provider's auth fields (consent, console-url, instructions, oauth, flow-declarations, fields). Same for `mobile-twilio`. No separate provider connector is created.

The other 3 providers (google, microsoft, github) have distinct IDs and migrate normally to `META-INF/connectors/*.yaml`.

**Migration summary:**

| Provider | Connector ID collision? | Action |
|----------|------------------------|--------|
| google | No (`calendar-google`, etc.) | Migrate to `META-INF/connectors/google.yaml` |
| microsoft | No (`calendar-microsoft`, etc.) | Migrate to `META-INF/connectors/microsoft.yaml` |
| github | No (`project-github`) | Migrate to `META-INF/connectors/github.yaml` |
| truelayer | Yes (`truelayer`) | Absorb into `bank-truelayer/connector-manifest.yaml` |
| twilio | Yes (`twilio`) | Absorb into `mobile-twilio/connector-manifest.yaml` |

For absorbed providers, `auth.family` is absent — the connector IS the family head. Enrichment skips connectors without `auth.family`.

### Naming: flows vs flowDeclarations

`AuthDeclaration` already has a `flows` field (`List<String>` — the flow names a connector participates in, e.g., `["delegated"]`). The provider's flow map (`Map<String, FlowDeclaration>`) is a different concept — it defines the flow configurations. These are named `flowDeclarations` to avoid collision.

### Deletions

| File | Reason |
|------|--------|
| `ProviderManifest.java` | Type merged into ConnectorManifest |
| `ProviderManifestLoader.java` | Discovery merged into ConnectorManifestLoader |
| `ProviderManifestTest.java` | Tests for deleted type |
| `ProviderManifestLoaderTest.java` | Tests for deleted loader |
| `RealProviderManifestTest.java` | Tests for deleted type |
| `META-INF/providers/*.yaml` (5 files) | Migrated to `META-INF/connectors/*.yaml` |
| `META-INF/providers/` directory | Empty after migration |

### Test impact

- `ConnectorManifestTest` — extended to cover new AuthDeclaration fields
- `ConnectorManifestLoaderTest` — extended to cover directory scanning and complete enrichment
- `DependencyResolverTest` — updated to remove families parameter, verify resolution from enriched manifests
- New test: verify migrated provider YAML files parse correctly as ConnectorManifest

## Scope boundary

This issue covers the type unification only. It does NOT:
- Change the `Connector` SPI interface
- Add new DAG resolution algorithms
- Modify the setup wizard or admin UI (they consume ConnectorManifest, which stays)
- Change the goal graph or resource SPI (#485 DAG-scoped is next)

## References

- `connectors-api/src/main/java/io/casehub/connectors/lifecycle/ProviderManifest.java` — type being deleted
- `connectors-api/src/main/java/io/casehub/connectors/lifecycle/ConnectorManifest.java` — type being extended
- `connectors-api/src/main/java/io/casehub/connectors/lifecycle/ConnectorManifestLoader.java` — loader being extended
- `connectors-api/src/main/java/io/casehub/connectors/lifecycle/ProviderManifestLoader.java` — loader being deleted
- `connectors-api/src/main/java/io/casehub/connectors/lifecycle/DependencyResolver.java` — dropping families param
- `connectors-api/src/main/java/io/casehub/connectors/lifecycle/OAuthConfigRegistry.java` — type references updating
- `connectors-api/src/main/java/io/casehub/connectors/lifecycle/ConnectorRegistry.java` — no structural change
- PP-20260609-e3a2bd (spi-id-method-naming) — unified manifest uses `id()`, consistent
- PP-20260609-0c3e24 (credential-config-ownership) — provider fields stay on auth, not on shared clients
