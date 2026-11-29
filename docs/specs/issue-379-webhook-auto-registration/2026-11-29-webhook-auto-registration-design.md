# Webhook Auto-Registration — Setup Playbook Auto-Trigger

**Issue:** casehubio/connectors#379 (Phase 4 of #356 ConnectorLifecycle epic)
**Branch:** issue-379-webhook-auto-registration
**Date:** 2026-11-29

## Problem

`ConnectorSetupExecutor` (#354) can execute setup playbooks, but only when `connectorSetup()` is called explicitly via the MCP tool. Telegram's webhook playbook, Signal's registration playbook — they work, but nothing triggers them when credentials are first stored. The setup path is manual where it should be automatic.

Additionally, runtime components (`InboundConnectorService`, `GmailWatchManager`, `CommandService`) manage their own activation lifecycle independently of the connector status system. They start eagerly at boot regardless of whether their connector is configured and ready.

## Scope

1. **Auto-trigger mechanism** — fire setup playbooks automatically when credentials are stored
2. **Runtime activation observers** — start runtime components when connectors become READY
3. **New setup playbooks** — Gmail Pub/Sub infrastructure validation, Discord bot token validation
4. **New manifest** — `email-google-inbound` connector manifest
5. **CommandService deferred registration** — `CommandService` migration to deferred registration with `ScopedHandlerRegistry` (registry types designed separately under casehubio/platform#1016)

Out of scope: WhatsApp manifest/playbook, async UI for setup progress, health monitoring infrastructure.

### Deferred from Phase 4 (#356)

These Phase 4 items are out of scope for this spec and tracked separately:

- **Cross-connector flows** (Signal registration via SMS provider) — requires `PlatformRegistration` SPI and cross-module dependency resolution. Tracked as casehubio/connectors#TBD.
- **Guided setup for external dashboards** (Slack workspace configuration, Discord developer portal) — requires browser automation or step-by-step guided flows. Tracked as casehubio/connectors#TBD.

Phase 4 is not complete when this spec ships. The epic (#356) status should reflect the remaining items.

## Architecture

Three layers:

```
Credential stored
  → CredentialStored event (async, virtual thread)
    → ConnectorSetupExecutor.execute()
      → SETTING_UP → playbook runs → READY
        → ConnectorSetupCompleted event
          → Runtime observers activate
```

### Principle: setup is the gate, not the ongoing operator

Setup playbooks handle one-time platform registration (webhook URLs, phone verification, credential validation). They prove the connector CAN work, then mark it READY. Runtime components observe READY and activate — they own the ongoing lifecycle (reconnection, renewal, re-registration).

## Changes to existing code

### ConnectorStatus enum

Add `SETTING_UP` to `connectors-api/.../ConnectorStatus.java`:

```java
public enum ConnectorStatus { READY, UNCONFIGURED, ERROR, DEGRADED, SETTING_UP }
```

`updateStatus()` (credential-based recomputation) must skip connectors in `SETTING_UP` state — a running playbook owns the status transition.

### ConnectorSetupExecutor changes

Four new behaviours:

1. **SETTING_UP guard** — before running the playbook, atomically set status to `SETTING_UP`. If status is already `SETTING_UP`, return "setup in progress" (concurrent exclusion).
2. **Fire event on BOTH success paths** — after `setStatus(READY)`, fire `ConnectorSetupCompleted(connectorId, status)`. This applies to both the playbook-success path AND the no-playbook path (`setupPlaybook == null`). Without this, runtime observers would never activate for connectors without setup playbooks.
3. **Idempotency update** — existing check expands: `READY && !force → skip` becomes `(READY || SETTING_UP) && !force → skip`.
4. **CDI event injection** — inject `Event<ConnectorSetupCompleted>` via the CDI constructor. The test-friendly constructors accept a `Consumer<ConnectorSetupCompleted>` callback instead, following the pattern already used by `ConnectorsBeans` → `InboundConnectorService` (which passes `Event<InboundMessage>::fireAsync` as a `Consumer`).

### CredentialFormService

`submitCredentials()` currently calls `registry.updateStatusByCredentialKey(credentialKey)` after storing credentials. This call is **removed** — the auto-trigger handles status transitions. Instead, fire `CredentialStored(credentialKey)` as an async CDI event after credential storage.

Removing `updateStatusByCredentialKey()` from the credential storage path eliminates a race condition: without it, the status would transition to READY before the auto-trigger fires, causing the executor to skip the setup playbook entirely. The auto-trigger is now the sole owner of credential-triggered status transitions.

### OAuthConsentService

`exchangeCode()` stores OAuth tokens and currently calls `registry.updateStatusByCredentialKey(credentialKey)` after token storage. Same change: **remove** `updateStatusByCredentialKey()`, fire `CredentialStored(credentialKey)` instead. This path handles all OAuth2 connectors (Google family, Microsoft family, GitHub, TrueLayer).

Since Gmail is an OAuth connector (family: google), its auto-trigger path goes through `exchangeCode()`, not `submitCredentials()`. Without this change, the Gmail playbook would never auto-trigger.

## New CDI event types

Both in the `graphql` module (keeps `connectors-api` CDI-free):

```java
public record CredentialStored(String credentialKey) {}
public record ConnectorSetupCompleted(String connectorId, ConnectorStatus status) {}
```

## Auto-trigger wiring

### SetupAutoTrigger

New `@ApplicationScoped` bean in `graphql`:

```java
@ApplicationScoped
public class SetupAutoTrigger {

    @Inject ConnectorRegistry registry;
    @Inject ConnectorSetupExecutor executor;

    public void onCredentialStored(@ObservesAsync CredentialStored event) {
        registry.connectorsByCredentialKey(event.credentialKey())
            .forEach(connectorId -> executor.execute(connectorId, false, false));
    }
}
```

`connectorsByCredentialKey(String)` is a new method on `ConnectorRegistry` — iterates registered manifests and returns connector IDs whose `credentialKey()` matches the given key. For connectors with an auth family (e.g. `family: google`), `credentialKey()` returns the family name; for connectors without a family (Telegram, Signal, Discord), it returns the connector `id`. This logic already exists in `updateStatusByCredentialKey()` (line 76-78 of `ConnectorRegistry.java`); the new method exposes the same mapping.

`@ObservesAsync` decouples the trigger from `submitCredentials()` — the credential store returns immediately while setup runs on a managed thread.

## Runtime activation observers

Three observer beans in `graphql`, each listening for `ConnectorSetupCompleted`:

### InboundConnectorActivator

```java
@ApplicationScoped
public class InboundConnectorActivator {

    @Inject InboundConnectorService inboundService;

    public void onSetupCompleted(@ObservesAsync ConnectorSetupCompleted event) {
        if (event.status() == ConnectorStatus.READY) {
            inboundService.start(event.connectorId());
        }
    }
}
```

`InboundConnectorService` changes:

1. **New overload** — `start(connectorId)` starts a single named inbound connector by looking it up in `pullRegistry`.
2. **Boot-time gating** — `InboundConnectorService` gains a `ConnectorRegistry` constructor parameter. The existing `start()` method (called by `ConnectorsBeans.onStart()` at boot) filters `pullRegistry` to only start connectors whose status is `READY`. Currently it starts all connectors unconditionally — `pullRegistry.values().forEach(c -> c.start(...))` with no status check.
3. **Producer update** — `ConnectorsBeans.inboundConnectorService()` passes `ConnectorRegistry` to the constructor.

Only pull-based connectors (`InboundConnector`) need this — webhook connectors are passive.

### GmailWatchActivator

```java
@ApplicationScoped
public class GmailWatchActivator {

    @Inject GmailWatchManager watchManager;

    public void onSetupCompleted(@ObservesAsync ConnectorSetupCompleted event) {
        if (event.status() == ConnectorStatus.READY
                && "email-google-inbound".equals(event.connectorId())) {
            watchManager.refreshWatches();
        }
    }
}
```

`GmailWatchManager` changes:

1. **Visibility** — `refreshWatches()` changes from `private` to `public`. `GmailWatchActivator` is in `graphql`; `GmailWatchManager` is in `email-google-inbound` — cross-package access requires `public`.
2. **READY gate** — `GmailWatchManager` gains a `ConnectorRegistry` constructor parameter. `onStartup()` checks `registry.status("email-google-inbound") == READY` before calling `refreshWatches()`. The existing `pubsubTopic.isBlank()` check is necessary but not sufficient — it verifies config is present, not that the connector is set up.

### CommandRegistrationActivator

```java
@ApplicationScoped
public class CommandRegistrationActivator {

    @Inject CommandService commandService;

    public void onSetupCompleted(@ObservesAsync ConnectorSetupCompleted event) {
        if (event.status() == ConnectorStatus.READY) {
            commandService.registerForPlatform(event.connectorId());
        }
    }
}
```

`CommandService.registerForPlatform(connectorId)` is a new method. It resolves the `ChatPlatform` instance by matching `connectorId` against `platform.id()` in its stored platforms list, then calls `platform.commands().registerAll(definitions)`. The constructor changes to defer registration — stores platforms and definitions but doesn't register until triggered. At boot, only platforms already READY get registered.

## New setup playbooks

### Discord setup playbook

New file: `playbooks/src/main/playbooks/discord-setup.yaml`

```yaml
steps:
  - health-check:
      url: "https://discord.com/api/v10/users/@me"
      headers:
        Authorization: "Bot {bot-token}"
      expected-status: 200
```

Validates the bot token. Command registration is a runtime concern handled by `CommandRegistrationActivator` after READY.

Discord's `connector-manifest.yaml` gains: `setup-playbook: playbooks/discord-setup.yaml`

### Gmail push setup playbook

New file: `playbooks/src/main/playbooks/gmail-push-setup.yaml`

```yaml
steps:
  - health-check:
      url: "https://www.googleapis.com/gmail/v1/users/me/profile"
      headers:
        Authorization: "Bearer {access-token}"
      expected-status: 200
```

Validates Google API credentials. Pub/Sub topic configuration is validated by the executor's variable resolution.

### New manifest: email-google-inbound

New file: `email-google-inbound/src/main/resources/META-INF/connector-manifest.yaml`

```yaml
connector:
  id: email-google-inbound
  platform: email
  description: "Gmail Push Notifications — Pub/Sub-based real-time inbox events"
  auth:
    type: oauth2
    family: google
  provides:
    - capability: email
      sub: [push]
  setup-playbook: playbooks/gmail-push-setup.yaml
  health:
    endpoint: "https://www.googleapis.com/gmail/v1/users/me/profile"
    interval: 60s
```

This follows the existing Google family pattern — `email-google`, `contacts-google`, `calendar-google`, and `document-google` all declare `family: google` with no explicit token fields. `credentialKey()` returns `"google"`, so credentials stored via the Google OAuth consent flow (under key `"google"`) are automatically matched. Declaring an explicit `access-token` field would break this — `credentialKey()` would return `"email-google-inbound"`, and tokens stored under `"google"` would never match.

### Signal and Telegram — no playbook changes

Signal's `signal-registration.yaml` and Telegram's `telegram-webhook-setup.yaml` are unchanged. Signal's WebSocket connectivity is a health concern, not setup. After phone registration → READY → `InboundConnectorActivator` starts the WebSocket.

### Playbook scope summary

| Connector | Playbook does | Runtime observer does | Existing? |
|-----------|--------------|----------------------|-----------|
| Telegram | health-check + setWebhook | Nothing (passive webhook) | Yes, unchanged |
| Signal | health-check + phone registration | Start WebSocket | Yes, unchanged |
| Gmail | validate API credentials | refreshWatches (per-user) | New |
| Discord | validate bot token | Register slash commands | New |

## CommandService migration

The `Handler<C,R>` dispatch registry types (`Handler`, `NamedHandlerRegistry`, `ScopedHandlerRegistry`, `MatchingHandlerRegistry`) are defined in `platform-api` under their own epic (casehubio/platform#1016) and designed in a separate spec. This spec describes only how `CommandService` uses them.

### CommandService deferred registration

`CommandService` currently registers commands eagerly in its constructor — it iterates all `ChatPlatform` instances and calls `platform.commands().registerAll(definitions)`. This means command registration happens at boot regardless of whether the platform's connector is READY.

The migration:

1. `CommandService` constructor stores platforms and definitions but **defers registration**. No `registerAll()` calls at construction time.
2. New method `registerForPlatform(String connectorId)` — resolves the `ChatPlatform` by matching `connectorId` against `platform.id()`, then calls `platform.commands().registerAll(definitions)`.
3. At boot, only platforms already READY get registered (the constructor checks `ConnectorRegistry` status).
4. `CommandRegistrationActivator` calls `registerForPlatform()` when a connector becomes READY post-boot.

The dispatch side delegates to `ScopedHandlerRegistry<CommandInvocation, CommandResponse, String>` (platform ID as scope key). This dependency is on casehubio/platform#1016 — the `CommandService` migration (casehubio/connectors#385) is sequenced after the registry types exist.

## MCP tool visibility

`ConnectorLifecycleOperations.connectorStatus()` returns `ConnectorDetailedStatus` which includes `setupStatus`. With the new `SETTING_UP` state, `setupStatus` gains three values:

- `NOT_RUN` — no setup has been attempted
- `IN_PROGRESS` — setup playbook is currently running (connector status is `SETTING_UP`)
- `COMPLETED` — setup finished (connector status is `READY` or `ERROR`)

An agent calling `connectorSetup()` while an auto-triggered setup is running gets "setup in progress" via the `SETTING_UP` guard. The agent can query `connectorStatus()` to see `IN_PROGRESS` and poll until it resolves.

## Testing

### Unit tests

| Test | What it verifies |
|------|-----------------|
| `SetupAutoTriggerTest` | credentialKey → connectorId mapping, executor called per connector |
| `ConnectorSetupExecutorTest` (extended) | SETTING_UP guard prevents concurrent runs, event fired on READY |
| `InboundConnectorActivatorTest` | observer starts inbound connector only on READY |
| `GmailWatchActivatorTest` | observer triggers refreshWatches only for email-google-inbound |
| `CommandRegistrationActivatorTest` | observer registers commands on READY |
| `CommandServiceDeferredRegistrationTest` | deferred registration, `registerForPlatform()`, boot-time gating |

### Integration tests

1. **End-to-end auto-trigger:** Store Telegram credentials → verify `CredentialStored` event fires → `ConnectorSetupExecutor` runs Telegram playbook → status transitions UNCONFIGURED → SETTING_UP → READY → `ConnectorSetupCompleted` event fires
2. **Concurrent exclusion:** Two simultaneous credential stores for the same connector → only one playbook runs, second returns "setup in progress"
3. **Incomplete credentials:** Store partial credentials → trigger fires, executor returns immediately (missing fields), status stays UNCONFIGURED

## Changes summary

| File | Change |
|------|--------|
| `connectors-api/.../ConnectorStatus.java` | Add `SETTING_UP` |
| `connectors-api/.../ConnectorRegistry.java` | Add `connectorsByCredentialKey()`, guard `updateStatus()` against `SETTING_UP` |
| `connectors-api/.../InboundConnectorService.java` | Add `start(connectorId)` overload, add `ConnectorRegistry` for boot-time READY gating |
| `graphql/.../ConnectorSetupExecutor.java` | Add SETTING_UP guard, fire `ConnectorSetupCompleted` on both paths, inject `Event<ConnectorSetupCompleted>` |
| `graphql/.../CredentialFormService.java` | Remove `updateStatusByCredentialKey()`, fire `CredentialStored` event from `submitCredentials()` |
| `graphql/.../OAuthConsentService.java` | Remove `updateStatusByCredentialKey()`, fire `CredentialStored` event from `exchangeCode()` |
| `graphql/.../CredentialStored.java` | **New.** CDI event record |
| `graphql/.../ConnectorSetupCompleted.java` | **New.** CDI event record |
| `graphql/.../SetupAutoTrigger.java` | **New.** Credential-to-setup bridge observer |
| `graphql/.../InboundConnectorActivator.java` | **New.** Starts inbound connectors on READY |
| `graphql/.../GmailWatchActivator.java` | **New.** Triggers Gmail watch registration on READY |
| `graphql/.../CommandRegistrationActivator.java` | **New.** Triggers command registration on READY |
| `core/.../ConnectorsBeans.java` | Pass `ConnectorRegistry` to `InboundConnectorService` producer |
| `chat-spi/.../CommandService.java` | Defer registration, add `registerForPlatform()`, add `ConnectorRegistry` for boot-time gating |
| `email-google-inbound/.../GmailWatchManager.java` | Make `refreshWatches()` public, inject `ConnectorRegistry`, add READY gate on startup |
| `email-google-inbound/src/main/resources/META-INF/connector-manifest.yaml` | **New.** Gmail push connector manifest (family: google) |
| `chat-discord/src/main/resources/META-INF/connector-manifest.yaml` | Add `setup-playbook` |
| `playbooks/src/main/playbooks/discord-setup.yaml` | **New.** Discord bot token validation |
| `playbooks/src/main/playbooks/gmail-push-setup.yaml` | **New.** Gmail API credential validation |

## References

- `graphql/.../ConnectorSetupExecutor.java` — existing setup orchestration (#354)
- `graphql/.../ConnectorLifecycleOperations.java` — MCP tool endpoint
- `graphql/.../CredentialFormService.java` — credential storage (API key / bot-token path)
- `graphql/.../OAuthConsentService.java` — credential storage (OAuth2 token exchange path)
- `connectors-api/.../ConnectorRegistry.java` — status tracking
- `email-google-inbound/.../GmailWatchManager.java` — existing watch registration
- `chat-spi/.../CommandService.java` — existing command dispatch
- `connectors-api/.../InboundConnectorService.java` — inbound connector lifecycle
- `chat-signal/.../SignalInboundConnector.java` — Signal WebSocket connector
- casehubio/connectors#354 spec — setup playbook execution design
- casehubio/connectors#356 spec — ConnectorLifecycle Phase 1 design
- casehubio/platform#1016 — generic handler dispatch registry epic
- casehubio/connectors#385 — connectors handler migration issue
