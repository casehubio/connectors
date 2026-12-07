# Decisions — #412 Signal Zero-Config

## D1: Scope

**Choice:** Transport modernization — Unix socket JSON-RPC transport, manifest simplification (remove `api-url`), registration flow
**Alternatives:**
- Full production including process management and auto-install (original) — conflated connector and goal system responsibilities
- Dev-only — simpler but requires rewrite for production
- Dev + production foundation — middle ground but still defers multi-tenant
**Rationale:** Process management (D3) and auto-install (D4) are goal system concerns, not connector concerns. The connector's scope is transport, manifest, and registration — the smallest meaningful unit that can't be phased further. Per-user config dirs and daemon topology are goal system infrastructure (D6).
**Trade-offs:** Narrower connector scope means more reliance on goal system maturity
**Sources:** Connector manifest survey, #390 design, #412 issue
**Exploration:** quick
**Status:** revised — scope narrowed after D3/D4/D6 revisions delegated lifecycle and installation to goal system (R1-06)

## D2: Transport

**Choice:** Unix socket JSON-RPC — `signal-cli daemon --socket <path>`; TCP JSON-RPC available as configuration override for environments without Unix socket support
**Alternatives:**
- TCP JSON-RPC only (original) — works everywhere but exposes a network port; port allocation complexity for multi-user deployments
- Support both HTTP and TCP — more code, two transport paths
- Keep REST intermediary (signal-cli-rest-api) — unnecessary indirection, extra SPOF
**Rationale:** Unix sockets provide filesystem-level security (permissions = authentication, no network exposure), eliminate port allocation (which unblocks per-user processes in D6), and follow the original #390 design direction (`--socket /tmp/signal-alice.sock`). Java 21 has native support via `UnixDomainSocketAddress` and `SocketChannel.open(StandardProtocolFamily.UNIX)`. The "harder to test remotely" dismissal was invalid — this is a local daemon; if remote communication were needed, TCP alone wouldn't suffice (you'd need TLS, authentication, etc.). TCP retained as a configuration fallback, not the default.
**Trade-offs:** Breaks compatibility with existing signal-cli-rest-api deployments. Unix sockets are a POSIX concept but Java 21's `UnixDomainSocketAddress` works on Windows 10+ via AF_UNIX.
**Framing protocol:** Newline-delimited JSON — each JSON-RPC message is one line terminated by `\n`. Same protocol over both Unix socket and TCP.
**Sources:** signal-cli documentation, #390 design (explicitly chose `--socket`), Java 21 `UnixDomainSocketAddress` API, SignalClient.java current implementation
**Exploration:** quick
**Status:** revised — changed from TCP-only to Unix socket primary after R1-02 showed original #390 design direction was dismissed without real analysis

## D3: Process lifecycle

**Choice:** Goal-system-managed — connector assumes daemon endpoint (socket file) exists and connects to it
**Alternatives:**
- Connector-managed via `SignalDaemonManager` CDI bean (original) — violates library boundary rule (ARC42 §1: "no business logic, routing, scheduling, templating, or retry orchestration"); creates dual-ownership with existing `signal-cli-running.yaml` goal; references phantom `SubprocessRuntime` pattern; introduces `casehub-platform-api` dependency not currently in `signal-cli` or `chat-signal`
- Platform SPI — cleaner separation but premature (only one consumer)
- External (systemd/launchd) — simpler code but worse dev experience
**Rationale:** Process lifecycle management is orchestration, not delivery infrastructure. The goal system (`signal-cli-running.yaml`) already handles daemon startup. Every other connector in the library assumes its external service is already running — Signal should follow the same pattern. The connector connects to a socket endpoint and fails gracefully if unavailable.
**Trade-offs:** Connector startup requires the goal system to have already started the daemon. If the goal system hasn't run, the connector reports "not reachable" (consistent with other connectors when their service is down).
**Depends on:** D2 (socket transport provides the endpoint)
**Sources:** ARC42 §1 library boundary rule, signal-cli-running.yaml (existing goal), connector pattern survey (all 16 other connectors assume service is running)
**Exploration:** quick
**Status:** revised — moved lifecycle to goal system after R1-01 demonstrated library boundary violation and dual-ownership with existing goal

