# Signal Zero-Config Dev Experience — Design

**Issue:** #412
**Date:** 2026-12-07
**Decisions:** [decisions.md](decisions.md)
**Revised:** After adversarial decision review (rounds 1–2)

## Problem

The Signal connector requires a pre-running signal-cli-rest-api at `localhost:7583` and exposes `api-url` as a user-facing field. The setup wizard dead-ends at "Service not reachable" because signal-cli isn't running. No other connector has this problem — all others are purely API-credential-based.

## Goal

A developer enters a phone number. Everything else is automatic: signal-cli installation, daemon startup, registration, SMS verification.

## Architecture

```
┌─────────────────────────────────────────────┐
│ Setup Wizard (browser)                       │
│  phone number → auto-install → registration  │
└──────────────────┬──────────────────────────┘
                   │ HTTP (setup API)
┌──────────────────▼──────────────────────────┐
│ Goal System (desiredstate)                   │
│  signal-cli-installed → signal-cli-running   │
│  → signal-registered                         │
│  Owns: install, daemon lifecycle, topology   │
└──────────────────┬──────────────────────────┘
                   │ starts daemon
┌──────────────────▼──────────────────────────┐
│ signal-cli daemon --socket <path>            │
│  --config ~/.casehub/signal/                 │
│  multi-account via "account" param           │
└──────────────────┬──────────────────────────┘
                   │ Unix socket (JSON-RPC)
┌──────────────────▼──────────────────────────┐
│ Connector (signal-cli + chat-signal modules) │
│  Assumes socket endpoint exists              │
│  Connects, sends, receives — delivery only   │
└─────────────────────────────────────────────┘
```

