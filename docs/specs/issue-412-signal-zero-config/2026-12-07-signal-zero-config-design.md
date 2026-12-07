# Signal Zero-Config Dev Experience — Design

**Issue:** #412
**Date:** 2026-12-07
**Decisions:** [decisions.md](decisions.md)

## Problem

The Signal connector requires a pre-running signal-cli-rest-api at `localhost:7583` and exposes `api-url` as a user-facing field. The setup wizard dead-ends at "Service not reachable" because signal-cli isn't running. No other connector has this problem — all others are purely API-credential-based.

## Goal

A developer enters a phone number. Everything else is automatic: signal-cli installation, daemon startup, registration, SMS verification. The connector handles transport and registration; the goal system handles lifecycle and installation.

## Separation of Concerns

| Responsibility | Owner | Rationale |
|---|---|---|
| Transport (Unix socket JSON-RPC) | Connector (`signal-cli` module) | Delivery infrastructure |
| Manifest (phone-number-only fields) | Connector (`chat-signal` module) | Connector configuration |
| Registration flow | Goal system (`signal-registered.yaml`) | Orchestration |
| Daemon lifecycle (start/stop) | Goal system (`signal-cli-running.yaml`) | Orchestration |
| Installation (brew/apt) | Goal system (`signal-cli-installed.yaml`) | Orchestration |
| Deployment topology (per-user vs shared) | Goal system / config | Infrastructure decision |

The connector library is pure delivery infrastructure (ARC42 §1). It assumes the daemon endpoint exists and connects to it. If unavailable, it reports "not reachable" — same pattern as every other connector.

## Architecture

```
┌─────────────────────────────────────────────┐
│ Setup Wizard (browser)                       │
│  phone number → goal system drives the rest  │
└──────────────────┬──────────────────────────┘
                   │
┌──────────────────▼──────────────────────────┐
│ Goal System                                  │
│  signal-cli-installed → signal-cli-running   │
│  → signal-registered                         │
└──────────────────┬──────────────────────────┘
                   │ starts daemon
┌──────────────────▼──────────────────────────┐
│ signal-cli daemon --socket <path>            │
│  --config ~/.casehub/signal/                 │
│  multi-account via "account" param           │
└──────────────────▲──────────────────────────┘
                   │ Unix socket JSON-RPC
┌──────────────────┴──────────────────────────┐
│ SignalClient (connector)                     │
│  connects to socket, sends/receives          │
│  doesn't know or care about daemon lifecycle │
└─────────────────────────────────────────────┘
```

## Changes by Module

### `core` module — `SignalConnector` migration

**SignalConnector**: Move from `core` to `chat-signal`. Currently `@ApplicationScoped` with CDI auto-discovery; rewritten as a manifest-produced bean (consistent with all other Signal beans). `send()` delegates to `SignalClient.send()` instead of `HttpHelper.postJson()`. `api-url` config dependency removed.

The `Connector` SPI registration for `"signal"` is preserved — `ConnectorService.send("signal", msg)` continues to route to `SignalConnector`. Callers (notification bridge, MCP tools) are unaffected.

```java
// New SignalConnector (in chat-signal module)
public class SignalConnector implements Connector {
    private final SignalClient client;
    private final String number;

    public SignalConnector(SignalClient client, String number) { ... }

    @Override public String id() { return "signal"; }

    @Override public boolean send(ConnectorMessage message) {
        if (number.isBlank()) return false;
        String text = formatMessage(message);
        return client.send(number, message.destination(), text, List.of()).ok();
    }
}
```

**What gets deleted from `core`**:
- `core/src/main/java/io/casehub/connectors/signal/SignalConnector.java`
- `core/src/test/java/io/casehub/connectors/signal/SignalConnectorTest.java`

### `signal-cli` module — transport layer

