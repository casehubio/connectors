# email-jmap — JMAP Email Connector Design

**Issue:** #456
**Date:** 2026-12-23
**Status:** Draft

## Summary

New `EmailPlatform` provider using JMAP (RFC 8620/8621) — the JSON-over-HTTP successor to IMAP. Works with any JMAP-compliant server: Reeva (free), self-hosted Stalwart, Fastmail, or any RFC 8621 implementation.

Single module. Read-only (EmailPlatform SPI). Thin client over `HttpHelper.CLIENT`.

## Module

`email-jmap` — implements `EmailPlatform` SPI via JMAP protocol.

### Dependencies

- `email-spi` — EmailPlatform interface and model types
- `connectors-api` — HttpHelper, Page, SyncResult/SyncRequest, ProviderErrorMapping, ProviderAuthException

No external JMAP libraries. Pure `HttpHelper.CLIENT` + `jakarta.json`.

## Architecture

### JmapClient

Thin HTTP client handling JMAP protocol mechanics:

- **Session discovery** — `GET {url}/.well-known/jmap` → caches session resource (API URL, account ID, capabilities)
- **Request execution** — `POST {apiUrl}` with JMAP method calls, handles `using` capabilities
- **Back-references** — batches `Email/query` + `Email/get` in a single request using JMAP result references
- **Blob download** — `GET {downloadUrl}` with accountId/blobId substitution
- **Error mapping** — JMAP method-level errors → `ProviderErrorMapping` / `ProviderAuthException`
- **Auth** — `Authorization: Basic {base64(username:password)}` header on every request

Session is cached per-user and re-discovered on 401.

### JmapEmailPlatform

`@ApplicationScoped`, `@SimulationEligible`. Implements `EmailPlatform`.

```java
public class JmapEmailPlatform implements EmailPlatform {
    String id() → "jmap"
    EmailOperations emailOps(String userId) → new JmapEmailOperations(userId)
}
```

Constructor takes `JmapClient` + credential resolution (via `ProviderCredentialFacade`). Test constructor takes `JmapClient` only.

### JmapEmailOperations

Inner class. Holds `userId`. Resolves credentials per call via facade.

| SPI method | JMAP call |
|-----------|-----------|
| `listMailboxes()` | `Mailbox/get` → map to `Mailbox(id, name, unreadCount)` |
| `listMessages(mailboxId, from, to, pagination)` | `Email/query` with filter + `Email/get` via back-reference → map to `Page<EmailSummary>` |
| `getMessage(mailboxId, messageId)` | `Email/get` with bodyProperties → map to `EmailMessage` |
| `getAttachmentContent(mailboxId, messageId, attachmentId)` | Blob download → `byte[]` |
| `search(query, pagination)` | `Email/query` with text filter + `Email/get` via back-reference → map to `Page<EmailSummary>` |

### JMAP ↔ EmailPlatform model mapping

| JMAP type | EmailPlatform type | Mapping |
|-----------|-------------------|---------|
| Mailbox | `Mailbox` | `id` → `id`, `name` → `name`, `unreadEmails` → `unreadCount` |
| Email (summary) | `EmailSummary` | `id` → `id`, `mailboxIds` → first key → `mailboxId`, `messageId[0]` → `messageId`, `from[0]` → `from`, `subject` → `subject`, `receivedAt` → `receivedAt`, `keywords.$seen` absent → `read=false` |
| Email (full) | `EmailMessage` | As above + `to`, `cc`, `bodyValues` → `bodyText`/`bodyHtml`, `attachments` list |
| Email attachment | `EmailAttachment` | `blobId` → `id`, `name` → `filename`, `type` → `contentType`, `size` → `size` |

### Incremental sync

JMAP responses include a `state` string per object type. `Email/changes` with a previous state returns `created`/`updated`/`destroyed` arrays.

Maps to `SyncResult<EmailSummary>(items, deletedIds, syncToken, hasMore)`:
- `syncToken` = JMAP state string
- `items` = created + updated IDs → fetched via `Email/get`
- `deletedIds` = destroyed array
- `hasMore` = `hasMoreChanges` from JMAP response

## Connector Manifest

```yaml
connector:
  id: jmap
  platform: email
  description: "JMAP email — any RFC 8621 provider (Reeva, Stalwart, Fastmail)"
  auth:
    type: basic
    fields:
      - name: url
        sensitive: false
        required: false
        default: "https://mail.reeva.me"
        description: "JMAP server base URL"
        help: "The server's base URL — JMAP session discovered via .well-known/jmap"
        example: "https://mail.reeva.me"
      - name: username
        sensitive: false
        description: "Email address or username"
        example: "agent@reeva.email"
      - name: password
        sensitive: true
        description: "Password or app-specific password"
  produces:
    - class: io.casehub.connectors.email.jmap.JmapEmailPlatform
      type: platform
      constructor-args:
        - bean: io.casehub.connectors.email.jmap.JmapClient
        - field: url
        - field: username
        - field: password
    - class: io.casehub.connectors.email.jmap.JmapClient
      type: client
      constructor-args:
        - value: "${casehub.connectors.jmap.url:https://mail.reeva.me}"
  provides:
    - capability: email
      sub: [receive, search]
  health:
    type: http
    url: "${casehub.connectors.jmap.url:https://mail.reeva.me}/.well-known/jmap"
    interval: "60s"
```

## Error Handling

| JMAP error | Mapping |
|-----------|---------|
| HTTP 401 | `ProviderAuthException(TOKEN_EXPIRED, "jmap")` → session re-discovery |
| HTTP 403 | `ProviderAuthException(FORBIDDEN, "jmap")` |
| HTTP 429 | `ProviderRateLimitedException` |
| Method-level `invalidArguments` | `IllegalArgumentException` |
| Method-level `notFound` | `NoSuchElementException` |

Credential not configured → `ProviderCredentialFacade.resolve()` returns empty → throw before making any HTTP call.

## Testing

- **Unit tests** with WireMock — mock JMAP session discovery + method responses
- Tests for each SPI method: listMailboxes, listMessages, getMessage, getAttachmentContent, search
- Tests for error mapping (401, 403, 429, method errors)
- Tests for incremental sync (state token round-trip)
- Tests for session caching and re-discovery on auth failure

## Protocols

| Protocol | Compliance |
|----------|-----------|
| shared-http-client | `HttpHelper.CLIENT` for all HTTP calls |
| spi-id-method-naming | `id()` returns `"jmap"` |
| credential-config-ownership | Credentials resolved at call time via facade, not stored on client |

## References

- RFC 8620 — JMAP core protocol (session, requests, push)
- RFC 8621 — JMAP Mail (Mailbox, Email, Thread, SearchSnippet)
- Reeva (https://reeva.me) — free JMAP provider, built on Stalwart
- Stalwart (https://stalw.art) — open-source JMAP server
- email-microsoft — thin client pattern reference
- email-google — Google API SDK pattern (rejected for JMAP)
- shared-http-client protocol
- credential-config-ownership protocol
- SyncResult/SyncRequest in connectors-api
