# io.casehub.connectors.ConnectorService

**Package:** `io.casehub.connectors`

**Kind:** `class`

## Fields

### `LOG` (`java.util.logging.Logger`)

### `eventSink` (`java.util.function.Consumer<io.casehub.connectors.SentMessage>`)

### `registry` (`java.util.Map<java.lang.String,io.casehub.connectors.Connector>`)

## Constructors

### `public ConnectorService(java.util.List<io.casehub.connectors.Connector> connectors, java.util.function.Consumer<io.casehub.connectors.SentMessage> eventSink)`

#### Parameters

- `connectors` (`java.util.List<io.casehub.connectors.Connector>`)
- `eventSink` (`java.util.function.Consumer<io.casehub.connectors.SentMessage>`)

## Methods

### `public java.util.Set<java.lang.String> ids()`

### `public boolean send(java.lang.String connectorId, io.casehub.connectors.ConnectorMessage message)`

#### Parameters

- `connectorId` (`java.lang.String`)
- `message` (`io.casehub.connectors.ConnectorMessage`)

### `public boolean supports(java.lang.String connectorId)`

#### Parameters

- `connectorId` (`java.lang.String`)

### `public static io.casehub.connectors.ConnectorService withEventSink(java.util.List<io.casehub.connectors.Connector> connectors, java.util.function.Consumer<io.casehub.connectors.SentMessage> eventSink)`

#### Parameters

- `connectors` (`java.util.List<io.casehub.connectors.Connector>`)
- `eventSink` (`java.util.function.Consumer<io.casehub.connectors.SentMessage>`)
