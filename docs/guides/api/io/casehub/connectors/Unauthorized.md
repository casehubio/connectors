# io.casehub.connectors.WebhookResult.Unauthorized

**Package:** `io.casehub.connectors`

**Kind:** `record`

The request failed authentication (invalid signature, replay, wrong token).

<p>POST → HTTP 200 + SECURITY log (suppress retry storms).
GET  → HTTP 403 (admin console setup — human needs a clear failure signal).

## Constructors

### `public Unauthorized()`

## Methods

### `public final boolean equals(java.lang.Object o)`

#### Parameters

- `o` (`java.lang.Object`)

### `public final int hashCode()`

### `public final java.lang.String toString()`
