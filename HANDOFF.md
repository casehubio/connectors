# HANDOFF — casehub-connectors

## Last Session

**#406 — Build-time goal graph validation (done).** Added `GoalGraphValidator` with two-tier severity: hard errors (dangling named refs, duplicate goals, cycles) always fail the build; unresolvable capability requirements warn by default, fail in `strict` mode. Wired into `ConnectorLifecycleProcessor` as two new `@BuildStep` methods. 19 tests. Review caught jar: protocol gap in goal discovery — fixed. Diary written.

**Stale issue cleanup.** Closed 7 issues that had landed but were never closed: #398, #382, #348, #347, #338, #212, #208. Epic #324 (MCP server packaging) stays open — substantial work remains.

## Immediate Next

**Verify the setup wizard end-to-end in a browser.** The #408 work (config-resolved fields, connectivity caching, read-only UI) and the backward-chaining goal graph (#403/#404) have never been visually verified. Run the app, open the wizard, walk through the Signal setup chain:

1. Signal connector → goal chain displays
2. SMS capability requirement → backward chains to Numbrrs/Twilio
3. Config-resolved fields (api-url) shown as read-only
4. Connectivity check runs and caches
5. Provider selection works

**Open question:** Signal's `signal-cli-installed` / `signal-cli-running` goals check an HTTP endpoint. Is there a way to distribute or auto-discover signal-cli rather than requiring a manual install? This needs investigation during the verification session.

**After verification:** Set up an email service with one of the SMS providers — test the cross-capability chain (e.g. TrueLayer bank requiring email[receive] for PSD2 consent).
