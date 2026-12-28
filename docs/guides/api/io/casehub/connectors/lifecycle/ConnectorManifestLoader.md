# io.casehub.connectors.lifecycle.ConnectorManifestLoader

**Package:** `io.casehub.connectors.lifecycle`

**Kind:** `class`

## Fields

### `LOG` (`java.util.logging.Logger`)

### `MAPPER` (`ObjectMapper`)

### `RESOURCE_PATH` (`java.lang.String`)

## Constructors

### `public ConnectorManifestLoader()`

## Methods

### `private static void addFileIfExists(java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest> list, java.nio.file.Path path)`

#### Parameters

- `list` (`java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest>`)
- `path` (`java.nio.file.Path`)

### `public static java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest> discover()`

### `public static java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest> discover(java.nio.file.Path projectDir, java.lang.String profile)`

#### Parameters

- `projectDir` (`java.nio.file.Path`)
- `profile` (`java.lang.String`)

### `public static java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest> discoverFromClasspath()`

### `private static io.casehub.connectors.lifecycle.ConnectorManifest enrichWithFamily(io.casehub.connectors.lifecycle.ConnectorManifest manifest, io.casehub.connectors.lifecycle.FamilyManifest family)`

#### Parameters

- `manifest` (`io.casehub.connectors.lifecycle.ConnectorManifest`)
- `family` (`io.casehub.connectors.lifecycle.ProviderManifest`)

### `static java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest> merge(java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest> manifests)`

#### Parameters

- `manifests` (`java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest>`)

### `public static java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest> resolveFamilies(java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest> connectors, java.util.Map<java.lang.String,io.casehub.connectors.lifecycle.FamilyManifest> families)`

#### Parameters

- `connectors` (`java.util.List<io.casehub.connectors.lifecycle.ConnectorManifest>`)
- `families` (`java.util.Map<java.lang.String,io.casehub.connectors.lifecycle.FamilyManifest>`)