The goal system manages daemon lifecycle and deployment topology (D3, D6). The connector assumes the socket endpoint exists and connects to it — consistent with every other connector in the library (D1). signal-cli is trusted code (#391); filesystem permissions provide key isolation without containers.

## Changes by Module

### `signal-cli` module — transport layer

**SignalSocketTransport** (new): Persistent Unix socket connection to signal-cli daemon. Handles:
- Outbound JSON-RPC request/response correlation via `id` field
- Inbound JSON-RPC notifications (push messages from signal-cli)
- Reconnection with exponential backoff on connection loss
- Thread-safe request multiplexing (multiple callers share one connection)
- Newline-delimited JSON framing (`\n`-terminated, one JSON object per line)

Transport connects to the socket path from MP Config property `casehub.signal.socket-path` (default: `~/.casehub/signal/signal-cli.sock`). Falls back to TCP via `casehub.signal.tcp-host` and `casehub.signal.tcp-port` if `casehub.signal.transport` is set to `tcp` (D2).

**SignalClient**: Rewrite `jsonRpc()` from HTTP (`HttpClient` → `URI("/api/v1/rpc")`) to `SignalSocketTransport`. Same JSON-RPC payload format — `{"jsonrpc": "2.0", "method": "send", "params": {...}, "id": N}` — just over Unix socket instead of HTTP. All public methods unchanged.

**SignalClient.downloadAttachment()**: Rewrite from HTTP GET (`{apiUrl}/v1/attachments/{attachmentId}`) to filesystem read. signal-cli stores downloaded attachments at `<config-dir>/data/attachments/<id>`. The connector reads files directly using the attachment ID from the JSON-RPC notification and the config directory path (D9).

**SignalWebSocket**: Delete. Inbound messages arrive as JSON-RPC notifications on the same socket connection that `SignalSocketTransport` manages (D5).

**In-flight recovery**: If the connection drops with an in-flight request, treat the send as failed and let the caller retry. Signal protocol handles deduplication at the recipient — duplicate sends are safe (D5).

### `chat-signal` module — platform

No `SignalDaemonManager`. Daemon lifecycle is the goal system's responsibility (D3).

**connector-manifest.yaml** changes:

```yaml
connector:
  id: signal
  platform: chat
  description: "Signal — secure messaging via signal-cli"
  auth:
    type: phone-verify
    fields:
      # api-url REMOVED from user-facing fields
      - name: number
        sensitive: false
        description: "Signal phone number"
        help: "Your phone number in E.164 format"
        example: "+447700900001"
  health:
    type: json-rpc
    socket: "${casehub.signal.socket-path:~/.casehub/signal/signal-cli.sock}"
    method: version
    interval: "30s"
```

The `health.type: json-rpc` field is new to the manifest infrastructure (D10). When present, `ConnectorLifecycleOperations` dispatches to a JSON-RPC health check instead of `ConnectivityChecker.check()`. This avoids expanding `ConnectivityChecker` with socket support (D8).

**SignalChatPlatform / SignalInboundConnector**: Constructor args change from `apiUrl` string to `SignalSocketTransport` bean injection. The transport is shared — one connection for the entire application.

### Goal YAML changes

**signal-cli-installed.yaml**:
```yaml
#@goal(signal-cli-installed)
#@description("signal-cli binary available on PATH")
#@provides(command:signal-cli)

satisfied-when:
  - command-check:
      command: signal-cli --version

achieve:
  - offer-install:
      auto:
        - when: ${platform.os} == 'macos'
          process: { command: brew, args: [install, signal-cli] }
        - when: ${platform.os} == 'linux'
          shell: |
            VERSION=$(curl -s https://api.github.com/repos/AsamK/signal-cli/releases/latest | grep tag_name | cut -d'"' -f4)
            curl -L "https://github.com/AsamK/signal-cli/releases/download/${VERSION}/signal-cli-${VERSION}-Linux.tar.gz" | tar xz -C /opt/
            ln -sf "/opt/signal-cli-${VERSION}/bin/signal-cli" /usr/local/bin/signal-cli
      manual:
        - when: ${platform.os} == 'macos'
          instruction: "brew install signal-cli"
        - when: ${platform.os} == 'linux'
          instruction: "Download from https://github.com/AsamK/signal-cli/releases and add to PATH"
```

Note: `apt install signal-cli` replaced — signal-cli is not in standard Debian/Ubuntu repositories (D4 factual correction).

**signal-cli-running.yaml**:
```yaml
#@goal(signal-cli-running)
#@description("signal-cli daemon accepting JSON-RPC connections on Unix socket")
#@requires(signal-cli-installed)

satisfied-when:
  - json-rpc:
      socket: "${casehub.signal.socket-path:~/.casehub/signal/signal-cli.sock}"
      method: version

achieve:
  - managed-process:
      command: signal-cli
      args: [daemon, --socket, "${casehub.signal.socket-path:~/.casehub/signal/signal-cli.sock}", --config, "${casehub.signal.config-dir:~/.casehub/signal/}"]
      pid-file: "${casehub.signal.config-dir:~/.casehub/signal/}/signal-cli.pid"
```

The `json-rpc` step type is extended to accept a `socket` parameter (alongside existing `url`) for Unix socket transport (D10). The `satisfied-when` check sends a `version` JSON-RPC call over the socket — a proper application-level health check, not a raw transport probe (D8).

**signal-registered.yaml**:
```yaml
#@goal(signal-registered)
#@description("Signal number registered and verified via signal-cli")
#@requires(signal-cli-running, capability: signal-number)
#@human-gating(PROVISION_ONLY)

satisfied-when:
  - json-rpc:
      socket: "${casehub.signal.socket-path:~/.casehub/signal/signal-cli.sock}"
      method: listAccounts
      expect-contains: "${number}"

achieve:
  - json-rpc:
      socket: "${casehub.signal.socket-path:~/.casehub/signal/signal-cli.sock}"
      method: register
      params:
        account: "${number}"
    on-failure:
      request-intervention:
        reason: "Signal registration blocked — possible CAPTCHA required"
  - wait-for-sms:
      to: "${number}"
      pattern: "Signal.*?(\\d{3}-\\d{3})"
      timeout: 120s
      capture: verification
  - json-rpc:
      socket: "${casehub.signal.socket-path:~/.casehub/signal/signal-cli.sock}"
      method: verify
      params:
        account: "${number}"
        verificationCode: "${verification.code}"
```

All `json-rpc` steps change from `url` (HTTP) to `socket` (Unix socket). The same MP Config property (`casehub.signal.socket-path`) coordinates the socket path between the goal system and the connector (D10).

### Config Property Coordination (D10)

The connector and goal system share these MP Config properties:

| Property | Default | Used by |
|----------|---------|---------|
| `casehub.signal.socket-path` | `~/.casehub/signal/signal-cli.sock` | Connector (transport endpoint), goal YAML (daemon `--socket` arg, `satisfied-when` checks, registration steps) |
| `casehub.signal.config-dir` | `~/.casehub/signal/` | Goal YAML (daemon `--config` arg, PID file location), connector (attachment file resolution base path) |
| `casehub.signal.transport` | `socket` | Connector only — `tcp` overrides to TCP transport for environments without Unix socket support |

Convention: the goal system starts the daemon with `--socket <socket-path>`. The connector connects to the same path. Both read the same MP Config property. No separate coordination mechanism needed — this is the standard MP Config pattern.

### Per-User Config Isolation

```
~/.casehub/signal/              (chmod 700)
├── data/                       signal-cli data directory
│   ├── accounts.json           account registry
│   ├── attachments/            downloaded attachment files
│   │   └── <attachment-id>     individual attachment file
│   └── +447700900001/          per-account crypto keys + sessions
│       ├── identity/
│       ├── sessions/
│       └── sender-keys/
├── signal-cli.sock             daemon Unix socket
└── signal-cli.pid              daemon PID file
```

Directory creation and permissions are the goal system's responsibility (`signal-cli-running.yaml` achieve step). The connector reads from this directory (attachment files, socket connection) but does not create or manage it (D3).

### Registration Flow (End-to-End)

1. User opens wizard at `/credential-form?connector=signal&wizard=true`
2. **signal-number** goal: user enters phone number (or selects from Numbrrs)
3. **signal-cli-installed** goal: wizard checks `which signal-cli`
   - Missing → shows "Install signal-cli" button + platform-appropriate instruction
   - User clicks button or runs command themselves
4. **signal-cli-running** goal: goal system starts daemon
   - Creates config dir, starts `signal-cli daemon --socket <path>`
   - `satisfied-when` passes (JSON-RPC `version` call succeeds over socket)
5. **signal-registered** goal: setup playbook executes
   - `register` JSON-RPC call with phone number (over socket)
   - If CAPTCHA required: intervention tool prompts user
   - SMS verification code arrives via Numbrrs (backward chaining)
   - `verify` JSON-RPC call with code (over socket)
6. Connector → READY

### Health Check (D8)

The manifest declares `health.type: json-rpc` with a socket path and method. `ConnectorLifecycleOperations` dispatches based on the health type:

- **`http`** (default, implicit when `type` absent): existing `ConnectivityChecker.check()` behaviour. All existing connectors continue unchanged.
- **`json-rpc`**: open socket (or TCP), send JSON-RPC method, verify valid response. Used by Signal.

`ConnectivityChecker` is NOT expanded with socket/TCP support. The JSON-RPC health check is implemented in `ConnectorLifecycleOperations` directly, using the same transport mechanism as the connector itself. This requires extending `HealthDeclaration` to:

```java
public record HealthDeclaration(
        String endpoint,    // existing — used by http type
        String type,        // new — "http" (default), "json-rpc"
        String socket,      // new — Unix socket path for json-rpc type
        String method,      // new — JSON-RPC method name for json-rpc type
        String interval) {} // existing
```

### Attachment Resolution (D9)

signal-cli's native daemon downloads attachments to `<config-dir>/data/attachments/<id>` automatically on receipt. The JSON-RPC notification includes attachment metadata with an `id` field. The connector resolves attachments by convention:

```
file path = <config-dir>/data/attachments/<attachment-id>
```

`SignalClient.downloadAttachment(attachmentId)` is rewritten from:
```java
// Before: HTTP GET to signal-cli-rest-api
HttpHelper.CLIENT.send(HttpRequest.newBuilder()
    .uri(URI.create(rpcUrl.replace("/api/v1/rpc", "") + "/v1/attachments/" + attachmentId))
    .GET().build(), HttpResponse.BodyHandlers.ofByteArray());
```

to:
```java
// After: direct filesystem read
Files.readAllBytes(Path.of(configDir, "data", "attachments", attachmentId));
```

**Implementation note:** The exact notification format (whether signal-cli provides `id`, `file`, or both in the attachment object) must be verified against signal-cli's native daemon documentation or by running the daemon and observing actual notifications before implementation begins. The fallback strategy if file paths are not in notifications: locate files by attachment ID within `<config-dir>/data/attachments/` — this is how signal-cli-rest-api resolves them internally.

### What Gets Deleted

- `SignalWebSocket.java` — replaced by `SignalSocketTransport` inbound notifications
- HTTP transport code in `SignalClient.jsonRpc()` — replaced by socket transport
- `api-url` manifest field — becomes internal config
- REST-style attachment download in `SignalClient.downloadAttachment()` — replaced by filesystem read (D9)

### Container Deployment (D7)

Container sidecar remains supported. signal-cli in a container exposes the Unix socket via shared volume mount:

```yaml
# Docker Compose example
services:
  signal-cli:
    image: asamk/signal-cli:latest
    command: ["daemon", "--socket", "/signal/signal-cli.sock", "--config", "/signal/data"]
    volumes:
      - signal-data:/signal
  casehub-app:
    volumes:
      - signal-data:/signal:ro  # read-only for connector
volumes:
  signal-data:
```

TCP port mapping is the alternative for environments where socket volume mounts aren't practical.

### Migration

Existing deployments using signal-cli-rest-api: this is a breaking change (D2). The REST intermediary is no longer supported. Users must switch to native signal-cli daemon. Migration path: install signal-cli, re-register (crypto keys don't transfer between signal-cli-rest-api and native signal-cli). Container deployments migrate by replacing the signal-cli-rest-api image with native signal-cli (D7).

## References

- #390 — original Signal redesign design (per-user config dirs, phone-number-only, Unix sockets)
- #391 — process isolation SPI (concluded signal-cli doesn't need it)
- signal-cli documentation: JSON-RPC daemon mode
- SignalClient.java — existing JSON-RPC implementation over HTTP
- Connector manifest survey — Signal is the only process-dependent connector
- Java 21 `UnixDomainSocketAddress` API
