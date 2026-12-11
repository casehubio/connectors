# io.casehub.connectors.http.HttpHelper

**Package:** `io.casehub.connectors.http`

**Kind:** `class`

Shared HTTP utilities for connector implementations.

<p>
Uses `java.net.http.HttpClient` — no external HTTP client dependency.

## Fields

### `CLIENT` (`java.net.http.HttpClient`)

Shared client — thread-safe, reused across all connectors.

### `LOG` (`java.util.logging.Logger`)

## Constructors

### `private HttpHelper()`

## Methods

### `public static java.lang.String hmacSha256Hex(java.lang.String payload, java.lang.String secret)`

Compute HMAC-SHA256 of `payload` with `secret`.

#### Parameters

- `payload` (`java.lang.String`)
- `secret` (`java.lang.String`)

#### Returns

`"sha256=" + hexDigest`

### `public static java.lang.String jsonEscape(java.lang.String s)`

Escape a string for inclusion in a JSON string value.
Handles backslash, double-quote, and basic control characters.

#### Parameters

- `s` (`java.lang.String`)

### `public static java.lang.String jsonQuote(java.lang.String value)`

Wrap a value in JSON double-quotes, or return `null` if value is null.

#### Parameters

- `value` (`java.lang.String`)

### `public static boolean postJson(java.lang.String url, java.lang.String json, java.lang.String[] headers)`

POST JSON to a URL. Logs and returns `false` on non-2xx or exception.

#### Parameters

- `url` (`java.lang.String`) — the target URL
- `json` (`java.lang.String`) — the JSON body
- `headers` (`java.lang.String[]`) — alternating header name/value pairs

#### Returns

`true` if the server returned a 2xx status
