# io.casehub.connectors.lifecycle.ConnectorRegistry

**Package:** `io.casehub.connectors.lifecycle`

**Kind:** `class`

## Fields

### `connectors` (`java.util.Map<java.lang.String,io.casehub.connectors.lifecycle.ConnectorRegistry.RegisteredConnector>`)

### `credentialFacade` (`io.casehub.connectors.lifecycle.ProviderCredentialFacade`)

## Constructors

### `public ConnectorRegistry()`

### `public ConnectorRegistry(io.casehub.connectors.lifecycle.ProviderCredentialFacade credentialFacade)`

#### Parameters

- `credentialFacade` (`io.casehub.connectors.lifecycle.ProviderCredentialFacade`)

## Methods

### `public java.util.List<io.casehub.connectors.lifecycle.ConnectorRegistry.RegisteredConnector> all()`

### `public java.util.List<io.casehub.connectors.lifecycle.ConnectorRegistry.RegisteredConnector> configured()`

### `public java.util.List<java.lang.String> connectorsByCredentialKey(java.lang.String credentialKey)`

#### Parameters

- `credentialKey` (`java.lang.String`)

### `public java.lang.String errorDetail(java.lang.String connectorId)`

#### Parameters

- `connectorId` (`java.lang.String`)

### `public java.util.Optional<io.casehub.connectors.lifecycle.ConnectorManifest> manifest(java.lang.String connectorId)`

#### Parameters

- `connectorId` (`java.lang.String`)

### `public void register(io.casehub.connectors.lifecycle.ConnectorManifest manifest, io.casehub.connectors.lifecycle.ConnectorStatus status)`

#### Parameters

- `manifest` (`io.casehub.connectors.lifecycle.ConnectorManifest`)
- `status` (`io.casehub.connectors.lifecycle.ConnectorStatus`)

### `private static java.util.List<java.lang.String> requiredFieldNames(io.casehub.connectors.lifecycle.ConnectorManifest.ConnectorDeclaration decl)`

#### Parameters

- `decl` (`io.casehub.connectors.lifecycle.ConnectorManifest.ConnectorDeclaration`)

### `public void setStatus(java.lang.String connectorId, io.casehub.connectors.lifecycle.ConnectorStatus status, java.lang.String errorDetail)`

#### Parameters

- `connectorId` (`java.lang.String`)
- `status` (`io.casehub.connectors.lifecycle.ConnectorStatus`)
- `errorDetail` (`java.lang.String`)

### `public io.casehub.connectors.lifecycle.ConnectorStatus status(java.lang.String connectorId)`

#### Parameters

- `connectorId` (`java.lang.String`)

### `public java.util.List<io.casehub.connectors.lifecycle.ConnectorRegistry.RegisteredConnector> unconfigured()`

### `public void updateStatus(java.lang.String connectorId)`

#### Parameters

- `connectorId` (`java.lang.String`)

### `public void updateStatusByCredentialKey(java.lang.String credentialKey)`

#### Parameters

- `credentialKey` (`java.lang.String`)