## D4: Auto-install

**Choice:** Goal-system-managed — installation handled entirely by `signal-cli-installed.yaml` goal
**Alternatives:**
- Auto-install button + manual command (original) — re-decides what the goal system already handles
- Detect + instruct only — safer but more friction
- Require pre-installed — worst dev experience
**Rationale:** The goal system already defines installation steps and presentation via `signal-cli-installed.yaml`. D4 was re-deciding what the goal system already handles. The UX of presenting installation options (button vs command) is a setup wizard concern, not a connector decision.
**Note:** `apt install signal-cli` in the existing goal YAML is factually incorrect — signal-cli is not in standard Debian/Ubuntu repositories. The goal YAML needs updating for Linux installation (GitHub release download, Flatpak, or manual install from AsamK releases).
**Depends on:** D1 (scope)
**Sources:** signal-cli-installed.yaml (existing goal), signal-cli GitHub releases page
**Exploration:** quick
**Status:** revised — removed as connector-level decision after R1-05 showed redundancy with goal system; Linux install path needs factual correction

## D5: Inbound messages

**Choice:** Single persistent connection for both send and receive, with specified framing and recovery
**Alternatives:**
- Separate connections — not possible with signal-cli's native daemon mode (single bidirectional channel)
- Maintain REST intermediary for independence — adds an SPOF and unnecessary indirection
**Rationale:** signal-cli's native daemon mode provides one bidirectional connection. JSON-RPC notifications (inbound messages) interleave with request/response pairs (outbound sends) on the same stream. This is not a design choice — it's the daemon's protocol. The current architecture's "two independent connections" (HTTP + WebSocket) both pass through signal-cli-rest-api, which itself maintains a single connection to signal-cli — the independence is at the transport layer only, not the service layer.
**Framing:** Newline-delimited JSON (`\n`-terminated). Each JSON-RPC message (request, response, or notification) is exactly one line. Response correlation uses the `id` field. Notifications (inbound messages) have no `id` field — they are fire-and-forget from signal-cli's perspective.
**In-flight recovery:** If the connection drops with an in-flight request (sent but no response received), the message delivery status is unknown. Recovery strategy: (1) reconnect with exponential backoff, (2) treat the in-flight send as failed and let the caller retry, (3) signal-cli provides at-most-once send semantics — duplicate sends are safe (Signal protocol handles deduplication at the recipient). No idempotency keys needed at the transport layer.
**Trade-offs:** Connection failure disrupts both send and receive simultaneously (same as current architecture when signal-cli-rest-api crashes — both HTTP and WebSocket connections fail together because they share the same intermediary).
**Depends on:** D2 (Unix socket transport)
**Sources:** signal-cli daemon mode documentation, Signal protocol deduplication semantics
**Exploration:** quick
**Status:** revised — added framing protocol specification and in-flight recovery strategy after R1-03 identified these gaps

## D6: Multi-account architecture

**Choice:** Transport-agnostic — connector connects to a socket endpoint; deployment topology (per-user processes vs shared daemon) is a goal system infrastructure decision
**Alternatives:**
- Single daemon, multi-account, per-user config dirs (original Approach C) — connector prescribes deployment topology
- Per-user process (Approach A) — process-level isolation; viable with Unix sockets (no port allocation)
- Single daemon shared config (Approach B) — simpler but no isolation
**Rationale:** With Unix sockets (D2), per-user processes become viable without port allocation complexity — each user gets `/tmp/signal-{userId}.sock`. With goal-system-managed lifecycle (D3), the deployment topology is a goal system decision, not a connector decision. The connector connects to whatever socket endpoint it's given and doesn't care whether the backing daemon serves one user or many. Per-user processes provide fault isolation and resource accounting; shared daemon is more resource-efficient. The goal system chooses the right topology for the deployment.
**Trade-offs:** Connector must accept either socket-per-user or shared-socket configuration. The socket path becomes a configuration parameter (default: `~/.casehub/signal/signal-cli.sock`).
**Depends on:** D2 (Unix socket transport enables both topologies)
**Sources:** #390 design (per-user config dirs), #391 conclusion (signal-cli is trusted code, doesn't need sandbox isolation — but that's about untrusted code, not blast radius), signal-cli multi-account support
**Exploration:** quick
**Status:** revised — made transport-agnostic after R1-07 showed Unix sockets eliminate port allocation (the stated reason for rejecting per-user processes) and R1-11 correctly identified D6→D3 dependency was fragile

