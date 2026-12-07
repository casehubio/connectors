# HANDOFF — casehub-connectors

## Last Session

**#412 — Signal zero-config (done).** Replaced HTTP/REST transport with Unix socket JSON-RPC. 4 batches implemented: SignalTcpTransport (persistent Unix socket connection), SignalClient rewrite (transport-based), HealthDeclaration JSON-RPC extension, platform wiring (manifest simplified, SignalConnector migrated, SignalWebSocket deleted), goal YAMLs updated. Code review found and fixed: transport disconnect recovery, connect() race condition, health check read timeout. Cross-repo dependency filed: casehubio/casehub-desiredstate#284 for json-rpc step type socket parameter.

**#409 — Setup wizard e2e verification (done).** Lazy-fetch fix for provider drill-down, cache-busting for setup-wizard.js.

**#411 — Setup wizard UX polish (done).** Credentials summary + Change button, spinner overlay, error banner, clear-credentials endpoint.

## Queue State

3 done items waiting to land (#409, #411, #412). Queue is empty after these.

**#410 — Goal chain status cascade** remains blocked on desiredstate#281.

## Open Issues Filed This Session

| Issue | Repo | Status |
|-------|------|--------|
| #284 | casehub-desiredstate | Open — json-rpc step type socket parameter |
