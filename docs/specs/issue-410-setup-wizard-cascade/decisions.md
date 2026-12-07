# Decisions — #410 Setup Wizard Cascade

## D1: Browser edge type granularity

**Choice:** Three visual states mapped to `ImpactKind` — `NONE` (local, no cascade), `CHECK` (optimistic "re-checking"), `DESTRUCTIVE` (immediate "invalidated")
**Alternatives:**
- Collapse to boolean `causesCascade` — simpler but loses the visual distinction between "definitely invalidated" and "maybe invalidated, checking"
- Same as DESTRUCTIVE for CHECK — simpler browser logic but loses the nuanced "re-checking" state that tells the user it might not cascade
**Rationale:** The user sees meaningful visual feedback that reflects the actual certainty level. CHECK edges are genuinely uncertain — the browser should communicate that.
**Trade-offs:** Three visual states instead of two. The browser needs to handle an amber "re-checking" state that resolves to either satisfied or invalidated when the server responds.
**Sources:** `ImpactKind` enum in desiredstate goal-resolver; `GoalEdge.causesCascade()`
**Exploration:** quick
**Status:** captured

## D2: Edge metadata placement in API response

**Choice:** Separate `edges` array in `SetupStatusResult` — list of `{from, to, impact}` alongside `goals`
**Alternatives:**
- Inline on GoalNode (`dependsOn` field per goal) — simpler for linear chains but awkward for fan-out
- Full `ResolvedGoalGraph` — maximum info but couples UI to internal graph model
**Rationale:** Mirrors the graph model cleanly. Goals and edges are separate concerns. Browser builds a local adjacency map from the array.
**Trade-offs:** Browser must build its own adjacency map from the flat edges array. Minor implementation cost.
**Sources:** `ResolvedGoalGraph` in desiredstate; current `SetupStatusResult` in `ConnectorLifecycleOperations.java`
**Exploration:** quick
**Status:** captured

## D3: NONE-edge cascade protocol

**Choice:** Local status update + server confirm — browser optimistically updates downstream goal statuses to "re-validating", submits credential change, uses server response to confirm. Corrective re-fetch only when server disagrees.
**Alternatives:**
- Local update only (lazy server check) — browser and server can silently diverge
- Always re-fetch — simpler but no round-trip reduction
**Rationale:** 1 round trip in the common case. The server response always contains the full settled graph, so the browser can self-correct.
**Trade-offs:** Browser must handle the rare correction case (server disagrees with optimistic update). Requires comparing local prediction with server response.
**Sources:** Current `_loadGraph()` full re-fetch pattern in setup-wizard.js
**Exploration:** quick
**Status:** captured

## D4: Rollback status flow

**Choice:** Synchronous in response — the credential-change POST blocks until rollback + re-plan completes, returns the full updated graph with new statuses
**Alternatives:**
- Async with polling — more responsive for slow rollbacks but adds polling complexity and transient status
- SSE/WebSocket stream — best UX for long rollbacks but significant infrastructure for a once-used wizard
**Rationale:** Rollback is typically fast (one JSON-RPC call or similar). A spinner/overlay during the POST is sufficient. The response includes which goals were invalidated and their new status.
**Trade-offs:** If rollback is slow (>5s), the user sees a spinner with no progress. Acceptable for setup wizard context.
**Sources:** `GoalDefinition.rollback()` in desiredstate; `NodeProvisioner.deprovision()`
**Exploration:** quick
**Status:** captured

## D5: Edge caching strategy

**Choice:** Edges always included in every `SetupStatusResult` response — no separate caching
**Alternatives:**
- Separate `/edges` endpoint with browser-side caching — smaller status responses but adds cache-invalidation question
**Rationale:** Edge types are static per manifest version — small payload overhead. Browser always has consistent edge + status data in one response. No cache invalidation needed.
**Trade-offs:** Slightly larger JSON responses. Negligible for the goal chain size (typically 3-6 goals).
**Sources:** `ConnectorManifest` stability — edges derive from manifest which doesn't change at runtime
**Exploration:** quick
**Status:** captured

## D6: Browser cascade algorithm

**Choice:** Edge-walk cascade — browser walks edges from changed goal via BFS, classifies cascade locally, decides POST type based on worst impact encountered
**Alternatives:**
- Server-classified hint — server tells browser the cascade type, no local graph walk. Simpler but no round-trip savings.
- Two-phase POST — browser always POSTs, server returns affected goals. Simplest but edges are decorative only.
**Rationale:** Browser has genuine graph intelligence. NONE-only cascades get optimistic update (no blocking wait). Mixed cascades (DESTRUCTIVE or CHECK present) block for rollback. Maximum round-trip savings.
**Trade-offs:** Browser needs a small graph library (adjacency map, BFS walk). ~30 lines of JS. The classification logic must stay in sync with the server's cascade rules.
**Sources:** `ResolvedGoalGraph.consumersOf()` in desiredstate
**Exploration:** quick
**Status:** captured
