# Named Credential Instances — Multi-Account Support Per Connector

**Issue:** casehubio/connectors#474
**Scale:** M/High
**Date:** 2026-12-30

## Summary

Support multiple named instances of the same connector type. Each instance
has its own credential set, status, and display name. The instance name is
derived from the credential's identity field (Signal → phone number,
Telegram → bot username), not a free-text label.

## Prerequisite: #470 — Lifecycle Processor Interface Types

`ConnectorLifecycleProcessor.registerSyntheticBeans()` registers synthetic
beans using `SyntheticBeanBuildItem.configure(DotName.createSimple(bean.className()))`
but never calls `.addType()` for the interfaces the class implements. This
means `SignalChatPlatform` (which implements `ChatPlatform`) is invisible to
`@All List<ChatPlatform>` injection points.

**Fix:** Use Jandex to scan the produced class at build time and add
`.addType()` for every interface in its hierarchy. The build step already
has access to the Jandex index through Quarkus's build infrastructure.

## Architecture

### Layer 1: ProviderCredentialFacade API

Add overloads with an optional `name` parameter. Existing two-arg methods
become defaults delegating to three-arg versions with `name = "default"`.

```java
// New overloads
Optional<String> resolve(String providerId, String field, String name);
Map<String, String> resolveAll(String providerId, String name);
boolean isConfigured(String providerId, List<String> requiredFields, String name);
CredentialSource source(String providerId, String field, String name);
default void store(String providerId, String field, String value, String name) {}
default void remove(String providerId, String field, String name) {}

// New: list all instance names for a provider
default List<String> instanceNames(String providerId) { return List.of("default"); }
```

### Layer 2: PersistentCredentialFacade Storage

Composite key `"providerId/name"` in the internal `Map<String, Map<String, String>>`.

- `resolve("signal", "number", "+447700900001")` → looks up key `"signal/+447700900001"`
- `resolve("signal", "number")` → looks up key `"signal"` (backward-compatible)
- Existing credential files without `/` are the `"default"` instance — no migration needed

The `instanceNames()` method scans map keys for the `providerId` prefix and
extracts distinct names.

### Layer 3: ConfigAwareCredentialFacade

Delegates to the wrapped facade with the name parameter. Environment variable
and config lookups apply only to the default instance — named instances
resolve exclusively from the credential store. This avoids env var naming
issues (phone numbers with `+` make invalid env var names) and matches the
intent: env/config is for deployment-time defaults, the credential store is
for runtime-managed instances.

### Layer 4: InMemoryCredentialFacade

Same composite key pattern. Used in tests.

### Layer 5: ConnectorManifest.AuthDeclaration

Add `nameField` to the record:

```java
public record AuthDeclaration(
    String type, String family, List<String> flows,
    OAuthDeclaration oauth, List<FieldDeclaration> fields,
    String nameField) { ... }
```

YAML:
```yaml
connector:
  id: signal
  auth:
    type: phone-verify
    name-field: number
    fields:
      - name: number
        description: "Signal phone number"
```

When `nameField` is null, the connector does not support named instances
(only the default). The ConnectorManifestLoader already handles YAML
deserialization — adding the field to the record is sufficient.

### Layer 6: ConnectorRegistry

Add per-instance status tracking alongside the existing per-type registration:

```java
public record InstanceInfo(String name, ConnectorStatus status, String errorDetail) {}

// New: instance tracking
Map<String, List<InstanceInfo>> instances; // connectorId → instances

void registerInstance(String connectorId, String instanceName, ConnectorStatus status);
List<InstanceInfo> instances(String connectorId);
void updateInstanceStatus(String connectorId, String instanceName);
```

The existing `RegisteredConnector` stays keyed by connector ID (one manifest
per type). Instance statuses layer on top. `updateStatus()` now also updates
default instance status.

### Layer 7: ProviderConfigOperations

Extend the API with instance-aware operations:

```java
// Configure a named instance
ProviderConfigureResult providerConfigure(String providerId, Map<String, String> fields, String instanceName);

// Remove a specific instance
ProviderConfigureResult providerUnconfigure(String providerId, String instanceName);

// List instances
List<InstanceSummary> providerInstances(String providerId);
```

The existing `providerConfigure(providerId, fields)` continues to work for
the default instance. When `instanceName` is provided, the facade stores
credentials under the composite key and the registry tracks the instance.

The `ProviderDiscoverResult.ProviderSummary` gains an `instances` field:
```java
public record InstanceSummary(String name, String status) {}
```

### Layer 8: CredentialStored Event

`CredentialStored` gains an optional instance name:

```java
public record CredentialStored(String credentialKey, String instanceName) {
    public CredentialStored(String credentialKey) { this(credentialKey, null); }
}
```

When `instanceName` is non-null, the registry updates that specific
instance's status. When null, it updates the default.

### Layer 9: CredentialFormService

`submitCredentials` gains awareness of instance names:
- If the connector's manifest declares `nameField`, extract the instance name
  from the submitted values
- Store credentials under the composite key
- Fire `CredentialStored` with the instance name
- Register the instance in the registry

### Layer 10: Pages-Auth UI

The `PagesProviderAdmin` component needs:
- Instance name shown in the credential row (derived from `nameField` value)
- "+ Add another" button on connectors that declare `nameField`
- Per-instance actions: disable, revoke, delete
- Each instance independently expandable with its own status indicator
- When adding a second instance: fresh form, no pre-fill

The discover API response includes instances per provider, so the UI can
render them.

### Layer 11: ConnectorLifecycleProcessor (#470)

Fix `registerSyntheticBeans` to register interface types:

```java
// In registerSyntheticBeans, after configure():
var jandexIndex = ...; // available in Quarkus build steps
var classInfo = jandexIndex.getClassByName(DotName.createSimple(bean.className()));
if (classInfo != null) {
    for (var iface : classInfo.interfaceNames()) {
        configurator.addType(ClassType.create(iface));
    }
}
```

This requires adding a `CombinedIndexBuildItem` parameter to the build step.

## Backward Compatibility

- Existing credential files work without modification — keys without `/`
  are the default instance
- Existing facade callers (two-arg methods) continue to resolve the default
- Connectors without `name-field` in their manifest have no instance UI
- Registry's existing per-type status is preserved alongside per-instance

## Not in Scope

- Multi-instance CDI bean creation (factory pattern) — beans resolve default
- Cross-instance coordination (load balancing across accounts)
- Instance-specific health checks (each instance's own probe)

## References

- `connectors-api/.../ProviderCredentialFacade.java` — facade interface
- `connectors-api/.../PersistentCredentialFacade.java` — file-backed storage
- `connectors-api/.../ConnectorManifest.java` — manifest records
- `connectors-api/.../ConnectorRegistry.java` — connector registration
- `graphql/.../ProviderConfigOperations.java` — provider config API
- `graphql/.../CredentialFormService.java` — credential form submission
- `connector-lifecycle/.../ConnectorLifecycleProcessor.java` — build-time bean registration
- `connector-lifecycle/.../ConnectorBeanCreator.java` — runtime bean creation
- `platform-api:StaticCredentialRecord` — already has `name` and `isDefault`
- `platform-api:StaticCredentialStore` — already has named-instance methods
- `connector-test-fixture/.../FileBackedStaticCredentialStore.java` — implements named methods
- `chat-signal/.../connector-manifest.yaml` — Signal manifest (phone number field)
- `chat-telegram/.../connector-manifest.yaml` — Telegram manifest (bot-token field)
- `.notes/specs/issue-474-named-credential-instances/decisions.md` — D1-D3
