# Domain-Specific Step Types for Signal Goal Pre-Flight

**Issue:** casehubio/connectors#423
**Date:** 2026-12-08
**Branch:** issue-423-signal-step-types

## Problem

The Signal goal chain uses `wait-for-sms` and `select-number` step types that are domain-specific to telephony/SMS. These don't belong in platform (which provides generic primitives like `json-rpc`, `capability-check`, `field-present`). They need `@Plugin` implementations in connectors so they're registered as `Definition` entries in the `PluginRegistry`, making them available to both the step runner and `ConditionProbeEvaluator`.

## Step types

### `wait-for-sms` (modify existing)

**Existing:** `mobile-spi/src/main/java/io/casehub/connectors/mobile/steps/WaitForSmsPlugin.java`
**Used in:** `signal-registered.yaml` achieve block

```yaml
wait-for-sms:
    to: "${number}"
    pattern: "Signal.*?(\\d{3}-\\d{3})"
    timeout: 120s
    capture: verification
```

Already implemented with polling, timeout, regex matching. Two modifications:
1. Make `provider` `@Optional` — when absent, auto-discover first SMS-capable provider from `MobilePlatformService`
2. Add `@Optional String capture` param — runner directive for naming the output variable

### `select-number`

**Used in:** `signal-phone-from-provider.yaml` achieve block

```yaml
select-number:
    capability: number-info
    filter: {capabilities: SMS}
```

`@Plugin("select-number")` record. Params: `capability` (what to look up, required), `filter` (capability filter map, optional). The execute method queries `MobilePlatform.numberInfo()` for available numbers, filters by requested capabilities, and returns the first matching number.

## Module placement

Both in `connectors-api/src/main/java/io/casehub/connectors/steps/` — alongside existing step type plugins (`RequireCapabilityPlugin`, `HealthCheckPlugin`, `ConnectorStatusPlugin`).

## Testing

Unit tests for each plugin in `connectors-api/src/test/java/`. Mock `MobilePlatform` to verify:
- Success case: matching SMS / available number
- Failure case: timeout / no matching number
- Edge cases: null filter, empty number list

## References

- `connectors-api/src/main/java/io/casehub/connectors/steps/RequireCapabilityPlugin.java` — existing @Plugin pattern
- `chat-signal/src/main/resources/META-INF/desiredstate/goals/signal-registered.yaml` — wait-for-sms usage
- `chat-signal/src/main/resources/META-INF/desiredstate/goals/signal-phone-from-provider.yaml` — select-number usage
- `mobile-spi/` — MobilePlatform, Sms, NumberInfo interfaces
- casehubio/platform#1070 — generic step type plugins
- casehubio/connectors#413 — GoalBackedPreFlight wiring (done)
