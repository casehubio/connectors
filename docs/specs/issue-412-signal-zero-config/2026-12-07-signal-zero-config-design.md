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

### `signal-cli` module — transport layer

**SignalTcpTransport** (new): Persistent connection to signal-cli daemon over Unix socket (default) or TCP (fallback). Handles:
- Newline-delimited JSON framing (`\n`-terminated messages)
- Outbound JSON-RPC request/response correlation via `id` field
- Inbound JSON-RPC notifications (push messages — no `id` field)
- Reconnection with exponential backoff on connection loss
- In-flight recovery: treat pending sends as failed on disconnect (Signal protocol deduplicates at recipient)
- Thread-safe request multiplexing

Transport selection via `casehub.signal.transport` config:
- `socket` (default): `UnixDomainSocketAddress` → `SocketChannel.open(StandardProtocolFamily.UNIX)` (Java 21)
- `tcp`: standard `Socket` to `host:port`

**SignalClient**: Rewrite `jsonRpc()` from HTTP to `SignalTcpTransport`. Same JSON-RPC payload format, same public API. All methods unchanged.

**SignalClient.downloadAttachment()**: Rewrite from HTTP GET to filesystem read. Attachments are at `<config-dir>/data/attachments/<id>`. Requires `casehub.signal.config-dir` config property.

**SignalWebSocket**: Delete. Inbound messages arrive as JSON-RPC notifications on the same transport connection.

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
  health:
    type: json-rpc
    socket: "${casehub.signal.socket-path:~/.casehub/signal/signal-cli.sock}"
    method: version
    interval: "30s"
```

Health check uses JSON-RPC `version` call over the transport connection (D8), not a raw socket probe.

**SignalChatPlatform / SignalInboundConnector**: Constructor args change from `apiUrl` string to `SignalTcpTransport` bean. Shared connection for the entire application.

### Goal YAML changes

**signal-cli-installed.yaml**: Add `offer-install` achieve type with auto button + manual command:
```yaml
achieve:
  - offer-install:
      auto:
        - when: ${platform.os} == 'macos'
          process: { command: brew, args: [install, signal-cli] }
      manual:
        - when: ${platform.os} == 'macos'
          instruction: "brew install signal-cli"
        - when: ${platform.os} == 'linux'
          instruction: "Download from github.com/AsamK/signal-cli/releases"
```
Note: `apt install signal-cli` is factually incorrect — signal-cli is not in standard Debian/Ubuntu repos.

**signal-cli-running.yaml**: Health check changes to Unix socket + JSON-RPC version call:
```yaml
satisfied-when:
  - json-rpc:
      socket: "${casehub.signal.socket-path:~/.casehub/signal/signal-cli.sock}"
      method: version

achieve:
  - managed-process:
      command: signal-cli
      args: [daemon, --socket, "${casehub.signal.socket-path:~/.casehub/signal/signal-cli.sock}", --config, "${casehub.signal.config-dir:~/.casehub/signal/}"]
```

**signal-registered.yaml**: Registration steps change from HTTP JSON-RPC to socket JSON-RPC:
```yaml
achieve:
  - json-rpc:
      socket: "${casehub.signal.socket-path:~/.casehub/signal/signal-cli.sock}"
      method: register
      params: { account: "${number}" }
```

### Shared Config Properties

| Property | Default | Used by |
|----------|---------|---------|
| `casehub.signal.socket-path` | `~/.casehub/signal/signal-cli.sock` | Connector transport, goal YAML daemon args, goal YAML health checks, goal YAML registration |
| `casehub.signal.config-dir` | `~/.casehub/signal/` | Goal YAML daemon args, connector attachment resolution |
| `casehub.signal.transport` | `socket` | Connector only — `tcp` overrides to TCP fallback |
| `casehub.signal.tcp-host` | `localhost` | Only when transport=tcp |
| `casehub.signal.tcp-port` | `7583` | Only when transport=tcp |

### Cross-Module Changes

**HealthDeclaration** (connectors-api): Add `type` field. Values: `http` (default, existing behaviour), `json-rpc` (new). When `type: json-rpc`, `ConnectorLifecycleOperations` dispatches to connector-managed health check instead of `ConnectivityChecker`. Backward-compatible — existing manifests without `type` field default to `http`.

**Goal system** (casehub-desiredstate): `json-rpc` step type extended with `socket` parameter alongside existing `url`. When `socket` present, step opens Unix domain socket. When `url` present, existing HTTP behaviour applies.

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

- `SignalWebSocket.java` — replaced by transport notifications
- HTTP transport in `SignalClient.jsonRpc()` — replaced by socket
- `api-url` manifest field — internal config only
- REST attachment download — replaced by filesystem read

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
