# io.casehub.connectors.intervention.InterventionService

**Package:** `io.casehub.connectors.intervention`

**Kind:** `interface`

## Methods

### `public abstract java.util.List<io.casehub.connectors.intervention.InterventionRequest> pending()`

### `public abstract java.util.Optional<io.casehub.connectors.intervention.InterventionRequest> resolve(java.lang.String id)`

#### Parameters

- `id` (`java.lang.String`)

### `public abstract io.casehub.connectors.intervention.InterventionRequest submit(java.lang.String url, java.lang.String reason, java.lang.String screenshotRef)`

#### Parameters

- `url` (`java.lang.String`)
- `reason` (`java.lang.String`)
- `screenshotRef` (`java.lang.String`)
