# Connector Test Fixture — Design Spec

**Issue:** #454
**Date:** 2026-12-23
**Status:** Draft
**Parent:** #437 — Connector test fixture showcase

## Summary

A Quarkus module in connectors that serves a Pages-based UI for testing all connectors end-to-end. Dashboard of connector cards, per-connector step wizards for setup and teardown, proof-of-life data panels. The "Run" button for the cascading bootstrap demo (#458).

## Architecture

### Module

`connector-test-fixture/` — Quarkus module, dev-only profile.

**Dependencies:**
- All connector modules (transitive via `mcp-server-connectors` or explicit)
- `connector-lifecycle` — `ConnectorLifecycleOperations`, `connectorSetupStatus`
- Pages web components — `pages-auth`, `pages-primitives` bundled as static JS

**Runtime:** Quarkus HTTP serving static HTML + JS. Backend is the existing `ConnectorLifecycleOperations` API (connectorSetupStatus, connectorStatus, connectorsReport). No new backend code needed for v1 — the fixture is a UI over existing APIs.

### Pages component reuse

| Component | Package | Purpose in fixture |
|-----------|---------|-------------------|
| `pages-status-step-list` | pages-primitives | Goal chain visualization per connector |
| `pages-credential-management` | pages-auth | Credential entry forms |
| `credential-row` | pages-auth | Individual credential display |
| `provider-status-row` | pages-auth | Provider status with actions |

Components are bundled to a standalone ES module and served as a static resource from the Quarkus app.

### UI structure

```
┌─────────────────────────────────────────────────┐
│  Connector Test Fixture          [Run All] [Teardown All]  │
├─────────────────────────────────────────────────┤
│                                                 │
│  ┌──────────┐ ┌──────────┐ ┌──────────┐       │
│  │ Numbrrs  │ │ Twilio   │ │ Signal   │  ...  │
│  │ ✅ Ready │ │ ⬜ Setup │ │ ⬜ Setup │       │
│  │ [2/2]    │ │ [0/2]    │ │ [0/6]    │       │
│  └──────────┘ └──────────┘ └──────────┘       │
│                                                 │
│  ┌──────────┐ ┌──────────┐ ┌──────────┐       │
│  │ Gmail    │ │ Outlook  │ │ Discord  │  ...  │
│  │ ⬜ Setup │ │ ⬜ Setup │ │ ⬜ Setup │       │
│  │ [0/3]    │ │ [0/2]    │ │ [0/2]    │       │
│  └──────────┘ └──────────┘ └──────────┘       │
│                                                 │
├─────────────────────────────────────────────────┤
│  Selected: Numbrrs                              │
│                                                 │
│  ┌─ Setup ──────────┐  ┌─ Data ──────────────┐ │
│  │ ✅ Enter API key  │  │ Numbers:            │ │
│  │ ✅ Verified       │  │ +447700900001 (SMS) │ │
│  │                   │  │ +447700900002 (SMS) │ │
│  └───────────────────┘  └─────────────────────┘ │
│                                                 │
│  ┌─ Teardown ───────┐                          │
│  │ ⬜ Revoke key     │                          │
│  │ ⬜ Clear store    │                          │
│  └───────────────────┘                          │
└─────────────────────────────────────────────────┘
```

### Connector card

Each card shows:
- Connector name + platform icon
- Status: Ready / Setup Required / Error / Running
- Goal progress: `[completed/total]` steps
- Compact step wizard (vertical, inline on the card when expanded)

Click to select → detail panel shows full step wizard + data panel + teardown.

### Step wizard

Every connector shows a step wizard, even if fully automated:
- Numbrrs: 2 steps (enter credentials → verified)
- Signal: 6 steps (install → running → phone → registered)
- Google family: 3 steps (OAuth consent → scopes granted → verified)

The wizard is both control and monitoring:
- **Manual mode:** user interacts with each step
- **Cascade mode:** steps advance automatically, wizard shows real-time progress
- **Intervention:** wizard pauses on CAPTCHA/manual steps, highlights what's needed

### Cascade runner

The "Run All" button:
1. Resolves the dependency graph across all connectors
2. Starts with the root (Numbrrs/Twilio — SMS provider)
3. Advances through the cascade: SMS → Email → OAuth providers → Chat providers
4. Each connector's step wizard updates in real-time
5. Pauses for human intervention (CAPTCHA, terms)
6. After intervention, resumes automatically

Implementation: polls `connectorSetupStatus` per connector on a timer (or EventSource if available). The backend goal graph drives execution; the fixture just visualizes progress.

### Teardown

Goal-based, symmetric with setup:

| Provider | Teardown mechanism |
|----------|-------------------|
| Signal | `signal-cli unregister` — FULL_TEARDOWN |
| Twilio | `DELETE /IncomingPhoneNumbers/{Sid}` — FULL_TEARDOWN |
| Google, Microsoft, GitHub, Discord, Slack | Token revoke API — TOKEN_REVOKE |
| TrueLayer | `DELETE /api/delete` — TOKEN_REVOKE |
| Reeva, Telegram, Numbrrs | Pre-provisioned, reused — MANUAL_ONLY |

V1: API-based teardown (token revoke + Signal unregister + Twilio release + credential store clear).
Future: Playwright-driven account deletion for providers with no delete API.

"Teardown All" runs teardown goals in reverse cascade order.

### Data panels

Per-connector proof-of-life:

| Platform | SPI call | Display |
|----------|----------|---------|
| email | `listMailboxes()` | Table: mailbox name, unread count |
| chat | `listChannels()` | Table: channel name, member count |
| calendar | `listCalendars()` | Table: calendar name |
| bank | `listAccounts()` | Table: account name, balance |
| document | `listFiles()` | Table: filename, size, modified |
| contacts | `list()` | Table: name, email |
| project | `issues().list()` | Table: issue #, title, state |
| mobile | `listNumbers()` | Table: number, capabilities |
| location | — | Show device position |
| commerce | — | Search a product |
| travel | — | Search a route |
| health | — | Search a provider |
| voice | `listVoices()` | Table: voice name, language |

V1 wires Numbrrs only. Others are placeholder cards.

## V1 scope

1. Module scaffold — Quarkus app, static serving, Pages bundle
2. Dashboard — 17 connector cards with status from `connectorSetupStatus`
3. Numbrrs detail — step wizard + credential entry + data panel (list numbers)
4. Placeholder cards for all other connectors
5. No cascade runner (v1 is per-connector, not automated cascade)
6. No teardown (v1 is setup and verify only)

## File structure

```
connector-test-fixture/
├── pom.xml
├── src/main/
│   ├── java/io/casehub/connectors/fixture/
│   │   ├── FixtureApp.java          — Quarkus app config
│   │   └── FixtureEndpoint.java     — REST endpoint serving fixture data
│   ├── resources/
│   │   ├── META-INF/resources/
│   │   │   ├── index.html           — main fixture page
│   │   │   ├── fixture.js           — fixture logic (vanilla JS or Lit)
│   │   │   └── pages-bundle.js      — bundled Pages web components
│   │   └── application.properties
│   └── test/java/io/casehub/connectors/fixture/
│       └── FixtureEndpointTest.java
```

## Protocols

| Protocol | Compliance |
|----------|-----------|
| shared-http-client | N/A — UI module, no outbound HTTP |
| credential-config-ownership | Delegates to existing ConnectorLifecycleOperations |

## References

- Pages `pages-auth` package — credential-management, credential-row, provider-status-row
- Pages `pages-primitives` — pages-status-step-list (#401)
- ConnectorLifecycleOperations — connectorSetupStatus, connectorStatus, connectorsReport
- mcp-server-connectors — existing Quarkus app pattern
- CredentialFormService — existing credential form endpoint (being replaced)
- #437 — parent epic
- #458 — cascading bootstrap (cascade runner target)
- Teardown research — API deletion capabilities per provider
