# io.casehub.connectors.InboundConnectorService

**Package:** `io.casehub.connectors`

**Kind:** `class`

## Fields

### `LOG` (`java.util.logging.Logger`)

### `connectorRegistry` (`io.casehub.connectors.lifecycle.ConnectorRegistry`)

### `eventBus` (`java.util.function.Consumer<io.casehub.connectors.InboundMessage>`)

### `pullRegistry` (`java.util.Map<java.lang.String,io.casehub.connectors.InboundConnector>`)

## Constructors

### `public InboundConnectorService(java.util.List<io.casehub.connectors.InboundConnector> pullConnectors, java.util.function.Consumer<io.casehub.connectors.InboundMessage> eventBus)`

#### Parameters

- `pullConnectors` (`java.util.List<io.casehub.connectors.InboundConnector>`)
- `eventBus` (`java.util.function.Consumer<io.casehub.connectors.InboundMessage>`)

### `public InboundConnectorService(java.util.List<io.casehub.connectors.InboundConnector> pullConnectors, java.util.function.Consumer<io.casehub.connectors.InboundMessage> eventBus, io.casehub.connectors.lifecycle.ConnectorRegistry connectorRegistry)`

#### Parameters

- `pullConnectors` (`java.util.List<io.casehub.connectors.InboundConnector>`)
- `eventBus` (`java.util.function.Consumer<io.casehub.connectors.InboundMessage>`)
- `connectorRegistry` (`io.casehub.connectors.lifecycle.ConnectorRegistry`)

## Methods

### `public java.util.Set<java.lang.String> pullIds()`

### `public void receive(io.casehub.connectors.InboundMessage message)`

#### Parameters

- `message` (`io.casehub.connectors.InboundMessage`)

### `public void start()`

### `public void start(java.lang.String connectorId)`

#### Parameters

- `connectorId` (`java.lang.String`)

### `public void stop()`

### `private static void validateId(java.lang.String id)`

#### Parameters

- `id` (`java.lang.String`)

### `public static io.casehub.connectors.InboundConnectorService withEventBus(java.util.List<io.casehub.connectors.InboundConnector> pullConnectors, java.util.function.Consumer<io.casehub.connectors.InboundMessage> eventBus)`

#### Parameters

- `pullConnectors` (`java.util.List<io.casehub.connectors.InboundConnector>`)
- `eventBus` (`java.util.function.Consumer<io.casehub.connectors.InboundMessage>`)
