# io.casehub.connectors.InboundMessageSink

**Package:** `io.casehub.connectors`

**Kind:** `interface`

Callback delivered to `InboundConnector.start(InboundMessageSink)` at startup.
Pull-based connectors call `receive()` when a new message arrives.

## Methods

### `public abstract void receive(io.casehub.connectors.InboundMessage message)`

#### Parameters

- `message` (`io.casehub.connectors.InboundMessage`)
