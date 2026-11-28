# Setup Playbook Execution — connectorSetup() wiring

**Issue:** casehubio/connectors#354 (Phase 4 of #356 ConnectorLifecycle epic)
**Branch:** issue-354-platform-registration-spi
**Date:** 2026-11-28

## Problem

Connector manifests declare `setup-playbook` paths and `requires` dependencies, and the playbook infrastructure can execute them, but `connectorSetup()` only validates credentials — it never runs the playbook. The setup-playbook reference is a dead pointer. Signal's registration playbook works standalone but cannot be triggered through the lifecycle API, and its `wait-for-sms` step hardcodes `provider: numbrrs` instead of using the dynamically resolved provider from `require-capability`.

## Scope

Wire `connectorSetup()` to execute setup playbooks declared in connector manifests. Prove with two connectors:
- **Signal** — SMS-verified phone registration (the most complex case: cross-connector dependency on an SMS provider)
- **Telegram** — webhook URL registration (simpler: no external dependencies, validates the engine works for non-SMS flows)

Out of scope: WhatsApp manifest/playbook (no connector manifest exists yet), async execution, Mosaic UI.

## Architecture

### ConnectorSetupExecutor

New CDI bean in the `graphql` module alongside `ConnectorLifecycleOperations`. The MCP tool delegates to it.

```java
@ApplicationScoped
public class ConnectorSetupExecutor {

    @Inject ConnectorRegistry registry;
    @Inject ProviderCredentialFacade credentialFacade;
    @Inject PlaybookRunnerCore playbookRunner;

    public ConnectorSetupResult execute(String connectorId, boolean force, boolean dryRun) {
        // 1. Idempotency check
        // 2. Credential validation
        // 3. Variable building (three sources)
        // 4. Playbook execution (if setup-playbook declared)
        // 5. Status update
    }
}
```

**Why `graphql` module:** `connectors-api` is framework-neutral with zero CDI/Quarkus dependencies. `ConnectorSetupExecutor` needs `PlaybookRunnerCore` from `yaml-step-runtime`, which the `graphql` module already depends on.

### ConnectorRegistry changes

Add explicit status transitions and error detail persistence to `connectors-api`:

```java
// New on ConnectorRegistry
void setStatus(String connectorId, ConnectorStatus status, String errorDetail);

// RegisteredConnector gains errorDetail
record RegisteredConnector(ConnectorManifest manifest, ConnectorStatus status, String errorDetail) {
    // existing constructor becomes: new RegisteredConnector(manifest, status, null)
}
```

Status semantics for setup:
- **READY** — credentials configured AND setup playbook succeeded (or no playbook declared)
- **UNCONFIGURED** — required credentials missing (setup not attempted)
- **ERROR** — credentials configured but setup playbook failed (e.g., SMS timeout, signal-cli unreachable)
- **DEGRADED** — not set by setup flow; reserved for health-check degradation

### Execution flow

```
connectorSetup(connectorId, force, dryRun)
  │
  ├─ status == READY && !force → return "already configured"
  │
  ├─ Validate credentials: resolve all required auth.fields
  │   └─ Missing required fields → return error (status stays UNCONFIGURED)
  │
  ├─ Build vars map (three sources, priority order):
  │   1. Credential values from ProviderCredentialFacade
  │   2. Manifest defaults for fields not in credential store
  │   3. Environment config from casehub.connectors.<key>
  │
  ├─ setupPlaybook == null → credential check sufficient, set READY
  │
  └─ setupPlaybook != null:
      │
      ├─ PlaybookRunnerCore.run(path, PlaybookRunConfig(vars, dryRun))
      │   ├─ health-check
      │   ├─ require-capability → resolves provider, injects {provider}
      │   ├─ ... connector-specific steps ...
      │   └─ result: PlaybookRunResult(success, captures, error, trace)
      │
      ├─ success → registry.setStatus(connectorId, READY, null)
      └─ failure → registry.setStatus(connectorId, ERROR, result.error())
```

### Variable resolution

The playbook vars map is built from three sources. Priority: credential store > manifest defaults > environment config.

| Source | Example | Resolution |
|--------|---------|------------|
| Credential values | `{api-url}`, `{number}`, `{bot-token}` | `credentialFacade.resolve(connectorId, fieldName)` |
| Manifest defaults | `{api-url}` for Telegram (default: `https://api.telegram.org`) | `manifest.auth().fields()` with non-null `defaultValue()` |
| Environment config | `{webhook-base-url}`, `{webhook-secret}` | `ConfigProvider.getConfig().getOptionalValue("casehub.connectors." + key, String.class)` |

Dependency provider IDs (`{provider}`) are NOT injected by the executor — `RequireCapabilityPlugin` resolves them at step execution time, which gives a stronger guarantee (current state, atomic with capability validation).

### Provider resolution

The existing `RequireCapabilityPlugin` already handles this:
1. Playbook step `require-capability: { capability: sms, sub: [receive] }` executes
2. Plugin calls `DependencyResolver.resolutionOptions("sms", ["receive"], registry)`
3. Selects first `ProviderOption` with READY status
4. Injects `{provider}` into playbook context via step output
5. Downstream step `wait-for-sms: { provider: "{provider}" }` receives the resolved provider ID

### Playbook changes

**signal-registration.yaml** — replace hardcoded provider:
```yaml
# Before
- wait-for-sms:
    provider: numbrrs
    to: "{number}"
    pattern: "Your Signal verification code.*?(\\d{3}-\\d{3})"
    timeout: 120s

# After
- wait-for-sms:
    provider: "{provider}"
    to: "{number}"
    pattern: "Your Signal verification code.*?(\\d{3}-\\d{3})"
    timeout: 120s
```

