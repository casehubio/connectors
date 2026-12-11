# io.casehub.connectors.ConnectorMessage

**Package:** `io.casehub.connectors`

**Kind:** `record`

A message to be delivered by a `Connector`.

<p>
The semantics of each field depend on the connector:
<ul>
<li><b>Slack / Teams</b> — `destination` is the webhook URL; `title`
    becomes the header/card title; `body` is the main text.</li>
<li><b>Twilio SMS</b> — `destination` is the E.164 phone number (e.g.
    `+447700900000`); `body` is the SMS text (max 1600 chars).</li>
<li><b>WhatsApp</b> — `destination` is the E.164 phone number; `body`
    is the message text.</li>
<li><b>Email</b> — `destination` is the recipient email address;
    `title` is the subject; `body` is the plain-text body.</li>
</ul>

<p>
`attributes` carries connector-specific extras — for example a Slack
channel override, a Teams card colour, or a WhatsApp template name. Connectors
that do not recognise an attribute silently ignore it.

## Fields

### `attributes` (`java.util.Map<java.lang.String,java.lang.String>`)

### `body` (`java.lang.String`)

### `destination` (`java.lang.String`)

### `title` (`java.lang.String`)

## Record Components

### `attributes` (`java.util.Map<java.lang.String,java.lang.String>`)

optional key-value metadata for connector-specific behaviour

### `body` (`java.lang.String`)

main text content

### `destination` (`java.lang.String`)

where to send: webhook URL, phone number, or email address

### `title` (`java.lang.String`)

optional subject or card title (null = connector default)

## Constructors

### `public ConnectorMessage(java.lang.String destination, java.lang.String body)`

Convenience constructor — body only, no title or attributes.

#### Parameters

- `destination` (`java.lang.String`)
- `body` (`java.lang.String`)

### `public ConnectorMessage(java.lang.String destination, java.lang.String title, java.lang.String body)`

Convenience constructor — no attributes.

#### Parameters

- `destination` (`java.lang.String`)
- `title` (`java.lang.String`)
- `body` (`java.lang.String`)

### `public ConnectorMessage(java.lang.String destination, java.lang.String title, java.lang.String body, java.util.Map<java.lang.String,java.lang.String> attributes)`

#### Parameters

- `destination` (`java.lang.String`)
- `title` (`java.lang.String`)
- `body` (`java.lang.String`)
- `attributes` (`java.util.Map<java.lang.String,java.lang.String>`)

## Methods

### `public java.util.Map<java.lang.String,java.lang.String> attributes()`

### `public java.lang.String body()`

### `public java.lang.String destination()`

### `public final boolean equals(java.lang.Object o)`

#### Parameters

- `o` (`java.lang.Object`)

### `public final int hashCode()`

### `public java.lang.String title()`

### `public final java.lang.String toString()`
