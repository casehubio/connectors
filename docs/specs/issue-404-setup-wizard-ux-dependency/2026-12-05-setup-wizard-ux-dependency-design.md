# Setup Wizard UX for Dependency Resolution

## Context

Issue #403 wired `connectorSetupStatus()` to the goal graph with resolution candidates. The backend works — backward chaining discovers capabilities, resolves providers, and interactive forms submit and redirect with `returnTo`. But the UI composition is poor: when Signal setup drills into Numbrrs configuration (a dependency), the page shows three disconnected elements — a horizontal step list, a vertical sidebar for Numbrrs's goals, and a card with "required by signal setup" text. No visual cohesion. The user loses context about where they are in the parent setup flow.

This design replaces the current server-rendered HTML (`CredentialFormService` StringBuilder) with a client-side Lit component that handles dependency chains at arbitrary depth with clear navigation.

## Design Principles

Three things must be visible at all times without interaction:
1. **Position** — where the user is in the overall dependency chain
2. **Reason** — why they're configuring this particular connector
3. **Return path** — how to get back to where they came from

The design shows **depth without breadth**: the full chain of *what* was configured is always visible, but *how* each connector was configured is only revealed when expanded.

## Navigation Pattern: Accordion Ancestry

The setup wizard renders as a vertical stack of connector cards. Only the active connector is expanded (showing its goal sidebar and content). All ancestors in the dependency chain appear above as collapsed summary rows with dependency badge indicators.

### Collapsed Row

A collapsed connector row shows:
- Connector name
- Status indicator (in progress, waiting, configured)
- Dependency badges — compact pills showing what this connector depends on, with their satisfaction status (e.g., `Numbrrs ✓ → Gateway`)

Collapsed rows are clickable — clicking any ancestor expands it and collapses everything below.

### Expanded Node

The expanded connector uses `pages-goal-progress` — the existing Lit component from `@casehubio/pages-goal-progress` — which provides:
- Vertical sidebar with `pages-status-step-list` showing the goal chain
- Content slot for the active goal's content (forms, candidate cards, provider lists)
- GoalNode interface matching the backend `SetupStatusResult.GoalNode`
- Auto-selection of the first active goal

### State Transitions

1. **Initial state:** Root connector (e.g., Signal) is expanded. No ancestors.
2. **User makes a choice** that requires a dependency (e.g., "From SMS provider" → picks Numbrrs): Signal collapses to a summary row. Numbrrs expands below it.
3. **Deeper dependency:** If Numbrrs itself needs Gateway, Numbrrs collapses. Gateway expands. Signal and Numbrrs are both collapsed above with their dependency badges visible.
4. **Dependency satisfied:** When a credential form is submitted successfully, the response includes updated status. If the dependency is now met, the accordion auto-advances — the satisfied connector collapses and its parent re-expands at the next unsatisfied step.
5. **Manual navigation:** Clicking any collapsed ancestor row expands it, collapsing everything below. The user can review completed steps or change earlier decisions.

### Depth Scaling

At depth N, there are N-1 collapsed rows above the active content. Each row is compact (~40px). At depth 4, that's ~120px of ancestor context — well within reasonable page space. The pattern degrades gracefully at depth 5+ (more scrolling to reach the active content) but this is a theoretical concern — real connector chains are typically 2-3 levels deep.

## Component Architecture

### Accordion Controller: `<setup-dependency-wizard>`

New Lit component that orchestrates the accordion pattern. Lives in the connectors `graphql` module (domain-specific to connector setup, not in the domain-agnostic pages library).

Responsibilities:
- Manages a stack of connector contexts
- Renders collapsed summary rows for ancestor connectors
- Renders the active connector's `pages-goal-progress` with content
- Handles expand/collapse transitions
- Coordinates credential submission and status refresh

Properties:
- `graph: SetupGraph` — the full resolved dependency graph (from D5)
- `active-connector: string` — which connector is currently expanded

### Composed Component: `pages-goal-progress`

Existing component, used as-is. One instance per connector in the chain, but only the expanded instance renders its sidebar + content slot. Collapsed instances are hidden; the accordion controller renders their summary row directly.

### Content Sub-Components

Each goal content type is a separate Lit element:
- `<setup-credential-form>` — form fields with validation and async submission
- `<setup-candidate-list>` — resolution candidate cards (manual entry, from-provider)
- `<setup-provider-list>` — provider selection cards (Numbrrs, Twilio)
- `<setup-status>` — ready/setup status message