**SignalTcpTransport** (new): Persistent connection to signal-cli daemon over Unix socket (default) or TCP (fallback). Handles:
- Newline-delimited JSON framing (`\n`-terminated messages)
- Outbound JSON-RPC request/response correlation via `id` field
- Inbound JSON-RPC notifications (push messages — no `id` field)
- Reconnection with exponential backoff on connection loss
- In-flight recovery: complete all pending `CompletableFuture`s exceptionally on disconnect (Signal protocol deduplicates at recipient)
- Thread-safe request multiplexing (see concurrency model below)

**Connection lifecycle:** Lazy connect-on-demand, not eager. The constructor stores the socket path — no connection attempt. The first `sendRequest()` call triggers the initial connection. If the daemon isn't running, the request fails (future completes exceptionally) and the caller handles it gracefully. This preserves the established fail-soft pattern: `SignalChatPlatform.init()` calls `client.health()` which triggers the first connection attempt; if it fails, the platform degrades with a warning log — identical to the existing behaviour when signal-cli-rest-api is unreachable. Reconnection with exponential backoff activates only after a previously-successful connection drops, not on initial connection failure.

Transport selection via `casehub.signal.transport` config:
- `socket` (default): `UnixDomainSocketAddress` → `SocketChannel.open(StandardProtocolFamily.UNIX)` (Java 21)
- `tcp`: standard `Socket` to `host:port`

**Concurrency model:**

Single reader thread, write-lock serialization, future-based response dispatch:

1. **Reader thread**: A dedicated virtual thread reads newline-delimited JSON from the socket. Each line is parsed as JSON. Messages with an `id` field are responses — dispatched to the matching `CompletableFuture` in the pending map. Messages without `id` are notifications — dispatched to registered notification listeners asynchronously (queued to avoid blocking the reader).

2. **Write serialization**: A `ReentrantLock` guards all writes to the socket. JSON-RPC requests are serialized to a single line (no embedded newlines), terminated with `\n`, and written atomically under the lock. This prevents interleaved partial writes from concurrent threads.

3. **Response dispatch**: `ConcurrentHashMap<Long, CompletableFuture<JsonNode>>` maps request `id` to pending future. `sendRequest()` creates the future, adds it to the map, writes the request under the write lock, and returns the future. Caller awaits with timeout. Reader thread completes the future when the matching response arrives.

4. **Disconnect handling**: On connection loss, the reader thread completes all pending futures exceptionally with a transport-closed exception, clears the pending map, and initiates reconnection with exponential backoff.

**Inbound notification format:**

The native signal-cli daemon sends JSON-RPC 2.0 notifications for inbound messages:
```json
{"jsonrpc": "2.0", "method": "receive", "params": {"envelope": {"source": "+1234", "timestamp": 123, "dataMessage": {"message": "hello", "groupInfo": {"groupId": "..."}, "attachments": [...], "quote": {...}}}}}
```

The outer framing differs from signal-cli-rest-api's WebSocket format (which omits the JSON-RPC wrapper and sends the envelope directly). The inner `envelope` structure is identical — both originate from the same signal-cli parsing code. `SignalTcpTransport` unwraps the JSON-RPC notification layer; existing envelope parsing logic from `SignalWebSocket.parseEvent()` is extracted into `SignalMessageParser.parse(JsonNode envelope)` and reused.

**SignalClient**: Constructor changes from `SignalClient(String apiUrl)` to `SignalClient(SignalTcpTransport transport, String configDir)`. Rewrite `jsonRpc()` from HTTP POST to `transport.sendRequest()`. Same JSON-RPC payload format, same public API. All domain methods (`send`, `listGroups`, `health`, etc.) unchanged.

New notification subscription API:
```java
public void addMessageListener(Consumer<SignalMessage> listener)
public void removeMessageListener(Consumer<SignalMessage> listener)
```

`SignalClient` registers with `SignalTcpTransport` for raw JSON-RPC notifications, parses them into `SignalMessage` objects via `SignalMessageParser`, and forwards to registered listeners. This keeps the platform layer (`SignalInboundConnector`) decoupled from the transport layer.

