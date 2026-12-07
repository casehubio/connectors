# Signal Zero-Config Dev Experience — Design

**Issue:** #412
**Date:** 2026-12-07
**Decisions:** [decisions.md](decisions.md)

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
│ SignalDaemonManager (CDI bean)               │
│  - starts/stops signal-cli daemon            │
│  - creates per-user config dirs              │
│  - manages single TCP port                   │
│  - auto-restart on crash                     │
└──────────────────┬──────────────────────────┘
                   │ TCP JSON-RPC (port 7583)
┌──────────────────▼──────────────────────────┐
│ signal-cli daemon --tcp 7583                 │
│  --config ~/.casehub/signal/                 │
│  multi-account via "account" param           │
└─────────────────────────────────────────────┘
```

Single daemon, multi-account, per-user config directory isolation. signal-cli is trusted code (D6); filesystem permissions provide key isolation without containers.

## Changes by Module

### `signal-cli` module — transport layer

**SignalTcpTransport** (new): Persistent TCP connection to signal-cli daemon. Handles:
- Outbound JSON-RPC request/response correlation via `id` field
- Inbound JSON-RPC notifications (push messages from signal-cli)
- Reconnection with exponential backoff on connection loss
- Thread-safe request multiplexing (multiple callers share one connection)

**SignalClient**: Rewrite `jsonRpc()` from HTTP (`HttpClient` → `URI("/api/v1/rpc")`) to `SignalTcpTransport`. Same JSON-RPC payload format — `{"jsonrpc": "2.0", "method": "send", "params": {...}, "id": N}` — just over TCP instead of HTTP. All public methods unchanged.

**SignalWebSocket**: Delete. Inbound messages arrive as JSON-RPC notifications on the same TCP connection that `SignalTcpTransport` manages.

### `chat-signal` module — lifecycle + platform

**SignalDaemonManager** (new CDI bean):

```java
@ApplicationScoped
public class SignalDaemonManager {
    @Inject ProcessExecutor processExecutor;  // platform-api SPI

    // Config
    // casehub.signal.config-dir  default: ~/.casehub/signal/
    // casehub.signal.tcp-port    default: 7583

    @PostConstruct void start()     // check installed, create config dir, start daemon
    @PreDestroy   void stop()       // kill daemon, cleanup PID file

    boolean isInstalled()           // ProcessExecutor: signal-cli --version
    boolean isRunning()             // TCP connect test to port
    void install()                  // ProcessExecutor: brew install signal-cli
    void ensureRunning()            // start if not running, verify health
}
```

Uses existing platform infrastructure:
- **`ProcessExecutor`** (platform-api) for one-shot commands: version check, install, any CLI probe. Gets allow-list security, timeout enforcement, and output capture for free.
- **`SubprocessRuntime` pattern** (agent-runtime-core) for the long-running daemon: `ProcessBuilder`-based spawn returning a managed `Process` handle.

Lifecycle:
1. `@PostConstruct`: check `isInstalled()` via `ProcessExecutor`. If yes, call `ensureRunning()`. If not, leave for the wizard to offer installation.
2. Daemon started via `ProcessBuilder` (following `SubprocessRuntime.spawn()` pattern): `signal-cli daemon --tcp localhost:7583 --config <dir>`
3. PID written to `<config-dir>/signal-cli.pid` for cleanup
4. Health check: periodic TCP connect + `version` JSON-RPC call. Auto-restart on 3 consecutive failures.
5. `@PreDestroy`: send SIGTERM, wait 5s, SIGKILL if needed.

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
    # TCP connect test instead of HTTP
    endpoint: "tcp://localhost:${casehub.signal.tcp-port:7583}"
    interval: "30s"
```

**SignalChatPlatform / SignalInboundConnector**: Constructor args change from `apiUrl` string to `SignalTcpTransport` bean injection. The transport is shared — one connection for the entire application.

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
          process: { command: apt, args: [install, -y, signal-cli] }
      manual:
        - when: ${platform.os} == 'macos'
          instruction: "brew install signal-cli"
        - when: ${platform.os} == 'linux'
          instruction: "sudo apt install signal-cli"
