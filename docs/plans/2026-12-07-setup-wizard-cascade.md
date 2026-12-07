# Setup Wizard Hybrid Cascade Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use
> subagent-driven-development (recommended) or executing-plans to
> implement this plan task-by-task. Each task follows TDD
> (test-driven-development) and uses ide-tooling for structural
> editing. Steps use checkbox (`- [ ]`) syntax for tracking.

**Focal issue:** #410 — Setup wizard goal chain should use dependency graph for status cascade
**Issue group:** #410

**Goal:** Wire desiredstate's structural/value edge model into the setup wizard so the browser can classify cascades locally, display immediate visual feedback, and reduce server round trips.

**Architecture:** Server enriches `SetupStatusResult` with edge metadata from `ResolvedGoalGraph`. Credential-change endpoints integrate the invalidation engine for cascade + rollback. Browser builds an adjacency map, walks edges via BFS to classify cascades, applies transient visual states, and reconciles against the server response.

**Tech Stack:** Java 21, Quarkus 3.32.2, Lit (LitElement web components), desiredstate goal-resolver

## Global Constraints

- Java 21 source, Java 26 JVM
- All casehubio artifacts are `0.2-SNAPSHOT` / `0.4-SNAPSHOT`
- Build: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn clean install`
- Connector library rule: no business logic, orchestration, or domain knowledge
- setup-wizard.js is a bundled Lit file — edit the source directly
- Edge types are `NONE`, `CHECK`, `DESTRUCTIVE` from desiredstate `ImpactKind` enum

---

## Batch 1: Server — Edge Metadata + Cascade Engine

After this batch: `connectorSetupStatus` returns edge metadata alongside goals. Credential-change endpoints run invalidation + rollback before re-evaluating. All existing tests still pass.

### Task 1: Add SetupEdge to SetupStatusResult and build edges

Add edge metadata to the setup status response. The `ResolvedGoalGraph` from desiredstate provides the edge data — extract `ImpactKind` per edge and include in the response.

**Files:**
- Modify: `graphql/src/main/java/io/casehub/connectors/graphql/dto/SetupStatusResult.java` — add `SetupEdge` record and `edges` field
- Modify: `graphql/src/main/java/io/casehub/connectors/graphql/ConnectorLifecycleOperations.java` — build edges from `ResolvedGoalGraph`
- Test: `graphql/src/test/java/io/casehub/connectors/graphql/ConnectorLifecycleOperationsTest.java` — verify edges in response

**Interfaces:**
- Consumes: `ResolvedGoalGraph.edges()` → `List<GoalEdge>`, `GoalEdge.consumes()` → `List<ConsumedOutput>`, `ConsumedOutput.impact()` → `ImpactKind`, `ImpactKind.NONE/CHECK/DESTRUCTIVE`
- Produces: `SetupStatusResult.edges()` → `List<SetupEdge>`, `SetupEdge(String from, String to, String impact)`

- [ ] **Step 1: Write failing test for edges in setup status**

Add a test in `ConnectorLifecycleOperationsTest` that verifies `connectorSetupStatus()` returns a non-null `edges` list with correct edge data for a connector with known dependencies.

```java
@Test
void setupStatus_includes_edges() {
    // Use an existing test connector that has goal dependencies
    var result = ops.connectorSetupStatus("signal");

    assertThat(result.edges()).isNotNull();
    // Signal has: cli-installed → cli-running → registered
    // At least 2 edges expected
    assertThat(result.edges()).hasSizeGreaterThanOrEqualTo(2);

    var edge = result.edges().stream()
            .filter(e -> e.from().contains("installed"))
            .findFirst().orElseThrow();
    assertThat(edge.to()).contains("running");
    assertThat(edge.impact()).isIn("NONE", "CHECK", "DESTRUCTIVE");
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl graphql -Dtest=ConnectorLifecycleOperationsTest#setupStatus_includes_edges -q`
Expected: FAIL — `edges()` method does not exist on `SetupStatusResult`

- [ ] **Step 3: Add SetupEdge record and edges field to SetupStatusResult**

Add inner record and extend the top-level record:

```java
public record SetupEdge(String from, String to, String impact) {}
```

Add `List<SetupEdge> edges` as a new field on `SetupStatusResult`. Use a compact constructor or add a backward-compatible factory/constructor so existing call sites that don't provide edges still compile (pass `List.of()` as default).

Read all existing construction sites of `SetupStatusResult` first — they'll need the new parameter.

- [ ] **Step 4: Build edges in ConnectorLifecycleOperations.connectorSetupStatus()**

After the existing goal chain is built, query the `ResolvedGoalGraph` for edges. The goal resolver is already available via CDI — find how goal evaluation is currently wired and obtain the graph from it.

```java
var setupEdges = new ArrayList<SetupStatusResult.SetupEdge>();
if (resolvedGraph != null) {
    for (var edge : resolvedGraph.edges()) {
        var worstImpact = edge.consumes().stream()
                .map(ConsumedOutput::impact)
                .max(Comparator.naturalOrder())
                .orElse(ImpactKind.NONE);
        setupEdges.add(new SetupStatusResult.SetupEdge(
                edge.parent(), edge.child(), worstImpact.name()));
    }
}
```

Pass `setupEdges` to the `SetupStatusResult` constructor.

Note: Read the existing code to understand how the goal resolver is accessed. The `ResolvedGoalGraph` may need to be obtained from a `GoalResolver` or `GoalGraphService` CDI bean. Check what beans are injected in `ConnectorLifecycleOperations`.

- [ ] **Step 5: Fix all existing SetupStatusResult construction sites**

Search for `new SetupStatusResult(` across the codebase and update each to include the edges parameter. For non-setup-status construction sites (e.g., in tests), pass `List.of()`.

- [ ] **Step 6: Run all graphql tests**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl graphql -q`
Expected: PASS

- [ ] **Step 7: Commit**

```bash
git add graphql/src/main/java/io/casehub/connectors/graphql/dto/SetupStatusResult.java
git add graphql/src/main/java/io/casehub/connectors/graphql/ConnectorLifecycleOperations.java
git add graphql/src/test/java/io/casehub/connectors/graphql/ConnectorLifecycleOperationsTest.java
git commit -m "feat: add SetupEdge metadata to connectorSetupStatus response

Edges built from ResolvedGoalGraph with worst-case ImpactKind per
dependency. Browser can use these for local cascade classification.

Refs #410"
```

### Task 2: Integrate invalidation engine into credential endpoints

Wire the desiredstate invalidation engine into the credential-change and clear-credentials endpoints. After saving/clearing a credential, run invalidation. If goals are invalidated and have rollback definitions, execute rollback synchronously. Return the settled `SetupStatusResult` directly from the POST (eliminating the browser's separate GET).

**Files:**
- Modify: `graphql/src/main/java/io/casehub/connectors/graphql/CredentialFormEndpoint.java` — integrate invalidation in `submit-credentials-for` and `clear-credentials`
- Modify: `graphql/src/test/java/io/casehub/connectors/graphql/ConnectorSetupExecutorTest.java` or create new test — test invalidation + rollback in credential flow
- Test: `graphql/src/test/java/io/casehub/connectors/graphql/CredentialCascadeTest.java`

**Interfaces:**
- Consumes: `InvalidationEngine.invalidate(goalName, oldValue, newValue)` → `InvalidationResult`, `NodeProvisioner.deprovision(goalName)`, `GoalDefinition.rollback()` → `List<ResolvedStep>`, `SetupStatusResult` with edges (Task 1)
- Produces: `submit-credentials-for` returns `SetupStatusResult` with settled statuses after cascade; `clear-credentials` returns `SetupStatusResult` instead of `{"deleted": field}`

- [ ] **Step 1: Write failing test for cascade on credential change**

```java
@Test
void submitCredentials_runs_invalidation_and_returns_settled_graph() {
    // Set up a connector with a DESTRUCTIVE edge dependency
    // Submit a credential change that affects a structural parent
    // Verify: invalidation engine was called
    // Verify: response contains settled statuses (not stale "satisfied")
    // Verify: response includes edges
}
```

The exact test setup depends on how the invalidation engine is wired. Read `CredentialFormEndpoint.java` and the test infrastructure to understand the mocking/CDI patterns used.

- [ ] **Step 2: Run test to verify it fails**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl graphql -Dtest=CredentialCascadeTest -q`
Expected: FAIL

- [ ] **Step 3: Integrate invalidation in submit-credentials-for**

In `CredentialFormEndpoint.submitCredentialsFor()` (line ~166), after `formService.submitCredentials(token, values)`:

1. Determine which goal the credential belongs to (from the credential key → goal mapping)
2. Call `invalidationEngine.invalidate(goalName, oldValues, newValues)`
3. If `result.invalidatedGoals()` is non-empty, execute rollback for each invalidated goal that has a rollback definition
4. Return `lifecycleOps.connectorSetupStatus(connectorId)` — this re-evaluates with the cascade already applied

The invalidation engine and node provisioner need to be injected via CDI. Read the existing injection patterns in the class.

- [ ] **Step 4: Update clear-credentials to return SetupStatusResult**

Change `clear-credentials` endpoints to return the full `SetupStatusResult` after clearing, with invalidation. Currently returns `{"deleted": field}` — change return type and run the same cascade flow.

- [ ] **Step 5: Run all graphql tests**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl graphql -q`
Expected: PASS

- [ ] **Step 6: Commit**

```bash
git add graphql/src/main/java/io/casehub/connectors/graphql/CredentialFormEndpoint.java
git add graphql/src/test/java/io/casehub/connectors/graphql/CredentialCascadeTest.java
git commit -m "feat: integrate invalidation engine in credential endpoints

submit-credentials-for and clear-credentials now run cascade +
rollback before re-evaluating. POST returns settled SetupStatusResult
directly, eliminating the browser's separate GET.

Refs #410"
```

---

## Batch 2: Browser — Cascade Display + Reconciliation

After this batch: setup wizard shows immediate cascade feedback on credential changes. NONE cascades are optimistic (1 round trip). DESTRUCTIVE/CHECK cascades show appropriate visual states and block until rollback completes.

### Task 3: Add cascade intelligence to setup-wizard.js

Add adjacency map construction, BFS cascade classification, three transient visual states, optimistic/blocking POST logic, and reconciliation.

**Files:**
- Modify: `graphql/src/main/resources/META-INF/resources/setup-wizard.js` — cascade logic + CSS + rendering updates

**Interfaces:**
- Consumes: `SetupStatusResult.edges` (array of `{from, to, impact}`), `activeGoal.id` (cascade start point), credential POST response now returns `SetupStatusResult` directly
- Produces: `_buildAdjacencyMap(edges)`, `_classifyCascade(goalId)`, `_reconcile(serverGoals)`, three new CSS dot states

- [ ] **Step 1: Add transient dot CSS classes**

Add three new CSS classes in the component's `static styles`:

```css
.dot--re-validating {
    background: #9ca3af;
    animation: pulse 1.2s ease-in-out infinite;
}
.dot--re-checking {
    background: #f59e0b;
    animation: pulse 1.2s ease-in-out infinite;
}
.dot--invalidated {
    background: #dc2626;
    animation: pulse 0.8s ease-in-out infinite;
}
@keyframes pulse {
    0%, 100% { opacity: 1; }
    50% { opacity: 0.4; }
}
```

- [ ] **Step 2: Add `_buildAdjacencyMap` method**

Called in `_loadGraph()` after the graph data is set:

```javascript
_buildAdjacencyMap(edges) {
    const map = new Map();
    for (const edge of (edges || [])) {
        if (!map.has(edge.from)) map.set(edge.from, []);
        map.get(edge.from).push({ to: edge.to, impact: edge.impact });
    }
    return map;
}
```

Store as `this._adjacencyMap` in the graph-load path.

- [ ] **Step 3: Add `_classifyCascade` method**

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

- [ ] **Step 4: Add `_applyCascadeDisplay` method**

Sets transient statuses on goal nodes before the POST:

```javascript
_applyCascadeDisplay(affected) {
    const statusMap = { NONE: 're-validating', CHECK: 're-checking', DESTRUCTIVE: 'invalidated' };
    for (const { goalId, impact } of affected) {
        const goal = this._graph.goals.find(g => g.id === goalId);
        if (goal) goal.status = statusMap[impact] || 're-validating';
    }
    this.requestUpdate();
}
```

- [ ] **Step 5: Add `_reconcile` method**

Applies server-returned statuses, clearing transients:

```javascript
_reconcile(serverGoals) {
    for (const serverGoal of serverGoals) {
        const localGoal = this._graph.goals.find(g => g.id === serverGoal.id);
        if (localGoal && localGoal.status !== serverGoal.status) {
            localGoal.status = serverGoal.status;
        }
    }
    this.requestUpdate();
}
```

- [ ] **Step 6: Wire cascade into credential submission flow**

Modify `_handleCredentialSubmit` (the method that calls `Z()` for the POST):

```javascript
async _handleCredentialSubmit(values) {
    const goalId = this._graph.activeGoal?.id;
    if (goalId && this._adjacencyMap) {
        const { affected, worstImpact } = this._classifyCascade(goalId);
        if (affected.length > 0) {
            this._applyCascadeDisplay(affected);
        }
        if (worstImpact !== 'NONE') {
            this._submitting = true;  // show blocking overlay
        }
    }

    // POST credentials — response now returns full SetupStatusResult
    const result = await Z(this._activeConnectorId, values);

    // Reconcile server response with local prediction
    if (result?.goals) {
        this._reconcile(result.goals);
        this._graph = result;
        this._adjacencyMap = this._buildAdjacencyMap(result.edges);
    } else {
        // Fallback: full re-fetch if response shape unexpected
        await this._loadGraph();
    }
    this._submitting = false;
    this.requestUpdate();
}
```

Also update `_handleClearCredentials` to use the same pattern — the clear endpoint now returns `SetupStatusResult`.

- [ ] **Step 7: Update `_loadGraph` to build adjacency map**

Add `this._adjacencyMap = this._buildAdjacencyMap(this._graph.edges);` after the graph is fetched.

- [ ] **Step 8: Test manually in browser**

1. Start the dev server
2. Open the setup wizard for Signal
3. Submit credentials → verify downstream goal dots show transient states
4. Verify dots settle to server-returned statuses
5. Clear credentials → verify cascade feedback
6. Test with a connector that has only NONE edges (should be optimistic, no overlay)

- [ ] **Step 9: Commit**

```bash
git add graphql/src/main/resources/META-INF/resources/setup-wizard.js
git commit -m "feat: add cascade intelligence to setup wizard

Browser builds adjacency map from edge metadata, classifies cascade
via BFS walk, shows transient visual states (re-validating, re-checking,
invalidated), and reconciles against server response. Credential POST
now single round trip.

Refs #410"
```

---

## References

- [2026-12-07-setup-wizard-cascade-design.md](../specs/issue-410-setup-wizard-cascade/2026-12-07-setup-wizard-cascade-design.md) — design spec
- [decisions.md](../specs/issue-410-setup-wizard-cascade/decisions.md) — D1–D6
- `graphql/src/main/java/io/casehub/connectors/graphql/dto/SetupStatusResult.java` — response DTO
- `graphql/src/main/java/io/casehub/connectors/graphql/ConnectorLifecycleOperations.java` — setup status builder
- `graphql/src/main/java/io/casehub/connectors/graphql/CredentialFormEndpoint.java:140-210` — credential endpoints
- `graphql/src/main/resources/META-INF/resources/setup-wizard.js` — Lit web component
- `ResolvedGoalGraph`, `GoalEdge`, `ImpactKind` in desiredstate goal-resolver
- `InvalidationEngine`, `InvalidationResult` in desiredstate goal-resolver
- GitHub #410, #281, #282
