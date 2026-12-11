# io.casehub.connectors.WebhookResult

**Package:** `io.casehub.connectors`

**Kind:** `interface`

Result returned by `WebhookInboundConnector.handle(WebhookRequest)`.

<p>The router pattern-matches exhaustively on this sealed type, making it
impossible to add a new result variant without updating the router.

<h2>HTTP status mapping (applied by the webhook router)</h2>
<ul>
<li>`Delivered` → 200 OK (after firing events)
<li>`Challenged` → 200 OK with the challenge body
<li>`Ignored` → 200 OK (no event fired)
<li>`Unauthorized` from POST → 200 OK + SECURITY WARNING log
    (suppress automated platform retries — Slack retries for up to 30 days on non-2xx)
<li>`Unauthorized` from GET → 403 Forbidden
    (admin console setup failure — the admin needs a clear failure signal)
<li>`Responded` → 200 OK with response body + events fired
    (invoke activities that require both message delivery and a JSON response)
</ul>
