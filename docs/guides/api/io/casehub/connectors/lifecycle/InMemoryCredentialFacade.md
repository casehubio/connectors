# io.casehub.connectors.lifecycle.InMemoryCredentialFacade

**Package:** `io.casehub.connectors.lifecycle`

**Kind:** `class`

## Fields

### `credentials` (`java.util.Map<java.lang.String,java.util.Map<java.lang.String,java.lang.String>>`)

## Constructors

### `public InMemoryCredentialFacade(java.util.Map<java.lang.String,java.util.Map<java.lang.String,java.lang.String>> credentials)`

#### Parameters

- `credentials` (`java.util.Map<java.lang.String,java.util.Map<java.lang.String,java.lang.String>>`)

## Methods

### `public boolean isConfigured(java.lang.String providerId, java.util.List<java.lang.String> requiredFields)`

#### Parameters

- `providerId` (`java.lang.String`)
- `requiredFields` (`java.util.List<java.lang.String>`)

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
