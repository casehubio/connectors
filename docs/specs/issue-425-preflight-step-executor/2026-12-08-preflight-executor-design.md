# PreFlightSequence Step Executor — Design Spec

**Issue:** casehubio/connectors#425
**Branch:** issue-425-preflight-step-executor
**Date:** 2026-12-08

## Problem

`GoalBackedPreFlight` (#413) produces a `PreFlightSequence` — an ordered list of setup
steps derived from the goal graph. Nothing executes it. The setup wizard needs an
orchestrator that walks the sequence, runs each step, pipes outputs between steps as
variables, prunes goals that become satisfied mid-execution, and handles intervention
pauses when steps fail.

## Design

### 1. PreFlightStep enrichment (cross-repo: desiredstate)

`PreFlightStep` gains an optional `FailureHandler` to carry `on-failure` decorator data
that `GoalPreFlightAdapter` currently drops:

```java
public record PreFlightStep(
        String goalName,
        String stepType,
        Map<String, Object> params,
        String condition,
        FailureHandler failureHandler) {

    public record FailureHandler(String stepType, Map<String, Object> params) {}

    public PreFlightStep(String goalName, String stepType,
                         Map<String, Object> params, String condition) {
        this(goalName, stepType, params, condition, null);
    }
}
```

`GoalPreFlightAdapter.collectPluginSteps()` is updated to extract `on-failure` from
`ps.decorators()` and build the `FailureHandler`. Existing 4-arg constructor remains for
backward compatibility — all existing tests pass without changes.

### 2. ExecutionResult sealed hierarchy

In `connector-lifecycle`, package `io.casehub.connectors.lifecycle`:

```java
public sealed interface ExecutionResult {

    record Completed(Map<String, Object> variables) implements ExecutionResult {}

    record Failed(int stepIndex, PreFlightStep step,
                  String error, Map<String, Object> variables) implements ExecutionResult {}

    record InterventionRequired(
            String interventionId,
            String reason,
            int stepIndex,
            Map<String, Object> variables,
            List<PreFlightStep> remainingSteps) implements ExecutionResult {}
}
```

- **Completed** — all steps ran (or were pruned). `variables` contains the full accumulated
  output context.
- **Failed** — a step returned `Result.Failure` with no `request-intervention` failure
  handler. `stepIndex` and `step` identify which step failed; `error` is the failure message.
- **InterventionRequired** — a step failed and its `FailureHandler` triggered
  `request-intervention`. The intervention has been submitted to `InterventionService`.
  `remainingSteps` and `variables` form a resumption snapshot.

### 3. VariableContext

Internal helper class managing the flat `Map<String, Object>` for variable interpolation:

- **Seed:** initial variables from credential fields and config (same source as
  `ConnectorSetupExecutor.buildVars()`).
- **Capture:** after a step succeeds, its `Result.output()` entries are written as
  `{capture}.{key}` where `capture` comes from `params.get("capture")` (or `stepType` if
  no capture param). Example: `wait-for-sms` with `capture: verification` and output
  `{code: "123-456"}` writes `verification.code` → `"123-456"`.
- **Interpolation:** `${x.y}` expressions in step params are resolved via dot-path lookup
  in the flat map. Unresolved expressions pass through unchanged (the step itself may
  handle them or fail).

### 4. PreFlightExecutor

In `connector-lifecycle`, package `io.casehub.connectors.lifecycle`:

```java
public class PreFlightExecutor {

    private final PluginRegistry pluginRegistry;
    private final ServiceRegistry serviceRegistry;
    private final GoalRegistry goalRegistry;
    private final ConditionProbeEvaluator evaluator;
    private final InterventionService interventionService;

    public ExecutionResult execute(PreFlightSequence sequence,
                                   Map<String, Object> seedVariables) { ... }

    public ExecutionResult resume(List<PreFlightStep> remainingSteps,
                                  Map<String, Object> variables) { ... }
}
```

**Constructor:** all five dependencies injected. Not a CDI bean itself — constructed by
the caller (e.g. `ConnectorLifecycleOperations` or a Quarkus build step recorder) so it
can also be used in tests without CDI.

**execute():** entry point. Builds `VariableContext` from `seedVariables`, then runs the
execution loop.

**resume():** re-entry after intervention. Takes the remaining steps and accumulated
variables from an `InterventionRequired` result. Runs the same loop starting from where
it paused.

### 5. Execution loop

```
for each step[i] in steps:
    1. CONDITION CHECK — if step.condition() is non-null and evaluates to false → skip
    2. GOAL PRUNING — look up step.goalName() in GoalRegistry. If
       evaluator.isSatisfied(goal), skip this step and all subsequent steps for the
       same goalName
    3. INTERPOLATE — resolve ${x.y} expressions in step.params() using VariableContext
    4. RESOLVE — pluginRegistry.resolve(step.stepType()). If absent → return Failed
    5. EXECUTE — definition.action().execute(interpolatedParams, serviceRegistry)
    6. HANDLE RESULT:
       - Success → capture outputs into VariableContext, continue
       - Skipped → continue
       - Failure:
         a. If step.failureHandler() is non-null and handler stepType is
            "request-intervention":
            - Interpolate handler params
            - Submit to InterventionService
            - Return InterventionRequired with remaining steps[i+1..] and variables
         b. Otherwise → return Failed
    7. RE-EVALUATE — after a successful step, check all remaining goals.
       Mark satisfied goalNames in a Set<String> so step 2 skips them efficiently.

return Completed(variables)
```

### 6. Goal re-evaluation detail

After each successful step execution:
1. Collect distinct `goalName` values from remaining steps
2. For each goalName not already in the satisfied set:
   - Look up `GoalDefinition` from `GoalRegistry`
   - Call `evaluator.isSatisfied(goal)`
   - If satisfied, add to the satisfied set
3. Steps whose `goalName` is in the satisfied set are skipped in the loop (step 2)

This is O(remaining_goals × probes_per_goal) per step — acceptable because pre-flight
sequences are small (typically 5-15 steps across 3-6 goals).

### 7. Condition evaluation

`PreFlightStep.condition()` contains expressions like `"${has_sms_provider}"`. The
executor evaluates conditions by interpolating the expression against the variable
context and checking truthiness:
- `null` or empty string → false (skip)
- `"false"` → false (skip)
- Anything else → true (execute)

This matches the existing `when` decorator semantics in the YAML step runtime.

### 8. Test strategy

**Unit tests** in `connector-lifecycle`:
- `PreFlightExecutorTest` — executor logic with stubbed PluginRegistry/ServiceRegistry:
  - Happy path: 3 steps execute in order, variables flow
  - Goal pruning: pre-satisfied goal skips its steps
  - Mid-execution pruning: step N satisfies a goal, steps N+1..M for that goal skipped
  - Intervention: step fails with request-intervention handler → InterventionRequired
  - Resumption: resume from InterventionRequired snapshot
  - Failure without handler: step fails → Failed result
  - Variable interpolation: `${capture.field}` resolves from prior step output
  - Unresolved step type: pluginRegistry.resolve() returns empty → Failed
  - Condition evaluation: steps with false conditions are skipped

**Integration test** in `integration-tests`:
- Signal setup flow end-to-end with:
  - Real `PluginRegistry` from `AptPluginSource`
  - Stubbed `MobilePlatformService` for `select-number` and `wait-for-sms`
  - Stubbed `InterventionService` for `request-intervention`
  - Verify: variable flow from select-number output through to verify step params
  - Verify: sms-receive goal pre-satisfied → its steps pruned
  - Verify: json-rpc failure triggers intervention

## Scope boundaries

**In scope:**
- PreFlightStep enrichment with FailureHandler
- GoalPreFlightAdapter update to extract on-failure decorators
- ExecutionResult sealed hierarchy
- VariableContext helper
- PreFlightExecutor with execute/resume
- Unit tests + integration test

**Out of scope:**
- UI integration (issue #427)
- API exposure via GraphQL/MCP (can be added later via ConnectorLifecycleOperations)
- Persistent execution state (in-memory only; resumption is caller's responsibility)
- Parallel step execution (pre-flight steps are sequential by design)
- Timeout handling on individual steps (steps like wait-for-sms handle their own timeouts)

## References

- `desiredstate/goal/adapter-playbook/PreFlightSequence.java` — the step list record
- `desiredstate/goal/adapter-playbook/PreFlightStep.java` — step record to enrich
- `desiredstate/goal/adapter-playbook/GoalPreFlightAdapter.java` — adapter to update
- `desiredstate/goal/probe/ConditionProbeEvaluator.java` — goal satisfaction evaluator
- `connector-lifecycle/GoalBackedPreFlight.java` — produces the sequence
- `connectors-api/intervention/InterventionService.java` — intervention submit/resolve SPI
- `mobile-spi/steps/WaitForSmsPlugin.java` — step plugin with capture output
- `mobile-spi/steps/SelectNumberPlugin.java` — step plugin with provider selection
- `chat-signal/resources/.../signal-registered.yaml` — YAML showing variable flow and on-failure
- `graphql/ConnectorSetupExecutor.java` — existing playbook-based setup executor (separate path)
- `platform/yaml-plugin-api/Result.java` — sealed Result type (Success/Failure/Skipped)
- `platform/yaml-plugin-api/PluginRegistry.java` — step type resolution
- `platform/yaml-plugin-api/ServiceRegistry.java` — service lookup for step execution
