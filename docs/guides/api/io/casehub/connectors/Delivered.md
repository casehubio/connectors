# io.casehub.connectors.WebhookResult.Delivered

**Package:** `io.casehub.connectors`

**Kind:** `record`

One or more messages were successfully parsed and should be delivered.

<p>A list handles platforms that batch multiple events per webhook call.

## Fields

### `messages` (`java.util.List<io.casehub.connectors.InboundMessage>`)

## Record Components

### `messages` (`java.util.List<io.casehub.connectors.InboundMessage>`)

## Constructors

### `public Delivered(java.util.List<io.casehub.connectors.InboundMessage> messages)`

#### Parameters

- `messages` (`java.util.List<io.casehub.connectors.InboundMessage>`)

## Methods

### `public final boolean equals(java.lang.Object o)`

#### Parameters

- `o` (`java.lang.Object`)

### `public final int hashCode()`

### `public java.util.List<io.casehub.connectors.InboundMessage> messages()`

### `public final java.lang.String toString()`
