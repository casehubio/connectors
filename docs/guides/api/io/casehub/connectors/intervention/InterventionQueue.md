# io.casehub.connectors.intervention.InterventionQueue

**Package:** `io.casehub.connectors.intervention`

**Kind:** `class`

## Fields

### `pending` (`java.util.concurrent.ConcurrentHashMap<java.lang.String,io.casehub.connectors.intervention.InterventionRequest>`)

### `timeout` (`java.time.Duration`)

## Constructors

### `public InterventionQueue(java.time.Duration timeout)`

#### Parameters

- `timeout` (`java.time.Duration`)

## Methods

### `private void evictExpired()`

### `public java.util.List<io.casehub.connectors.intervention.InterventionRequest> pending()`

### `public java.util.Optional<io.casehub.connectors.intervention.InterventionRequest> resolve(java.lang.String id)`

#### Parameters

- `id` (`java.lang.String`)

### `public io.casehub.connectors.intervention.InterventionRequest submit(java.lang.String url, java.lang.String reason, java.lang.String screenshotRef)`

#### Parameters

- `url` (`java.lang.String`)
- `reason` (`java.lang.String`)
- `screenshotRef` (`java.lang.String`)
