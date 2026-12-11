# io.casehub.connectors.WebhookInboundConnector

**Package:** `io.casehub.connectors`

**Kind:** `class`

Base class for webhook-based inbound connectors (Slack, Teams, WhatsApp, Twilio SMS).

<p>This class does <strong>not</strong> implement `InboundConnector`. Webhook
connectors have no pull lifecycle — their lifecycle is HTTP/JAX-RS. They are discovered
by the webhook router and by the inbound connector service only when the latter also
needs to manage pull connectors in the same deployment.

<h2>ID contract</h2>
`id()` must be lowercase, URL-safe, no slashes or spaces (pattern:
`[a-z0-9][a-z0-9\-]*`). It is also the URL path segment:
`POST /connectors/{id`/webhook}. Validated at startup by the webhook router.

<h2>Exception safety</h2>
`handle()` must not throw. Catch all exceptions internally and return
`WebhookResult.Ignored` or `WebhookResult.Unauthorized` on error.
The router wraps `handle()` in a try-catch as defense-in-depth, but that
catch is a last resort — not a substitute for connector-level error handling.

## Constructors

### `public WebhookInboundConnector()`

## Methods

### `public abstract io.casehub.connectors.WebhookResult handle(io.casehub.connectors.WebhookRequest request)`

Handle an inbound HTTP request (GET or POST).

<p>Must not throw — catch exceptions internally and return an appropriate result.

#### Parameters

- `request` (`io.casehub.connectors.WebhookRequest`) — the normalised inbound request

#### Returns

the action the router should take

### `public abstract java.lang.String id()`

Unique identifier, also the URL path segment.
Examples: `"slack-inbound"`, `"whatsapp-inbound"`.
