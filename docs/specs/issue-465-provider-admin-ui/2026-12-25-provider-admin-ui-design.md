# Provider Admin UI — Design Spec

**Issue:** casehubio/connectors#465
**Branch:** issue-465-provider-admin-ui
**Date:** 2026-12-25

## Summary

Mount the existing `PagesProviderAdmin` component in the fixture dashboard, wired to the `providerDiscover`/`providerConfigure` API from #464. Fix the broken credential submission paths in `fixture.js` (PUT endpoints were removed in #464).

## What Changes

### fixture.js

1. **Add providers section** — New `loadProviders()` function calls `GET /api/connectors/providers/providerDiscover`, transforms the response into the shape `PagesProviderAdmin` expects, and mounts a `<pages-provider-admin>` element in a new dashboard section.

2. **Fix `connection.configure` event handler** — Currently calls the removed `PUT /api/fixture/connectors/{id}/credentials/{field}` endpoints. Replace with a `POST /api/connectors/providers/providerConfigure` call that sends `{ familyId, fields }`.

3. **Fix `submitApiKey` function** — Currently calls the removed per-field PUT endpoints. Replace with a `POST /api/connectors/providers/providerConfigure` call. For standalone connectors (no family), fall back to `POST /api/connectors/lifecycle/credential-form/submit-credentials-for`.

4. **Remove `mountProviderRow` function** — This mounted the per-connector `<pages-provider-status-row>` using data from the removed `GET /{id}/provider` endpoint. The provider admin section replaces this.

### index.html

Add `<pages-provider-admin>` import to the page. The component is already available via the pages-bundle (registered by bundle-entry.js import).

### bundle-entry.js

Add import for `PagesProviderAdmin`:
```javascript
import '@casehubio/pages-auth/dist/pages/provider-admin.js';
```

## Data Shape Mapping

`providerDiscover` returns `ProviderSummary` objects. `PagesProviderAdmin` expects a `providers` array with shape:
```javascript
{
  providerId: summary.familyId,
  displayName: summary.description,
  type: 'oauth',
  configured: summary.status !== 'UNCONFIGURED',
  setupInfo: {
    consoleUrl: summary.consoleUrl,
    consoleLabel: summary.consoleLabel,
    instructions: summary.instructions,
    redirectUri: null  // from family manifest oauth declaration
  },
  credentials: null  // values never exposed by the API
}
```

## Event Flow

1. User clicks "Configure" on a provider row → form expands
2. User enters client-id, client-secret → clicks "Save"
3. `PagesProviderAdmin` emits `connection.configure` event with `{ provider, clientId, clientSecret }`
4. `fixture.js` handler catches event → calls `providerConfigure(familyId, { "client-id": clientId, "client-secret": clientSecret })`
5. API stores credentials, fires `CredentialStored`, updates connector statuses
6. Handler reloads connectors and providers to reflect new status

## Scope Boundaries

**In scope:** fixture.js changes, bundle-entry.js import, index.html providers section
**Out of scope:** Dynamic field rendering (casehubio/casehub-pages#836), new Lit components, fixture.js rewrite
**Dependency:** casehubio/casehub-pages#836 for manifest-driven fields (not blocking)

## References

- `connector-test-fixture/src/main/resources/META-INF/resources/fixture.js` — main fixture JS
- `connector-test-fixture/src/main/webui/src/bundle-entry.js` — component imports
- `.casehub-packages/packages/pages-auth/dist/pages/provider-admin.js` — existing component
- `graphql/src/main/java/io/casehub/connectors/graphql/ProviderConfigOperations.java` — backend API
- casehubio/connectors#464 — provider config API (backend)
- casehubio/casehub-pages#836 — manifest-driven fields (follow-on)
