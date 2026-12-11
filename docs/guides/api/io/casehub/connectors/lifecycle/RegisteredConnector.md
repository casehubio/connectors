# io.casehub.connectors.lifecycle.ConnectorRegistry.RegisteredConnector

**Package:** `io.casehub.connectors.lifecycle`

**Kind:** `record`

## Fields

### `errorDetail` (`java.lang.String`)

### `manifest` (`io.casehub.connectors.lifecycle.ConnectorManifest`)

### `status` (`io.casehub.connectors.lifecycle.ConnectorStatus`)

## Record Components

### `errorDetail` (`java.lang.String`)

### `manifest` (`io.casehub.connectors.lifecycle.ConnectorManifest`)

### `status` (`io.casehub.connectors.lifecycle.ConnectorStatus`)

## Constructors

### `public RegisteredConnector(io.casehub.connectors.lifecycle.ConnectorManifest manifest, io.casehub.connectors.lifecycle.ConnectorStatus status)`

#### Parameters

- `manifest` (`io.casehub.connectors.lifecycle.ConnectorManifest`)
- `status` (`io.casehub.connectors.lifecycle.ConnectorStatus`)

### `public RegisteredConnector(io.casehub.connectors.lifecycle.ConnectorManifest manifest, io.casehub.connectors.lifecycle.ConnectorStatus status, java.lang.String errorDetail)`

#### Parameters

- `manifest` (`io.casehub.connectors.lifecycle.ConnectorManifest`)
- `status` (`io.casehub.connectors.lifecycle.ConnectorStatus`)
- `errorDetail` (`java.lang.String`)

## Methods

### `public final boolean equals(java.lang.Object o)`

#### Parameters

- `o` (`java.lang.Object`)

### `public java.lang.String errorDetail()`

### `public final int hashCode()`

### `public io.casehub.connectors.lifecycle.ConnectorManifest manifest()`

### `public io.casehub.connectors.lifecycle.ConnectorStatus status()`

### `public final java.lang.String toString()`