## D7: Container deployment model

**Choice:** Container sidecar remains supported — signal-cli can run in a container exposing a Unix socket via volume mount or TCP port
**Alternatives:**
- Require native installation only — simpler but breaks Docker/Kubernetes deployments
- Maintain signal-cli-rest-api Docker image — keeps REST intermediary we're eliminating
**Rationale:** The transport change (REST → native JSON-RPC) doesn't inherently require abandoning container deployment. signal-cli in a container can expose a Unix socket via shared volume mount or TCP via port mapping. The breaking change is dropping signal-cli-rest-api (the REST intermediary), not dropping containers. Users on Docker Compose or Kubernetes can run signal-cli as a sidecar container with `--socket` exposed via volume.
**Trade-offs:** Container deployment documentation must be updated to show the new setup (native JSON-RPC instead of REST API). Migration from signal-cli-rest-api requires re-registration (crypto keys don't transfer).
**Sources:** #390 design, Docker volume mount documentation, standard sidecar container pattern
**Exploration:** surfaced by review (R1-08) — previously implicit
**Status:** captured

## D8: Health check strategy

**Choice:** JSON-RPC application-level health check — send `version` JSON-RPC call over the transport connection and verify a valid response
**Alternatives:**
- TCP connect test (proposed in original design) — only verifies port/socket is open; daemon could be hung, deadlocked, or broken while still accepting connections
- HTTP health check (current) — requires REST intermediary we're eliminating
- File-based check (PID file exists) — doesn't verify daemon is processing
**Rationale:** A raw TCP/socket connect is a quality regression from the current HTTP health check. The existing `SignalClient.health()` method already implements the right pattern: send a `version` JSON-RPC call and verify a valid response. This verifies the daemon is processing requests, not just that the socket exists. `ConnectivityChecker` should not be expanded with TCP/socket support — this would change a shared module's abstraction for one connector's needs. Health checks should be connector-managed via the JSON-RPC transport.
**Trade-offs:** Health check requires an active transport connection (not just a socket probe). If the transport connection itself is down, the health check fails — which is the correct behavior.
**Sources:** ConnectivityChecker.java (HTTP-only), SignalClient.health() (existing JSON-RPC health check pattern), connector-manifest.yaml current health endpoint
**Exploration:** surfaced by review (R1-09, R1-10) — previously implicit
**Status:** captured

## D9: Attachment resolution

**Choice:** Filesystem-based — read attachment files from signal-cli data directory using attachment ID from JSON-RPC notifications and a path convention: `<config-dir>/data/attachments/<id>`
**Alternatives:**
- JSON-RPC `getAttachment` method — may not exist in signal-cli's native daemon protocol
- REST endpoint download (current) — requires signal-cli-rest-api intermediary we're eliminating
- Base64-encoded in notification — signal-cli doesn't do this for large files
**Rationale:** signal-cli's native daemon mode downloads attachments to `<config-dir>/data/attachments/` automatically on receipt. The JSON-RPC notification includes attachment metadata with an `id` field. The connector resolves attachments by convention: `Path.of(configDir, "data", "attachments", attachmentId)`. This is the same path convention signal-cli-rest-api uses internally when serving attachments via HTTP — we're removing the HTTP layer and reading directly. `SignalClient.downloadAttachment()` is rewritten from HTTP GET to `Files.readAllBytes()`.
**Verification required:** The exact attachment metadata format in signal-cli's native daemon JSON-RPC notifications (whether the notification provides `id`, `file`, or both) must be verified against signal-cli documentation or by running the daemon before implementation begins. Fallback if paths are absent: locate files by attachment ID within `<config-dir>/data/attachments/`.
**Trade-offs:** Requires the connector to have filesystem access to the signal-cli data directory. In containerized deployments (D7), this means a shared volume between signal-cli and the application container.
**Depends on:** D2 (transport), D10 (config-dir property coordination)
**Sources:** signal-cli daemon mode documentation, signal-cli-rest-api attachment serving implementation, SignalClient.downloadAttachment() current implementation (line 230), SignalInboundConnector.handleMessage() attachment processing
**Exploration:** surfaced by review (R1-04) — previously unresolved gap in design spec; refined after R2-03 flagged unverified notification format assumption
**Status:** revised — refined from "file paths in notifications" to "attachment ID + path convention" after R2-03 identified unverified assumption

## D10: Connector-to-goal-system interface contract

**Choice:** Shared MP Config properties for socket path and config directory; `HealthDeclaration` extended with `type` field for connector-managed health checks; goal system `json-rpc` step type extended with `socket` parameter
**Alternatives:**
- Implicit convention only (undocumented shared paths) — brittle, fails silently on mismatch
- Connector manages its own lifecycle (original D3) — violates library boundary rule
- Keep HTTP paths alive for goal system while connector uses sockets — dual transport, unnecessary complexity
**Rationale:** The connector and goal system must agree on three integration points:

**1. Socket path coordination.** Both read `casehub.signal.socket-path` (default: `~/.casehub/signal/signal-cli.sock`) from MP Config. The goal YAML uses this in `--socket` args and `satisfied-when` checks. The connector uses it as the transport endpoint. Same config property → same path. This is the standard MP Config pattern used by all connectors.

**2. Health check manifest integration.** `HealthDeclaration` gains a `type` field: `http` (default, implicit when absent — existing behaviour preserved), `json-rpc` (new). When `type: json-rpc`, `ConnectorLifecycleOperations` dispatches to a JSON-RPC health check using the `socket` and `method` fields instead of `ConnectivityChecker.check()`. Existing connectors with no `type` field are unaffected. `HealthDeclaration` becomes: `record HealthDeclaration(String endpoint, String type, String socket, String method, String interval)`.

**3. Registration flow transport.** The goal system's `json-rpc` step type (used by `signal-registered.yaml`) is extended to accept `socket` alongside existing `url`. When `socket` is present, the step type opens a Unix domain socket connection and sends JSON-RPC over it. When `url` is present, the existing HTTP behaviour applies. This is a goal system change (`casehub-desiredstate`), not a connector change.

**Config properties:**

| Property | Default | Used by |
|----------|---------|---------|
| `casehub.signal.socket-path` | `~/.casehub/signal/signal-cli.sock` | Connector transport, goal YAML daemon args, goal YAML satisfied-when, goal YAML registration steps |
| `casehub.signal.config-dir` | `~/.casehub/signal/` | Goal YAML daemon args, goal YAML PID file, connector attachment resolution (D9) |
| `casehub.signal.transport` | `socket` | Connector only — `tcp` overrides to TCP fallback |

**Trade-offs:** Extends two cross-cutting interfaces: `HealthDeclaration` (manifest infrastructure) and the `json-rpc` step type (goal system). Both are small, backward-compatible additions. The `HealthDeclaration` extension is connector-agnostic — any future connector needing non-HTTP health checks benefits.
**Depends on:** D2 (socket transport), D3 (goal-system-managed lifecycle), D8 (connector-managed health checks)
**Sources:** ConnectorManifest.HealthDeclaration (connectors-api), ConnectorLifecycleOperations lines 381-397 (graphql module), signal-registered.yaml (json-rpc steps over HTTP), HealthCheckPlugin (connectors-api)
**Exploration:** surfaced by review (R2-02) — previously implicit
**Status:** captured
