# Setup Wizard Hybrid Cascade

**Focal issue:** #410 — Setup wizard goal chain should use dependency graph for status cascade
**Depends on:** casehubio/casehub-desiredstate#281 (incremental goal graph), casehubio/casehub-desiredstate#282 (declarative rollback)

## Problem

`connectorSetupStatus` evaluates goals independently with hardcoded ordering. The setup wizard re-fetches the entire goal graph on every credential change — no local intelligence, no cascade awareness. Status can show "satisfied" on downstream goals when upstream goals are invalidated (e.g., "Run setup ✓" when signal-number is blocked).

With #281 and #282 landed, the desiredstate runtime now models structural vs value dependency edges (`ImpactKind`: `NONE`, `CHECK`, `DESTRUCTIVE`) and declarative rollback actions. The setup wizard can use this graph intelligence for immediate visual feedback, local cascade classification, and reduced server round trips.

## Design

### Server: edge metadata in SetupStatusResult

`SetupStatusResult` gains an `edges` field — a flat list of `SetupEdge` records built from the `ResolvedGoalGraph`:

```java
public record SetupEdge(String from, String to, String impact) {}
```

`impact` is the string form of `ImpactKind`: `"NONE"`, `"CHECK"`, or `"DESTRUCTIVE"`. When a goal has multiple consumed outputs from the same parent with different impact kinds, the edge carries the worst (DESTRUCTIVE > CHECK > NONE).

Edges are always included in every `SetupStatusResult` response — no separate endpoint, no caching. Edge types are static per manifest version; the payload overhead is negligible for typical goal chains (3–6 goals, 2–5 edges).

#### Building edges from the goal graph

`ConnectorLifecycleOperations.connectorSetupStatus()` already iterates the goal chain to build `GoalNode` entries. After building goals, it queries the `ResolvedGoalGraph` for edges between them:

```java
var setupEdges = new ArrayList<SetupEdge>();
for (var edge : resolvedGraph.edges()) {
    var worstImpact = edge.consumes().stream()
            .map(ConsumedOutput::impact)
            .max(Comparator.naturalOrder())
            .orElse(ImpactKind.NONE);
    setupEdges.add(new SetupEdge(
            edge.parent(), edge.child(), worstImpact.name()));
}
```

The `ResolvedGoalGraph` is obtained from the goal resolver — the same resolver that already drives goal evaluation. This is a read operation with no side effects.

#### Credential-change endpoint: cascade + rollback

The credential-change POST (`submit-credentials-for`) currently saves the credential and re-evaluates the goal chain. With cascade support:

1. Save the credential value
2. Query the invalidation engine: `InvalidationResult result = invalidationEngine.invalidate(changedGoalName, oldValue, newValue)`
3. If `result.invalidatedGoals()` is non-empty:
   a. For each invalidated goal with a `rollback` definition, execute rollback steps synchronously via `NodeProvisioner.deprovision()`
   b. Re-evaluate the goal chain from scratch (the invalidation may have cleared resolutions)
4. Return the full `SetupStatusResult` with settled statuses and edges

The POST blocks until rollback completes. Rollback is typically one operation (a JSON-RPC call, an API revocation) — sub-second in practice.

### Browser: edge-walk cascade

The setup wizard JS builds a local adjacency map from the `edges` array on each graph load.

#### Adjacency map

```javascript
_buildAdjacencyMap(edges) {
    const map = new Map();
    for (const edge of edges) {
        if (!map.has(edge.from)) map.set(edge.from, []);
        map.get(edge.from).push({ to: edge.to, impact: edge.impact });
    }
    return map;
}
```

#### Cascade classification

When the user changes a credential tied to a goal, the browser walks the adjacency map via BFS from the changed goal:

```javascript
_classifyCascade(changedGoalId) {
    const affected = [];
    let worstImpact = 'NONE';
    const queue = [changedGoalId];
    const visited = new Set();

    while (queue.length > 0) {
        const current = queue.shift();
        if (visited.has(current)) continue;
        visited.add(current);

        for (const edge of (this._adjacencyMap.get(current) || [])) {
            affected.push({ goalId: edge.to, impact: edge.impact });
            if (edge.impact === 'DESTRUCTIVE') worstImpact = 'DESTRUCTIVE';
            else if (edge.impact === 'CHECK' && worstImpact !== 'DESTRUCTIVE') worstImpact = 'CHECK';
            queue.push(edge.to);
        }
    }

    return { affected, worstImpact };
}
```

#### Cascade display

Before the POST, the browser immediately updates downstream goal dots based on the classification:

