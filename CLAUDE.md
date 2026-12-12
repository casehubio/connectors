<!-- GENERATED FILE — do not edit directly.
     Edit claude-md.yaml in this repo + platform.yaml in parent,
     then run: python3 ../parent/docs/claude-md/generate.py
     Source: docs/claude-md/template.md + platform.yaml + claude-md.yaml -->

# CLAUDE.md

**Name:** casehub-connectors

## CaseHub Platform Context

**This repo:** External platform integration — 78 modules across 11 platform SPIs (chat, calendar, bank, email, voice, mobile, document, project) with vendor extensions

**CaseHub** is a 31-repo Quarkus/Java platform for accountable multi-agent AI systems.
Four tiers:
- **Foundation:** platform, ledger, work, qhorus, eidos, neocortex, connectors, worker, ras, desiredstate, iot, pages, mosaic
- **Orchestration:** engine
- **Integration:** agency, claudony, workers, openclaw, ops, chat-app, casehub-langchain4j
- **Applications:** aml, clinical, devtown, life, drafthouse, quarkmind, soc, fsitrading, scaffold

This repo sits in the **foundation** tier.

**Pre-release discipline:**
- Best design is paramount — APIs can change across repos. No backward compatibility constraints.
- Right work in the right repo. Check platform docs first: does this already exist? Is this the right owner?
- Check decisions against the platform for coherence. Don't reinvent what another repo provides.

**Documentation — read via parent, write locally:**

Read all docs — including this repo's — through parent:
- `../parent/docs/INDEX.md` — start here, links to every repo and topic
- `../parent/docs/brief/PLATFORM-BRIEF.md` — full capability catalog
- `../parent/docs/repos/<name>/` — any repo's guides via submodule
- GitHub fallback: `https://raw.githubusercontent.com/casehubio/parent/main/docs/`

Parent aggregates all 31 repos as submodules under `docs/repos/<name>/`.
That includes this repo — don't follow links back into your own repo
through parent; you're already here.

Parent is READ-ONLY. Never commit or write to parent.

Write guide updates to this repo's local copies:
- `docs/guides/consumer-guide.md`
- `docs/guides/contributor-guide.md`

CI syncs local guides into parent's copies automatically.

---

## Project Type

**Type:** java
**Stack:** Java 21 (on Java 26 JVM), Quarkus 3.39.3

---

## Work Tracking

**Issue tracking:** enabled
**Repository:** casehubio/connectors

All commits reference an issue — `Refs #N` or `Closes #N`. Before implementation,
check for an active issue. If none, run issue-workflow Phase 1 first.

---

## Documentation Index

| Topic | Document | Section |
|-------|----------|---------|
| Outbound delivery pipeline | `docs/guides/contributor-guide.md` | §Outbound Delivery Pipeline |
| Inbound pipeline | `docs/guides/contributor-guide.md` | §Inbound Pipeline |
| Chat platform architecture | `docs/guides/contributor-guide.md` | §Chat Platform Architecture |
| User-scoped accessor pattern | `docs/guides/contributor-guide.md` | §User-Scoped Accessor Pattern |
| Voice platform architecture | `docs/guides/contributor-guide.md` | §Voice Platform Architecture |
| Notification bridge architecture | `docs/guides/contributor-guide.md` | §Notification Bridge Architecture |
| Full module details (78 modules) | `docs/guides/contributor-guide.md` | §Full Module Details |
| Creating vendor extensions | `docs/guides/contributor-guide.md` | §Creating Vendor Extensions |
| Consumer SPIs (Connector, ChatPlatform, etc.) | `docs/guides/consumer-guide.md` | §Key Consumer APIs and SPIs |
| Module structure | `docs/guides/consumer-guide.md` | §Module Structure |
| MCP tool surface | `docs/guides/consumer-guide.md` | §MCP Tool Surface |
| Configuration | `docs/guides/consumer-guide.md` | §Configuration |
| Calendar platform architecture | `docs/guides/contributor-guide.md` | §Calendar Platform Architecture |
| Bank feed platform architecture | `docs/guides/contributor-guide.md` | §Bank Feed Platform Architecture |
| Email platform architecture | `docs/guides/contributor-guide.md` | §Email Platform Architecture |
| CalendarPlatform SPI | `docs/guides/consumer-guide.md` | §CalendarPlatform SPI |
| BankPlatform SPI | `docs/guides/consumer-guide.md` | §BankPlatform SPI |
| EmailPlatform SPI | `docs/guides/consumer-guide.md` | §EmailPlatform SPI |
| VoicePlatform SPI | `docs/guides/consumer-guide.md` | §VoicePlatform SPI |
| MobilePlatform SPI | `docs/guides/consumer-guide.md` | §MobilePlatform SPI |

---

## Build & Test

```bash
mvn clean install                        # build all modules
```

**Use `mvn` not `./mvnw`** — wrapper not configured.

**Versions:** Quarkus `3.39.3`, casehub `0.4-SNAPSHOT`. Bump together across all repos.

---

## Key Rule

Do not add business logic, orchestration, or domain knowledge here. This library is
pure delivery infrastructure — it sends outbound messages and receives inbound ones.
Callers decide when, what, and to whom.


---

## Critical Gotchas

These cause silent failures — read before making changes in the relevant area.

- **`UnsupportedCapabilityException` provides recovery metadata.** API methods check `supports()` before calling capability sub-interfaces — the exception carries operation, capability, provider, and supportedCapabilities for LLM self-correction.
- **`Connector.channelType()` defaults to `id()`.** Return `null` to opt out of notification bridging. Override to map to a different channel type.
- **WhatsApp inbound uses `DeferredDelivery`.** Media download happens in a virtual thread — the immediate message arrives first, media content follows asynchronously.

---

## IntelliJ MCP Tools

Two servers available: `mcp__intellij__*` and `mcp__intellij-index__*`. Prefer IntelliJ over Bash for all code navigation. Check availability at session start.


---

## Writing Style Guide

Blog and diary entries: load `~/claude-workspace/writing-styles/blog-technical.md` before drafting.
