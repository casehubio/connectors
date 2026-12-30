# HANDOFF — casehub-connectors

## Last Session

Completed #474 (Named credential instances — multi-account support per connector) and #470 (Lifecycle processor synthetic beans missing interface types). Branch `issue-474-named-credential-instances` with 8 commits.

**#474 scope:** Composite key pattern (`providerId/name`) in credential facade for named instances. `AuthDeclaration.nameField` on connector manifests. Per-instance status tracking in `ConnectorRegistry`. Instance-aware provider config API (`providerConfigureInstance`, `providerUnconfigureInstance`, `providerInstances`). `CredentialFormService` extracts instance name from submitted values. Pages-auth UI renders instance sub-rows with "+ Add another" button (committed to pages repo on `issue-840-migrate-connector-ui-to-pages`).

**#470 scope:** `ConnectorLifecycleProcessor.registerSyntheticBeans()` now uses Jandex `CombinedIndexBuildItem` to scan produced classes for interface types and adds them via `.addType()`. Fixes `@All List<ChatPlatform>` injection.

**Review fix:** `providerConfigureInstance` was registering instances under provider family ID instead of per-connector. Fixed to iterate member connectors. Also added deduplication to `registerInstance`.

## Immediate Next Step

Queue is at the end — no remaining items. Work end will land and publish.

## References

- `docs/specs/issue-474-named-credential-instances/2026-12-30-named-credential-instances-design.md`
- `docs/blog/2026-12-30-mdp01-one-signal-account-was-never-enough.md`
- `.notes/plans/2026-12-30-named-credential-instances.md`
- `.notes/specs/issue-474-named-credential-instances/decisions.md` — D1-D3
- Pages repo commit `5ad44f6e` on `issue-840-migrate-connector-ui-to-pages`
