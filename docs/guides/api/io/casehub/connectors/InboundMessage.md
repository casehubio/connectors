# io.casehub.connectors.InboundMessage

**Package:** `io.casehub.connectors`

**Kind:** `record`

A message received from an external system via an `InboundConnector`.

<p>`connectorType` is always non-null — the stable semantic transport
category (e.g. `"slack"`, `"email"`). Used as the CloudEvent
`type` suffix. See `InboundConnectorTypes`.

<p>`attachments` is always non-null; it is `List.of()` for connectors
that produce no attachments. Email inbound populates it from the MIME structure.

<p>`tenancyId` is nullable — null in single-tenant deployments.

## Fields

### `attachments` (`java.util.List<io.casehub.connectors.Attachment>`)

### `connectorId` (`java.lang.String`)

### `connectorType` (`java.lang.String`)

### `content` (`java.lang.String`)

### `externalChannelRef` (`java.lang.String`)

### `externalSenderId` (`java.lang.String`)

### `metadata` (`java.util.Map<java.lang.String,java.lang.String>`)

### `receivedAt` (`java.time.Instant`)

### `tenancyId` (`java.lang.String`)

## Record Components

### `attachments` (`java.util.List<io.casehub.connectors.Attachment>`)

### `connectorId` (`java.lang.String`)

### `connectorType` (`java.lang.String`)

### `content` (`java.lang.String`)

### `externalChannelRef` (`java.lang.String`)

### `externalSenderId` (`java.lang.String`)

### `metadata` (`java.util.Map<java.lang.String,java.lang.String>`)

### `receivedAt` (`java.time.Instant`)

### `tenancyId` (`java.lang.String`)

## Constructors

### `public InboundMessage(java.lang.String connectorId, java.lang.String connectorType, java.lang.String externalSenderId, java.lang.String externalChannelRef, java.lang.String content, java.util.List<io.casehub.connectors.Attachment> attachments, java.time.Instant receivedAt, java.util.Map<java.lang.String,java.lang.String> metadata, java.lang.String tenancyId)`

#### Parameters

- `connectorId` (`java.lang.String`)
- `connectorType` (`java.lang.String`)
- `externalSenderId` (`java.lang.String`)
- `externalChannelRef` (`java.lang.String`)
- `content` (`java.lang.String`)
- `attachments` (`java.util.List<io.casehub.connectors.Attachment>`)
- `receivedAt` (`java.time.Instant`)
- `metadata` (`java.util.Map<java.lang.String,java.lang.String>`)
- `tenancyId` (`java.lang.String`)

## Methods

### `public java.util.List<io.casehub.connectors.Attachment> attachments()`

### `public java.lang.String connectorId()`

### `public java.lang.String connectorType()`

### `public java.lang.String content()`

### `public final boolean equals(java.lang.Object o)`

#### Parameters

- `o` (`java.lang.Object`)

### `public java.lang.String externalChannelRef()`

### `public java.lang.String externalSenderId()`

### `public final int hashCode()`

### `public java.util.Map<java.lang.String,java.lang.String> metadata()`

### `public java.time.Instant receivedAt()`

### `public java.lang.String tenancyId()`

### `public final java.lang.String toString()`
