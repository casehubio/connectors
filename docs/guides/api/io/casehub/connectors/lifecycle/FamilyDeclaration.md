# io.casehub.connectors.lifecycle.FamilyManifest.FamilyDeclaration

**Package:** `io.casehub.connectors.lifecycle`

**Kind:** `record`

## Fields

### `consent` (`io.casehub.connectors.lifecycle.FamilyManifest.ConsentStrategy`)

### `description` (`java.lang.String`)

### `fields` (`java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest.FieldDeclaration>`)

### `flows` (`java.util.Map<java.lang.String,io.casehub.connectors.lifecycle.FamilyManifest.FlowDeclaration>`)

### `id` (`java.lang.String`)

### `oauth` (`io.casehub.connectors.lifecycle.FamilyManifest.OAuthDeclaration`)

## Record Components

### `consent` (`io.casehub.connectors.lifecycle.FamilyManifest.ConsentStrategy`)

### `description` (`java.lang.String`)

### `fields` (`java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest.FieldDeclaration>`)

### `flows` (`java.util.Map<java.lang.String,io.casehub.connectors.lifecycle.FamilyManifest.FlowDeclaration>`)

### `id` (`java.lang.String`)

### `oauth` (`io.casehub.connectors.lifecycle.FamilyManifest.OAuthDeclaration`)

## Constructors

### `public FamilyDeclaration(java.lang.String id, java.lang.String description, io.casehub.connectors.lifecycle.FamilyManifest.ConsentStrategy consent, io.casehub.connectors.lifecycle.FamilyManifest.OAuthDeclaration oauth, java.util.Map<java.lang.String,io.casehub.connectors.lifecycle.FamilyManifest.FlowDeclaration> flows, java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest.FieldDeclaration> fields)`

#### Parameters

- `id` (`java.lang.String`)
- `description` (`java.lang.String`)
- `consent` (`io.casehub.connectors.lifecycle.FamilyManifest.ConsentStrategy`)
- `oauth` (`io.casehub.connectors.lifecycle.FamilyManifest.OAuthDeclaration`)
- `flows` (`java.util.Map<java.lang.String,io.casehub.connectors.lifecycle.FamilyManifest.FlowDeclaration>`)
- `fields` (`java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest.FieldDeclaration>`)

## Methods

### `public io.casehub.connectors.lifecycle.FamilyManifest.ConsentStrategy consent()`

### `public java.lang.String description()`

### `public final boolean equals(java.lang.Object o)`

#### Parameters

- `o` (`java.lang.Object`)

### `public java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest.FieldDeclaration> fields()`

### `public java.util.Map<java.lang.String,io.casehub.connectors.lifecycle.FamilyManifest.FlowDeclaration> flows()`

### `public final int hashCode()`

### `public java.lang.String id()`

### `public io.casehub.connectors.lifecycle.FamilyManifest.OAuthDeclaration oauth()`

### `public final java.lang.String toString()`
