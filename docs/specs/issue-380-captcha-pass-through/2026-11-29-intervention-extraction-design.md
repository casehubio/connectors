# Intervention Infrastructure Extraction

**Issue:** casehubio/connectors#380
**Date:** 2026-11-29

## Problem

The intervention queue (pause automated flow, hand off to human for CAPTCHA solving, resume) is locked inside `WebPlatform` in `web-spi`/`web`. Connector setup flows — specifically automated OAuth consent driven by Playwright that encounters a CAPTCHA — cannot use it without depending on the entire web platform stack.

## Design

### Extract to `connectors-api`

Move three types from `web-spi`/`web` into `connectors-api` under a new `io.casehub.connectors.intervention` package:

**`InterventionRequest`** (move from `io.casehub.connectors.web.model`)

```java
package io.casehub.connectors.intervention;

public record InterventionRequest(
    String id,
    String url,
    String reason,
    String screenshotRef,
    Instant submittedAt
) { ... }
```

**`InterventionService`** (new — extracted from `WebPlatform.InterventionManagement`)

```java
package io.casehub.connectors.intervention;

public interface InterventionService {
    InterventionRequest submit(String url, String reason, String screenshotRef);
    List<InterventionRequest> pending();
    Optional<InterventionRequest> resolve(String id);
}
```

This matches the existing `InterventionQueue` API shape, not `WebPlatform.InterventionManagement`'s narrower shape (which returns `String` from `request()` and `void` from `resolve()`).

**`InterventionQueue`** (move from `io.casehub.connectors.web`, implements `InterventionService`)

```java
package io.casehub.connectors.intervention;

public class InterventionQueue implements InterventionService {
    // Unchanged implementation: ConcurrentHashMap + timeout eviction
}
```

### WebPlatform delegation

`WebPlatform.InterventionManagement` stays in `web-spi` unchanged. The existing implementations (`DefaultInterventionManagement`, `RefInterventionManagement`) delegate to `InterventionService`:

```java
// In DefaultWebPlatform
class DefaultInterventionManagement implements InterventionManagement {
    @Override
    public String request(String url, String reason) {
        return interventionService.submit(url, reason, null).id();
    }

    @Override
    public List<InterventionRequest> pending() {
        return interventionService.pending();
    }

    @Override
    public void resolve(String requestId, String html) {
        interventionService.resolve(requestId);
    }
}
```

This is what happens today — `DefaultInterventionManagement` already delegates to `InterventionQueue`. The only change is that `InterventionQueue` now implements `InterventionService` and lives in `connectors-api`.

### What stays in web-spi

- `WebPlatform.InterventionManagement` interface — unchanged
- `WebPlatform.SessionTransfer` interface — browser-specific
- `BrowserCookie` record — browser-specific
- `InterventionResult` in `web` module — MCP return type for web capture results

### Package migration

| Type | From | To |
|------|------|----|
| `InterventionRequest` | `io.casehub.connectors.web.model` | `io.casehub.connectors.intervention` |
| `InterventionQueue` | `io.casehub.connectors.web` | `io.casehub.connectors.intervention` |
| `InterventionService` | (new) | `io.casehub.connectors.intervention` |

### Import updates

Consumers that import `InterventionRequest` from `web.model` need updating:

**In connectors repo:**
- `web-spi/WebPlatform.java` — import change
- `web-spi/NoOpWebPlatform.java` — import change
- `web/DefaultWebPlatform.java` — import change, delegation wiring
- `web-ref/RefWebPlatform.java` — import change, delegation wiring
- `web-ref/InMemoryWebBackend.java` — import change
- `web/InterventionQueueTest.java` — import change
- `web/SessionTransferTest.java` — may need setUp change

**In neocortex repo (follow-up):**
- `CorpusApiBean.java` — import change for `InterventionRequest`
- `CorpusApi.java` — import change
- `InterventionIntegrationTest.java` — import change

### Testing

- Move `InterventionQueueTest` from `web` to `connectors-api` with updated imports
- Verify existing `SessionTransferTest` still passes (no changes to SessionTransfer)
- Verify `web-ref/RefWebPlatformTest` and `web-spi/NoOpWebPlatformTest` still pass
- Full `mvn clean install` to catch any missed import changes

## Out of scope

- MCP tool surface for setup-flow interventions — future issue when setup flows actually use Playwright
- `InterventionResult` extraction — stays in `web` module, only used by web capture MCP tools
- Deprecating `WebPlatform.InterventionManagement` — can happen later if the standalone `InterventionService` proves sufficient

## References

- `web-spi/.../InterventionRequest.java` — record being moved
- `web/.../InterventionQueue.java` — implementation being moved
- `web-spi/.../WebPlatform.java:61` — InterventionManagement interface (stays)
- `web/.../DefaultWebPlatform.java:199` — DefaultInterventionManagement (updates to delegate)
- `neocortex/corpus-management/.../CorpusApiBean.java:668` — consumer of InterventionManagement
- `neocortex/docs/specs/issue-882-html-positional-markdown-parser/2026-11-09-intervention-inbox-design.md` — original design
- casehubio/connectors#375 — surfaced this need during google-oauth-family brainstorming
