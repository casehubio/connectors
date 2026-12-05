# Setup Wizard UX for Dependency Resolution — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use
> subagent-driven-development (recommended) or executing-plans to
> implement this plan task-by-task. Each task follows TDD
> (test-driven-development) and uses ide-tooling for structural
> editing. Steps use checkbox (`- [ ]`) syntax for tracking.

**Focal issue:** #404 — Design setup wizard UX for dependency resolution
**Issue group:** #404

**Goal:** Replace the server-rendered setup wizard with a client-side Lit component that uses accordion ancestry to handle dependency chains at arbitrary depth, composing `pages-goal-progress` for each connector's internal view.

**Architecture:** A new `<setup-dependency-wizard>` Lit component in the connectors graphql module orchestrates accordion expand/collapse across connector dependency chains. It composes `pages-goal-progress` (from `@casehubio/pages-goal-progress`) for each connector's goal sidebar + content. Content sub-components handle each goal type (credential form, candidate list, provider list, status). The backend `connectorSetupStatus()` is extended with recursive dependency resolution and a new JSON endpoint for fetch-based data loading. Credential submission uses async fetch with optimistic status updates.

**Tech Stack:** Lit 3.x, TypeScript, `@casehubio/pages-goal-progress`, `@casehubio/pages-primitives`, esbuild, Java 21/Quarkus (backend endpoint)

## Global Constraints

- Java 21 source (Java 26 JVM), Quarkus 3.32.2
- Lit 3.3.x (match pages-goal-progress dependency)
- Component lives in `graphql` module — domain-specific, not in pages
- No changes to `pages-goal-progress` itself — compose, don't modify
- No changes to goal graph model (GoalRegistry, GoalResolver, goal YAML files)
- esbuild bundle served from `META-INF/resources/` (same pattern as `pages-status-step-list.js`)
- Build with `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn clean install`

---

## Batch 1: Backend — Recursive Dependency Graph Endpoint

### Task 1: Extend SetupStatusResult with dependency tree

**Files:**
- Modify: `graphql/src/main/java/io/casehub/connectors/graphql/dto/SetupStatusResult.java`
- Test: `graphql/src/test/java/io/casehub/connectors/graphql/dto/SetupStatusResultTest.java`

**Interfaces:**
- Produces: `SetupStatusResult.DependencyNode(connectorId: String, reason: String, status: String, goals: List<GoalNode>, activeGoal: ActiveGoalContent, dependencies: List<DependencyNode>)`
- Produces: `SetupStatusResult` gains field `dependencies: List<DependencyNode>`

- [ ] **Step 1: Write test for DependencyNode record and SetupStatusResult with dependencies**

```java
@Test
void dependencyNode_carries_nested_dependencies() {
    var gateway = new SetupStatusResult.DependencyNode(
            "gateway", "api-routing", "UNCONFIGURED",
            List.of(new SetupStatusResult.GoalNode("credentials:gateway", "Credentials", "active", null)),
            null, List.of());
    var numbrrs = new SetupStatusResult.DependencyNode(
            "numbrrs", "sms/receive", "UNCONFIGURED",
            List.of(new SetupStatusResult.GoalNode("credentials:numbrrs", "Credentials", "active", null)),
            null, List.of(gateway));
    var result = new SetupStatusResult("signal", "SETUP_REQUIRED",
            List.of(new SetupStatusResult.GoalNode("capability:signal-number", "Phone number", "blocked", null)),
            null, List.of(numbrrs));

    assertThat(result.dependencies()).hasSize(1);
    assertThat(result.dependencies().getFirst().connectorId()).isEqualTo("numbrrs");
    assertThat(result.dependencies().getFirst().dependencies()).hasSize(1);
    assertThat(result.dependencies().getFirst().dependencies().getFirst().connectorId()).isEqualTo("gateway");
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl graphql -Dtest=SetupStatusResultTest#dependencyNode_carries_nested_dependencies -f /Users/mdproctor/claude/casehub/connectors/pom.xml`
Expected: compilation error — `DependencyNode` does not exist

