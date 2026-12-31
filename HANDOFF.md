# HANDOFF — casehub-connectors

## Last Session

Completed #485 (DAG-scoped admin UI) and #487 (re-editable resolved credentials). Two branches landed on main.

**#485 scope:** Replaced hardcoded admin/credentials view toggle with infrastructure/integrations pages driven by `platform` field. `discoverProviders()` broadened from root-provider heuristic to `platform == null || has provider markers`. Dual-role connectors (numbrrs, twilio) show on both pages. `fixture.js` renamed view modes, filtered `buildProviderRows()` by platform.

**#487 scope:** Cross-repo fix (connectors + pages). API: `FormField` gains `providerOptions` for `via:` resolved credentials. Pages: `setup-wizard.ts` fixed `_handleChangeGoal` to use `editableFields` lookup instead of brittle heuristic. Fixture: added `setup.credential-delete` event handler. Flow: click satisfied wizard step → Edit → delete credential → reload → provider selection reopens.

## Immediate Next Step

Queue is fully drained — no remaining items.

## References

- `docs/specs/issue-485-dag-scoped-admin-ui/2026-12-31-dag-scoped-admin-ui-design.md`
- `docs/blog/2026-12-31-mdp05-scoped-pages.md`
- Pages repo commit `1a324029` on main — wizard field lookup fix