**SignalClient.downloadAttachment()**: Rewrite from HTTP GET to filesystem read. Attachments are at `<config-dir>/data/attachments/<id>`. Uses `configDir` from constructor. Fallback: if the convention path doesn't exist, scan the attachments directory for files matching the ID prefix.

**SignalMessageParser** (new, extracted from `SignalWebSocket.parseEvent()`): Parses a signal-cli `envelope` JSON node into a `SignalMessage`. Same parsing logic as `SignalWebSocket.parseEvent()` lines 95–131, extracted for reuse by both the transport notification handler and tests.

**SignalWebSocket**: Delete. Inbound messages arrive as JSON-RPC notifications on the same transport connection, dispatched through `SignalClient`'s listener API.

### `chat-signal` module — manifest + platform

**connector-manifest.yaml**:

```yaml
connector:
  id: signal
  platform: chat
  description: "Signal — secure messaging via signal-cli"
  auth:
    type: phone-verify
    fields:
      # api-url REMOVED — internal config only
      - name: number
        sensitive: false
        description: "Signal phone number"
        help: "Your phone number in E.164 format"
        example: "+447700900001"
  produces:
    - class: io.casehub.connectors.signal.cli.SignalTcpTransport
      type: transport
      constructor-args:
        - value: "${casehub.signal.socket-path:${user.home}/.casehub/signal/signal-cli.sock}"
    - class: io.casehub.connectors.signal.cli.SignalClient
      type: client
      constructor-args:
        - bean: io.casehub.connectors.signal.cli.SignalTcpTransport
        - value: "${casehub.signal.config-dir:${user.home}/.casehub/signal/}"
    - class: io.casehub.connectors.chat.signal.SignalChatPlatform
      type: platform
      constructor-args:
        - bean: io.casehub.connectors.signal.cli.SignalClient
        - field: number
    - class: io.casehub.connectors.chat.signal.SignalInboundConnector
      type: inbound-connector
      constructor-args:
        - bean: io.casehub.connectors.signal.cli.SignalClient
        - field: number
    - class: io.casehub.connectors.chat.signal.SignalInboundTranslator
      type: translator
    - class: io.casehub.connectors.chat.signal.SignalConnector
      type: connector
      constructor-args:
        - bean: io.casehub.connectors.signal.cli.SignalClient
        - field: number
  health:
    type: json-rpc
    socket: "${casehub.signal.socket-path:${user.home}/.casehub/signal/signal-cli.sock}"
    method: version
    interval: "30s"
```

Health check uses JSON-RPC `version` call over the transport connection (D8), not a raw socket probe.

**SignalChatPlatform**: Constructor changes from `(SignalClient, String apiUrl, String number)` to `(SignalClient, String number)`. The `apiUrl` parameter is removed — `SignalChatPlatform` delegates all operations to `SignalClient` and does not need transport-level details. "Not configured" detection changes from `apiUrl.isBlank() || number.isBlank()` to `number.isBlank()` only — the phone number is the only user-provided configuration; socket path availability is an infrastructure concern handled by the health check and goal system.

**SignalInboundConnector**: Constructor changes from `(SignalClient, String apiUrl, String number)` to `(SignalClient, String number)`. The `apiUrl` parameter is removed — `SignalWebSocket` creation is replaced by `client.addMessageListener()` subscription. `start()` registers a listener via `SignalClient`; `stop()` removes it. No direct dependency on `SignalTcpTransport` — the platform layer talks exclusively through `SignalClient`.

**SignalConnector** (moved from `core`): New manifest-produced bean. Implements `Connector` SPI with `id() = "signal"`. `send()` delegates to `SignalClient.send()`. See `core` module section above.

### Goal YAML changes