- [ ] **Step 3: Add DependencyNode record and extend SetupStatusResult**

Add to `SetupStatusResult.java`:

```java
public record DependencyNode(String connectorId, String reason, String status,
                              List<GoalNode> goals, ActiveGoalContent activeGoal,
                              List<DependencyNode> dependencies) {}
```

Extend the `SetupStatusResult` record to add `dependencies` parameter:

```java
public record SetupStatusResult(String connectorId, String status,
                                 List<GoalNode> goals, ActiveGoalContent activeGoal,
                                 List<DependencyNode> dependencies) {
```

Update all existing factory usages — the existing constructor calls pass 4 args; they now need a 5th (`List.of()` for no dependencies).

- [ ] **Step 4: Fix all compilation errors from the new parameter**

Search for all usages of `new SetupStatusResult(` and add `List.of()` as the 5th argument. Update test helpers similarly.

- [ ] **Step 5: Run tests to verify they pass**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl graphql -f /Users/mdproctor/claude/casehub/connectors/pom.xml`
Expected: all tests PASS

- [ ] **Step 6: Commit**

```bash
git add graphql/src/main/java/io/casehub/connectors/graphql/dto/SetupStatusResult.java graphql/src/test/
git commit -m "feat: add DependencyNode to SetupStatusResult for recursive graph (#404)"
```

### Task 2: Recursive dependency resolution in connectorSetupStatus()

**Files:**
- Modify: `graphql/src/main/java/io/casehub/connectors/graphql/ConnectorLifecycleOperations.java:280-440`
- Test: `graphql/src/test/java/io/casehub/connectors/graphql/ConnectorLifecycleOperationsTest.java`

**Interfaces:**
- Consumes: `SetupStatusResult.DependencyNode` from Task 1
- Produces: `connectorSetupStatus(connectorId)` now populates `dependencies` recursively

- [ ] **Step 1: Write test for recursive dependency resolution**

```java
@Test
void connectorSetupStatus_includes_dependency_graph() {
    // Set up: Signal requires sms/receive, Numbrrs provides sms/receive
    // Numbrrs is UNCONFIGURED
    var result = operations.connectorSetupStatus("signal");

    assertThat(result.dependencies()).isNotEmpty();
    var dep = result.dependencies().stream()
                     .filter(d -> d.connectorId().equals("numbrrs"))
                     .findFirst();
    assertThat(dep).isPresent();
    assertThat(dep.get().reason()).contains("sms");
    assertThat(dep.get().goals()).isNotEmpty();
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl graphql -Dtest=ConnectorLifecycleOperationsTest#connectorSetupStatus_includes_dependency_graph -f /Users/mdproctor/claude/casehub/connectors/pom.xml`
Expected: FAIL — dependencies list is empty (`List.of()`)

- [ ] **Step 3: Implement recursive dependency resolution**

Extract the dependency discovery logic from `connectorSetupStatus()` into a helper method that calls itself recursively with a `Set<String> visited` to prevent cycles:

```java
private List<SetupStatusResult.DependencyNode> resolveDependencies(
        String connectorId, Set<String> visited) {
    var deps = new ArrayList<SetupStatusResult.DependencyNode>();
    // For each unsatisfied capability requirement, find providers
    // For each provider, recursively call connectorSetupStatus-like logic
    // to build its GoalNode list and nested dependencies
    // Guard: if provider connectorId is in visited, skip (cycle)
    return deps;
}
```

Call this from `connectorSetupStatus()` and pass the result as the `dependencies` parameter to the `SetupStatusResult` constructor.

- [ ] **Step 4: Run tests to verify they pass**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl graphql -f /Users/mdproctor/claude/casehub/connectors/pom.xml`
Expected: all tests PASS

- [ ] **Step 5: Commit**

```bash
git add graphql/src/main/java/io/casehub/connectors/graphql/ConnectorLifecycleOperations.java graphql/src/test/
git commit -m "feat: recursive dependency resolution in connectorSetupStatus (#404)"
```

### Task 3: JSON endpoint for setup graph

**Files:**
- Modify: `graphql/src/main/java/io/casehub/connectors/graphql/CredentialFormEndpoint.java`
- Test: `graphql/src/test/java/io/casehub/connectors/graphql/CredentialFormEndpointTest.java` (or integration test)

**Interfaces:**
- Consumes: `ConnectorLifecycleOperations.connectorSetupStatus()` with dependencies from Task 2
- Produces: `GET /api/connectors/lifecycle/setup-graph?connector={id}` returning `SetupStatusResult` as JSON

- [ ] **Step 1: Write test for JSON endpoint**

```java
@Test
void setupGraph_returns_json_with_dependencies() {
    // Mock or wire up registry + lifecycle ops
    var response = given()
            .queryParam("connector", "signal")
            .when().get("/api/connectors/lifecycle/setup-graph")
            .then().statusCode(200)
            .contentType(ContentType.JSON)
            .extract().as(SetupStatusResult.class);

    assertThat(response.connectorId()).isEqualTo("signal");
    assertThat(response.goals()).isNotEmpty();
}
```

- [ ] **Step 2: Run test to verify it fails**

Expected: 404 — endpoint does not exist

- [ ] **Step 3: Add JSON endpoint to CredentialFormEndpoint**

```java
@GET
@Path("/setup-graph")
@Produces(MediaType.APPLICATION_JSON)
public Response setupGraph(@QueryParam("connector") String connectorId) {
    if (connectorId == null || connectorId.isBlank()) {
        return Response.status(400).entity(Map.of("error", "Missing connector parameter")).build();
    }
    var registry = registryInstance.isResolvable() ? registryInstance.get() : null;
    if (registry == null) {
        return Response.status(500).entity(Map.of("error", "Connector registry not available")).build();
    }
    if (registry.manifest(connectorId).isEmpty()) {
        return Response.status(404).entity(Map.of("error", "Unknown connector: " + connectorId)).build();
    }
    return Response.ok(lifecycleOps.connectorSetupStatus(connectorId)).build();
}
```

- [ ] **Step 4: Add JSON endpoint for credential submission**

```java
@POST
@Path("/submit-credentials")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public Response submitCredentialsJson(@QueryParam("token") String token,
                                      Map<String, String> values) {
    if (token == null || token.isBlank()) {
        return Response.status(400).entity(Map.of("error", "Missing token")).build();
    }
    var session = formService.session(token);
    if (session.isEmpty()) {
        return Response.status(404).entity(Map.of("error", "Invalid or expired token")).build();
    }
    var stored = formService.submitCredentials(token, values);
    if (!stored) {
        return Response.status(409).entity(Map.of("error", "Already submitted")).build();
    }
    // Return updated status for optimistic update
    var updatedStatus = lifecycleOps.connectorSetupStatus(session.get().connectorId());
    return Response.ok(updatedStatus).build();
}
```

- [ ] **Step 5: Run tests to verify they pass**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl graphql -f /Users/mdproctor/claude/casehub/connectors/pom.xml`
Expected: all tests PASS

- [ ] **Step 6: Commit**

```bash
git add graphql/src/main/java/io/casehub/connectors/graphql/CredentialFormEndpoint.java graphql/src/test/
git commit -m "feat: JSON endpoints for setup graph and credential submission (#404)"
```

---

## Batch 2: Frontend — Accordion Wizard Component

### Task 4: TypeScript types and data model

**Files:**
- Create: `graphql/src/main/webui/src/types.ts`
- Create: `graphql/src/main/webui/src/setup-graph.ts`
- Create: `graphql/src/main/webui/tsconfig.json`
- Create: `graphql/src/main/webui/package.json`
- Test: `graphql/src/main/webui/src/setup-graph.test.ts`

**Interfaces:**
- Produces: `SetupGraph` interface (mirrors `SetupStatusResult` with `DependencyNode`)
- Produces: `fetchSetupGraph(connectorId: string): Promise<SetupGraph>`
- Produces: `submitCredentials(token: string, values: Record<string, string>): Promise<SetupGraph>`

- [ ] **Step 1: Create webui directory structure and package.json**

```bash
mkdir -p /Users/mdproctor/claude/casehub/connectors/graphql/src/main/webui/src
```

Write `package.json`:
```json
{
  "name": "@casehubio/setup-wizard",
  "version": "0.1.0",
  "private": true,
  "type": "module",
  "scripts": {
    "build": "node build.mjs",
    "typecheck": "tsc --noEmit",
    "test": "vitest run"
  },
  "dependencies": {
    "@casehubio/pages-goal-progress": "workspace:^",
    "@casehubio/pages-primitives": "workspace:^",
    "@casehubio/pages-data": "workspace:^",
    "lit": "^3.3.3"
  },
  "devDependencies": {
    "esbuild": "^0.28.1",
    "typescript": "~5.8.0",
    "vitest": "^3.2.1"
  }
}
```

Write `tsconfig.json`:
```json
{
  "compilerOptions": {
    "target": "ES2022",
    "module": "ES2022",
    "moduleResolution": "bundler",
    "strict": true,
    "declaration": true,
    "esModuleInterop": true,
    "experimentalDecorators": true,
    "useDefineForClassFields": false,
    "outDir": "dist",
    "rootDir": "src"
  },
  "include": ["src"]
}
```

- [ ] **Step 2: Write TypeScript types**

Write `src/types.ts`:
```typescript
import type { GoalNode } from '@casehubio/pages-goal-progress';

export interface FormField {
  name: string;
  label: string;
  type: string;
  required: boolean;
  help: string | null;
  placeholder: string | null;
  value: string | null;
}

export interface ProviderOption {
  connectorId: string;
  label: string;
  status: string;
  setupUrl: string;
}

export interface GoalCandidate {
  goalName: string;
  description: string | null;
  available: boolean;
  unmetRequires: string[];
  achieveType: string | null;
  providers: ProviderOption[];
}

export interface ActiveGoalContent {
  id: string;
  type: 'credentials' | 'capability' | 'setup' | 'ready';
  fields: FormField[] | null;
  providers: ProviderOption[] | null;
  candidates: GoalCandidate[] | null;
}

export interface DependencyNode {
  connectorId: string;
  reason: string;
  status: string;
  goals: GoalNode[];
  activeGoal: ActiveGoalContent | null;
  dependencies: DependencyNode[];
}

export interface SetupGraph {
  connectorId: string;
  status: string;
  goals: GoalNode[];
  activeGoal: ActiveGoalContent | null;
  dependencies: DependencyNode[];
}
```

- [ ] **Step 3: Write fetch helper with test**

Write test `src/setup-graph.test.ts`:
```typescript
import { describe, it, expect, vi } from 'vitest';
import { fetchSetupGraph, submitCredentials } from './setup-graph.js';

describe('fetchSetupGraph', () => {
  it('fetches and returns setup graph', async () => {
    const mockGraph = { connectorId: 'signal', status: 'SETUP_REQUIRED', goals: [], activeGoal: null, dependencies: [] };
    globalThis.fetch = vi.fn().mockResolvedValue({ ok: true, json: () => Promise.resolve(mockGraph) });

    const result = await fetchSetupGraph('signal');
    expect(result.connectorId).toBe('signal');
    expect(fetch).toHaveBeenCalledWith('/api/connectors/lifecycle/credential-form/setup-graph?connector=signal');
  });
});
```

Write `src/setup-graph.ts`:
```typescript
import type { SetupGraph } from './types.js';

export async function fetchSetupGraph(connectorId: string): Promise<SetupGraph> {
  const resp = await fetch(`/api/connectors/lifecycle/credential-form/setup-graph?connector=${encodeURIComponent(connectorId)}`);
  if (!resp.ok) throw new Error(`Setup graph fetch failed: ${resp.status}`);
  return resp.json();
}

export async function submitCredentials(token: string, values: Record<string, string>): Promise<SetupGraph> {
  const resp = await fetch(`/api/connectors/lifecycle/credential-form/submit-credentials?token=${encodeURIComponent(token)}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(values),
  });
  if (!resp.ok) throw new Error(`Credential submission failed: ${resp.status}`);
  return resp.json();
}
```

- [ ] **Step 4: Run tests**

Run: `cd /Users/mdproctor/claude/casehub/connectors/graphql/src/main/webui && npx vitest run`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add graphql/src/main/webui/
git commit -m "feat: TypeScript types and fetch helpers for setup graph (#404)"
```

