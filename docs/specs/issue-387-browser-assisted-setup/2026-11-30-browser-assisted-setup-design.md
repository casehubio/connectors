# Browser-Assisted Connector Setup with CAPTCHA Intervention

## Context

OAuth consent flows redirect to a browser. When the browser hits a CAPTCHA before the consent screen, the automated flow stalls. The agent needs to detect the stall, request human intervention (via #386's MCP tools), and resume once the human solves it and the OAuth callback fires.

The existing flow: `credentialInput(connectorId)` returns an OAuth URL → agent/human opens it in a browser → OAuth provider redirects to `/oauth/callback/{family}` → `OAuthConsentService.exchangeCode()` stores tokens and fires `CredentialStored` CDI event → `SetupAutoTrigger` runs the setup playbook.

This issue adds the "wait and detect stall" piece between steps 2 and 3.

## Design

### Agent Flow

1. Agent calls `credentialInput(connectorId)` → gets OAuth URL
2. Agent opens the URL in a browser (Playwright MCP, system browser, or tells the human)
3. Agent calls `setupAwaitCallback(connectorId, timeoutSeconds)` → **blocks**
4. **Happy path:** OAuth consent completes → callback fires → `CredentialStored` event → tool returns `{status: "completed", credentialKey}`
5. **CAPTCHA path:** Timeout expires → tool auto-calls `InterventionService.submit()` → returns `{status: "intervention_requested", interventionId, url}` → agent tells human to solve CAPTCHA → human solves → consent completes → agent calls `setupAwaitCallback` again (should complete quickly since callback may already have fired) → returns `{status: "completed"}`

### Components

#### `BrowserAuthWaiter` — CDI event bridge

`@ApplicationScoped` bean in `io.casehub.connectors.graphql`.

Manages a `ConcurrentHashMap<String, CompletableFuture<String>>` keyed by `credentialKey`. Provides:

- `awaitCallback(String credentialKey, Duration timeout)` → registers a `CompletableFuture`, returns it. If the credential was already stored (checked via `ProviderCredentialFacade`), completes immediately.
- `void onCredentialStored(@ObservesAsync CredentialStored event)` → completes the matching future if one exists.

The `CompletableFuture` is removed from the map on completion (success or timeout) to avoid leaks.

```java
@ApplicationScoped
public class BrowserAuthWaiter {

    private final ConcurrentHashMap<String, CompletableFuture<String>> pending = new ConcurrentHashMap<>();
    private final ProviderCredentialFacade credentialFacade;

    // CDI + test constructors

    public CompletableFuture<String> awaitCallback(String credentialKey, Duration timeout) {
        // Fast path: credential already stored
        if (credentialFacade.resolve(credentialKey, "access-token").isPresent()) {
            return CompletableFuture.completedFuture(credentialKey);
        }
        var future = new CompletableFuture<String>();
        pending.put(credentialKey, future);
        // Schedule timeout removal
        future.orTimeout(timeout.toMillis(), java.util.concurrent.TimeUnit.MILLISECONDS)
              .whenComplete((r, ex) -> pending.remove(credentialKey));
        return future;
    }

    public void onCredentialStored(@ObservesAsync CredentialStored event) {
        var future = pending.get(event.credentialKey());
        if (future != null) {
            future.complete(event.credentialKey());
        }
    }
}
```

#### `setupAwaitCallback` — MCP tool method

New `@PlatformMutation` on `ConnectorLifecycleOperations`:

```java
@PlatformMutation("Wait for OAuth callback — blocks until credentials arrive or timeout triggers intervention")
public BrowserAuthResult setupAwaitCallback(String connectorId, Integer timeoutSeconds) {
    var manifest = registry.manifest(connectorId).orElseThrow(...);
    var credentialKey = manifest.connector().credentialKey();
    var timeout = Duration.ofSeconds(timeoutSeconds != null ? timeoutSeconds : 30);

    try {
        var key = browserAuthWaiter.awaitCallback(credentialKey, timeout).get();
        return BrowserAuthResult.completed(key);
    } catch (Exception e) {
        // Timeout — auto-request intervention
        var authUrl = /* rebuild from credentialInput logic or store from prior call */;
        var intervention = interventionService.submit(authUrl, "OAuth callback timeout — possible CAPTCHA", null);
        return BrowserAuthResult.interventionRequested(intervention.id(), authUrl);
    }
}
```

#### `BrowserAuthResult` — DTO

```java
public record BrowserAuthResult(String status, String credentialKey, String interventionId, String url) {
    public static BrowserAuthResult completed(String credentialKey) {
        return new BrowserAuthResult("completed", credentialKey, null, null);
    }
    public static BrowserAuthResult interventionRequested(String interventionId, String url) {
        return new BrowserAuthResult("intervention_requested", null, interventionId, url);
    }
}
```

### Wiring

- `BrowserAuthWaiter` injected into `ConnectorLifecycleOperations` via `Instance<BrowserAuthWaiter>` with null fallback (tool returns error if unavailable)
- `InterventionService` already injected (from #386)
- `CredentialStored` CDI event already fired by `OAuthConsentService.exchangeCode()` — no changes needed there

### Testing

**Unit tests for `BrowserAuthWaiter`:**
- `awaitCallback_completes_on_event` — submit future, fire event, verify completion
- `awaitCallback_times_out` — submit future with short timeout, verify `TimeoutException`
- `awaitCallback_completes_immediately_if_credential_exists` — pre-store credential, verify instant return
- `awaitCallback_ignores_unrelated_events` — submit future for key A, fire event for key B, verify A still pending
- `awaitCallback_cleans_up_on_timeout` — verify map entry removed after timeout

**Unit tests for `setupAwaitCallback` MCP method:**
- `setupAwaitCallback_returns_completed_on_fast_callback` — pre-complete the waiter
- `setupAwaitCallback_returns_intervention_on_timeout` — let it timeout, verify intervention auto-submitted
- `setupAwaitCallback_throws_for_unknown_connector` — unknown connectorId

**Integration test:**
- End-to-end: call `setupAwaitCallback`, fire `CredentialStored` from another thread, verify completion

## What This Does Not Do

- No browser launch — the tool returns URLs; the agent decides how to open them
- No CAPTCHA detection heuristics — timeout is the signal; Playwright-based page inspection is agent-side
- No persistent intervention tracking — uses the same in-memory `InterventionQueue` from #386
- No retry logic — if the first `setupAwaitCallback` returns `intervention_requested`, the agent calls it again after the human resolves the CAPTCHA

## References

- `graphql/src/main/java/io/casehub/connectors/graphql/ConnectorLifecycleOperations.java` — target class
- `graphql/src/main/java/io/casehub/connectors/graphql/OAuthConsentService.java` — fires `CredentialStored` on successful token exchange
- `graphql/src/main/java/io/casehub/connectors/graphql/OAuthCallbackEndpoint.java` — receives OAuth redirect
- `graphql/src/main/java/io/casehub/connectors/graphql/CredentialStored.java` — CDI event record
- `graphql/src/main/java/io/casehub/connectors/graphql/SetupAutoTrigger.java` — existing `CredentialStored` observer
- `connectors-api/src/main/java/io/casehub/connectors/intervention/InterventionService.java` — intervention SPI (#386)
- casehubio/connectors#386 — MCP intervention tools (prerequisite, just landed)
- casehubio/connectors#380 — InterventionService extraction
- casehubio/connectors#375 — surfaced during OAuth family design
