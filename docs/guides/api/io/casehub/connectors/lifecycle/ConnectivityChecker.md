# io.casehub.connectors.lifecycle.ConnectivityChecker

**Package:** `io.casehub.connectors.lifecycle`

**Kind:** `class`

## Fields

### `CONFIG_PATTERN` (`java.util.regex.Pattern`)

### `FIELD_PATTERN` (`java.util.regex.Pattern`)

### `JSON_MAPPER` (`ObjectMapper`)

### `READ_TIMEOUT` (`java.time.Duration`)

## Constructors

### `public ConnectivityChecker()`

## Methods

### `public static io.casehub.connectors.lifecycle.ConnectivityChecker.ConnectivityResult check(java.lang.String endpointTemplate, java.util.Map<java.lang.String,java.lang.String> fieldValues, java.util.function.Function<java.lang.String,java.util.Optional<java.lang.String>> configLookup)`

#### Parameters

- `endpointTemplate` (`java.lang.String`)
- `fieldValues` (`java.util.Map<java.lang.String,java.lang.String>`)
- `configLookup` (`java.util.function.Function<java.lang.String,java.util.Optional<java.lang.String>>`)

### `public static io.casehub.connectors.lifecycle.ConnectivityChecker.ConnectivityResult checkJsonRpc(java.lang.String socketPath, java.lang.String method)`

#### Parameters

- `socketPath` (`java.lang.String`)
- `method` (`java.lang.String`)

### `public static java.lang.String interpolateFields(java.lang.String template, java.util.Map<java.lang.String,java.lang.String> fieldValues)`

#### Parameters

- `template` (`java.lang.String`)
- `fieldValues` (`java.util.Map<java.lang.String,java.lang.String>`)

### `public static java.lang.String resolveConfigExpressions(java.lang.String template, java.util.function.Function<java.lang.String,java.util.Optional<java.lang.String>> configLookup)`

#### Parameters

- `template` (`java.lang.String`)
- `configLookup` (`java.util.function.Function<java.lang.String,java.util.Optional<java.lang.String>>`)