### Task 5: Content sub-components

**Files:**
- Create: `graphql/src/main/webui/src/setup-credential-form.ts`
- Create: `graphql/src/main/webui/src/setup-candidate-list.ts`
- Create: `graphql/src/main/webui/src/setup-status.ts`
- Test: `graphql/src/main/webui/src/setup-credential-form.test.ts`

**Interfaces:**
- Consumes: `FormField`, `GoalCandidate`, `ProviderOption`, `ActiveGoalContent` from Task 4
- Produces: `<setup-credential-form>` element (fires `credential-submit` event with `{token, values}`)
- Produces: `<setup-candidate-list>` element (fires `candidate-select` event with `{goalName, connectorId}`)
- Produces: `<setup-status>` element (renders ready/setup messages)

- [ ] **Step 1: Write test for credential form submission event**

```typescript
import { describe, it, expect } from 'vitest';
import { SetupCredentialForm } from './setup-credential-form.js';

describe('SetupCredentialForm', () => {
  it('is defined as a custom element', () => {
    expect(customElements.get('setup-credential-form')).toBeDefined();
  });
});
```

- [ ] **Step 2: Implement `<setup-credential-form>`**

A Lit element that takes `fields: FormField[]` and `token: string` properties. Renders input fields. On submit, fires a `credential-submit` custom event with `{ token, values: Record<string, string> }`. CSS reuses pages design tokens.

