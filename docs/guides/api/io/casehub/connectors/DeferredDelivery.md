# io.casehub.connectors.WebhookResult.DeferredDelivery

**Package:** `io.casehub.connectors`

**Kind:** `record`

Some messages are available immediately; others require async work (e.g. media download).

<p>The router delivers `immediate` messages synchronously, then spawns a
virtual thread for the `deferred` supplier. If the supplier fails, the
router logs but does not retry — the connector controls retry policy internally.

## Fields

### `deferred` (`java.util.function.Supplier<java.util.List<io.casehub.connectors.InboundMessage>>`)

### `immediate` (`java.util.List<io.casehub.connectors.InboundMessage>`)

## Record Components

### `deferred` (`java.util.function.Supplier<java.util.List<io.casehub.connectors.InboundMessage>>`)

### `immediate` (`java.util.List<io.casehub.connectors.InboundMessage>`)

## Constructors

### `public DeferredDelivery(java.util.List<io.casehub.connectors.InboundMessage> immediate, java.util.function.Supplier<java.util.List<io.casehub.connectors.InboundMessage>> deferred)`

#### Parameters

- `immediate` (`java.util.List<io.casehub.connectors.InboundMessage>`)
- `deferred` (`java.util.function.Supplier<java.util.List<io.casehub.connectors.InboundMessage>>`)

## Methods

### `public java.util.function.Supplier<java.util.List<io.casehub.connectors.InboundMessage>> deferred()`

### `public final boolean equals(java.lang.Object o)`

#### Parameters

- `o` (`java.lang.Object`)

### `public final int hashCode()`

### `public java.util.List<io.casehub.connectors.InboundMessage> immediate()`

### `public final java.lang.String toString()`
