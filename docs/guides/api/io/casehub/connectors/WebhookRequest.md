# io.casehub.connectors.WebhookRequest

**Package:** `io.casehub.connectors`

**Kind:** `record`

A transport-agnostic representation of an inbound HTTP webhook request.

<p>Built by the webhook router from HTTP types at the HTTP boundary.
Connector implementations receive this record and have no dependency on JAX-RS.

<h2>Header normalisation</h2>
The router normalises all header keys to lower-case before building this record.
Connectors use `request.headers().get("x-slack-signature")` without
per-site case handling.

<h2>requestUrl</h2>
Required for Twilio's `X-Twilio-Signature` scheme, which signs the full
request URL. Populated by the router from the absolute path (POST)
or the request URI (GET). If the service runs behind a reverse proxy,
configure proxy address forwarding so the URL reflects the public address
Twilio used when signing.

## Fields

### `body` (`java.lang.String`)

### `headers` (`java.util.Map<java.lang.String,java.util.List<java.lang.String>>`)

### `method` (`io.casehub.connectors.HttpMethod`)

### `queryParams` (`java.util.Map<java.lang.String,java.lang.String>`)

### `requestUrl` (`java.lang.String`)

## Record Components

### `body` (`java.lang.String`)

### `headers` (`java.util.Map<java.lang.String,java.util.List<java.lang.String>>`)

### `method` (`io.casehub.connectors.HttpMethod`)

### `queryParams` (`java.util.Map<java.lang.String,java.lang.String>`)

### `requestUrl` (`java.lang.String`)

## Constructors

### `public WebhookRequest(java.lang.String body, java.util.Map<java.lang.String,java.util.List<java.lang.String>> headers, java.util.Map<java.lang.String,java.lang.String> queryParams, io.casehub.connectors.HttpMethod method, java.lang.String requestUrl)`

#### Parameters

- `body` (`java.lang.String`)
- `headers` (`java.util.Map<java.lang.String,java.util.List<java.lang.String>>`)
- `queryParams` (`java.util.Map<java.lang.String,java.lang.String>`)
- `method` (`io.casehub.connectors.HttpMethod`)
- `requestUrl` (`java.lang.String`)

## Methods

### `public java.lang.String body()`

### `public final boolean equals(java.lang.Object o)`

#### Parameters

- `o` (`java.lang.Object`)

### `public final int hashCode()`

### `public java.lang.String header(java.lang.String name)`

Returns the first value for the given (lower-cased) header name, or null.

#### Parameters

- `name` (`java.lang.String`)

### `public java.util.Map<java.lang.String,java.util.List<java.lang.String>> headers()`

### `public io.casehub.connectors.HttpMethod method()`

### `public java.util.Map<java.lang.String,java.lang.String> queryParams()`

### `public java.lang.String requestUrl()`

### `public java.lang.String tenancyId()`

Returns the tenancy ID from the `x-tenancy-id` header, or null.

### `public final java.lang.String toString()`