- [ ] **Step 3: Implement `<setup-candidate-list>`**

Takes `candidates: GoalCandidate[]`. Renders each candidate as a card — available candidates have an action (inline form or select button), unavailable candidates show unmet requirements and provider cards. Fires `candidate-select` with `{ goalName, connectorId }` when a provider is selected.

- [ ] **Step 4: Implement `<setup-status>`**

Takes `type: 'setup' | 'ready'` and `message: string`. Renders a status message. Minimal component.

- [ ] **Step 5: Run tests**

Run: `cd /Users/mdproctor/claude/casehub/connectors/graphql/src/main/webui && npx vitest run`
Expected: PASS

- [ ] **Step 6: Commit**

```bash
git add graphql/src/main/webui/src/
git commit -m "feat: content sub-components — credential form, candidate list, status (#404)"
```

### Task 6: Accordion wizard component

**Files:**
- Create: `graphql/src/main/webui/src/setup-dependency-wizard.ts`
- Test: `graphql/src/main/webui/src/setup-dependency-wizard.test.ts`

**Interfaces:**
- Consumes: `SetupGraph`, `DependencyNode` from Task 4
- Consumes: `fetchSetupGraph`, `submitCredentials` from Task 4
- Consumes: `<setup-credential-form>`, `<setup-candidate-list>`, `<setup-status>` from Task 5
- Consumes: `<pages-goal-progress>` from `@casehubio/pages-goal-progress`
- Produces: `<setup-dependency-wizard connector-id="signal">` custom element

