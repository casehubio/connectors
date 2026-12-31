# DAG-Scoped Admin UI — Design Spec

**Issue:** #485
**Branch:** issue-485-dag-scoped-admin-ui
**Scale:** M/Med

## Problem

The fixture dashboard hardcodes two view modes — `admin` (provider family cards) and `credentials` (per-connector credential list). With the unified connector DAG (#481), this split is arbitrary. Providers and integrations are both connectors; the distinction is a scoping convention, not a type difference.

The `+` button in each view only shows connectors appropriate to that hardcoded mode. There's no way to add any connector at any level.

## Design

### Page demarcation

Replace the hardcoded view toggle with two pages driven by the connector manifest's `platform` field:

- **Infrastructure page** (parent): connectors where `platform == null`. These exist to provide resources, credentials, and capabilities to other connectors. Shows: credential forms, resource tables, console links, status.
- **Integrations page** (child): connectors where `platform != null`. These are what the application consumes (chat, calendar, email, voice). Shows: setup wizard, status, what resources they're consuming from parent connectors.

### Scope visibility

The integrations page can see infrastructure connector status (READY/UNCONFIGURED) and resource listings (phone numbers, accounts) but cannot see or edit credentials/auth config. This is already natural — the child page simply doesn't render credential forms for infrastructure connectors.

### API changes

**Extend `discoverProviders()`** or add a new `discoverAll()` endpoint that returns every registered connector with:
- All existing fields (providerId, description, status, fields, connectors, iconUrl, etc.)
- `pageType`: `"infrastructure"` or `"integration"` — derived from `platform == null`
- `platform`: the platform value for integrations (chat, calendar, email, voice, etc.)

Currently `ConnectorManifestLoader.discoverProviders()` filters to only root providers (`family == null` with consent/flows/console). The new endpoint returns everything.

### "+" button

On either page, the `+` button lists all connectors categorised for that page (infrastructure or integration). This replaces the current behavior where the admin view only shows provider families and the credentials view only shows connectors grouped by family.

### fixture.js changes

1. Replace `viewMode` (`'credentials'` / `'admin'`) with `'infrastructure'` / `'integrations'`
2. `loadAll()` calls the new/extended discovery endpoint
3. Partition connectors by `pageType` instead of by family grouping
4. Infrastructure page: render using existing `PagesProviderAdmin` and resource sections
5. Integrations page: render using existing `PagesCredentialManagement` with setup wizard

### Pages components

No changes. `PagesProviderAdmin`, `PagesSetupWizard`, `PagesCredentialManagement`, and `PagesProviderStatusRow` all continue to work — they receive data shaped by fixture.js, and the data shape doesn't change.

## Out of scope

- ACL enforcement (future — currently convention-based)
- Custom page arrangements beyond the two-page default
- Production Pages app changes (this is fixture-only for now)

## References

- `connector-test-fixture/src/main/resources/META-INF/resources/fixture.js` — current dashboard
- `graphql/src/main/java/io/casehub/connectors/graphql/ProviderConfigOperations.java` — discovery API
- `graphql/src/main/java/io/casehub/connectors/graphql/ConnectorLifecycleOperations.java` — setup status
- `graphql/src/main/java/io/casehub/connectors/graphql/dto/SetupStatusResult.java` — graph data model
- `connectors-api/src/main/java/io/casehub/connectors/lifecycle/ConnectorManifest.java` — unified manifest
- Issue #481 — unified connector DAG
- Issue #477 — provider resource strategy
