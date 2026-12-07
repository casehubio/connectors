# Decisions — #412 Signal Zero-Config

## D1: Scope

**Choice:** Full production — per-user config dirs, process management, registration chain
**Alternatives:**
- Dev-only — simpler but requires rewrite for production
- Dev + production foundation — middle ground but still defers multi-tenant
**Rationale:** Signal is the only connector needing process management; do it properly once
**Trade-offs:** Larger initial scope
**Sources:** Connector manifest survey, #390 design
**Exploration:** quick
**Status:** captured

## D2: Transport

**Choice:** Native TCP JSON-RPC only — drop REST intermediary (signal-cli-rest-api)
**Alternatives:**
- Support both HTTP and TCP — more code, two transport paths
- Unix socket only — most secure but harder to test remotely
**Rationale:** signal-cli daemon natively speaks JSON-RPC over TCP; the REST bridge is unnecessary indirection
**Trade-offs:** Breaks compatibility with existing signal-cli-rest-api deployments
**Sources:** signal-cli documentation, SignalClient.java current implementation
**Exploration:** quick
**Status:** captured

## D3: Process lifecycle

**Choice:** Connector-managed — Signal module starts/stops signal-cli itself
**Alternatives:**
- Platform SPI — cleaner separation but premature (only one consumer)
- External (systemd/launchd) — simpler code but worse dev experience
**Rationale:** Survey of all connectors shows Signal is the only one needing process management; no other consumer for a platform SPI
**Trade-offs:** If a second connector needs process management, extract to SPI then
**Depends on:** D1 (full production scope)
**Sources:** Connector manifest survey (16 connectors, all others API-only)
**Exploration:** quick
**Status:** captured

## D4: Auto-install

**Choice:** Auto-install button + manual command — user chooses
**Alternatives:**
- Detect + instruct only — safer but more friction
- Require pre-installed — worst dev experience
**Rationale:** Offer both paths; power users paste the command, others click the button
**Trade-offs:** Runs shell commands from server-side (brew install)
**Depends on:** D1 (full production scope)
**Sources:** brew info signal-cli (v0.14.10 available)
**Exploration:** quick
**Status:** captured

## D5: Inbound messages

**Choice:** Single persistent TCP connection for both send and receive
**Alternatives:**
- Separate connections — isolates concerns but more complex
**Rationale:** signal-cli native TCP pushes inbound as JSON-RPC notifications on the same connection; no need for SignalWebSocket
**Trade-offs:** Connection failure disrupts both send and receive simultaneously
**Depends on:** D2 (native TCP)
**Sources:** signal-cli daemon --tcp documentation
**Exploration:** quick
**Status:** captured

## D6: Multi-account architecture

**Choice:** Single daemon, multi-account, per-user config dirs (Approach C)
**Alternatives:**
- Per-user process (Approach A) — process-level isolation but complex port allocation
- Single daemon shared config (Approach B) — simpler but no isolation
**Rationale:** signal-cli supports multi-account natively via `account` param; per-user config dirs provide key isolation without container overhead
**Trade-offs:** No process-level isolation between users; single process crash affects all users
**Depends on:** D3 (connector-managed lifecycle)
**Sources:** #390 design (per-user config dirs), #391 conclusion (signal-cli is trusted code)
**Exploration:** quick
**Status:** captured
