# Goal Graph API for External UI — Design

**Issue:** casehubio/connectors#428
**Branch:** issue-428-goal-graph-api-external
**Date:** 2026-12-08

## Problem

The setup wizard UI renders a linear step list from `connectorSetupStatus`. The actual goal dependency structure is a DAG — diamond dependencies, alternative resolution paths, capability requirements. The linear chain loses this structure and the UI can't show *why* the user is being asked for something or how their progress unlocks downstream goals.

The `ResolvedGoalGraph` from `GoalPlanner.plan()` carries exactly this information but `GoalBackedPreFlight.resolve()` discards it after flattening to a `PreFlightSequence`.

## Approach

Evolve `connectorSetupStatus` to carry real graph structure from the planner. No new endpoints — the existing `@PlatformQuery` already serves as the graph API, state query, and re-evaluation trigger (every call re-evaluates from scratch via `GoalStateEvaluator`).

## Changes

### 1. Enrich `SetupStatusResult.GoalNode`

Current:
```java
record GoalNode(String id, String label, String status, String description)
```

New:
```java
record GoalNode(String id, String label, String status, String description,
                List<String> provides, List<RequirementNode> requires,
                List<String> achieveSteps)

record RequirementNode(String name, String type)
```

- `provides` — capability names this goal provides (from `GoalDefinition.provides()`)
- `requires` — dependencies: `type` is `"named"` or `"capability"`, `name` is the goal/capability name (from `GoalRequirement`)
- `achieveSteps` — step type names from the achieve block (e.g., `["json-rpc", "wait-for-sms"]`). Params excluded — they may contain interpolation expressions with credential references.

Lifecycle nodes (credentials, connectivity, setup, ready) have empty `provides`/`requires`/`achieveSteps` — they aren't goal-graph nodes, they're setup-wizard lifecycle steps.

### 2. Replace synthetic edges with real graph edges

Current `SetupEdge`:
```java
record SetupEdge(String from, String to, String impact)
```

New:
```java
record SetupEdge(String from, String to, String type, String label)
```

- `type` — `"named"` (goal-to-goal), `"capability"` (goal-to-capability-provider), or `"lifecycle"` (synthetic lifecycle ordering)
- `label` — the requirement name (e.g., `"signal-cli-running"`, `"sms/receive"`) or null for lifecycle edges

Edges come from two sources:
1. `ResolvedGoalGraph.edges()` — real dependency edges from the planner
2. Synthetic lifecycle edges — from the graph's root goal to `credentials:<id>`, then credentials → connectivity → setup → ready

### 3. Use `GoalPlanner` for graph construction

Inject `GoalPlanner` into `ConnectorLifecycleOperations`. The `connectorSetupStatus` method:

1. Find the connector's root goal — the goal whose name starts with `connectorId + "-"` and has empty `provides()` (terminal consumer, same filter already at line 318)
2. Call `planner.plan(rootGoalName, goalRegistry, goalStateEvaluator)` to get the `ResolvedGoalGraph`
3. Map each `ResolvedGoal` to a `GoalNode` with satisfaction state from `ResolvedGoal.alreadySatisfied()`
4. Map each `GoalEdge` to a `SetupEdge` with type and label from the `GoalRequirement`
5. Append lifecycle nodes and synthetic lifecycle edges as before

When no planner is available (null injection) or the connector has no goal-based setup, fall back to the current manifest-based node construction. This keeps backward compatibility for connectors that haven't migrated to goal graphs.

**Multiple root goals:** A connector may have multiple terminal consumer goals (empty `provides()`). Plan each root separately and merge the resulting graphs — union of goals (deduplicated by name) and union of edges. In practice Signal has one root (`signal-registered`), but the code must not assume this.

**Planner failures:** `GoalPlanner.plan()` can throw `GoalPlanningException` (e.g., circular dependencies, missing goals). Catch it and fall back to the manifest-based node construction, adding the error message to the response so the UI can surface it. The graph is best-effort — a planner failure should degrade gracefully, not break the wizard.

**GoalNode backward compatibility:** Adding 3 new fields to the `GoalNode` record breaks existing 4-arg constructor calls in tests. Add a compat constructor `GoalNode(id, label, status, description)` that defaults `provides`, `requires`, `achieveSteps` to `List.of()`. This keeps existing test code compiling while new tests use the full constructor.

### 4. Variable context

