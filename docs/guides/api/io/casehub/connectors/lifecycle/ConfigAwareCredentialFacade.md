# io.casehub.connectors.lifecycle.ConfigAwareCredentialFacade

**Package:** `io.casehub.connectors.lifecycle`

**Kind:** `class`

## Fields

### `configLookup` (`java.util.function.Function<java.lang.String,java.util.Optional<java.lang.String>>`)

### `delegate` (`io.casehub.connectors.lifecycle.ProviderCredentialFacade`)

## Constructors

### `public ConfigAwareCredentialFacade(io.casehub.connectors.lifecycle.ProviderCredentialFacade delegate)`

#### Parameters

- `delegate` (`io.casehub.connectors.lifecycle.ProviderCredentialFacade`)

### `public ConfigAwareCredentialFacade(io.casehub.connectors.lifecycle.ProviderCredentialFacade delegate, java.util.function.Function<java.lang.String,java.util.Optional<java.lang.String>> configLookup)`

#### Parameters

- `delegate` (`io.casehub.connectors.lifecycle.ProviderCredentialFacade`)
- `configLookup` (`java.util.function.Function<java.lang.String,java.util.Optional<java.lang.String>>`)

## Methods

### `public java.util.function.Function<java.lang.String,java.util.Optional<java.lang.String>> configLookup()`

### `public boolean isConfigured(java.lang.String providerId, java.util.List<java.lang.String> requiredFields)`

#### Parameters

- `providerId` (`java.lang.String`)
- `requiredFields` (`java.util.List<java.lang.String>`)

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

### `static java.lang.String toConfigKey(java.lang.String providerId, java.lang.String field)`

#### Parameters

- `providerId` (`java.lang.String`)
- `field` (`java.lang.String`)

### `static java.lang.String toEnvKey(java.lang.String providerId, java.lang.String field)`

#### Parameters

- `providerId` (`java.lang.String`)
- `field` (`java.lang.String`)
