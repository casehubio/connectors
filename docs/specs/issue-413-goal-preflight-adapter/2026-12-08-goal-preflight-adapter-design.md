# Wire GoalPreFlightAdapter into Connector Lifecycle

**Issue:** casehubio/connectors#413
**Date:** 2026-12-08
**Branch:** issue-413-goal-preflight-adapter

## Problem

The connector lifecycle discovers goal YAML files at build time and validates them, but never uses them at runtime. The existing setup path resolves `ConnectorManifest.setupPlaybook` via `DependencyResolver`. Connectors with goal YAMLs (like Signal with 6 goals) should use the richer goal resolution mechanism: backward chaining through `GoalResolver` → condition probing via `ConditionProbeEvaluator` → step extraction via `GoalPreFlightAdapter` → `PreFlightSequence`.

## Design

### Routing strategy

Runtime service with build-time registry population (D2). Build time populates what's known statically (goal definitions into a registry). Runtime resolves what needs state (which goals are satisfied via condition probes).

When goal YAMLs are present for a connector, the goal-backed path produces a `PreFlightSequence`. When absent, the existing `DependencyResolver` + `setupPlaybook` path is unchanged.

### Build-time changes

**ConnectorLifecycleProcessor — two new build steps:**

1. `registerGoalRegistry` — consumes `GoalBuildItem`, uses a recorder to create an `InMemoryGoalRegistry` populated with the discovered `GoalDefinition` entries, registers as synthetic CDI bean. Only fires when `GoalBuildItem` is non-empty.

2. `registerGoalPreFlightServices` — uses a recorder to create and register:
   - `GoalResolver` (implements `GoalPlanner`) — no-arg constructor, stateless
   - `GoalPreFlightAdapter` — stateless
   - `ConditionProbeEvaluator` (implements `GoalStateEvaluator`) — constructed with `PluginRegistry` + `ServiceRegistry` from platform's `yaml-plugin-api`

   Only fires when `GoalBuildItem` is non-empty.

**ConnectorLifecycleRecorder** — new recorder class. Methods:
- `createGoalRegistry(List<GoalDefinition>)` → `RuntimeValue<InMemoryGoalRegistry>`
- `createGoalResolver()` → `RuntimeValue<GoalResolver>`
- `createGoalPreFlightAdapter()` → `RuntimeValue<GoalPreFlightAdapter>`
- `createConditionProbeEvaluator(RuntimeValue<PluginRegistry>, RuntimeValue<ServiceRegistry>)` → `RuntimeValue<ConditionProbeEvaluator>`

### Runtime service

**`GoalBackedPreFlight`** — registered as synthetic CDI bean via `ConnectorLifecycleRecorder`:
- Constructor takes: `GoalRegistry`, `GoalPlanner`, `GoalPreFlightAdapter`, `GoalStateEvaluator`
- `Optional<PreFlightSequence> resolve(String targetGoal)` — resolves the goal chain via `GoalPlanner.plan()`, adapts via `GoalPreFlightAdapter.adapt()`, returns the step sequence
- Returns `Optional.empty()` when the target goal is not in the registry

The caller (lifecycle orchestrator) calls `GoalBackedPreFlight.resolve()` first. If present, uses the goal-backed sequence. If empty, falls back to `DependencyResolver` + `setupPlaybook`.

### GoalStateEvaluator implementation

`ConditionProbeEvaluator` (from `goal-probe` module, D1). Evaluates each goal's `satisfiedWhen()` probes via `PluginRegistry` step type resolution. A goal with no matching probes evaluates as unsatisfied — producing the full chain, which is correct for first setup of a connector.

### Maven dependency changes

**Parent pom.xml `<dependencyManagement>` — add:**
- `io.casehub:casehub-desiredstate-goal-resolver:${project.version}`
- `io.casehub:casehub-desiredstate-goal-probe:${project.version}`

**connector-lifecycle/pom.xml — add:**
- `io.casehub:casehub-desiredstate-goal-core` (InMemoryGoalRegistry)
- `io.casehub:casehub-desiredstate-goal-resolver` (GoalResolver)
- `io.casehub:casehub-desiredstate-goal-playbook` (GoalPreFlightAdapter, PreFlightSequence)
- `io.casehub:casehub-desiredstate-goal-probe` (ConditionProbeEvaluator)

### Integration test

Test in `integration-tests` module: Signal connector setup resolves via goal chain.

1. Bootstrap a Quarkus test with Signal's goal YAMLs on the classpath
2. Inject `GoalBackedPreFlight`
3. Call `resolve("signal-registered")`
4. Assert `PreFlightSequence` contains the expected steps in dependency order:
   - `signal-cli-installed` steps (install signal-cli)
   - `signal-cli-running` steps (start signal-cli)
   - Signal phone acquisition steps (from `signal-phone-manual` or `signal-phone-from-provider`)
   - `signal-registered` steps (register with Signal)
5. Verify the existing `setupPlaybook` path still works for a connector without goals

## Acceptance criteria mapping

| Criterion | Covered by |
|-----------|-----------|
| GoalPreFlightAdapter produces PreFlightSequence for Signal setup | Integration test step 3-4 |
| Existing setup-playbook path continues to work | Integration test step 5, build steps only fire when goals non-empty |
| Signal setup resolves goal chain with correct step sequence | Integration test step 4 |

## References

- `connector-lifecycle/deployment/ConnectorLifecycleProcessor.java` — existing build steps (discoverGoals, validateGoalGraph)
- `connectors-api/lifecycle/DependencyResolver.java` — current resolution path
- `chat-signal/resources/META-INF/desiredstate/goals/` — 6 Signal goal YAML files
- `desiredstate/goal/resolver/GoalResolver.java` — goal planning
- `desiredstate/goal/adapter-playbook/GoalPreFlightAdapter.java` — graph → step sequence
- `desiredstate/goal/probe/ConditionProbeEvaluator.java` — runtime condition evaluation
- casehubio/platform#1070 — step type plugins (landed)
- casehubio/connectors#423 — domain-specific step types (wait-for-sms, select-number)