Add an optional field to `SetupStatusResult`:

```java
record SetupStatusResult(String connectorId, String status,
                         List<GoalNode> goals, ActiveGoalContent activeGoal,
                         List<DependencyNode> dependencies, List<SetupEdge> edges,
                         Map<String, Object> variables)
```

- `variables` is null when no execution is in progress
- Populated from `ExecutionResult.variables()` after `PreFlightExecutor` runs
- The UI holds variables between calls (stateless round-trip model, consistent with `InterventionRequired`)

### 5. TypeScript type updates

```typescript
export interface GoalNode {
  id: string;
  label: string;
  status: GoalStatus;
  description?: string;
  provides?: string[];
  requires?: RequirementNode[];
  achieveSteps?: string[];
}

export interface RequirementNode {
  name: string;
  type: 'named' | 'capability';
}

export interface SetupEdge {
  from: string;
  to: string;
  type: 'named' | 'capability' | 'lifecycle';
  label: string | null;
}

export interface SetupGraph {
  connectorId: string;
  status: string;
  goals: GoalNode[];
  activeGoal: ActiveGoalContent | null;
  dependencies: DependencyNode[];
  edges: SetupEdge[];
  variables?: Record<string, unknown>;
}
```

## UI interaction model

No new endpoints. The wizard loop:

1. Fetch `connectorSetupStatus(connectorId)` → graph with satisfaction states
2. Render the dependency DAG — satisfied nodes green, active node highlighted, blocked nodes greyed
3. User acts on the active goal (enters credentials, completes SMS verification)
4. Re-fetch `connectorSetupStatus(connectorId)` → evaluator checks probes against updated state
5. Graph updates — newly satisfied goals turn green, the step sequence may shorten
6. Repeat until all goals satisfied and status is READY

## Files changed

| File | Change |
|------|--------|
| `graphql/.../dto/SetupStatusResult.java` | Enrich `GoalNode`, change `SetupEdge`, add `variables`, add `RequirementNode` |
| `graphql/.../ConnectorLifecycleOperations.java` | Inject `GoalPlanner`, build nodes/edges from `ResolvedGoalGraph`, fallback for non-goal connectors |
| `graphql/src/main/webui/src/types.ts` | Match enriched types |
| `graphql/.../GoalGraphSetupStatusIntegrationTest.java` | Assert real graph edges, goal metadata, graph structure |
| New: integration test for re-evaluation | Complete a step (store credential), re-fetch, verify graph state changes |

## What doesn't change

- `GoalBackedPreFlight` — still produces flat `PreFlightSequence` for `PreFlightExecutor`
- `PreFlightExecutor` — still runs steps sequentially with variable flow
- `ActiveGoalContent` — still carries the detail for the active (first unsatisfied) goal
- `CredentialFormService` / `CredentialFormEndpoint` — still serve HTML forms
- `ConnectorSetupExecutor` — still handles playbook execution

## Testing

1. **Graph structure test:** Load Signal goal YAML, build graph, assert `GoalNode` list includes all goals (not just the linear chain), assert edges match `GoalEdge` from planner
2. **Satisfaction state test:** Set evaluator to satisfy specific goals, verify `GoalNode.status` reflects per-goal state
3. **Re-evaluation test:** Fetch status → store credential → re-fetch → verify credential goal transitions from active to satisfied
4. **Fallback test:** Connector without goal-based setup still returns linear lifecycle chain
5. **Serialization test:** Enriched `SetupStatusResult` round-trips through Jackson

## References

- `ConnectorLifecycleOperations.java:284-557` — current `connectorSetupStatus` implementation
- `GoalBackedPreFlight.java` — graph creation and flattening
- `PreFlightExecutor.java` — step execution with variable flow and re-evaluation
- `ResolvedGoalGraph` (casehub-desiredstate-goal-api) — graph structure: goals, edges, goalOutputs
- `GoalEdge` (casehub-desiredstate-goal-api) — dependency edge: parent, child, requirement
- `GoalDefinition` (casehub-desiredstate-goal-api) — goal metadata: name, description, provides, requires, achieve, satisfiedWhen
- `GoalGraphSetupStatusIntegrationTest.java` — existing test fixture with Signal goal chain
- casehubio/connectors#425 — PreFlightExecutor (dependency, completed)
- casehubio/connectors#426 — Registry population (dependency, completed)