Content dispatch: the accordion controller switches on `ActiveGoalContent.type` to render the correct sub-component in the `pages-goal-progress` content slot.

## Data Flow

### Endpoint: Extend `connectorSetupStatus()`

The existing `connectorSetupStatus(connectorId)` returns a flat goal chain for one connector. Extend it to include nested dependency status recursively:

```
connectorSetupStatus("signal") → {
  connectorId: "signal",
  status: "IN_PROGRESS",
  goals: [...],
  activeGoal: {...},
  dependencies: [
    {
      connectorId: "numbrrs",
      reason: "sms/receive",
      status: "UNCONFIGURED",
      goals: [...],
      activeGoal: {...},
      dependencies: [
        {
          connectorId: "gateway",
          reason: "api-routing",
          status: "UNCONFIGURED",
          goals: [...],
          activeGoal: {...},
          dependencies: []
        }
      ]
    },
    {
      connectorId: "twilio",
      reason: "sms/receive",
      status: "UNCONFIGURED",
      ...
    }
  ]
}
```

The response is a tree rooted at the requested connector. Each node includes its own goal chain + nested dependencies. The client walks this tree to build the accordion. Guard against cycles with a visited set during recursive resolution.

### Credential Submission: Async Fetch + Optimistic Update

Credential forms submit via `fetch()` POST (not form POST with redirect). The response returns the updated `SetupStatusResult` for the submitted connector. The client updates its local graph state:
- Submitted connector's goal chain status updates
- Parent's dependency badge updates
- If the dependency is now satisfied, the accordion auto-advances to the parent

No full graph re-fetch needed for synchronous operations (credential save is instant). For async setup steps (playbook execution), the component can poll or listen for SSE updates — but that's out of scope for this issue.

### Shell Page

The server delivers a minimal HTML shell:
- `<meta>` tags, viewport
- `<script type="module">` loading the bundled component
- `<setup-dependency-wizard connector-id="signal">` with the root connector ID
- The component fetches its own data on mount

This replaces `CredentialFormService.generateFormHtml()`. The endpoint at `/api/connectors/lifecycle/credential-form` serves the shell page. The existing `pages-status-step-list.js` bundle is extended (or a new bundle is built via esbuild) to include the new components.

## Error States

The backend `GoalStatus` type should include `error` alongside `satisfied | active | pending | blocked`. This distinguishes "not configured" (blocked — go configure it) from "configured but broken" (error — investigate). The `pages-goal-progress` component already maps status to variant; `error` maps to `danger`.

## What This Does Not Do

- No new visual progress bar — the segmented bar treatment (C) was explored but loses nesting information at depth. The accordion pattern prioritises context over aesthetics.
- No tree visualisation — #399 established that the goal graph should present as a linear sequence per connector, not a tree.
- No SPA router — the accordion is a single-page component, not a full application. URL changes are limited to hash fragments for deep-linking.
- No changes to the goal graph model — the backend `GoalRegistry`, `GoalResolver`, and goal YAML files are unchanged. Only the presentation layer changes.
- No changes to `pages-goal-progress` itself — the existing component is composed, not modified.

## Testing

- Unit tests for the accordion controller: expand/collapse state management, dependency badge rendering, auto-advance on satisfaction
- Unit tests for each content sub-component: form submission, candidate selection, provider card rendering
- Integration test: full setup flow — Signal → Numbrrs → credential submit → auto-advance back to Signal
- Playwright e2e: live app verification of the visual composition

## References

- `pages-goal-progress/src/pages-goal-progress.ts` — existing Lit component for goal sidebar + content
- `pages-goal-progress/src/types.ts` — GoalNode interface, GoalStatus type
- `graphql/src/main/java/io/casehub/connectors/graphql/CredentialFormService.java` — current server-rendered approach (replaced)
- `graphql/src/main/java/io/casehub/connectors/graphql/dto/SetupStatusResult.java` — data model
- `graphql/src/main/java/io/casehub/connectors/graphql/ConnectorLifecycleOperations.java` — setup status endpoint
- casehubio/connectors#399 — goal-aware setup wizard, sequential step-through
- casehubio/connectors#403 — wired connectorSetupStatus to goal graph
- PatternFly wizard design guidelines — sub-step collapse/expand, progressive wizards
- NNG wizard definition — perceived linearity despite branching logic
- `docs/blog/2026-12-05-mp01-backward-chaining-meets-the-browser.md` — session diary documenting the UX problem
