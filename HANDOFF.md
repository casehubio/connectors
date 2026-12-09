# HANDOFF — casehub-connectors

## Last Session (2026-12-08/09)

**#428 — Goal graph API for external UI (landed).** Evolved `connectorSetupStatus` to expose the real goal dependency graph from `GoalPlanner` instead of a synthetic linear chain. `GoalNode` enriched with provides/requires/achieveSteps, `SetupEdge` changed to type/label model, `GoalPlanner` injected into `ConnectorLifecycleOperations` with fallback when unavailable. TypeScript types and `setup-dependency-wizard` updated for new edge model.

**#427 — Setup wizard UI step rendering (landed).** `WizardStep` enriched with `uiParams` (filtered per step type). 5 Lit web components created (`setup-step-prompt`, `setup-step-wait`, `setup-step-picker`, `setup-step-intervention`, `setup-step-auto`) with `setup-step-renderer` dispatcher. Wired into dependency wizard's setup case with step progress dots.

**Review follow-ups filed:** #430 (picker receives no options for select-number), #431 (wait step has no completion mechanism).

## Queue State

Queue is on main. Next item: **#429 — Document stepIndex contract for resume callers** (XS/Low). Run `work continue` to start it.

Remaining after #429: nothing in the current queue.

## Known Issues

- Two pre-existing test failures: `GoalGraphValidationStrictModeTest`, `SetupChainIT` (CalendarInfo `name` field). Skip with `-Dtest='!GoalGraphValidationStrictModeTest,!SetupChainIT'`.
- `variables` field on `SetupStatusResult` is always null — intentionally deferred.