| Impact | Dot state | Visual |
|--------|-----------|--------|
| `NONE` | `re-validating` | Grey spinner |
| `CHECK` | `re-checking` | Amber spinner |
| `DESTRUCTIVE` | `invalidated` | Red pulse |

These are transient browser-only states. The server never sends them — it always returns settled statuses (`satisfied`, `active`, `pending`, `blocked`).

#### POST behaviour

The browser decides the POST type based on `worstImpact`:

- **`NONE` only:** Optimistic POST. Submit credential change, expect the response to confirm the local prediction. If the server's returned statuses match the local prediction, done (1 round trip). If they differ, apply the server's version (self-correcting, still 1 round trip).

- **`CHECK` or `DESTRUCTIVE` present:** Blocking POST with spinner overlay. The server runs invalidation + rollback synchronously. The response contains the settled graph. Browser applies it directly, clearing all transient states.

#### Reconciliation

After every POST response, the browser compares each goal's server-returned status against its local prediction:

```javascript
_reconcile(serverGoals) {
    for (const serverGoal of serverGoals) {
        const localGoal = this._goals.find(g => g.id === serverGoal.id);
        if (localGoal && localGoal.status !== serverGoal.status) {
            localGoal.status = serverGoal.status;  // server wins
        }
    }
    this.requestUpdate();  // Lit re-render
}
```

No corrective re-fetch is needed — the response always contains the full graph. The reconciliation handles both the common case (prediction correct) and the rare case (prediction wrong) in one code path.

### Goal-to-credential mapping

The browser needs to know which goal is affected when a credential changes. The existing `activeGoal` field already carries this — `activeGoal.id` matches the `GoalNode.id` in the goals array (e.g., `"credentials:signal"`). When the user submits credentials for a goal, the browser uses `activeGoal.id` as the cascade start point.

For the "Change" action on a satisfied goal (clearing credentials), the browser uses the goal ID of the goal being changed.

### Dependency connector cascade

The existing `dependencies` tree in `SetupStatusResult` (recursive `DependencyNode` for dependency connectors) is unaffected. Each dependency connector has its own goals and edges — the cascade is scoped to one connector's goal chain. Cross-connector cascade (a change in connector A invalidating connector B) is handled by the server's invalidation engine, not the browser.

## Files changed

### Server (Java)

| File | Change |
|------|--------|
| `graphql/src/main/java/io/casehub/connectors/graphql/dto/SetupStatusResult.java` | Add `SetupEdge` record and `edges` field |
| `graphql/src/main/java/io/casehub/connectors/graphql/ConnectorLifecycleOperations.java` | Build edges from `ResolvedGoalGraph`; integrate invalidation engine in credential-change endpoint |
| `graphql/src/test/java/io/casehub/connectors/graphql/ConnectorLifecycleOperationsTest.java` | Test edge generation, cascade + rollback flow |

### Browser (JS)

| File | Change |
|------|--------|
| `graphql/src/main/resources/META-INF/resources/setup-wizard.js` | Adjacency map, cascade classification, transient visual states, reconciliation |

### Dependencies

| Dependency | What's needed |
|------------|---------------|
| `casehub-desiredstate-goal-resolver` | `ResolvedGoalGraph`, `GoalEdge`, `ImpactKind`, `InvalidationResult`, `InvalidationEngine` |
| `casehub-desiredstate-goal-yaml` | `GoalDefinition.rollback()` |

## Not in scope

- **Cross-connector cascade display** — the browser does not visualise cascade across dependency connectors. The server handles this internally.
- **Animated cascade paths** — goal dots update immediately; no animated line drawing between them. Can be added later as a UX polish.
- **Edge type overrides** — edge types come from the manifest/goal YAML. No runtime override mechanism.
- **Partial rollback** — if rollback fails, the POST returns an error. No partial-success state.

## References

- `graphql/src/main/java/io/casehub/connectors/graphql/ConnectorLifecycleOperations.java` — setup status builder, credential-change endpoint
- `graphql/src/main/java/io/casehub/connectors/graphql/dto/SetupStatusResult.java` — response DTO
- `graphql/src/main/resources/META-INF/resources/setup-wizard.js` — Lit web component
- `ResolvedGoalGraph` in desiredstate goal-resolver — graph model with edges and outputs
- `GoalEdge`, `ConsumedOutput`, `ImpactKind` — edge type model
- `InvalidationEngine`, `InvalidationResult` — cascade engine
- `GoalDefinition.rollback()` — declarative rollback steps
- `NodeProvisioner.deprovision()` — rollback execution
- [decisions.md](decisions.md) — D1–D6
