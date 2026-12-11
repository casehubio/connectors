# io.casehub.connectors.lifecycle.ConnectorManifest.ConnectorDeclaration

**Package:** `io.casehub.connectors.lifecycle`

**Kind:** `record`

## Fields

### `auth` (`io.casehub.connectors.lifecycle.ConnectorManifest.AuthDeclaration`)

### `description` (`java.lang.String`)

### `health` (`io.casehub.connectors.lifecycle.ConnectorManifest.HealthDeclaration`)

### `id` (`java.lang.String`)

### `platform` (`java.lang.String`)

### `produces` (`java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest.BeanDeclaration>`)

### `provides` (`java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest.CapabilityDeclaration>`)

### `requires` (`java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest.RequirementDeclaration>`)

### `setupPlaybook` (`java.lang.String`)

## Record Components

### `auth` (`io.casehub.connectors.lifecycle.ConnectorManifest.AuthDeclaration`)

### `description` (`java.lang.String`)

### `health` (`io.casehub.connectors.lifecycle.ConnectorManifest.HealthDeclaration`)

### `id` (`java.lang.String`)

### `platform` (`java.lang.String`)

### `produces` (`java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest.BeanDeclaration>`)

### `provides` (`java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest.CapabilityDeclaration>`)

### `requires` (`java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest.RequirementDeclaration>`)

### `setupPlaybook` (`java.lang.String`)

## Constructors

### `public ConnectorDeclaration(java.lang.String id, java.lang.String platform, java.lang.String description, io.casehub.connectors.lifecycle.ConnectorManifest.AuthDeclaration auth, java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest.BeanDeclaration> produces, java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest.RequirementDeclaration> requires, java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest.CapabilityDeclaration> provides, java.lang.String setupPlaybook, io.casehub.connectors.lifecycle.ConnectorManifest.HealthDeclaration health)`

#### Parameters

- `id` (`java.lang.String`)
- `platform` (`java.lang.String`)
- `description` (`java.lang.String`)
- `auth` (`io.casehub.connectors.lifecycle.ConnectorManifest.AuthDeclaration`)
- `produces` (`java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest.BeanDeclaration>`)
- `requires` (`java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest.RequirementDeclaration>`)
- `provides` (`java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest.CapabilityDeclaration>`)
- `setupPlaybook` (`java.lang.String`)
- `health` (`io.casehub.connectors.lifecycle.ConnectorManifest.HealthDeclaration`)

## Methods

### `public io.casehub.connectors.lifecycle.ConnectorManifest.AuthDeclaration auth()`

### `public java.lang.String credentialKey()`

### `public java.lang.String description()`

### `public final boolean equals(java.lang.Object o)`

#### Parameters

- `o` (`java.lang.Object`)

### `public final int hashCode()`

### `public io.casehub.connectors.lifecycle.ConnectorManifest.HealthDeclaration health()`

### `public java.lang.String id()`

### `public java.lang.String platform()`

### `public java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest.BeanDeclaration> produces()`

### `public java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest.CapabilityDeclaration> provides()`

### `public java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest.RequirementDeclaration> requires()`

### `public java.lang.String setupPlaybook()`

### `public final java.lang.String toString()`
