## D1: Navigation pattern for dependency chains

**Choice:** Accordion ancestry with graph indicators — collapsible connector cards stacked vertically, only the active node expanded. Collapsed rows show dependency sub-graph as compact badges (depth without breadth). Click any ancestor to expand it and collapse descendants.
**Alternatives:**
- Breadcrumb stack + flat wizard — clean but loses nesting info at depth 3+, each connector as a separate page
- Stacked card slide/push (SPA) — visual continuity via animation but complex SPA state management, poor for agents (no distinct URL per step)
- Hub-and-spoke with status cards — polished version of current UI but doesn't fundamentally solve the composition problem
- Flat segmented progress bar — attractive but completely loses nesting information at depth
**Rationale:** The accordion pattern shows the full chain of *what* was configured (depth) at all times, while hiding *how* each was configured (breadth) until expanded. Scales to arbitrary depth naturally — each additional level is just another collapsed row. The dependency badge trail on collapsed rows preserves graph shape awareness without overwhelming the user.
**Trade-offs:** More complex component than a flat bar. Collapsed rows take vertical space — at depth 5+ the stack of ancestors pushes the active content down. No visual progress bar aesthetic (we lose treatment C's clean look).
**Sources:** PatternFly wizard sub-steps (collapse on completion, expand on arrival), iOS drill-down navigation, casehubio/connectors#399 (linear step-through, not tree), NNG (perceived linearity)
**Exploration:** deep-analysis
**Status:** captured

## D2: Rendering architecture

**Choice:** Client-side Lit web component that fetches setup status via API. Server delivers shell page + component bundle.
**Alternatives:**
- Server-rendered HTML (StringBuilder) — current approach, simpler but can't handle dynamic expand/collapse or in-page state
- Hybrid (server renders initial state, client hydrates) — complexity of both worlds
**Rationale:** The accordion interaction (expand/collapse, re-fetch on dependency satisfaction, navigate between levels) requires client-side state. A Lit component is consistent with the pages library. The server already serves the pages-status-step-list.js bundle — same pattern.
**Trade-offs:** Requires a new API endpoint for setup status data (or reusing connectorSetupStatus via fetch). The CredentialFormService StringBuilder approach is replaced, not augmented.
**Sources:** pages-status-step-list.ts (existing Lit component pattern), CredentialFormService.java (current approach being replaced)
**Exploration:** quick
**Status:** captured

## D3: Component scope — new component allowed

**Choice:** Compose `pages-goal-progress` instances — one per connector in the dependency chain — with a new accordion controller managing expand/collapse and dependency badge rendering. The new code is the orchestration layer only; `pages-goal-progress` handles each connector's internal sidebar + content slot.
**Alternatives:**
- New purpose-built component from scratch — duplicates sidebar rendering, goal-to-step mapping, and event handling that `pages-goal-progress` already provides
- Extend `pages-goal-progress` with built-in accordion nesting — overloads a component that works well for single-connector progress display
- Compose multiple pages-status-step-list instances — too low-level; misses goal semantics already in pages-goal-progress
**Rationale:** `pages-goal-progress` already provides the sidebar + content slot layout with GoalNode interface matching the backend SetupStatusResult.GoalNode. It maps goal status to step variants, emits goal:selected events, and auto-selects the active goal. The accordion ancestry (D1) adds the cross-connector nesting — a separate concern that belongs in a separate orchestration component.
**Trade-offs:** The accordion controller needs to coordinate expand/collapse across multiple `pages-goal-progress` instances. Only the expanded instance renders its sidebar; collapsed instances show only the summary row with dependency badges. This is a different render mode than `pages-goal-progress` currently supports — may need a collapsed/summary render prop or CSS-based hiding.
**Sources:** pages-goal-progress/src/pages-goal-progress.ts, pages-goal-progress/src/types.ts (GoalNode, GoalStatus), decision review R1-03/R1-05/R1-08
**Exploration:** quick
**Status:** revised

## D4: Content rendering — pluggable sub-components

**Choice:** Wizard component handles accordion/navigation only. Each goal content type is a separate Lit element rendered via render callback or slot: `<setup-credential-form>`, `<setup-candidate-list>`, `<setup-provider-list>`, `<setup-status>`.
**Alternatives:**
- All-in-one component — single component handles all goal types internally. Simpler API but monolithic, harder to test/reuse individual goal renderers
**Rationale:** The goal types are independent rendering concerns. A credential form has form state, validation, submission. A candidate list has selection state. Keeping them separate makes each testable and reusable. The wizard orchestrates; the sub-components render.
**Trade-offs:** More files, more component registrations. The wizard needs a content dispatch mechanism (switch on goal type → render correct sub-component).
**Sources:** CredentialFormService.java (renderCredentialsForm, renderResolutionCandidates, renderCapabilityProviders — already separate methods), SetupStatusResult.ActiveGoalContent type discriminator
**Exploration:** quick
**Depends on:** D3 (new component scope)
**Status:** captured

## D5: Data flow — single graph endpoint

**Choice:** New API endpoint that returns the full resolved dependency graph from the root connector down. One fetch gets the complete tree. Component walks it to render collapsed badges and expanded content.
**Alternatives:**
- Lazy per-connector fetch — lighter initial payload but more HTTP calls and latency on expand/collapse, can't render dependency badges without fetching children
- Eager fetch, lazy expand — full graph upfront with lazy rendering. Same data flow but deferred DOM creation. Good optimisation but architecturally the same as single graph endpoint.
**Rationale:** The accordion pattern needs graph-wide awareness to render collapsed dependency badges on ancestor rows. Without the full tree, a collapsed row for Signal can't show "Numbrrs ✓ → Gateway" because it hasn't fetched Numbrrs' or Gateway's status yet. One fetch, full picture.
**Trade-offs:** Larger initial payload for deep chains. The existing connectorSetupStatus() returns a flat chain for one connector — the new endpoint wraps it recursively. Must handle cycles (the goal graph is a DAG, but the endpoint should guard against misconfiguration).
**Sources:** ConnectorLifecycleOperations.connectorSetupStatus(), GoalRegistry.resolutionCandidates(), SetupStatusResult
**Exploration:** quick
**Depends on:** D2 (Lit component), D1 (accordion needs full graph)
**Status:** captured

## D6: State management — in-page SPA, not HTTP redirects

**Choice:** All connector setups coexist in the same DOM. Form state for the parent connector persists while the user configures a dependency. Credential submission is an async fetch (not a form POST with redirect). The accordion controller manages which connector's content is visible.
**Alternatives:**
- HTTP redirect model (current) — each connector setup is a separate page load with server-side FormSession. returnTo parameter drives redirect on submit. Simple but destroys parent context on navigation.
- Modal sub-wizard — dependency setup opens in a modal overlay, parent stays visible underneath. Works at depth 2 but modals-in-modals at depth 3+ is bad UX.
**Rationale:** The accordion ancestry pattern (D1) requires the parent and child to coexist in the DOM — collapsing Signal and expanding Numbrrs is an in-page transition, not a navigation. This eliminates the returnTo redirect model. Credential submission becomes a fetch POST that returns updated status, allowing the accordion to re-evaluate and potentially auto-advance to the next step.
**Trade-offs:** CredentialFormEndpoint's POST+redirect flow is replaced. FormSession server-side state may still be needed for CSRF/token validation, but the page lifecycle changes from multi-page to single-page. The existing endpoint can serve the shell page; subsequent interaction is client-side.
**Sources:** CredentialFormEndpoint.java (current POST+redirect), CredentialFormService.FormSession, decision review R1-16
**Exploration:** quick
**Depends on:** D1 (accordion), D2 (Lit component)
**Status:** captured

## D7: Refresh strategy — optimistic update after submission

**Choice:** Credential submission returns the updated SetupStatusResult for the submitted connector. The client updates its local graph state optimistically — the submitted connector's status changes, its parent's dependency badge updates, and the accordion auto-advances to the next unsatisfied step if the dependency is now met.
**Alternatives:**
- Full graph re-fetch after each submission — simple but discards in-progress form state in other panels and adds latency
- SSE push — pages has SSEManager infrastructure, but adds server-side complexity for a synchronous operation (credential save is instant, not async)
- Manual refresh — user clicks "check status" after configuring a dependency. Poor UX for a known-synchronous operation.
**Rationale:** Credential save is synchronous — the server knows immediately whether the dependency is now satisfied. Returning the updated status in the submission response eliminates a round-trip and lets the UI update instantly. No need for push infrastructure when the trigger is a user action with a known response.
**Trade-offs:** If a dependency has side effects (e.g., a setup playbook runs async after credential save), the optimistic update may show "satisfied" before the playbook completes. For async setup steps, a polling or SSE fallback may be needed — but that's a separate concern from the synchronous credential save path.
**Sources:** CredentialFormService.submitCredentials(), CredentialStored CDI event, SetupAutoTrigger, decision review R1-17
**Exploration:** quick
**Depends on:** D5 (data flow), D6 (in-page SPA)
**Status:** captured
