# Connectors Handler Migration Design

**Issue:** casehubio/connectors#385
**Parent:** casehubio/platform#1016 (Generic handler dispatch registry)
**Date:** 2026-12-01

## Context

Platform#1016 delivered a generic handler dispatch infrastructure in `platform-api`
(`io.casehub.platform.api.handler`): `Handler<C,R>`, `NamedHandlerRegistry<C,R>`,
`ScopedHandlerRegistry<C,R,K>`, `MatchingHandlerRegistry<C,R>`, and `VoidHandler<C>`.

The connectors repo has two instances of the same dispatch pattern — a Map of handlers
keyed by name, with CDI discovery and name-based dispatch:

| Instance | Module | Current type | Dispatch |
|----------|--------|-------------|----------|
| `CommandService` | chat-spi | `Map<String, CommandHandler>` | `handlers.get(commandName)` |
| `InvokeService` | chat-teams | `Map<String, InvokeHandler>` | `handlers.get(request.name())` |

Both are straightforward name-based dispatch. Neither uses scoping.

## Design

### Interface adaptation

Both `CommandHandler` and `InvokeHandler` already have `handle()` methods matching
the `Handler<C,R>` SAM:

- `CommandHandler.handle(CommandInvocation): CommandResponse`
- `InvokeHandler.handle(InvokeRequest): InvokeResponse`

Each interface extends `Handler<C,R>` directly. No changes to implementations.

```java
public interface CommandHandler extends Handler<CommandInvocation, CommandResponse> {
    CommandDefinition definition();
    @Override CommandResponse handle(CommandInvocation invocation);
}

public interface InvokeHandler extends Handler<InvokeRequest, InvokeResponse> {
    String name();
    @Override InvokeResponse handle(InvokeRequest request);
}
```

### CommandService migration

Replace `Map<String, CommandHandler>` with `NamedHandlerRegistry<CommandInvocation, CommandResponse>`.

**Constructor:** Iterate `List<CommandHandler>`, register each with
`registry.register(handler.definition().name(), handler)`. The duplicate-name guard
stays in the constructor — `NamedHandlerRegistry.register()` does a silent `put()`,
so explicit checking is needed to preserve the existing fail-fast behaviour.

**dispatch():** Wrap `registry.dispatch()` to preserve the existing fallback: return
`CommandResponse.Immediate("Unknown command: ...")` on miss instead of throwing
`IllegalArgumentException`. Use `registry.contains(name)` to check before dispatching.

**definitions():** Unchanged — still derives from the `CommandHandler` list held at
construction time (the registry doesn't store the original handler objects in a
retrievable way, so the definitions list is built separately).

**Registration side unchanged:** `registerForPlatform()` and platform command
publishing use the definitions list, not the dispatch registry.

### InvokeService migration

Replace `Map<String, InvokeHandler>` with `NamedHandlerRegistry<InvokeRequest, InvokeResponse>`.

**Constructor:** Iterate `List<InvokeHandler>`, register each with
`registry.register(handler.name(), handler)`. Same duplicate-name guard pattern.

**dispatch():** Wrap `registry.dispatch()` to preserve fail-safe behaviour: return
`InvokeResponse.Accepted()` on miss (no handler) and on exception (handler failure).
Use `registry.contains(name)` before dispatching, catch exceptions around the dispatch
call.

### What doesn't change

- CDI wiring in `TeamsBeans` and `ChatBeans` — still produce the same service beans
  from `@All List<CommandHandler>` / `@All List<InvokeHandler>`
- `TeamsInboundConnector.handleInvoke()` — calls `invokeService.dispatch()` unchanged
- All 4 ref InvokeHandler implementations — `name()` + `handle()` unchanged
- All CommandHandler implementations — `definition()` + `handle()` unchanged
- `InvokeRequest`, `InvokeResponse`, `CommandInvocation`, `CommandResponse` types
- `InvokeResponseSerializer`, `ComposeAttachment`

### Tests

Existing tests should pass with minimal changes:
- `InvokeServiceTest` — constructs service directly, calls dispatch
- `InvokeServiceCdiTest` — CDI integration, verifies discovery + dispatch
- `TeamsInvokeFlowTest` — end-to-end invoke flow
- `CommandServiceTest` — dispatch, unknown command, duplicate guard, definitions

No new test classes needed. The migration is internal — external behaviour is preserved.

## References

- `platform-api/.../handler/Handler.java` — generic handler interface
- `platform-api/.../handler/NamedHandlerRegistry.java` — name-based dispatch registry
- `chat-spi/.../command/CommandService.java` — current CommandService implementation
- `chat-teams/.../teams/InvokeService.java` — current InvokeService implementation
- Session 1 work notes — established migration patterns (InvokeHandler bridge, Matcher bridge)
- casehubio/platform#1016 — parent epic
- casehubio/connectors#385 — this issue
