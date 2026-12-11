# io.casehub.connectors.WebhookResult.Responded

**Package:** `io.casehub.connectors`

**Kind:** `record`

Messages are delivered AND a response body is returned to the caller.

<p>Used for Bot Framework invoke activities (Adaptive Card actions, task modules)
where the HTTP response body determines what happens in the client
(card update, task module dialog, message display).

## Fields

### `contentType` (`java.lang.String`)

### `messages` (`java.util.List<io.casehub.connectors.InboundMessage>`)

### `responseBody` (`java.lang.String`)

## Record Components

### `contentType` (`java.lang.String`)

### `messages` (`java.util.List<io.casehub.connectors.InboundMessage>`)

### `responseBody` (`java.lang.String`)

## Constructors

### `public Responded(java.lang.String responseBody, java.lang.String contentType, java.util.List<io.casehub.connectors.InboundMessage> messages)`

#### Parameters

- `responseBody` (`java.lang.String`)
- `contentType` (`java.lang.String`)
- `messages` (`java.util.List<io.casehub.connectors.InboundMessage>`)

## Methods

### `public java.lang.String contentType()`

### `public final boolean equals(java.lang.Object o)`

#### Parameters

- `o` (`java.lang.Object`)

### `public final int hashCode()`

### `public java.util.List<io.casehub.connectors.InboundMessage> messages()`

### `public java.lang.String responseBody()`

### `public final java.lang.String toString()`
