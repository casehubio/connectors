# io.casehub.connectors.InboundConnector

**Package:** `io.casehub.connectors`

**Kind:** `interface`

SPI for <em>pull-based</em> inbound message transports (e.g. IMAP polling).

<p>Implementations are discovered at startup via framework-specific mechanisms.
`InboundConnectorService` calls `.start(InboundMessageSink)` at startup
and `.stop()` at shutdown.

<p>Webhook-based transports do <strong>not</strong> implement this interface;
they extend `WebhookInboundConnector` instead, which has no lifecycle methods.

<h2>ID contract</h2>
`id()` must be lowercase, URL-safe, no slashes or spaces (pattern:
`[a-z0-9][a-z0-9\-]*`). Validated at registration — a violation causes
startup failure.

## Methods

### `public abstract java.lang.String id()`

Unique identifier for this connector type.
Examples: `"email-inbound"`, `"jira-inbound"`.

#### Returns

lowercase, URL-safe id; must not be null or blank

### `public abstract void start(io.casehub.connectors.InboundMessageSink sink)`

Start receiving messages. Called once at application startup.

#### Parameters

- `sink` (`io.casehub.connectors.InboundMessageSink`) — the callback to invoke when a message arrives

### `public abstract void stop()`

Stop receiving messages. Called at application shutdown.
