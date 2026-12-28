# Chat-Signal Test Fixture — Design Spec

**Issue:** #450 (parent: #437)
**Branch:** `issue-450-chat-signal-test-fixture`
**Scale:** M / Complexity: Med

## Scope

Wire the Signal connector into the existing `connector-test-fixture` module with two operating modes:

- **Mock mode** (`casehub.signal.mock=true`) — fully self-contained, zero external dependencies. A mock transport replaces the Unix socket to signal-cli; a mock SMS platform provides verification codes. Exercises real `SignalClient`, `SignalChatPlatform`, goal chain resolution, and preflight execution.
- **Real mode** (`casehub.signal.mock=false`) — connects to a real signal-cli daemon and uses a real SMS provider (Numbrrs or Twilio). Full end-to-end verification including sending to an external recipient.

All new code lives in the existing `connector-test-fixture` module. No new Maven modules.

## Architecture

### Components

```
┌─────────────────────────────────────────────────────────────────┐
│  connector-test-fixture                                         │
│                                                                 │
│  ┌──────────────────────┐    ┌─────────────────────────┐       │
│  │  SignalFixtureBeans   │    │  MockSignalTransport     │       │
│  │  (CDI producer)       │───▶│  (in-memory JSON-RPC)    │       │
│  │                       │    │  - method stubs           │       │
│  │  mock=true:           │    │  - loopback notifications │       │
│  │    MockSignalTransport│    └─────────────────────────┘       │
│  │    MockSmsPlatform    │                                       │
│  │                       │    ┌─────────────────────────┐       │
│  │  mock=false:          │    │  MockSmsPlatform         │       │
│  │    real transport     │    │  (MobilePlatform impl)   │       │
│  │    real SMS provider  │    │  - sms/receive capability │       │
│  └──────────────────────┘    │  - canned verification   │       │
│                               │  - test phone number     │       │
│                               └─────────────────────────┘       │
│                                                                 │
│  Existing infrastructure (unchanged):                           │
│  FixtureBeans, FixtureResource, FileBackedStaticCredentialStore │
│  FixtureCurrentPrincipal, FixtureRolesAugmentor                │
└─────────────────────────────────────────────────────────────────┘
         │
         │ uses (unchanged)
         ▼
┌─────────────────────────────────┐  ┌──────────────────────────┐
│  signal-cli module               │  │  chat-signal module       │
│  SignalTcpTransport              │  │  SignalChatPlatform       │
│  SignalClient                    │  │  SignalConnector          │
│  SignalMessageParser             │  │  SignalInboundConnector   │
│                                  │  │  SignalInboundTranslator  │
└─────────────────────────────────┘  └──────────────────────────┘
```

### MockSignalTransport

Extends `SignalTcpTransport` (concrete class — constructor stores socket path without connecting, so subclassing is safe):