**signal-cli-installed.yaml**: Fix incorrect Linux installation command. Use existing `process:` + `when:` step types (no new step types needed — presentation is a setup wizard concern per D4):
```yaml
satisfied-when:
  - command-check:
      command: signal-cli --version

achieve:
  - when: ${platform.os} == 'macos'
    process:
      command: brew
      args: [install, signal-cli]
  - when: ${platform.os} == 'linux'
    manual:
      instruction: "Install signal-cli from GitHub releases: github.com/AsamK/signal-cli/releases"
```
Note: `apt install signal-cli` in the existing YAML is factually incorrect — signal-cli is not in standard Debian/Ubuntu repos. Linux installation uses a `manual:` step with `instruction:` sub-field (consistent with `sms-receive.yaml`, `telegram-bot-authenticated.yaml`, `discord-bot-authenticated.yaml`).

**signal-cli-running.yaml**: Health check changes to Unix socket + JSON-RPC version call:
```yaml
satisfied-when:
  - json-rpc:
      socket: "${casehub.signal.socket-path:${user.home}/.casehub/signal/signal-cli.sock}"
      method: version

achieve:
  - process:
      command: signal-cli
      args: [daemon, --socket, "${casehub.signal.socket-path:${user.home}/.casehub/signal/signal-cli.sock}", --config, "${casehub.signal.config-dir:${user.home}/.casehub/signal/}"]
```

**signal-registered.yaml**: Registration steps change from HTTP JSON-RPC to socket JSON-RPC:
```yaml
achieve:
  - json-rpc:
      socket: "${casehub.signal.socket-path:${user.home}/.casehub/signal/signal-cli.sock}"
      method: register
      params: { account: "${number}" }
```

### Shared Config Properties

| Property | Default | Used by |
|----------|---------|---------|
| `casehub.signal.socket-path` | `${user.home}/.casehub/signal/signal-cli.sock` | Connector transport, goal YAML daemon args, goal YAML health checks, goal YAML registration |
| `casehub.signal.config-dir` | `${user.home}/.casehub/signal/` | Goal YAML daemon args, connector attachment resolution |
| `casehub.signal.transport` | `socket` | Connector only — `tcp` overrides to TCP fallback |
| `casehub.signal.tcp-host` | `localhost` | Only when transport=tcp |
| `casehub.signal.tcp-port` | `7583` | Only when transport=tcp |

### Cross-Module Changes

**HealthDeclaration** (connectors-api): Extend record from `(String endpoint, String interval)` to `(String endpoint, String type, String socket, String method, String interval)`. Jackson deserialization is backward-compatible — existing manifests without `type`, `socket`, or `method` fields deserialize with `null` values, preserving existing behaviour. Test call sites using the two-arg constructor (`ConnectorLifecycleOperationsTest`, `ConnectorSetupExecutorTest`) must be updated to use the new record shape.

`type` values: `http` (default when null — existing behaviour), `json-rpc` (new).

**ConnectivityChecker** (connectors-api): Add `checkJsonRpc(String socketPath, String method)` static method alongside existing `check()`. Opens a one-shot Unix domain socket connection, sends a JSON-RPC request (`{"jsonrpc":"2.0","method":"<method>","id":1}`), reads the response, and returns a `ConnectivityResult`. This is a simple open/send/receive/close — no multiplexing, no reconnection, no notification handling. Distinct from `SignalTcpTransport`'s persistent connection. Returns `"connected"` on valid JSON-RPC response, `"unreachable"` on `ConnectException`, `"error"` on JSON-RPC error response.

```java
public static ConnectivityResult checkJsonRpc(String socketPath, String method) {
    // UnixDomainSocketAddress → SocketChannel.open(UNIX)
    // Socket read timeout: READ_TIMEOUT (10s), consistent with HTTP check
    // Write JSON-RPC request + \n
    // Read response line, parse JSON
    // Check for "result" (connected) vs "error" (error)
    // Returns "timeout" on read timeout expiration
}
```

