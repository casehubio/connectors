# io.casehub.connectors.lifecycle.PersistentCredentialFacade

**Package:** `io.casehub.connectors.lifecycle`

**Kind:** `class`

## Fields

### `LOG` (`java.util.logging.Logger`)

### `MAPPER` (`ObjectMapper`)

### `credentials` (`java.util.Map<java.lang.String,java.util.Map<java.lang.String,java.lang.String>>`)

### `credentialsFile` (`java.nio.file.Path`)

## Constructors

### `public PersistentCredentialFacade(java.nio.file.Path credentialsFile)`

#### Parameters

- `credentialsFile` (`java.nio.file.Path`)

## Methods

### `public boolean isConfigured(java.lang.String providerId, java.util.List<java.lang.String> requiredFields)`

#### Parameters

- `providerId` (`java.lang.String`)
- `requiredFields` (`java.util.List<java.lang.String>`)

### `private static java.util.Map<java.lang.String,java.util.Map<java.lang.String,java.lang.String>> load(java.nio.file.Path path)`

#### Parameters

- `path` (`java.nio.file.Path`)

### `private void persist()`

### `public void remove(java.lang.String providerId, java.lang.String field)`

#### Parameters

- `providerId` (`java.lang.String`)
- `field` (`java.lang.String`)

### `public java.util.Optional<java.lang.String> resolve(java.lang.String providerId, java.lang.String field)`

#### Parameters

- `providerId` (`java.lang.String`)
- `field` (`java.lang.String`)

### `public java.util.Map<java.lang.String,java.lang.String> resolveAll(java.lang.String providerId)`

#### Parameters

- `providerId` (`java.lang.String`)

### `public io.casehub.connectors.lifecycle.ProviderCredentialFacade.CredentialSource source(java.lang.String providerId, java.lang.String field)`

#### Parameters

- `providerId` (`java.lang.String`)
- `field` (`java.lang.String`)

### `public void store(java.lang.String providerId, java.lang.String field, java.lang.String value)`

#### Parameters

- `providerId` (`java.lang.String`)
- `field` (`java.lang.String`)
- `value` (`java.lang.String`)