- [ ] **Step 1: Write tests for accordion state management**

```typescript
import { describe, it, expect } from 'vitest';
import { SetupDependencyWizard } from './setup-dependency-wizard.js';

describe('SetupDependencyWizard', () => {
  it('is defined as a custom element', () => {
    expect(customElements.get('setup-dependency-wizard')).toBeDefined();
  });
});
```

- [ ] **Step 2: Implement the accordion wizard component**

A Lit element with:
- Property: `connectorId: string` (attribute: `connector-id`)
- State: `graph: SetupGraph | null`, `activeConnectorId: string`, `ancestorStack: string[]`
- `connectedCallback`: calls `fetchSetupGraph(this.connectorId)` and stores result
- `render()`:
  1. For each ancestor in the stack, render a collapsed summary row (connector name, status, dependency badges)
  2. For the active connector, render `<pages-goal-progress>` with the connector's goals and content dispatch
- Content dispatch: switch on `activeGoal.type` → render `<setup-credential-form>`, `<setup-candidate-list>`, or `<setup-status>`
- Event handlers:
  - `credential-submit` → call `submitCredentials()`, update graph optimistically, auto-advance if dependency satisfied
  - `candidate-select` → push current connector to ancestor stack, set selected dependency connector as active
  - Collapsed row click → pop stack back to clicked ancestor, set it as active