Socket read timeout uses the same `READ_TIMEOUT = Duration.ofSeconds(10)` as the existing HTTP `check()` method. If the daemon accepts the socket connection but never responds (hung process, deadlock), the check returns a `ConnectivityResult` with status `"timeout"` and `retryable: true`.

**ConnectorLifecycleOperations** (graphql): Health check dispatch updated. When `decl.health().type()` is null or `"http"`, calls existing `ConnectivityChecker.check()`. When `"json-rpc"`, calls `ConnectivityChecker.checkJsonRpc(decl.health().socket(), decl.health().method())`. Socket path resolved via same config lookup mechanism as endpoint URLs.

**Goal system** (casehub-desiredstate): `json-rpc` step type extended with `socket` parameter alongside existing `url`. When `socket` present, step opens Unix domain socket and sends JSON-RPC over it. When `url` present, existing HTTP behaviour applies. Same plugin, extended with socket support. Cross-project issue to be filed against `casehub-desiredstate` (dependency: desiredstate change must land before connector goal YAMLs reference `socket:` parameter).

## Container Deployment (D7)

signal-cli in a container exposes a Unix socket via shared volume:
```yaml
# docker-compose example
services:
  signal-cli:
    image: signal-cli-daemon
    volumes:
      - signal-socket:/run/signal
    command: daemon --socket /run/signal/signal-cli.sock
  app:
    volumes:
      - signal-socket:/run/signal
volumes:
  signal-socket:
```

TCP fallback available for environments where volume mounts aren't practical.

## Registration Flow (End-to-End)

1. User opens wizard, enters phone number
2. **signal-cli-installed** goal: wizard checks → offers auto-install button + manual command
3. **signal-cli-running** goal: goal system starts daemon with `--socket`
4. **connectivity** check: JSON-RPC `version` call over socket — passes
5. **signal-registered** goal: `register` → SMS via Numbrrs → `verify`
6. Connector → READY

## What Gets Deleted

Production code:
- `SignalWebSocket.java` — replaced by transport notifications via `SignalClient` listener API
- `SignalConnector.java` (from `core`) — moved to `chat-signal` and rewritten as manifest-produced bean
- HTTP transport in `SignalClient.jsonRpc()` — replaced by `SignalTcpTransport`
- `api-url` manifest field — internal config only
- REST attachment download in `SignalClient.downloadAttachment()` — replaced by filesystem read

Test code:
- `SignalWebSocketTest.java` — replaced by `SignalMessageParserTest.java` (testing extracted parser) + `SignalTcpTransportTest.java` (testing transport)
- `SignalConnectorTest.java` (from `core`) — replaced by new test in `chat-signal` for the rewritten `SignalConnector`
- `SignalClientTest.java` — rewrite to stub `SignalTcpTransport` instead of HTTP responses
- `ConnectorLifecycleOperationsTest.java` — update `HealthDeclaration` constructor calls to new record shape
- `ConnectorSetupExecutorTest.java` — update `HealthDeclaration` constructor calls to new record shape

## ARC42STORIES.MD Update

Add Signal to the External Interfaces table (§3):

| System | Direction | Protocol | Auth |
|---|---|---|---|
| Signal (via signal-cli) | Outbound + ChatPlatform + Inbound | Unix socket JSON-RPC (newline-delimited) | Phone number + SMS verification via goal system |

This is the first connector using Unix socket JSON-RPC instead of HTTP REST — a new protocol category for the library.

## Migration

Breaking change from signal-cli-rest-api. Users must:
1. Install native signal-cli (`brew install signal-cli`)
2. Re-register (crypto keys don't transfer between signal-cli-rest-api and native)
3. Remove `api-url` from connector configuration

## References

- #390 — original Signal redesign design (per-user sockets, phone-number-only)
- #391 — process isolation SPI (signal-cli doesn't need it)
- Java 21 `UnixDomainSocketAddress` API
- signal-cli daemon `--socket` documentation
- Connector manifest survey — Signal is the only process-dependent connector
- ARC42 §1 — library boundary rule (no orchestration in connectors)
