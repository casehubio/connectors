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

**Choice:** New purpose-built `<pages-setup-wizard>` component (or similar name) rather than extending pages-status-step-list or composing multiple instances.
**Alternatives:**
- Compose multiple pages-status-step-list instances — the component is a flat list with no nesting; composing it for accordion ancestry would fight its API
- Extend pages-status-step-list with tree support — adds complexity to a component that works well for its current purpose
**Rationale:** The accordion ancestry pattern is fundamentally different from a step list. It manages a stack of connector contexts, each with its own goal chain, expand/collapse state, and dependency badge rendering. A new component is the clean boundary.
**Trade-offs:** New component to build and maintain. Must share the pages design token system for visual consistency.
**Sources:** pages-status-step-list.ts (types.ts — StatusStepNode interface), pages-primitives package structure
**Exploration:** quick
**Status:** captured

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
