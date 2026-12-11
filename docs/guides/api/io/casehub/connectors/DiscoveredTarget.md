# io.casehub.connectors.DiscoveredTarget

**Package:** `io.casehub.connectors`

**Kind:** `record`

A delivery target discovered at runtime via `ConnectorDiscovery`.

## Fields

### `displayName` (`java.lang.String`)

### `id` (`java.lang.String`)

## Record Components

### `displayName` (`java.lang.String`)

human-readable label shown in `list_channels` output (e.g. `#general`)

### `id` (`java.lang.String`)

the identifier to pass to MCP tools (e.g. Slack channel ID `C123ABC`)

## Constructors

### `public DiscoveredTarget(java.lang.String id, java.lang.String displayName)`

#### Parameters

- `id` (`java.lang.String`)
- `displayName` (`java.lang.String`)

## Methods

### `public java.lang.String displayName()`

### `public final boolean equals(java.lang.Object o)`

#### Parameters

- `o` (`java.lang.Object`)

### `public final int hashCode()`

### `public java.lang.String id()`

### `public final java.lang.String toString()`