- [ ] **Step 3: Write collapsed row rendering**

Each collapsed row shows:
```html
<div class="collapsed-row" @click=${() => this._expandTo(connectorId)}>
  <span class="collapse-icon">▸</span>
  <span class="connector-name">${connectorId}</span>
  <span class="connector-summary">— ${summary}</span>
  <span class="dep-badges">${badges}</span>
</div>
```

Dependency badges: iterate over the connector's `dependencies` list, render each as a small pill with its status (✓ or active indicator).

- [ ] **Step 4: Run tests**

Run: `cd /Users/mdproctor/claude/casehub/connectors/graphql/src/main/webui && npx vitest run`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add graphql/src/main/webui/src/setup-dependency-wizard.*
git commit -m "feat: accordion dependency wizard component (#404)"
```

---

## Batch 3: Wiring — Bundle, Shell Page, Integration

### Task 7: esbuild bundle and shell page

**Files:**
- Create: `graphql/src/main/webui/build.mjs`
- Modify: `graphql/src/main/java/io/casehub/connectors/graphql/CredentialFormEndpoint.java`
- Modify: `graphql/src/main/java/io/casehub/connectors/graphql/CredentialFormService.java`
- Create: `graphql/src/main/resources/META-INF/resources/setup-wizard.js` (build output)

**Interfaces:**
- Consumes: All TS components from Tasks 4-6
- Produces: Bundled JS at `META-INF/resources/setup-wizard.js`
- Produces: Shell page served at `GET /api/connectors/lifecycle/credential-form?connector=X`

- [ ] **Step 1: Write esbuild config**

Write `build.mjs`:
```javascript
import * as esbuild from 'esbuild';

await esbuild.build({
  entryPoints: ['src/setup-dependency-wizard.ts'],
  bundle: true,
  format: 'esm',
  outfile: '../resources/META-INF/resources/setup-wizard.js',
  minify: true,
  sourcemap: false,
  target: 'es2022',
  external: [],
});
```

- [ ] **Step 2: Build the bundle**

Run: `cd /Users/mdproctor/claude/casehub/connectors/graphql/src/main/webui && npm install && node build.mjs`
Expected: `setup-wizard.js` created in `META-INF/resources/`

- [ ] **Step 3: Add shell page method to CredentialFormService**

Add a method that returns a minimal HTML shell:
```java
public String setupWizardShell(String connectorId) {
    return "<!DOCTYPE html><html><head><meta charset=\"utf-8\">"
         + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">"
         + "<title>Setup " + esc(connectorId) + "</title>"
         + "<script type=\"module\" src=\"/setup-wizard.js\"></script>"
         + "<style>body{font-family:system-ui,-apple-system,sans-serif;background:#f5f5f5;padding:2rem;margin:0}"
         + "setup-dependency-wizard{display:block;max-width:680px;margin:0 auto}</style>"
         + "</head><body>"
         + "<setup-dependency-wizard connector-id=\"" + esc(connectorId) + "\"></setup-dependency-wizard>"
         + "</body></html>";
}
```

- [ ] **Step 4: Update CredentialFormEndpoint to serve the shell**

Modify `getForm()`: when no `token` is provided and `connector` is set, serve the new shell page instead of the old StringBuilder HTML. Keep the token-based form flow for backward compatibility during transition.

- [ ] **Step 5: Run full build and verify**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn clean install -f /Users/mdproctor/claude/casehub/connectors/pom.xml`
Expected: BUILD SUCCESS