```

**signal-cli-running.yaml**:
```yaml
#@goal(signal-cli-running)
#@description("signal-cli daemon accepting JSON-RPC connections")
#@requires(signal-cli-installed)

satisfied-when:
  - tcp-check:
      host: localhost
      port: ${casehub.signal.tcp-port:7583}

achieve:
  - managed-process:
      command: signal-cli
      args: [daemon, --tcp, "localhost:${casehub.signal.tcp-port:7583}", --config, "${casehub.signal.config-dir:~/.casehub/signal/}"]
      pid-file: "${casehub.signal.config-dir:~/.casehub/signal/}/signal-cli.pid"
```

**signal-registered.yaml**: Unchanged — JSON-RPC `register` and `verify` calls work identically over TCP.

### Per-User Config Isolation

```
~/.casehub/signal/              (chmod 700)
├── data/                       signal-cli data directory
│   ├── accounts.json           account registry
│   └── +447700900001/          per-account crypto keys + sessions
│       ├── identity/
│       ├── sessions/
│       └── sender-keys/
└── signal-cli.pid              daemon PID file
```

Created by `SignalDaemonManager.start()`. Each account's crypto material is isolated in its own subdirectory by signal-cli natively.

### Registration Flow (End-to-End)

1. User opens wizard at `/credential-form?connector=signal&wizard=true`
2. **signal-number** goal: user enters phone number (or selects from Numbrrs)
3. **signal-cli-installed** goal: wizard checks `which signal-cli`
   - Missing → shows "Install signal-cli" button + `brew install signal-cli` command
   - User clicks button or runs command themselves
4. **signal-cli-running** goal: `SignalDaemonManager.ensureRunning()` starts daemon
   - Creates config dir, starts `signal-cli daemon --tcp 7583`
   - Connectivity check passes (TCP connect to 7583)
5. **signal-registered** goal: setup playbook executes
   - `register` JSON-RPC call with phone number
   - If CAPTCHA required: intervention tool prompts user
   - SMS verification code arrives via Numbrrs (backward chaining)
   - `verify` JSON-RPC call with code
6. Connector → READY

### Connectivity Check

The health endpoint changes from HTTP (`http://localhost:7583/api/v1/rpc`) to TCP connect test. The `ConnectivityChecker` needs a `tcp://` scheme handler:

```java
// In ConnectivityChecker
if (endpoint.startsWith("tcp://")) {
    var uri = URI.create(endpoint);
    try (var socket = new Socket()) {
        socket.connect(new InetSocketAddress(uri.getHost(), uri.getPort()), 5000);
        return ConnectivityResult.connected(endpoint);
    } catch (IOException e) {
        return ConnectivityResult.unreachable(endpoint, e.getMessage());
    }
}
```

### What Gets Deleted

- `SignalWebSocket.java` — replaced by `SignalTcpTransport` inbound notifications
- HTTP transport code in `SignalClient.jsonRpc()` — replaced by TCP
- `api-url` manifest field — becomes internal config
- REST-style attachment download in `SignalClient.downloadAttachment()` — needs TCP equivalent or signal-cli file path resolution

### Migration

Existing deployments using signal-cli-rest-api: this is a breaking change (D2). The REST intermediary is no longer supported. Users must switch to native signal-cli daemon. Migration path: install signal-cli, re-register (crypto keys don't transfer between signal-cli-rest-api and native signal-cli).

## References

- #390 — original Signal redesign design (per-user config dirs, phone-number-only)
- #391 — process isolation SPI (concluded signal-cli doesn't need it)
- signal-cli documentation: JSON-RPC daemon mode
- SignalClient.java — existing JSON-RPC implementation over HTTP
- Connector manifest survey — Signal is the only process-dependent connector
