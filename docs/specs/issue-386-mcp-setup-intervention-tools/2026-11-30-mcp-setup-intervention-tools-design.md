# MCP Tools for Setup-Flow Interventions

## Context

Issue #380 extracted `InterventionService` to `connectors-api`, making the submit/pending/resolve queue pattern available beyond web capture. Setup flows need MCP tools so agents can pause when a browser-based setup step (OAuth consent, phone verification) hits a CAPTCHA or other human-required challenge, and resume once a human resolves it.

## Design

### Placement

Add three methods to `ConnectorLifecycleOperations`, the existing `@McpDomain("connectors/lifecycle")` class. This class already owns `connectorSetup` and `credentialInput` — intervention is part of the same agent-driven setup flow.

### CDI Wiring

Inject `Instance<InterventionService>` following the existing pattern in `ConnectorLifecycleOperations`. When no CDI bean is available, fall back to a local `InterventionQueue(Duration.ofMinutes(10))`. Add a package-private constructor overload for test injection.

### MCP Tools

**`setupRequestIntervention`** — `@PlatformMutation`
- Parameters: `String url`, `String reason`, `String screenshotRef`
- Calls `InterventionService.submit(url, reason, screenshotRef)`
- Returns `InterventionResult(String id, String url, String reason, String screenshotRef, Instant submittedAt)`
- Description: "Request human intervention during connector setup — pauses the flow until resolved"

**`setupPendingInterventions`** — `@PlatformQuery`
- No parameters
- Calls `InterventionService.pending()`
- Returns `PendingInterventionsResult(List<InterventionEntry> interventions)` where `InterventionEntry(String id, String url, String reason, String screenshotRef, Instant submittedAt)`
- Description: "List pending intervention requests awaiting human resolution"

**`setupResolveIntervention`** — `@PlatformMutation`
- Parameters: `String interventionId`
- Calls `InterventionService.resolve(interventionId)`
- Returns `InterventionResolveResult(boolean resolved, String interventionId)`
- Description: "Mark an intervention as resolved — resumes the setup flow"

### DTOs

Three records in `io.casehub.connectors.graphql.dto`:

```java
public record InterventionResult(String id, String url, String reason,
                                  String screenshotRef, Instant submittedAt) {}

public record PendingInterventionsResult(List<InterventionEntry> interventions) {
    public record InterventionEntry(String id, String url, String reason,
                                     String screenshotRef, Instant submittedAt) {}
}

public record InterventionResolveResult(boolean resolved, String interventionId) {}
```

### Testing

Add test methods to `ConnectorLifecycleOperationsTest`:
- `setupRequestIntervention_submits_and_returns_request`
- `setupPendingInterventions_returns_empty_when_none`
- `setupPendingInterventions_returns_submitted_requests`
- `setupResolveIntervention_resolves_and_returns_true`
- `setupResolveIntervention_returns_false_for_unknown_id`

Tests inject `InterventionQueue` directly via the package-private constructor — no CDI needed.

## What This Does Not Do

- No persistent storage for interventions (in-memory queue with timeout eviction, same as web)
- No webhook callback when intervention is resolved (the agent polls via `setupPendingInterventions`)
- No browser automation — #387 handles browser-assisted setup with CAPTCHA intervention

## References

- `connectors-api/src/main/java/io/casehub/connectors/intervention/InterventionService.java` — SPI
- `connectors-api/src/main/java/io/casehub/connectors/intervention/InterventionQueue.java` — implementation
- `graphql/src/main/java/io/casehub/connectors/graphql/ConnectorLifecycleOperations.java` — target class
- casehubio/connectors#380 — InterventionService extraction
- casehubio/connectors#375 — surfaced the need during OAuth family design
- casehubio/connectors#387 — downstream: browser-assisted connector setup
