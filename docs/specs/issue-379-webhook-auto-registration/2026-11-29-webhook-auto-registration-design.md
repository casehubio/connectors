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
5. **Generic handler registry** — `Handler<C,R>` dispatch infrastructure in `platform-api`; `CommandService` migration to `ScopedHandlerRegistry`

Out of scope: WhatsApp manifest/playbook, async UI for setup progress, health monitoring infrastructure.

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

Three new behaviours:

1. **SETTING_UP guard** — before running the playbook, atomically set status to `SETTING_UP`. If status is already `SETTING_UP`, return "setup in progress" (concurrent exclusion).
2. **Fire event on success** — after `setStatus(READY)`, fire `ConnectorSetupCompleted(connectorId, status)`.
3. **Idempotency update** — existing check expands: `READY && !force → skip` becomes `(READY || SETTING_UP) && !force → skip`.

### CredentialFormService

After `submitCredentials()` stores credentials and updates the registry, fire `CredentialStored(credentialKey)` as an async CDI event. The credential key maps to connector IDs through the manifest family system.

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

`connectorsByCredentialKey(String)` is a new method on `ConnectorRegistry` — iterates registered manifests and returns connector IDs whose auth family matches the credential key. This mapping already exists implicitly (manifests declare `auth.family`); the method makes it queryable.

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

`InboundConnectorService.start(connectorId)` is a new overload — starts a single named inbound connector. The existing no-arg `start()` (called at startup) continues to start all connectors already READY. Only pull-based connectors (`InboundConnector`) need this — webhook connectors are passive.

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

`GmailWatchManager.onStartup()` gains a READY gate: skip `refreshWatches()` if the connector isn't READY.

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
id: email-google-inbound
name: Gmail Push Notifications
family: google
auth:
  type: oauth2
  fields:
    - name: access-token
      required: true
setup-playbook: playbooks/gmail-push-setup.yaml
health:
  endpoint: "https://www.googleapis.com/gmail/v1/users/me/profile"
  interval: 60s