- Constructor: `super("mock")` — dummy path, never used.
- `connect()` — overridden to no-op.
- `isConnected()` — overridden to return `true`.
- `sendRequest(String method, ObjectNode params) → CompletableFuture<JsonNode>` — overridden. Looks up method in a `ConcurrentHashMap<String, Function<ObjectNode, JsonNode>>` stub registry. Returns a completed future with the stub response. If the method is `send` and loopback is enabled, also fires a notification through the listener chain.
- `addNotificationListener(Consumer<JsonNode>)` / `removeNotificationListener(Consumer<JsonNode>)` — overridden to manage own listener list (parent's is private).
- `fireNotification(JsonNode)` — dispatches to tracked listeners (used by loopback).
- `close()` — overridden to no-op.

**Pre-configured stubs for goal chain:**

| Method | Response | Purpose |
|--------|----------|---------|
| `version` | `{"version": "0.14.1"}` | `signal-cli-running` probe |
| `listAccounts` | `["+447700900001"]` (after register) | `signal-registered` probe |
| `register` | `{}` | Registration step |
| `verify` | `{}` | Verification step |
| `send` | `{"timestamp": "<epoch>"}` | Messaging + loopback |
| `listGroups` | `[...]` (canned group) | Discovery |
| `listContacts` | `[...]` (canned contact) | Discovery |

**Loopback mechanism:** When `send` is called, the mock builds a notification JSON envelope matching `SignalMessageParser`'s expected format and fires it through all registered notification listeners. This causes `SignalClient` to parse it and dispatch to `SignalInboundConnector`'s message handler.

**State progression:** The `listAccounts` stub initially returns `[]` (number not registered). After a successful `register` + `verify` sequence, it returns `["<number>"]`. This lets the `signal-registered` goal's `satisfied-when` probe correctly detect the state transition.

### MockSmsPlatform

Implements `MobilePlatform` with two capabilities:

- **`NumberInfo`** — `listNumbers()` returns one `PhoneNumber` with id `"mock-1"`, number `"+447700900001"`, capabilities `{SMS}`, status `ACTIVE`.
- **`Sms`** — `listMessages(PageRequest)` returns a list including one message matching the Signal verification pattern: body `"Your Signal verification code: 123-456"`, from `"+1234567890"`, to `"+447700900001"`. `send()` returns `SendResult.failure("mock SMS is receive-only")`.

**ID:** `"mock-sms"` — registers in `MobilePlatformService` alongside any real providers.

**Goal chain interaction:**
- `sms-receive` goal's `capability-check` probe sees the mock platform providing `sms/receive`
- `signal-phone-from-provider` goal's `select-number` step finds the mock number via `NumberInfo`
- `signal-registered` goal's `wait-for-sms` step finds the canned verification message via `Sms.listMessages()`

### SignalFixtureBeans

CDI producer class with config-driven switching:

```java
@ApplicationScoped
public class SignalFixtureBeans {

    @ConfigProperty(name = "casehub.signal.mock", defaultValue = "true")
    boolean mockMode;

    @Produces @ApplicationScoped
    public SignalTcpTransport signalTransport() {
        if (mockMode) {
            return new MockSignalTransport();
        }
        String socketPath = ConfigProvider.getConfig()
            .getValue("casehub.signal.socket-path", String.class);
        return new SignalTcpTransport(socketPath);
    }

    @Produces @ApplicationScoped
    @IfBuildProperty(name = "casehub.signal.mock", stringValue = "true")
    public MobilePlatform mockSmsPlatform() {
        return new MockSmsPlatform();
    }

    @Produces @DefaultBean @ApplicationScoped
    public GoalStateEvaluator goalStateEvaluator(
            ConnectorRegistry registry,
            ProviderCredentialFacade credentialFacade) {
        // Delegate to existing FixtureBeans evaluator logic
        GoalStateEvaluator base = /* existing evaluator from FixtureBeans */;
        if (!mockMode) return base;
        // In mock mode, short-circuit signal-cli-installed
        return goal -> "signal-cli-installed".equals(goal.name()) || base.evaluate(goal);
    }
}
```

The `SignalClient`, `SignalChatPlatform`, `SignalConnector`, and `SignalInboundConnector` are created by the connector lifecycle processor from the manifest — they inject the `SignalTcpTransport` bean, which is either mock or real depending on config.

### Configuration

In `application.properties`:

```properties
# Mock mode (default for fixture)
casehub.signal.mock=true

# Real mode overrides
%real.casehub.signal.mock=false
%real.casehub.signal.socket-path=${user.home}/.casehub/signal/signal-cli.sock
%real.casehub.signal.config-dir=${user.home}/.casehub/signal/
```

## Flows

### Mock Mode — Goal Chain Resolution

1. **`signal-cli-installed`** — `command-check` probe runs `signal-cli --version` on the OS (not through the transport). In mock mode, signal-cli won't be on PATH. `SignalFixtureBeans` produces an augmented `GoalStateEvaluator` that wraps the existing one and short-circuits `signal-cli-installed` to `true` when `casehub.signal.mock=true`.
2. **`signal-cli-running`** — `json-rpc` probe calls `version` via transport. Mock transport returns `{"version": "0.14.1"}`. Goal satisfied.
3. **`sms-receive`** — `capability-check` sees `MockSmsPlatform` providing `sms/receive`. Goal satisfied.
4. **`signal-phone-from-provider`** — `select-number` step queries `MockSmsPlatform.numberInfo()`. Returns `+447700900001`. Stored as credential field `number`.
5. **`signal-registered`** — Three achieve steps:
   - `json-rpc` `register` → mock returns success
   - `wait-for-sms` → `MockSmsPlatform.sms().listMessages()` returns message matching `Signal.*?(\d{3}-\d{3})`, captures `123-456`
   - `json-rpc` `verify` with code `123-456` → mock returns success, mock updates `listAccounts` to include the number

### Mock Mode — Messaging Smoke Test

1. Send: `ChatPlatform.messaging().send(channel, content)` → `SignalChatPlatform` → `SignalClient.send()` → `MockSignalTransport` returns success + fires loopback notification
2. Receive: Notification → `SignalClient` message listeners → `SignalInboundConnector.handleMessage()` → `InboundMessage` CDI event
3. Verify: `InboundMessage` received with correct sender, channel, and body

### Real Mode — Full End-to-End

1. Goal chain resolves against real signal-cli daemon and real SMS provider
2. Send message to an external Signal recipient
3. Wait for and verify a reply via `SignalInboundConnector`

## Test Plan

### Unit Tests (in connector-test-fixture)

- `MockSignalTransportTest` — verify stub responses, loopback notification firing, state progression (listAccounts before/after register)
- `MockSmsPlatformTest` — verify number listing, SMS message listing with verification pattern, send failure
- `SignalFixtureBeansTest` — verify mock mode produces mock transport and mock SMS; verify real mode produces real transport

### Integration Tests (in connector-test-fixture or integration-tests)

- `SignalGoalChainFixtureTest` — Quarkus test with `casehub.signal.mock=true`. Verifies:
  - All 6 goals resolve in correct dependency order
  - PreFlight sequence completes successfully
  - Credential store contains the phone number after setup
  - Connector status transitions to READY

- `SignalMessagingFixtureTest` — Quarkus test with `casehub.signal.mock=true`. Verifies:
  - Send via `ChatPlatform.messaging()` returns `SendResult.success()`
  - Loopback notification produces an `InboundMessage` event
  - Message content matches what was sent

## Out of Scope

- Pages UI changes — the existing fixture UI already displays all connectors via `FixtureResource` and `ConnectorRegistry`. Signal will appear automatically once the manifest is on the classpath (which it already is).
- New Maven modules — everything goes in `connector-test-fixture`.
- Changes to `chat-signal` or `signal-cli` modules — all production code is unchanged.

## References

- `chat-signal/src/test/MockSignalServer.java` — existing Unix socket mock, pattern for the in-memory version
- `signal-cli/SignalTcpTransport.java` — transport API to replicate
- `signal-cli/SignalClient.java` — consumer of the transport, all JSON-RPC call patterns
- `chat-signal/SignalChatPlatform.java` — ChatPlatform implementation using SignalClient
- `chat-signal/SignalInboundConnector.java` — inbound message listener wiring
- `mobile-spi/MobilePlatform.java` — SPI for mock SMS platform
- `connector-test-fixture/FixtureBeans.java` — existing CDI producer pattern
- `chat-signal/src/main/resources/META-INF/desiredstate/goals/` — all 6 goal YAML files
- `chat-signal/src/main/resources/META-INF/connector-manifest.yaml` — Signal connector manifest
- `chat-signal/src/test/SignalGoalPreFlightTest.java` — existing goal chain test patterns
