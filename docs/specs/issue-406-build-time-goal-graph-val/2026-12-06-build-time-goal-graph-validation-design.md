# Build-Time Validation for Goal Graph Dependency Resolution

## Problem

When a goal YAML declares `#@requires(goal-name)` or `#@requires(capability: X)` but the target goal or capability provider is not on the classpath, the broken chain is only visible at runtime — the setup wizard shows a blocked goal with no resolution path. Users have no way to understand what's wrong.

The goal graph is currently assembled and validated entirely at runtime: `McpServerBeans.goalRegistry()` discovers goal YAMLs via classpath scanning, `GoalResolver` detects cycles at planning time, and `InMemoryGoalRegistry` catches duplicates on registration. None of this runs at build time.

## Design

### Two-tier severity model

Validation errors fall into two categories based on whether the problem is structurally broken or just potentially incomplete.

**Hard errors (always fail the build):**

| Check | Rationale |
|-------|-----------|
| Dangling named goal references | `#@requires(signal-cli-running)` is a concrete pointer — if the target goal doesn't exist on the classpath, there is no alternative resolution path. Always broken. |
| Duplicate goal names | Two goal YAMLs declaring `#@goal(sms-receive)`. The runtime already throws on this; build time is better. |
| Cycles in named dependencies | Goal A requires goal B requires goal A. Always wrong. |

**Warnings (default) / errors (strict mode via `casehub.goal-graph.validation=strict`):**

| Check | Rationale |
|-------|-----------|
| Unresolvable capability requirements | `#@requires(capability: sms, sub: receive)` with no provider on the classpath. The goal graph is designed to be extensible — a provider might be intentionally absent in a partial configuration and added later. |

The distinction: named references are concrete pointers — missing target is a bug. Capability requirements are abstract needs — they can be intentionally unmet.

### Implementation location

Extend the existing `ConnectorLifecycleProcessor` in the `connector-lifecycle` deployment module. This module already discovers connector manifests at build time via `ManifestBuildItem` and runs `@BuildStep` methods during Quarkus augmentation with the full application classpath available.

### New build items and steps

**`GoalBuildItem`** — a `SimpleBuildItem` holding `List<GoalDefinition>` discovered from `META-INF/desiredstate/goals/*.yaml` at build time.

**`discoverGoals()` `@BuildStep`** — mirrors the runtime classpath scanning in `McpServerBeans.goalRegistry()` but runs during Quarkus augmentation. Uses `GoalYamlParser` from `casehub-desiredstate-goal-yaml` to parse each discovered YAML. Produces `GoalBuildItem`.

**`validateGoalGraph(ManifestBuildItem, GoalBuildItem)` `@BuildStep`** — consumes both build items, performs all validation checks, and either fails the build or logs warnings via Quarkus's build-time logging.

### Validation logic

The validation step builds two indexes from the inputs:

1. **Provided capabilities** — union of all manifest `provides` declarations (`CapabilityDeclaration`) and all goal `#@provides` annotations
2. **Known goal names** — set of all goal names from `GoalBuildItem`

Then runs checks in order:

1. **Duplicate goal names** — scan for collisions in the known goal names set. Report both source files.

2. **Dangling named goal references** — for each `GoalRequirement.Named(goalName)` across all goals, verify `goalName` exists in the known goal names set.

3. **Cycles in named dependencies** — build a directed graph of `Named` requirements only, run a topological sort (Kahn's algorithm or DFS-based). Report the cycle path.

4. **Unresolvable capability requirements** — for each `GoalRequirement.Capability(name, sub)` across all goals, and each `RequirementDeclaration(capability, sub)` across all manifests, check that at least one entry in the provided capabilities index matches. Matching rule (from `DependencyResolver.matches()`): unqualified provider (empty sub) satisfies any qualified requirement; qualified provider must contain all required sub-capabilities.

### Reporting format

```
BUILD FAILURE: Goal graph validation failed
  ERROR: Goal 'signal-registered' requires goal 'signal-cli-running' which is not on the classpath
  ERROR: Duplicate goal name 'sms-receive' found in chat-signal and mobile-twilio

WARN: Goal 'signal-phone-from-provider' requires capability 'sms[receive]' but no provider found on classpath
WARN: Connector 'truelayer' requires capability 'email[receive]' but no provider found on classpath
```

### Configuration

| Property | Default | Effect |
|----------|---------|--------|
| `casehub.goal-graph.validation` | `warn` | Capability requirement misses are warnings |
| `casehub.goal-graph.validation` | `strict` | Capability requirement misses fail the build |
| `casehub.goal-graph.validation` | `off` | Skip all validation |

Hard errors (duplicates, dangling refs, cycles) always fail regardless of this setting.

### New dependency

The `connector-lifecycle` deployment module POM adds:

```xml
<dependency>
    <groupId>io.casehub</groupId>
    <artifactId>casehub-desiredstate-goal-yaml</artifactId>
</dependency>
```

This provides `GoalYamlParser`, `GoalDefinition`, `GoalRequirement`, and `GoalParseResult`.

### Testing

Unit tests in `connector-lifecycle` using synthetic goal YAMLs and manifests in test resources:

| Test case | Input | Expected |
|-----------|-------|----------|
| Valid graph | All named refs resolved, all capabilities provided | No errors, no warnings |
| Dangling named ref | Goal requires non-existent goal | Build failure |
| Duplicate goal name | Two goals with same name | Build failure |
| Cycle detection | A→B→A | Build failure with cycle path |
| Missing capability provider | Goal requires capability with no provider | Warning logged |
| Missing capability + strict mode | Same, with `validation=strict` | Build failure |
| Sub-capability matching | `sms` provider satisfies `sms[receive]` requirement | No warning |
| Cross-source resolution | Goal `#@provides(X)` satisfies manifest `requires: capability: X` | No warning |

## References

- `connector-lifecycle/src/main/java/.../deployment/ConnectorLifecycleProcessor.java` — existing build-time processor
- `connector-lifecycle/src/main/java/.../deployment/ManifestBuildItem.java` — existing manifest build item
- `connectors-api/src/main/java/.../ConnectorManifest.java` — `CapabilityDeclaration`, `RequirementDeclaration`
- `connectors-api/src/main/java/.../DependencyResolver.java` — runtime capability matching logic
- `mcp-server-connectors/src/main/java/.../McpServerBeans.java:82-115` — runtime goal discovery to replicate
- `docs/specs/issue-365-manifest-requires/` — manifest requires/provides design (#365)
- casehubio/connectors#404 — setup wizard UX that surfaced the problem
- casehubio/connectors#406 — this issue