- [ ] **Step 6: Commit**

```bash
git add graphql/src/main/webui/ graphql/src/main/resources/META-INF/resources/setup-wizard.js graphql/src/main/java/
git commit -m "feat: esbuild bundle and shell page for setup wizard (#404)"
```

### Task 8: Integration test — full setup flow

**Files:**
- Modify: `graphql/src/test/java/io/casehub/connectors/graphql/GoalGraphSetupStatusIntegrationTest.java`

**Interfaces:**
- Consumes: JSON endpoint from Task 3, recursive resolution from Task 2

- [ ] **Step 1: Write integration test for dependency graph endpoint**

```java
@Test
void setupGraph_returns_signal_with_numbrrs_dependency() {
    // Signal requires sms/receive → Numbrrs provides it
    var result = operations.connectorSetupStatus("signal");

    assertThat(result.dependencies()).isNotEmpty();
    var numbrrs = result.dependencies().stream()
                         .filter(d -> d.connectorId().equals("numbrrs"))
                         .findFirst().orElseThrow();
    assertThat(numbrrs.reason()).contains("sms");
    assertThat(numbrrs.goals()).isNotEmpty();
}
```

- [ ] **Step 2: Write integration test for credential submission with optimistic update**

```java
@Test
void submitCredentials_returns_updated_status() {
    // Create session for numbrrs
    var token = formService.createSession("numbrrs", numbrrsManifest);
    // Submit credentials
    formService.submitCredentials(token, Map.of("api-key", "test-key"));
    // Check updated status
    var result = operations.connectorSetupStatus("numbrrs");
    assertThat(result.status()).isEqualTo("READY");
}
```

- [ ] **Step 3: Run integration tests**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl graphql -Dtest=GoalGraphSetupStatusIntegrationTest -f /Users/mdproctor/claude/casehub/connectors/pom.xml`
Expected: PASS

- [ ] **Step 4: Commit**

```bash
git add graphql/src/test/
git commit -m "test: integration tests for dependency graph and credential submission (#404)"
```

---

## References

- [2026-12-05-setup-wizard-ux-dependency-design.md] — design spec this plan implements
- [decisions.md] — 7 design decisions (D1-D7)
- [graphql/src/main/java/io/casehub/connectors/graphql/ConnectorLifecycleOperations.java:280] — existing connectorSetupStatus method
- [graphql/src/main/java/io/casehub/connectors/graphql/CredentialFormEndpoint.java] — existing endpoint (modified)
- [graphql/src/main/java/io/casehub/connectors/graphql/CredentialFormService.java] — current server-rendered approach (replaced)
- [graphql/src/main/java/io/casehub/connectors/graphql/dto/SetupStatusResult.java] — data model (extended)
- [pages-goal-progress/src/pages-goal-progress.ts] — composed Lit component
- [pages-goal-progress/src/types.ts] — GoalNode, GoalStatus interfaces
- [graphql/src/main/resources/META-INF/resources/pages-status-step-list.js] — existing bundle pattern
- [GitHub #404] — focal issue
- [GitHub #403] — prior work: wired connectorSetupStatus to goal graph
- [GitHub #399] — goal-aware setup wizard, sequential step-through
