# HANDOFF — casehub-connectors

## Last Session

Two items covered:

**#405 — Frontend rendering tests (done).** Added happy-dom as vitest environment. Wrote 18 rendering tests across 4 components — `setup-credential-form`, `setup-candidate-list`, `setup-status`, `setup-dependency-wizard`. Tests render elements into real DOM, query shadow roots, dispatch user events, verify custom events fire with correct detail shapes and `composed: true`. Total test count: 39 (21 existing + 18 new). Branch: `issue-405-frontend-tests-setup-wizard`.

**#407 — Goal resolution store (brainstormed, moving to slot).** Refined the design: `GoalResolutionStore` SPI belongs in `desiredstate-goal-api`, not connectors — it's a goal framework concern. Scoping (per-user, per-tenant) is orthogonal to the store contract. Filed companion issue `casehubio/casehub-desiredstate#278`. Updated #407 body and bumped scale to M. No implementation code — moving to a slot for cross-repo work.

## Immediate Next Step

#408 — Wizard skips config-resolved fields and checks connectivity (M/Med). Self-contained in connectors.

## Queue

1. ~~#405~~ — Done, waiting to land on `issue-405-frontend-tests-setup-wizard`
2. #407 — Moving to slot (cross-repo: desiredstate + connectors)
3. #408 — Skip config-resolved fields, check connectivity (M/Med) ← next
4. #406 — Build-time validation for goal graph (M/Med)

## Notes for Next Session

- Branch `issue-407-separate-goal-resolution-creds` has #405 test commits stacked + diary entry, but no #407 implementation code.
- The bug in #407 is in `McpServerBeans.java:120-153` — `goalStateEvaluator()` checks `PersistentCredentialFacade` via `field-present` and `credential-check` probes, conflating infra credentials with user intent.
- `casehubio/casehub-desiredstate#278` is the companion issue for the SPI.
- Pre-existing test failures in `integration-tests/SetupChainIntegrationTest` — Signal's manifest no longer has `requires` (moved to goal graph in #402/#403).
- The wizard is at `/api/connectors/lifecycle/credential-form?connector=signal&wizard=true`
