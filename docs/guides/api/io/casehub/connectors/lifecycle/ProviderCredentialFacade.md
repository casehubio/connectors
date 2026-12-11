# io.casehub.connectors.lifecycle.ProviderCredentialFacade

**Package:** `io.casehub.connectors.lifecycle`

**Kind:** `interface`

## Methods

### `public abstract boolean isConfigured(java.lang.String providerId, java.util.List<java.lang.String> requiredFields)`

#### Parameters

- `providerId` (`java.lang.String`)
- `requiredFields` (`java.util.List<java.lang.String>`)

### `public default void remove(java.lang.String providerId, java.lang.String field)`

#### Parameters

- `providerId` (`java.lang.String`)
- `field` (`java.lang.String`)

### `public abstract java.util.Optional<java.lang.String> resolve(java.lang.String providerId, java.lang.String field)`

#### Parameters

- `providerId` (`java.lang.String`)
- `field` (`java.lang.String`)

### `public abstract java.util.Map<java.lang.String,java.lang.String> resolveAll(java.lang.String providerId)`

#### Parameters

- `providerId` (`java.lang.String`)

### `public abstract io.casehub.connectors.lifecycle.ProviderCredentialFacade.CredentialSource source(java.lang.String providerId, java.lang.String field)`

#### Parameters

- `providerId` (`java.lang.String`)
- `field` (`java.lang.String`)

### `public default void store(java.lang.String providerId, java.lang.String field, java.lang.String value)`

#### Parameters

- `providerId` (`java.lang.String`)
- `field` (`java.lang.String`)
- `value` (`java.lang.String`)
