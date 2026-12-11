# io.casehub.connectors.lifecycle.OAuthConfigRegistry.OAuthConfig

**Package:** `io.casehub.connectors.lifecycle`

**Kind:** `record`

## Fields

### `consent` (`io.casehub.connectors.lifecycle.FamilyManifest.ConsentStrategy`)

### `flows` (`java.util.Map<java.lang.String,io.casehub.connectors.lifecycle.FamilyManifest.FlowDeclaration>`)

### `oauth` (`io.casehub.connectors.lifecycle.FamilyManifest.OAuthDeclaration`)

## Record Components

### `consent` (`io.casehub.connectors.lifecycle.FamilyManifest.ConsentStrategy`)

### `flows` (`java.util.Map<java.lang.String,io.casehub.connectors.lifecycle.FamilyManifest.FlowDeclaration>`)

### `oauth` (`io.casehub.connectors.lifecycle.FamilyManifest.OAuthDeclaration`)

## Constructors

### `public OAuthConfig(io.casehub.connectors.lifecycle.FamilyManifest.OAuthDeclaration oauth, io.casehub.connectors.lifecycle.FamilyManifest.ConsentStrategy consent)`

#### Parameters

- `oauth` (`io.casehub.connectors.lifecycle.FamilyManifest.OAuthDeclaration`)
- `consent` (`io.casehub.connectors.lifecycle.FamilyManifest.ConsentStrategy`)

### `public OAuthConfig(io.casehub.connectors.lifecycle.FamilyManifest.OAuthDeclaration oauth, io.casehub.connectors.lifecycle.FamilyManifest.ConsentStrategy consent, java.util.Map<java.lang.String,io.casehub.connectors.lifecycle.FamilyManifest.FlowDeclaration> flows)`

#### Parameters

- `oauth` (`io.casehub.connectors.lifecycle.FamilyManifest.OAuthDeclaration`)
- `consent` (`io.casehub.connectors.lifecycle.FamilyManifest.ConsentStrategy`)
- `flows` (`java.util.Map<java.lang.String,io.casehub.connectors.lifecycle.FamilyManifest.FlowDeclaration>`)

## Methods

### `public io.casehub.connectors.lifecycle.FamilyManifest.ConsentStrategy consent()`

### `public java.util.List<java.lang.String> delegatedScopes()`

### `public final boolean equals(java.lang.Object o)`

#### Parameters

- `o` (`java.lang.Object`)

### `public java.util.Map<java.lang.String,io.casehub.connectors.lifecycle.FamilyManifest.FlowDeclaration> flows()`

### `public final int hashCode()`

### `public io.casehub.connectors.lifecycle.FamilyManifest.OAuthDeclaration oauth()`

### `public final java.lang.String toString()`
