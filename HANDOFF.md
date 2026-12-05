# HANDOFF — casehub-connectors

## Last Session

Implemented the setup wizard (#404) — 8 TDD tasks across 3 batches (backend recursive dependency graph, frontend Lit components, wiring). Ran work-end which landed #403 and #404 to main. Then extensive manual testing with the running Quarkus MCP server surfaced and fixed multiple issues directly on main:

- JSON serialization (records need explicit ObjectMapper without quarkus-rest-jackson)
- GoalStateEvaluator wired to ConnectorRegistry AND satisfied-when probes (field-present, credential-check)
- Credential form tree-shaking fix (side-effect import for custom element registration)
- Manual entry inline form with stopPropagation
- READY provider pills clickable with "— Use" action and provider-ready event
- select-number candidates expandable (removed prompt-field gate)
- Backward goal navigation with satisfied summary + Change button
- DELETE credential endpoint (POST /delete-credential) for Change flow
- 21 vitest state machine tests covering the full wizard lifecycle

Design insights from manual testing captured in issues:
- #407 — Separate goal resolution from credential storage (user-scoped intent vs infrastructure credentials)
- #408 — Wizard should skip config-resolved fields and check connectivity
- #406 — Build-time validation for goal graph dependency resolution

## Immediate Next Step

#405 is active — deeper frontend component tests. The 21 state machine tests exist but are unit-level (calling methods directly). Need Playwright E2E tests or happy-dom rendering tests that catch shadow DOM event propagation issues the unit tests missed.

## Queue

1. #405 — Deeper frontend tests (S/Med) ← active
2. #407 — Goal resolution store — user-scoped setup intent (M/Med)
3. #408 — Skip config-resolved fields, check connectivity (M/Med)
4. #406 — Build-time validation for goal graph (M/Med)

## Notes for Next Session

- Post-landing fixes are on main, not a feature branch. The MCP server at port 8089 may still be running — kill before starting.
- Pre-existing test failures in `integration-tests/SetupChainIntegrationTest` — Signal's manifest no longer has `requires` (moved to goal graph in #402/#403).
- The `PersistentCredentialFacade` persists to a YAML file. Test credentials from this session may persist — use `POST /delete-credential` to reset.
- The wizard is at `/api/connectors/lifecycle/credential-form?connector=signal&wizard=true`
- Numbrrs shows as READY from persisted test credentials — this is the accidental caching that #407 addresses.
- `via:numbrrs` placeholder stored when user clicks "Use Numbrrs" — real provider number resolution not yet implemented.
