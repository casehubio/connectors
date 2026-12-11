# io.casehub.connectors.ConnectorDiscovery

**Package:** `io.casehub.connectors`

**Kind:** `interface`

Optional SPI for connectors whose delivery targets are discoverable at runtime.

<p>Implementations are discovered automatically via framework-specific mechanisms.
The `list_channels` MCP tool aggregates all registered implementations.

<h2>Contract for implementations</h2>
<ul>
<li>Should not throw — the caller catches exceptions per-discovery and continues,
    but a throwing implementation produces a warning log entry and skips this
    connector's results. Return an empty list instead of throwing on failure.</li>
<li>Must return quickly — no long-running blocking calls without virtual-thread
    offloading.</li>
</ul>

## Methods

### `public abstract java.util.List<io.casehub.connectors.DiscoveredTarget> discover()`

Discovers the delivery targets available for this connector.

<p>Implementations should not throw — the caller catches exceptions per-discovery
and continues, but a throwing implementation produces a warning log entry and skips
this connector's results. Return an empty list instead of throwing on failure.

#### Returns

list of discovered targets; never null; empty list on failure or when
        no targets are reachable

### `public abstract java.lang.String id()`

The connector type id this discovery is associated with.
Must match the value returned by the corresponding `Connector.id()`.

#### Returns

the connector type id; never null or blank
