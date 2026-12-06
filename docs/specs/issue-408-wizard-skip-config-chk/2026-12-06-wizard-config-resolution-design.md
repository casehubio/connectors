# Wizard Config Resolution and Connectivity Check

**Issue:** casehubio/connectors#408
**Branch:** issue-408-wizard-skip-config-chk
**Date:** 2026-12-06

## Problem

The setup wizard shows all credential fields as requiring user input, even
when they have config defaults or are resolvable from the environment.
Signal's `api-url` field has a Quarkus config default
(`${casehub.signal.api-url:http://localhost:7583}`), but the credential
facade reports it as `NONE` because neither `PersistentCredentialFacade`
nor `InMemoryCredentialFacade` checks SmallRye Config or environment
variables. The wizard also has no way to verify that a resolved URL is
actually reachable before advancing.

## Design

### 1. Config-aware credential resolution (decorator)

A new `ConfigAwareCredentialFacade` wraps the existing facade and adds
SmallRye Config and manifest-default resolution as fallback sources.

**Resolution order:**

| Priority | Source | CredentialSource |
|----------|--------|------------------|
| 1 | Credential store (user-entered) | `CREDENTIAL_STORE` |
| 2 | Environment variable (`System.getenv`) | `ENVIRONMENT` |
| 3 | SmallRye Config (application.properties, system props) | `CONFIG` |
| 4 | Manifest field `default` value | `CONFIG` |
| 5 | None | `NONE` |

Environment variables are checked explicitly via `System.getenv()` before
SmallRye Config so the source can be reported accurately. The env var key
follows SmallRye convention: `CASEHUB_SIGNAL_API_URL` for config key
`casehub.signal.api-url`. SmallRye Config and manifest defaults both
report as `CONFIG` — the user-facing distinction is "from environment"
vs "from config" vs "you entered this".

**Config key convention:** `casehub.<connector-id>.<field-name>`. Derived
automatically — no manifest changes needed. SmallRye Config resolves env
vars by convention (`CASEHUB_SIGNAL_API_URL` for `casehub.signal.api-url`).

**Class design:**

```java
@ApplicationScoped
public class ConfigAwareCredentialFacade implements ProviderCredentialFacade {

    private final ProviderCredentialFacade delegate;    // PersistentCredentialFacade
    private final ConnectorRegistry registry;           // for manifest access
    private final Config config;                        // SmallRye Config

    // resolve(): delegate first, then config lookup, then manifest default
    // source(): returns which layer answered
    // store()/remove(): pass through to delegate
}
```

CDI wiring: `ConfigAwareCredentialFacade` is `@ApplicationScoped` with
`@Priority(1)` to override the delegate. It injects
`PersistentCredentialFacade` directly (by concrete type, not by
interface) as the delegate. All other injection points that use
`ProviderCredentialFacade` get the decorator automatically.

**Non-conventional config keys:** If a connector uses config property
names that don't follow the `casehub.<id>.<field>` convention, the
config lookup silently returns empty and falls through to manifest
defaults or `NONE`. This is by design — the convention covers all
current connectors. If a future connector needs a non-standard key,
the manifest `FieldDeclaration` can be extended with an optional
`config-property` override at that point.

### 2. connectorSetupStatus() changes

The credentials goal logic changes from binary (missing vs present) to
three states:

| State | Rendering |
|-------|-----------|
| Field resolved from credential store | Not shown (already entered) |
| Field resolved from config/env | Shown as read-only with source badge |
| Field not resolved | Shown as active input |

`connectorSetupStatus()` builds the `FormField` list from all declared
fields (not just missing ones). Each `FormField` gains two new properties:

```java
public record FormField(String name, String label, String type,
                        boolean required, String help, String placeholder,
                        String value, String source, boolean readOnly) {}
```

- `source`: `"credential_store"`, `"config"`, `"environment"`, or `null`
  (for fields needing user input)
- `readOnly`: `true` when resolved from config/env/store; `false` for
  user-entry fields

The credentials goal status:
- All fields resolved (any source) → `"satisfied"` if no connectivity
  check, or advance to connectivity goal
- Some fields need user input → `"active"` with the form
- Blocked by capability goals → `"pending"`

### 3. Connectivity goal node

A new goal node with ID `connectivity:<connectorId>` appears in the goal
chain between Credentials and Setup-playbook, but only when the manifest
declares a `health.endpoint`.

**Goal chain order:**
Capabilities → Credentials → **Connectivity** → Setup-playbook → Ready

**When it activates:** After the credentials goal is satisfied (all fields
resolved from any source).

**What it does:**
1. Resolves the health endpoint URL by interpolating both syntaxes:
   - `{field-name}` → credential/config-resolved field value
   - `${config.key:default}` → SmallRye Config expression
