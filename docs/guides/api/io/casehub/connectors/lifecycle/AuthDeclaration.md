# io.casehub.connectors.lifecycle.ConnectorManifest.AuthDeclaration

**Package:** `io.casehub.connectors.lifecycle`

**Kind:** `record`

## Fields

### `family` (`java.lang.String`)

### `fields` (`java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest.FieldDeclaration>`)

### `flows` (`java.util.List<java.lang.String>`)

### `oauth` (`io.casehub.connectors.lifecycle.FamilyManifest.OAuthDeclaration`)

### `type` (`java.lang.String`)

## Record Components

### `family` (`java.lang.String`)

### `fields` (`java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest.FieldDeclaration>`)

### `flows` (`java.util.List<java.lang.String>`)

### `oauth` (`io.casehub.connectors.lifecycle.FamilyManifest.OAuthDeclaration`)

### `type` (`java.lang.String`)

## Constructors

### `public AuthDeclaration(java.lang.String type, java.lang.String family, java.util.List<java.lang.String> flows, io.casehub.connectors.lifecycle.FamilyManifest.OAuthDeclaration oauth, java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest.FieldDeclaration> fields)`

#### Parameters

- `type` (`java.lang.String`)
- `family` (`java.lang.String`)
- `flows` (`java.util.List<java.lang.String>`)
- `oauth` (`io.casehub.connectors.lifecycle.FamilyManifest.OAuthDeclaration`)
- `fields` (`java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest.FieldDeclaration>`)

## Methods

### `public final boolean equals(java.lang.Object o)`

#### Parameters

- `o` (`java.lang.Object`)

### `public java.lang.String family()`

### `public java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest.FieldDeclaration> fields()`

### `public java.util.List<java.lang.String> flows()`

### `public final int hashCode()`

### `public io.casehub.connectors.lifecycle.FamilyManifest.OAuthDeclaration oauth()`

### `public final java.lang.String toString()`

### `public java.lang.String type()`