```

### Signal and Telegram — no playbook changes

Signal's `signal-registration.yaml` and Telegram's `telegram-webhook-setup.yaml` are unchanged. Signal's WebSocket connectivity is a health concern, not setup. After phone registration → READY → `InboundConnectorActivator` starts the WebSocket.

### Playbook scope summary

| Connector | Playbook does | Runtime observer does | Existing? |
|-----------|--------------|----------------------|-----------|
| Telegram | health-check + setWebhook | Nothing (passive webhook) | Yes, unchanged |
| Signal | health-check + phone registration | Start WebSocket | Yes, unchanged |
| Gmail | validate API credentials | refreshWatches (per-user) | New |
| Discord | validate bot token | Register slash commands | New |

## Generic Handler<C,R> dispatch registry

### Motivation

Survey across all casehub repositories found 20 instances of the same dispatch pattern. Every repo reimplements: collect named handlers, dispatch by name or predicate. No shared abstraction exists.

### New types in platform-api

Zero dependencies (pure Java), placed in `platform-api`:

```java
@FunctionalInterface
public interface Handler<C, R> {
    R handle(C context);
}
```

#### NamedHandlerRegistry — O(1) name-based dispatch

```java
public class NamedHandlerRegistry<C, R> {
    void register(String name, Handler<C, R> handler);
    R dispatch(String name, C context);
    Set<String> names();
}
```

#### ScopedHandlerRegistry — O(1) scoped name-based dispatch

```java
public class ScopedHandlerRegistry<C, R, K> {
    void register(K scope, String name, Handler<C, R> handler);
    void registerGlobal(String name, Handler<C, R> handler);
    R dispatch(K scope, String name, C context);
    Set<String> names(K scope);
}
```

#### MatchingHandlerRegistry — O(n) predicate-based dispatch

```java
public class MatchingHandlerRegistry<C, R> {
    void register(Handler<C, R> handler, Predicate<C> matcher);
    void register(Handler<C, R> handler, Predicate<C> matcher, int priority);
    R dispatch(C context);          // first match
    List<R> dispatchAll(C context);  // all matches
}
```

### CommandService migration

`CommandService` in `chat-spi` delegates to `ScopedHandlerRegistry<CommandInvocation, CommandResponse, String>` where the key is the platform ID. Its dispatch method delegates to the registry. Registration with external platforms (Discord API, Slack API) remains a lifecycle concern triggered by `CommandRegistrationActivator`.

### Epic: casehubio/platform#1016

9 child issues filed across 9 repos for incremental migration of remaining 18 instances.

## Testing

### Unit tests

| Test | What it verifies |
|------|-----------------|
| `SetupAutoTriggerTest` | credentialKey → connectorId mapping, executor called per connector |
| `ConnectorSetupExecutorTest` (extended) | SETTING_UP guard prevents concurrent runs, event fired on READY |
| `InboundConnectorActivatorTest` | observer starts inbound connector only on READY |
| `GmailWatchActivatorTest` | observer triggers refreshWatches only for email-google-inbound |
| `CommandRegistrationActivatorTest` | observer registers commands on READY |
| `NamedHandlerRegistryTest` | register, dispatch, unknown name handling |
| `ScopedHandlerRegistryTest` | scoped + global registration, scope isolation |
| `MatchingHandlerRegistryTest` | first-match, all-match, priority ordering |

### Integration tests

1. **End-to-end auto-trigger:** Store Telegram credentials → verify `CredentialStored` event fires → `ConnectorSetupExecutor` runs Telegram playbook → status transitions UNCONFIGURED → SETTING_UP → READY → `ConnectorSetupCompleted` event fires
2. **Concurrent exclusion:** Two simultaneous credential stores for the same connector → only one playbook runs, second returns "setup in progress"
3. **Incomplete credentials:** Store partial credentials → trigger fires, executor returns immediately (missing fields), status stays UNCONFIGURED

## Changes summary

| File | Change |
|------|--------|
| `connectors-api/.../ConnectorStatus.java` | Add `SETTING_UP` |
| `connectors-api/.../ConnectorRegistry.java` | Add `connectorsByCredentialKey()`, guard `updateStatus()` against `SETTING_UP` |
| `graphql/.../ConnectorSetupExecutor.java` | Add SETTING_UP guard, fire `ConnectorSetupCompleted` event |
| `graphql/.../CredentialFormService.java` | Fire `CredentialStored` event from `submitCredentials()` |
| `graphql/.../CredentialStored.java` | **New.** CDI event record |
| `graphql/.../ConnectorSetupCompleted.java` | **New.** CDI event record |
| `graphql/.../SetupAutoTrigger.java` | **New.** Credential-to-setup bridge observer |
| `graphql/.../InboundConnectorActivator.java` | **New.** Starts inbound connectors on READY |
| `graphql/.../GmailWatchActivator.java` | **New.** Triggers Gmail watch registration on READY |
| `graphql/.../CommandRegistrationActivator.java` | **New.** Triggers command registration on READY |
| `connectors-api/.../InboundConnectorService.java` | Add `start(connectorId)` overload |
| `chat-spi/.../CommandService.java` | Defer registration, add `registerForPlatform()`, delegate dispatch to `ScopedHandlerRegistry` |
| `email-google-inbound/.../GmailWatchManager.java` | Add READY status gate on startup |
| `email-google-inbound/src/main/resources/META-INF/connector-manifest.yaml` | **New.** Gmail push connector manifest |
| `chat-discord/src/main/resources/META-INF/connector-manifest.yaml` | Add `setup-playbook` |
| `playbooks/src/main/playbooks/discord-setup.yaml` | **New.** Discord bot token validation |
| `playbooks/src/main/playbooks/gmail-push-setup.yaml` | **New.** Gmail API credential validation |
| **platform-api** (cross-repo) | |
| `platform-api/.../handler/Handler.java` | **New.** `@FunctionalInterface Handler<C, R>` |
| `platform-api/.../handler/NamedHandlerRegistry.java` | **New.** Name-based dispatch |
| `platform-api/.../handler/ScopedHandlerRegistry.java` | **New.** Scoped name-based dispatch |
| `platform-api/.../handler/MatchingHandlerRegistry.java` | **New.** Predicate-based dispatch |

## References

- `graphql/.../ConnectorSetupExecutor.java` — existing setup orchestration (#354)
- `graphql/.../ConnectorLifecycleOperations.java` — MCP tool endpoint
- `graphql/.../CredentialFormService.java` — credential storage
- `connectors-api/.../ConnectorRegistry.java` — status tracking
- `email-google-inbound/.../GmailWatchManager.java` — existing watch registration
- `chat-spi/.../CommandService.java` — existing command dispatch
- `connectors-api/.../InboundConnectorService.java` — inbound connector lifecycle
- `chat-signal/.../SignalInboundConnector.java` — Signal WebSocket connector
- casehubio/connectors#354 spec — setup playbook execution design
- casehubio/connectors#356 spec — ConnectorLifecycle Phase 1 design
- casehubio/platform#1016 — generic handler dispatch registry epic
- casehubio/connectors#385 — connectors handler migration issue