2. Makes a GET request using `HttpHelper.CLIENT` with a short timeout
   (5 seconds connect, 10 seconds read)
3. Sets goal status based on the response

**Goal statuses:**

| Result | Goal status | Description |
|--------|-------------|-------------|
| 2xx response | `satisfied` | "Connected to <endpoint>" |
| Connection refused | `active` | "Service not reachable at <url>" |
| Timeout | `active` | "Connection timed out" |
| Non-2xx | `active` | "Service returned <status>" |
| No health.endpoint | (skipped) | Goal not added to chain |

**Gating:** The connectivity goal blocks advancement. The wizard shows the
result inline (green check or red error with retry button). The user cannot
advance to setup-playbook until connectivity succeeds.

**ActiveGoalContent for connectivity:**

Add a `ConnectivityResult` record to `SetupStatusResult` and a nullable
`connectivity` field to `ActiveGoalContent`:

```java
public record ConnectivityResult(String endpoint,
        String status, String message, boolean retryable) {}
// status: "connected", "unreachable", "timeout", "error"
```

```java
public static ActiveGoalContent connectivity(String id,
        ConnectivityResult result) {
    return new ActiveGoalContent(id, "connectivity",
            null, null, null, null, result);
}
```

The `connectivity` field is null for all non-connectivity goal types.
`retryable` is `true` for all failure states.

### 4. Wizard UI changes

#### FormField TypeScript interface

```typescript
export interface FormField {
  name: string;
  label: string;
  type: string;
  required: boolean;
  help: string | null;
  placeholder: string | null;
  value: string | null;
  source: 'credential_store' | 'config' | 'environment' | null;
  readOnly: boolean;
}
```

#### setup-credential-form.ts

Pre-configured fields (where `source` is non-null and `readOnly` is true)
render as disabled inputs with:
- The resolved value displayed (masked for sensitive fields: `type: "password"`)
- A source badge: "from config" or "from environment"
- No validation — the value is already set

User-entry fields render as normal active inputs.

Submit button:
- "Submit" when any field has `readOnly: false`
- "Continue" when all fields are `readOnly: true` (all pre-configured)

#### Connectivity goal rendering

New section in the wizard for the `connectivity` goal type:
- **Checking:** spinner with "Checking connectivity..."
- **Connected:** green check icon with "Connected to <service>"
- **Failed:** red error icon with the error message and a "Retry" button

The connectivity check runs automatically when the goal becomes active
(after credential submit or when all fields are pre-configured). Retry
re-fetches the setup graph, which re-runs the connectivity check
server-side.

### 5. Signal manifest update

Signal's `api-url` field should be updated to `required: false` with
an explicit default, matching the Telegram pattern. This makes the
intent clear in the manifest regardless of config resolution:

```yaml
fields:
  - name: api-url
    required: false
    sensitive: false
    default: "http://localhost:7583"
    description: "signal-cli API URL"
    help: "URL of the signal-cli REST API"
    example: "http://localhost:7583"
```

The config-aware facade resolves it via SmallRye Config
(`casehub.signal.api-url`) with the manifest default as final fallback.

## Scope

**In scope:**
- `ConfigAwareCredentialFacade` decorator in `connectors-api`
- `connectorSetupStatus()` changes in `graphql` module
- `FormField` record extension (source, readOnly)
- Connectivity goal node in the goal chain
- Wizard UI: read-only fields, source badges, connectivity display
- Signal manifest update
- Tests: facade resolution order, connectivity goal states, UI rendering

**Out of scope:**
- OAuth/service-connection credential sources (future work)
- Periodic background health monitoring (existing `health.interval` concern)
- Health check for connectors without `health.endpoint`

## References

- `connectors-api/.../ProviderCredentialFacade.java` — facade interface and CredentialSource enum
- `connectors-api/.../ConnectorManifest.java` — HealthDeclaration, FieldDeclaration
- `graphql/.../ConnectorLifecycleOperations.java:279-388` — connectorSetupStatus goal chain
- `graphql/.../dto/SetupStatusResult.java` — GoalNode, FormField, ActiveGoalContent
- `graphql/.../webui/src/types.ts` — TypeScript interfaces
- `graphql/.../webui/src/setup-credential-form.ts` — credential form component
- `chat-signal/.../connector-manifest.yaml` — Signal manifest (the motivating case)
- `chat-telegram/.../connector-manifest.yaml` — Telegram manifest (field default pattern)
- `docs/protocols/connectors/shared-http-client.md` — HttpHelper.CLIENT for health check
- `docs/protocols/connectors/credential-config-ownership.md` — credentials at call time
- casehubio/connectors#404 — wizard UX design
- casehubio/connectors#407 — goal resolution / credential storage separation
