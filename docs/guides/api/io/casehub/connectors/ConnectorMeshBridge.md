# io.casehub.connectors.ConnectorMeshBridge

**Package:** `io.casehub.connectors`

**Kind:** `interface`

SPI — notifies the active mesh implementation that a connector delivery has been
dispatched via an MCP tool call.

<p>The default implementation (`NoOpConnectorMeshBridge`) does nothing.
When `qhorus/connector-backend` is on the classpath, its implementation
activates by classpath presence and posts a `STATUS` message to the channel
configured via `casehub.qhorus.connector-backend.delivery-channel`.
If no channel is configured, the implementation is a no-op (casehubio/qhorus#249).

<h2>Contract for implementations</h2>
<ul>
<li>Must return quickly — no blocking network I/O on the calling thread.</li>
<li>Must tolerate missing or misconfigured delivery channel without throwing.</li>
<li>Must never throw — exceptions propagate to the MCP tool caller.</li>
</ul>

## Methods

### `public abstract void notifyDelivered(java.lang.String connectorId, java.lang.String destination, java.lang.String content)`

Called after each MCP-initiated connector dispatch.

#### Parameters

- `connectorId` (`java.lang.String`) — connector type id — use the connector's `ID` constant,
                    e.g. `io.casehub.connectors.slack.SlackConnector.ID`
- `destination` (`java.lang.String`) — delivery target: webhook URL, E.164 number, email address, or channel ID
- `content` (`java.lang.String`) — message body, pre-sanitized and truncated to 500 chars;
                    `null` is permitted — implementations must treat it as empty
