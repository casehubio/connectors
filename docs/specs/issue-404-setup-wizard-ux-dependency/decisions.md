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
