# HANDOFF — casehub-connectors

## Last Session

**#409 — Setup wizard e2e verification (done).** Walked the Signal setup wizard in a browser. Found and fixed: lazy-fetch for provider drill-down (Twilio showed "Connector not found in graph" because dependencies array was empty when capability was met by another provider), cache-busting for setup-wizard.js (immutable/max-age headers prevented JS updates).

**#411 — Setup wizard UX polish (done).** Fixed: satisfied credentials showing empty "Continue" screen (now shows summary + Change button), added spinner overlay during submissions, added error banner with dismiss on failure, added clear-credentials endpoint so "Change" on credentials actually resets.

**#410 — Goal chain status cascade (filed, blocked on desiredstate#281).** Setup wizard shows "Run setup ✓" when signal-number is blocked. Needs structural vs value dependency edges in the goal framework. Filed desiredstate#281 for incremental goal graph with GOAP-inspired plan repair semantics.

**#412 — Signal zero-config (active, design + plan complete).** Design reviewed (decision review standard + spec review standard, 3 rounds each). 10 decisions captured. Plan written: 4 batches, 6 tasks. Ready for implementation.

## Immediate Next

**Execute the #412 implementation plan.** Start with `work continue`, read `docs/plans/2026-12-07-signal-zero-config.md`. The plan has 4 batches:

1. **Transport Foundation** — SignalMessageParser (extract from WebSocket), SignalTcpTransport (Unix socket JSON-RPC), SignalClient rewrite (HTTP → transport)
2. **Health Check Infrastructure** — HealthDeclaration type field + ConnectivityChecker.checkJsonRpc()
3. **Platform Wiring** — Manifest simplification, platform class rewiring, SignalConnector migration from core to chat-signal, delete SignalWebSocket
4. **Goal YAML + Docs** — Update goal YAMLs for socket transport, ARC42STORIES.MD

**Key design decisions:**
- Unix socket primary, TCP fallback (D2)
- Connector assumes daemon exists, doesn't manage lifecycle (D3 — goal system handles it)
- Single persistent connection for send + receive (D5)
- Transport-agnostic deployment topology (D6)
- JSON-RPC health check, not raw socket probe (D8)
- Filesystem-based attachment resolution (D9)

**Cross-repo dependency:** desiredstate needs `json-rpc` step type extended with `socket` parameter before goal YAMLs can use `socket:` instead of `url:`. File companion issue on casehub-desiredstate if not done.

## Open Issues Filed This Session

| Issue | Repo | Status |
|-------|------|--------|
| #409 | connectors | Done (verification) |
| #410 | connectors | Blocked on desiredstate#281 |
| #411 | connectors | Done (UX polish) |
| #412 | connectors | Active — plan ready, implementation next |
| #281 | desiredstate | Open — incremental goal graph |