**telegram-webhook-setup.yaml** — no changes needed. Already uses credential variables.

### connectorSetup() MCP tool update

```java
@PlatformMutation("Execute setup playbook for a connector")
public ConnectorSetupResult connectorSetup(String connectorId, boolean force, boolean dryRun) {
    return setupExecutor.execute(connectorId, force, dryRun);
}
```

Adds `force` parameter. Existing `dryRun` passes through to `PlaybookRunConfig`. The `force × dryRun` matrix:

| | dryRun=false | dryRun=true |
|---|---|---|
| force=false | Normal setup (skip if READY) | Validate credentials + simulate playbook (skip if READY) |
| force=true | Re-run setup playbook | Validate + simulate even if READY |

### Idempotency

- READY + !force → no-op, return "already configured"
- READY + force → re-run playbook (explicit opt-in for destructive re-registration)
- UNCONFIGURED → attempt setup (validate credentials first)
- ERROR → re-attempt setup (previous attempt failed)

Signal re-registration is destructive (new identity, breaks existing groups). The force flag prevents accidental re-registration.

### Error handling

| Failure | Playbook behaviour | Status | Error detail |
|---------|-------------------|--------|-------------|
| Missing credentials | No playbook execution | UNCONFIGURED | "Missing required credentials: [api-url, number]" |
| No READY SMS provider | `require-capability` step fails | ERROR | "No provider satisfying sms [receive] is configured" |
| Health check failure | `health-check` step fails | ERROR | "Health check failed: {url} returned {status}" |
| SMS timeout | `wait-for-sms` step fails | ERROR | "SMS verification timed out after 120s" |
| HTTP step failure | `http-post` step fails | ERROR | Step-level error from PlaybookRunResult |
| Transport disconnect | Playbook runs to completion | READY or ERROR | Caller misses response; retry returns current status |

### Playbook path resolution

`ConnectorManifest.setupPlaybook()` stores a relative path (e.g., `playbooks/signal-registration.yaml`). Resolution: classpath resource lookup via `Thread.currentThread().getContextClassLoader().getResource(path)`, consistent with how `PlaybookRunnerCore` loads playbook files. The playbook YAML files are packaged in module JARs under `src/main/playbooks/` and appear on the classpath.

## Testing

### Unit tests (ConnectorSetupExecutor)

Mock `ConnectorRegistry`, `ProviderCredentialFacade`, `PlaybookRunnerCore`:

1. **Idempotency**: READY + !force → returns "already configured", no playbook execution
2. **Force re-setup**: READY + force → playbook executes
3. **ERROR retry**: ERROR status → playbook executes (re-attempt)
4. **Missing credentials**: required field missing → returns error, no playbook, stays UNCONFIGURED
5. **Variable building**: credentials + defaults + env config merged correctly, priority order verified
6. **No playbook**: connector without setup-playbook → credential check sufficient, set READY
7. **Playbook success**: mock runner returns success → status set to READY
8. **Playbook failure**: mock runner returns failure → status set to ERROR with detail
9. **dryRun passthrough**: dryRun=true passes through to PlaybookRunConfig

### Integration test

End-to-end with `mobile-ref` as SMS provider:

1. Configure `mobile-ref` as READY in registry (provides `sms [receive]`)
2. Configure Signal credentials (`api-url`, `number`) in credential facade
3. Mock signal-cli HTTP endpoints (register, verify)
4. Seed `mobile-ref` with a matching SMS message
5. Call `connectorSetup("chat-signal", false, false)`
6. Verify: `require-capability` resolves `mobile-ref` → `wait-for-sms` polls `mobile-ref` → verification code extracted → verify endpoint called → status transitions to READY

### Playbook variable injection test

Verify that `{provider}` from `require-capability` step output reaches downstream `wait-for-sms` step as a variable.

## Changes summary

| File | Change |
|------|--------|
| `connectors-api/.../ConnectorRegistry.java` | Add `setStatus(id, status, errorDetail)`, add `errorDetail` to `RegisteredConnector` |
| `graphql/.../ConnectorSetupExecutor.java` | **New.** Setup orchestration service |
| `graphql/.../ConnectorLifecycleOperations.java` | Update `connectorSetup()` to delegate to executor, add `force` parameter |
| `playbooks/signal-registration.yaml` | Replace `provider: numbrrs` with `provider: "{provider}"` |
| `graphql/src/test/.../ConnectorSetupExecutorTest.java` | **New.** Unit tests |
| `integration-tests/src/test/.../SetupPlaybookIntegrationTest.java` | **New.** End-to-end test |

## References

- `graphql/src/main/java/.../ConnectorLifecycleOperations.java` — existing connectorSetup() implementation
- `connectors-api/src/main/java/.../ConnectorRegistry.java` — status tracking
- `connectors-api/src/main/java/.../DependencyResolver.java` — requires/provides resolution
- `connectors-api/src/main/java/.../steps/RequireCapabilityPlugin.java` — step-level provider resolution
- `mobile-spi/src/main/java/.../steps/WaitForSmsPlugin.java` — SMS polling step
- `playbooks/src/main/playbooks/signal-registration.yaml` — Signal registration playbook
- `playbooks/src/main/playbooks/telegram-webhook-setup.yaml` — Telegram webhook playbook
- `PlaybookRunnerCore` (platform yaml-step-runtime) — playbook execution engine
- ConnectorLifecycle epic #356, decisions D11 (playbooks for init steps)
- Decision review: `/Users/mdproctor/reviews/casehub-connectors/issue-354-decision-20261128-190500/`
