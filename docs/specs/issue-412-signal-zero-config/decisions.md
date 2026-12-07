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

**Choice:** Filesystem-based — read attachment files directly from signal-cli data directory using file paths provided in JSON-RPC notifications
**Alternatives:**
- JSON-RPC `getAttachment` method — may not exist in signal-cli's native daemon protocol
- REST endpoint download (current) — requires signal-cli-rest-api intermediary we're eliminating
- Base64-encoded in notification — signal-cli doesn't do this for large files
**Rationale:** signal-cli's native daemon mode downloads attachments to the data directory automatically on receipt. The JSON-RPC notification includes attachment metadata with local file paths relative to the config directory. The connector reads files directly from `<config-dir>/attachments/`. This eliminates the network roundtrip of the current `downloadAttachment()` HTTP GET to `{apiUrl}/v1/attachments/{attachmentId}` and removes the dependency on signal-cli-rest-api's attachment serving endpoint. `SignalClient.downloadAttachment()` is rewritten from HTTP GET to filesystem read using the config directory path.
**Trade-offs:** Requires the connector to have filesystem access to the signal-cli data directory. In containerized deployments (D7), this means a shared volume between signal-cli and the application container.
**Sources:** signal-cli daemon mode documentation, SignalClient.downloadAttachment() current implementation (line 230), SignalInboundConnector.handleMessage() attachment processing
**Exploration:** surfaced by review (R1-04) — previously unresolved gap in design spec
**Status:** captured
