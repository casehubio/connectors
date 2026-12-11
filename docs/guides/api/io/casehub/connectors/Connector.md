# io.casehub.connectors.Connector

**Package:** `io.casehub.connectors`

**Kind:** `interface`

SPI for outbound message delivery.

<p>
Implementations are discovered at startup via framework-specific mechanisms.
The `.id()` string identifies the connector type and is used to route
messages to the correct implementation.

<p>
Built-in implementations: `"slack"`, `"teams"`.
The `connectors-email` module provides `"email"`.
SMS (`"twilio-sms"`) and WhatsApp (`"whatsapp"`) are provided
by `mobile-twilio` bridge connectors.

<h2>Contract</h2>
<ul>
<li>`send()` must not throw unchecked exceptions — log failures and return.</li>
<li>`send()` may block briefly (HTTP call) but should complete within its
    configured timeout. Callers are responsible for async dispatch if needed.</li>
<li>`send()` must be thread-safe — it may be called from multiple threads.</li>
</ul>

## Methods

### `public default java.lang.String channelType()`

Notification channel type this connector implements.

<p>Defaults to `.id()`. Override to map to a different channel type
(e.g., `"sms"` for a Twilio connector with id `"twilio-sms"`).
Return `null` to opt out of notification bridging.

#### Returns

channel type string, or null to opt out

### `public abstract java.lang.String id()`

Unique identifier for this connector type.
Examples: `"slack"`, `"teams"`, `"twilio-sms"`,
`"whatsapp"`, `"email"`.

#### Returns

the connector type string; must not be null or blank

### `public abstract boolean send(io.casehub.connectors.ConnectorMessage message)`

Send a message via this connector.

#### Parameters

- `message` (`io.casehub.connectors.ConnectorMessage`) — the message to deliver; must not be null

#### Returns

true if delivery succeeded, false on failure
