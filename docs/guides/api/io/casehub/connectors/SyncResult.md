# io.casehub.connectors.SyncResult

**Package:** `io.casehub.connectors`

**Kind:** `record`

## Fields

### `deletedIds` (`java.util.List<java.lang.String>`)

### `hasMore` (`boolean`)

### `items` (`java.util.List<T>`)

### `syncToken` (`java.lang.String`)

## Record Components

### `deletedIds` (`java.util.List<java.lang.String>`)

### `hasMore` (`boolean`)

### `items` (`java.util.List<T>`)

### `syncToken` (`java.lang.String`)

## Constructors

### `public SyncResult(java.util.List<T> items, java.util.List<java.lang.String> deletedIds, java.lang.String syncToken, boolean hasMore)`

#### Parameters

- `items` (`java.util.List<T>`)
- `deletedIds` (`java.util.List<java.lang.String>`)
- `syncToken` (`java.lang.String`)
- `hasMore` (`boolean`)

## Methods

### `public java.util.List<java.lang.String> deletedIds()`

### `public final boolean equals(java.lang.Object o)`

#### Parameters

- `o` (`java.lang.Object`)

### `public boolean hasMore()`

### `public final int hashCode()`

### `public java.util.List<T> items()`

### `public java.lang.String syncToken()`

### `public final java.lang.String toString()`
