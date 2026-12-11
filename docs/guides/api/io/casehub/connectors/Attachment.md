# io.casehub.connectors.Attachment

**Package:** `io.casehub.connectors`

**Kind:** `record`

An attachment extracted from an inbound message.

<p>`filename` is nullable — MIME does not require a filename.
`contentType` is the base MIME type, parameters stripped and lowercased
(e.g. `"application/pdf"`, never `"Application/PDF; name=invoice.pdf"`).
`content` is defensively copied on construction and access.

<h2>V1 constraint</h2>
Content is fully materialised into a heap-resident `byte[]`. Callers
processing large files (multi-MB PDFs, scans) must account for heap pressure.
Streaming is deferred to a future version.

## Fields

### `content` (`byte[]`)

### `contentType` (`java.lang.String`)

### `filename` (`java.lang.String`)

## Record Components

### `content` (`byte[]`)

### `contentType` (`java.lang.String`)

### `filename` (`java.lang.String`)

## Constructors

### `public Attachment(java.lang.String filename, java.lang.String contentType, byte[] content)`

#### Parameters

- `filename` (`java.lang.String`)
- `contentType` (`java.lang.String`)
- `content` (`byte[]`)

## Methods

### `public byte[] content()`

### `public java.lang.String contentType()`

### `public boolean equals(java.lang.Object obj)`

#### Parameters

- `obj` (`java.lang.Object`)

### `public java.lang.String filename()`

### `public int hashCode()`

### `public java.lang.String toString()`
