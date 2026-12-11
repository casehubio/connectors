# io.casehub.connectors.TranscriptNormaliser

**Package:** `io.casehub.connectors`

**Kind:** `class`

STT engines reformat structured identifiers: "TX-7429" → "TX 7,429".
This normaliser strips formatting so comparisons match on content.

## Constructors

### `private TranscriptNormaliser()`

## Methods

### `public static boolean containsNormalised(java.lang.String transcript, java.lang.String expected)`

#### Parameters

- `transcript` (`java.lang.String`)
- `expected` (`java.lang.String`)

### `public static java.lang.String normalise(java.lang.String transcript)`

#### Parameters

- `transcript` (`java.lang.String`)
