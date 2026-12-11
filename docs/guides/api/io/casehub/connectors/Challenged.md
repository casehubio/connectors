# io.casehub.connectors.WebhookResult.Challenged

**Package:** `io.casehub.connectors`

**Kind:** `record`

A platform challenge/verification handshake — respond with `responseBody`.

<p>`contentType` is included because Slack expects `application/json`
while WhatsApp expects `text/plain`.

## Fields

### `contentType` (`java.lang.String`)

### `responseBody` (`java.lang.String`)

## Record Components

### `contentType` (`java.lang.String`)

### `responseBody` (`java.lang.String`)

## Constructors

### `public Challenged(java.lang.String responseBody, java.lang.String contentType)`

#### Parameters

- `responseBody` (`java.lang.String`)
- `contentType` (`java.lang.String`)

## Methods

### `public java.lang.String contentType()`

### `public final boolean equals(java.lang.Object o)`

#### Parameters

- `o` (`java.lang.Object`)

### `public final int hashCode()`

### `public java.lang.String responseBody()`

### `public final java.lang.String toString()`
