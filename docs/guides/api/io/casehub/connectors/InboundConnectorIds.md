# io.casehub.connectors.InboundConnectorIds

**Package:** `io.casehub.connectors`

**Kind:** `class`

Canonical connector ID constants for the built-in inbound connectors.

<p>These match the value returned by each connector's `InboundConnector.id()` /
`WebhookInboundConnector.id()` method. Routing code in downstream modules
can reference these constants without depending on the specific connector
implementation modules.

## Fields

### `CHAT_INJECT` (`java.lang.String`)

### `DISCORD_INBOUND` (`java.lang.String`)

### `EMAIL` (`java.lang.String`)

### `GMAIL_PUSH` (`java.lang.String`)

### `IRC` (`java.lang.String`)

### `NUMBRRS_SMS` (`java.lang.String`)

### `SIGNAL_INBOUND` (`java.lang.String`)

### `SLACK_INBOUND` (`java.lang.String`)

### `TEAMS_INBOUND` (`java.lang.String`)

### `TELEGRAM_INBOUND` (`java.lang.String`)

### `TWILIO_SMS` (`java.lang.String`)

### `WHATSAPP` (`java.lang.String`)

## Constructors

### `private InboundConnectorIds()`
