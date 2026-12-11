# io.casehub.connectors.lifecycle.DependencyResolver

**Package:** `io.casehub.connectors.lifecycle`

**Kind:** `class`

## Fields

### `availableUserResolvers` (`java.util.Set<java.lang.String>`)

### `credentialFacade` (`io.casehub.connectors.lifecycle.ProviderCredentialFacade`)

### `families` (`java.util.Map<java.lang.String,io.casehub.connectors.lifecycle.FamilyManifest>`)

### `familyMembers` (`java.util.Map<java.lang.String,java.util.List<java.lang.String>>`)

### `manifestsById` (`java.util.Map<java.lang.String,io.casehub.connectors.lifecycle.ConnectorManifest>`)

### `providersByCapability` (`java.util.Map<java.lang.String,java.util.List<io.casehub.connectors.lifecycle.DependencyResolver.ProviderEntry>>`)

## Constructors

### `public DependencyResolver(java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest> manifests)`

#### Parameters

- `manifests` (`java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest>`)

### `public DependencyResolver(java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest> manifests, io.casehub.connectors.lifecycle.ProviderCredentialFacade credentialFacade)`

#### Parameters

- `manifests` (`java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest>`)
- `credentialFacade` (`io.casehub.connectors.lifecycle.ProviderCredentialFacade`)

### `public DependencyResolver(java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest> manifests, io.casehub.connectors.lifecycle.ProviderCredentialFacade credentialFacade, java.util.Map<java.lang.String,io.casehub.connectors.lifecycle.FamilyManifest> families)`

#### Parameters

- `manifests` (`java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest>`)
- `credentialFacade` (`io.casehub.connectors.lifecycle.ProviderCredentialFacade`)
- `families` (`java.util.Map<java.lang.String,io.casehub.connectors.lifecycle.FamilyManifest>`)

### `public DependencyResolver(java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest> manifests, io.casehub.connectors.lifecycle.ProviderCredentialFacade credentialFacade, java.util.Map<java.lang.String,io.casehub.connectors.lifecycle.FamilyManifest> families, java.util.Set<java.lang.String> availableUserResolvers)`

#### Parameters

- `manifests` (`java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest>`)
- `credentialFacade` (`io.casehub.connectors.lifecycle.ProviderCredentialFacade`)
- `families` (`java.util.Map<java.lang.String,io.casehub.connectors.lifecycle.FamilyManifest>`)
- `availableUserResolvers` (`java.util.Set<java.lang.String>`)

## Methods

### `private static boolean matches(java.util.List<java.lang.String> providerSub, java.util.List<java.lang.String> requiredSub)`

#### Parameters

- `providerSub` (`java.util.List<java.lang.String>`)
- `requiredSub` (`java.util.List<java.lang.String>`)

### `public java.util.List<io.casehub.connectors.lifecycle.ResolutionOption> resolutionOptions(java.lang.String capability, java.util.List<java.lang.String> sub, io.casehub.connectors.lifecycle.ConnectorRegistry registry)`

#### Parameters

- `capability` (`java.lang.String`)
- `sub` (`java.util.List<java.lang.String>`)
- `registry` (`io.casehub.connectors.lifecycle.ConnectorRegistry`)

### `public java.util.List<io.casehub.connectors.lifecycle.UnmetRequirement> unmetRequirements(java.lang.String connectorId, io.casehub.connectors.lifecycle.ConnectorRegistry registry)`

#### Parameters

- `connectorId` (`java.lang.String`)
- `registry` (`io.casehub.connectors.lifecycle.ConnectorRegistry`)
