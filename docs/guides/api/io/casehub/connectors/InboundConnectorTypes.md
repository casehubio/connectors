# io.casehub.connectors.InboundConnectorTypes

**Package:** `io.casehub.connectors`

**Kind:** `class`

Semantic connector-type constants for inbound connectors.

<p>These are provider-agnostic and direction-agnostic labels used in the CloudEvent
`type` field and by routing code. Values use the channel name only (no
`-inbound` suffix, no provider prefix like `twilio-`).

<p>For connector IDs (which do include `-inbound` and provider), see
`InboundConnectorIds`.

## Fields

### `DISCORD` (`java.lang.String`)

### `EMAIL` (`java.lang.String`)

### `IRC` (`java.lang.String`)

### `SIGNAL` (`java.lang.String`)

### `SLACK` (`java.lang.String`)

### `SMS` (`java.lang.String`)

### `TEAMS` (`java.lang.String`)

### `TELEGRAM` (`java.lang.String`)

### `VOICE` (`java.lang.String`)

### `WHATSAPP` (`java.lang.String`)

## Constructors

### `private InboundConnectorTypes()`
