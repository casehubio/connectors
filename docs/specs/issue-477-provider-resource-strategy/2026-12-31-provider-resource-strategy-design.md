# Provider Resource Strategy — Unified Connector DAG

## Problem

Provider connectors conflate two concerns: authenticating with the provider and selecting/provisioning resources from it. Numbrrs has a `numbers` field in its auth config where the user manually lists phone numbers — but the Numbrrs API can list available numbers. The `numbers` field is configuration that belongs at the resource level, not the credential level.

This is a general pattern across dependency providers:

| Provider | Credential | Resources |
|----------|-----------|-----------|
| Numbrrs | API key | Phone numbers |
| Twilio | Account SID + auth token | Phone numbers, messaging services |
| Google | OAuth tokens | Calendars, mailboxes, documents |
| TrueLayer | OAuth tokens | Bank accounts |

The current system has no concept of provider resources. `NumberInfo.listNumbers()` exists but implementations either return statically configured data (Numbrrs) or call the API without exposing it as a resource management surface (Twilio, Dial). There's no provisioning path and no way for the admin UI to show what resources a provider has.

### Deeper issue: provider identity

The current architecture has two manifest schemas that model the same underlying thing:

- **`ProviderManifest`** — an external service's auth config (OAuth, consent, flows). Currently treated as a "credential family."
- **`ConnectorManifest`** — an individual integration with its own auth, capabilities, and dependencies.

But a provider is not a credential family. A provider is an external service. It provides things — credentials, resources, capabilities. Some providers have one connector (Numbrrs), some have many (Google). The family relationship is just multiple connectors depending on the same provider's credentials.

**Target architecture:** Everything is a connector with `provides`/`requires`. A "provider" is a connector whose role is providing auth and resources. The dependency graph forms a DAG:

- **Root providers** (top of the DAG) — external services, no upstream connector dependencies. Numbrrs, Google, Twilio.
- **Leaf integrations** (bottom of the DAG) — capabilities consumers use. Signal messaging, Gmail calendar sync.
- **Middle nodes** — connectors that both require and provide, transforming upstream into downstream.
- **System-provided connectors** — pre-satisfied nodes (ref implementations, internal bridges).

The UI becomes two views on this graph: "What services have I connected?" (top-down) and "What can I use?" (bottom-up). The setup wizard walks the DAG upward from an unsatisfied leaf to a satisfied provider.

**This issue** implements the resource layer — the first step toward the unified model. The current `ProviderManifest`/`ConnectorManifest` split stays; full unification is a follow-up.

## Design

### 1. Resource declarations in `provides`

The `provides` list in connector manifests currently accepts capability declarations. We add a second type: **resource declarations**.

```yaml
# Capability (existing)
provides:
  - capability: sms
    sub: [receive]

# Resource (new)
provides:
  - resource: phone-number
    operations: [list]
```

A resource declaration names a resource type (convention-based string, same as capabilities) and the operations the provider supports for that resource.

**Operations:**

| Operation | Meaning |
|-----------|---------|
| `list` | Provider can enumerate its resources |
| `provision` | Provider can create new resources on demand |
| `release` | Provider can decommission resources |

Operations are optional — a provider that can list but not provision declares `operations: [list]`.

**`requires` gains resource references:**

```yaml
requires:
  - resource: phone-number
    reason: "Need a phone number for Signal registration"
```

A connector can require a resource the same way it requires a capability. The dependency resolver matches resource requirements to resource providers.

### 2. Manifest schema changes

`ConnectorManifest.java` additions:

```java
public record ResourceDeclaration(
        String resource,
        List<String> operations) {
    public ResourceDeclaration {
        if (resource == null || resource.isBlank())
            throw new IllegalArgumentException("resource type required");
        if (operations == null) operations = List.of();
    }
}
```

`ConnectorDeclaration` gains a `resources` field alongside existing `provides`:

```java
public record ConnectorDeclaration(
        // ... existing fields ...
        List<CapabilityDeclaration> provides,
        List<ResourceDeclaration> resources,    // new
        // ... rest ...
) {}
```

Resources are a separate top-level field rather than mixed into `provides` for two reasons: (a) they have different fields (`operations` vs `sub`), and (b) keeping them separate makes the YAML obvious to read. The unified DAG model (follow-up) may converge them into a single `provides` list with a discriminator; for now, explicit separation is clearer.

`RequirementDeclaration` gains an optional `resource` field. The existing null-check on `capability` is replaced with an exclusive-or validation:

```java
public record RequirementDeclaration(
        String capability,
        String resource,       // new — mutually exclusive with capability
        List<String> sub,
        String reason) {
    public RequirementDeclaration {
        boolean hasCapability = capability != null && !capability.isBlank();
        boolean hasResource   = resource != null && !resource.isBlank();
        if (hasCapability == hasResource)
            throw new IllegalArgumentException(
                    "exactly one of capability or resource required");
        if (sub == null) sub = List.of();
    }
}
```

A requirement references either a capability or a resource, not both.

### 3. Generic resource SPI

New interfaces and types in `connectors-api`:

```java
package io.casehub.connectors.resource;

public interface ResourceOperations {
    String resourceType();
    List<ResourceEntry> list();
}
```

```java
// Multi-valued attributes use multiple entries with the same key (e.g. one per capability).
public record ResourceAttribute(String key, String value) {}

public record ResourceEntry(
        String id,
        String displayName,
        String status,
        List<ResourceAttribute> attributes) {}
```

`ResourceEntry.id` is an **opaque, provider-defined handle**. It is only valid when passed to the `release()` method on the same `ResourceOperations` instance that produced it. Callers must never mix IDs across provider instances.

Optional provisioning extension:

```java
public interface ResourceProvisioning extends ResourceOperations {
    ResourceEntry provision(Map<String, Object> params);
    void release(String resourceId);
}
```

**`ResourceRegistry`** — a plain class in `connectors-api` (no CDI annotation, following the same pattern as `ConnectorRegistry`). It is registered as a synthetic singleton bean by `ConnectorLifecycleProcessor` via a new `ResourceRegistryBeanCreator`:

```java
// connectors-api — no CDI dependency
public class ResourceRegistry {

    // Three-part key: (connectorId, instanceName, resourceType).
    // instanceName is null for the default credential set.
    public void register(String connectorId, String instanceName, ResourceOperations ops) { ... }

    // Convenience for default-instance registration
    public void register(String connectorId, ResourceOperations ops) {
        register(connectorId, null, ops);
    }

    public Optional<ResourceOperations> lookup(
            String connectorId, String instanceName, String resourceType) { ... }

    public List<ResourceOperations> forConnector(String connectorId) { ... }

    // Returns all (connectorId, instanceName) pairs that provide this resource type.
    // Invariant: every ConnectorInstance returned here has a non-empty lookup() result —
    // the registry never exposes a connector that failed to register its operations.
    public List<ConnectorInstance> connectorsProviding(String resourceType) { ... }

    public record ConnectorInstance(String connectorId, String instanceName) {}
}
```

**Registration:** `ConnectorLifecycleProcessor` registers `ResourceRegistry` as a synthetic singleton at build time (via `ResourceRegistryBeanCreator`, mirroring `RegistryBeanCreator` for `ConnectorRegistry`). The registry starts empty.

**Population at runtime:** A CDI bean `MobilePlatformResourceRegistrar` in `mobile-spi` observes `StartupEvent` and populates the registry. It injects `@All List<MobilePlatform>` and `ResourceRegistry`. For each platform, it registers the default-instance resource operations:

```java
@ApplicationScoped
public class MobilePlatformResourceRegistrar {

    @Inject @All List<MobilePlatform> platforms;
    @Inject ResourceRegistry resourceRegistry;

    void onStart(@Observes StartupEvent event) {
        for (var platform : platforms) {
            if ("none".equals(platform.id())) continue;   // skip NoOpMobilePlatform

            if (platform.supports(MobilePlatform.NumberInfo.class)) {
                resourceRegistry.register(
                        platform.id(),
                        platform.numberInfo().asResourceOperations());
            }
        }
    }
}
```

**Named instance limitation:** `ConnectorLifecycleProcessor` creates one synthetic CDI bean per manifest `produces` entry, using the default credential set. Named credential instances (Twilio sub-accounts) create `InstanceInfo` status entries in `ConnectorRegistry` but do NOT create separate CDI beans. Therefore, this registrar only populates the default-instance key (`instanceName = null`). The three-part registry key is forward-compatible — a follow-up issue will extend `ConnectorLifecycleProcessor` to create per-instance CDI beans (or the registrar will construct temporary platforms per instance using `ProviderCredentialFacade.instanceNames()`), enabling named-instance resource registration.

This pattern is SPI-neutral: when bank or email platform SPIs gain resource operations, their own registrar beans follow the same approach. `MobilePlatformResourceRegistrar` is intentionally scoped to the mobile SPI — it does not need to know about other SPIs, and other SPIs don't need to know about it.

### 4. MobilePlatform SPI changes

`NumberInfo` adapts to the resource SPI:

```java
interface NumberInfo {
    List<PhoneNumber> listNumbers();
    NumberCapabilities lookup(String phoneNumber);

    default ResourceOperations asResourceOperations() {
        return new ResourceOperations() {
            @Override public String resourceType() { return "phone-number"; }
            @Override public List<ResourceEntry> list() {
                return listNumbers().stream()
                    .map(n -> {
                        // Multi-valued capability attribute: one ResourceAttribute per capability
                        var attrs = n.capabilities().stream()
                                .map(cap -> new ResourceAttribute("capabilities", cap.name()))
                                .collect(java.util.stream.Collectors.toList());
                        return new ResourceEntry(n.id(), n.number(), n.status().name(), attrs);
                    })
                    .toList();
            }
        };
    }
}
```

`NumberInfo` keeps its typed API — consumers that know they're working with phone numbers use `listNumbers()` and get `PhoneNumber` records. The `asResourceOperations()` adapter exposes the same data through the generic interface for the admin UI and resource resolver.

**New optional sub-interface** for providers that can provision:

```java
interface NumberProvisioning extends NumberInfo {
    PhoneNumber provision(NumberProvisionRequest request);
    void release(String numberId);
    List<PhoneNumber> availableNumbers(NumberSearchCriteria criteria);
}

record NumberProvisionRequest(String countryCode, NumberType type, String areaCode) {}
record NumberSearchCriteria(String countryCode, NumberType type, String contains) {}
```

**`MobilePlatform` interface changes:**

The interface gains a `numberProvisioning()` accessor alongside the existing `numberInfo()`:

```java
public interface MobilePlatform extends PlatformExtensible {
    // ... existing accessors ...
    NumberInfo numberInfo();
    NumberProvisioning numberProvisioning();   // new
    // ...
}
```

The `@SimulationEligible` annotation gains `"numberProvisioning"`:

```java
@SimulationEligible(name = "mobile-platform",
        capabilities = {"sms", "voiceCall", "voiceCallControl", "voicemail",
                        "messaging", "numberInfo", "numberProvisioning"})
```

**`NoOpMobilePlatform` changes:**

```java
static final NumberProvisioning NO_OP_NUMBER_PROVISIONING = new NumberProvisioning() {
    @Override public List<PhoneNumber> listNumbers() { return List.of(); }
    @Override public NumberCapabilities lookup(String phoneNumber) {
        return new NumberCapabilities(phoneNumber, null, Set.of(), null, null);
    }
    @Override public PhoneNumber provision(NumberProvisionRequest request) {
        throw new UnsupportedOperationException(NO_PLATFORM);
    }
    @Override public void release(String numberId) {
        throw new UnsupportedOperationException(NO_PLATFORM);
    }
    @Override public List<PhoneNumber> availableNumbers(NumberSearchCriteria criteria) {
        return List.of();
    }
};

@Override
public NumberProvisioning numberProvisioning() {
    return NO_OP_NUMBER_PROVISIONING;
}
```

Capability-checked via `supports()`:

```java
var platform = mobilePlatformService.platform("twilio");
if (platform.supports(MobilePlatform.NumberProvisioning.class)) {
    var available = platform.numberProvisioning().availableNumbers(criteria);
    var provisioned = platform.numberProvisioning().provision(request);
}
```

**Builder changes — `MobilePlatform.Builder`:**

```java
interface Builder {
    Builder sms(Sms sms);
    // ... existing methods ...
    Builder numberInfo(NumberInfo numberInfo);
    Builder numberProvisioning(NumberProvisioning np);  // new
    MobilePlatform build();
}
```

**`DefaultMobilePlatformBuilder` changes:**

```java
// new field:
private MobilePlatform.NumberProvisioning numberProvisioning;

// new method:
@Override
public MobilePlatform.Builder numberProvisioning(MobilePlatform.NumberProvisioning np) {
    this.numberProvisioning = np;
    return this;
}
```

In `build()`, `numberProvisioning` takes precedence over `numberInfo` (since it is a strict superset):

```java
// In build():
var resolvedNumberInfo = numberProvisioning != null ? numberProvisioning : numberInfo;
if (resolvedNumberInfo != null) supported.add(MobilePlatform.NumberInfo.class);
if (numberProvisioning != null) supported.add(MobilePlatform.NumberProvisioning.class);

return new BuiltMobilePlatform(id, Set.copyOf(supported),
    sms != null ? sms : NoOpMobilePlatform.NO_OP_SMS,
    // ... existing no-op substitutions ...
    resolvedNumberInfo != null ? resolvedNumberInfo : NoOpMobilePlatform.NO_OP_NUMBER_INFO,
    numberProvisioning != null ? numberProvisioning : NoOpMobilePlatform.NO_OP_NUMBER_PROVISIONING);
```

This follows the existing invariant: all capability accessors return non-null. `supports()` gates capability checks but callers must not NPE when calling an accessor without checking `supports()` first.

**`BuiltMobilePlatform` changes:**

The record gains a `numberProvisioning` field:

```java
record BuiltMobilePlatform(
        String id,
        Set<Class<?>> supported,
        MobilePlatform.Sms sms,
        // ... existing fields ...
        MobilePlatform.NumberInfo numberInfo,
        MobilePlatform.NumberProvisioning numberProvisioning) implements MobilePlatform {

    @Override public NumberInfo numberInfo() {
        // numberProvisioning satisfies NumberInfo since it extends it
        return numberProvisioning != null ? numberProvisioning : numberInfo;
    }

    public NumberProvisioning numberProvisioning() {
        return numberProvisioning;
    }
}
```

Callers that have already been using `platform.numberInfo()` continue to work. Callers that need provisioning check `platform.supports(MobilePlatform.NumberProvisioning.class)` and then cast or access via a typed method.

### 5. DependencyResolver changes

The resolver gains resource-aware matching. Because the resolver already holds all manifests in memory (`manifestsById`), it does not need a `ResourceRegistry` reference — resource requirements are resolved by scanning `resources` declarations in connector manifests and checking status via the existing `ConnectorRegistry` parameter.

**`UnmetRequirement` gains a `resource` field:**

```java
public record UnmetRequirement(
        String capability,       // null for resource requirements
        String resource,         // null for capability requirements — new field
        List<String> sub,
        String reason,
        List<ResolutionOption> options) {}
```

**`ResourceResolutionOption` joins the `ResolutionOption` sealed hierarchy:**

```java
public sealed interface ResolutionOption {
    record ProviderOption(...) implements ResolutionOption {}
    record ManualOption(...) implements ResolutionOption {}
    record ProviderOAuthOption(...) implements ResolutionOption {}
    record ProviderClientCredentialsOption(...) implements ResolutionOption {}
    record ResourceProviderOption(                // new permitted subtype
            String connectorId,
            ConnectorStatus status,
            List<String> operations) implements ResolutionOption {}
}
```

This replaces the standalone `ResourceResolutionOption` record. The return type of `resourceOptions()` is now `List<ResolutionOption>`, type-compatible with the `options` field on `UnmetRequirement`.

**New method:**

```java
public List<ResolutionOption> resourceOptions(
        String resourceType, ConnectorRegistry registry) {
    return manifestsById.values().stream()
            .filter(m -> m.connector().resources() != null &&
                    m.connector().resources().stream()
                     .anyMatch(r -> resourceType.equals(r.resource())))
            .map(m -> {
                var connectorId = m.connector().id();
                var status = registry.status(connectorId);
                var ops = m.connector().resources().stream()
                        .filter(r -> resourceType.equals(r.resource()))
                        .findFirst().get().operations();
                return (ResolutionOption) new ResolutionOption.ResourceProviderOption(
                        connectorId,
                        status != null ? status : ConnectorStatus.UNCONFIGURED,
                        ops);
            })
            .toList();
}
```

**`unmetRequirements()` changes:**

The method now skips the `req.capability()` call for resource requirements. The existing loop is split:

```java
for (var req : manifest.connector().requires()) {
    if (req.resource() != null) {
        // Resource requirement: check that at least one READY connector provides it
        var options = resourceOptions(req.resource(), registry);
        boolean satisfied = options.stream()
                .filter(o -> o instanceof ResolutionOption.ResourceProviderOption)
                .map(o -> (ResolutionOption.ResourceProviderOption) o)
                .anyMatch(p -> p.status() == ConnectorStatus.READY);
        if (!satisfied) {
            result.add(new UnmetRequirement(
                    null, req.resource(), req.sub(), req.reason(), options));
        }
    } else {
        // Capability requirement: existing logic
        var options = resolutionOptions(req.capability(), req.sub(), registry);
        boolean satisfied = options.stream()
                .filter(o -> o instanceof ResolutionOption.ProviderOption)
                .map(o -> (ResolutionOption.ProviderOption) o)
                .anyMatch(p -> p.status() == ConnectorStatus.READY);
        if (!satisfied) {
            result.add(new UnmetRequirement(
                    req.capability(), null, req.sub(), req.reason(), options));
        }
    }
}
```

`DependencyResolver`'s constructor signature is unchanged — `ResourceRegistry` is not a constructor dependency. The existing `DependencyResolverCreator` needs no changes.

**`GoalGraphValidator` changes:**

`GoalGraphValidator.checkUnresolvableCapabilities()` iterates `manifest.connector().requires()` and calls `req.capability()` unconditionally. After the `RequirementDeclaration` changes, resource requirements have `capability = null`. This causes a spurious warning (`"requires capability 'null'"`) or a build failure in strict mode.

The manifest requirements loop must guard on `req.capability() != null`:

```java
for (var req : reqs) {
    if (req.capability() == null) continue;   // skip resource requirements
    if (!capabilityProvided(req.capability(), req.sub(), providedCapabilities)) {
        // ... existing warning logic
    }
}
```

A parallel `checkUnresolvableResources()` method validates resource requirements against `resources` declarations in manifests:

```java
private static void checkUnresolvableResources(List<ConnectorManifest> manifests,
                                                 List<String> warnings) {
    var providedResources = new HashSet<String>();
    for (var m : manifests) {
        if (m.connector().resources() != null) {
            m.connector().resources().forEach(r -> providedResources.add(r.resource()));
        }
    }

    for (var manifest : manifests) {
        var reqs = manifest.connector().requires();
        if (reqs == null) continue;
        for (var req : reqs) {
            if (req.resource() == null) continue;
            if (!providedResources.contains(req.resource())) {
                warnings.add("Connector '" + manifest.connector().id()
                        + "' requires resource '" + req.resource()
                        + "' but no provider found on classpath");
            }
        }
    }
}
```

`validate()` calls `checkUnresolvableResources(manifests, warnings)` after `checkUnresolvableCapabilities()`.

### 6. Numbrrs migration

**Manifest change:**

```yaml
connector:
  id: numbrrs
  platform: mobile
  description: "Numbrrs — UK mobile SIM numbers for inbound SMS and voice"
  auth:
    type: api-key
    fields:
      - name: api-key
        description: "Numbrrs API key"
        help: "Log in to your Numbrrs dashboard → Settings → API Keys"
      - name: signing-secret
        required: false
        description: "Webhook signing secret"
  # numbers field REMOVED from auth
  resources:
    - resource: phone-number
      operations: [list]
  produces:
    - class: NumbrrsMobilePlatform
      type: platform
      constructor-args:
        - field: api-key
        # numbers arg REMOVED
    - class: NumbrrsInboundConnector
      type: inbound-connector
      constructor-args:
        - field: signing-secret
  provides:
    - capability: sms
      sub: [receive]
    # number-info capability REMOVED — superseded by the resource declaration above.
    # All connectors that previously required capability: number-info must be migrated
    # to require: [resource: phone-number] (see §7 signal goal migration).
```

**`NumbrrsClient` gains `listNumbers()`:**

```java
public JsonNode listNumbers() {
    return get("/numbers");
}
```

Calls `GET /api/v1/numbers` on the Numbrrs API. Returns the account's phone numbers.

**`NumbrrsMobilePlatform` changes:**

```java
public class NumbrrsMobilePlatform implements MobilePlatform {

    public NumbrrsMobilePlatform(String apiKey) {
        this(new NumbrrsClient(apiKey));
    }

    NumbrrsMobilePlatform(NumbrrsClient client) {
        this.delegate = MobilePlatform.builder("numbrrs")
                .sms(new NumbrrsSms(client))
                .numberInfo(new NumbrrsNumberInfo(client))  // client, not static list
                .build();
    }

    // ...

    private record NumbrrsNumberInfo(NumbrrsClient client) implements NumberInfo {
        @Override
        public List<PhoneNumber> listNumbers() {
            var response = client.listNumbers();
            if (response == null) return List.of();
            var numbers = response.isArray() ? response : response.path("numbers");
            var result = new ArrayList<PhoneNumber>();
            if (numbers.isArray()) {
                for (var n : numbers) {
                    result.add(new PhoneNumber(
                        n.path("id").asText(n.path("number").asText()),
                        n.path("number").asText(),
                        EnumSet.of(NumberCapability.SMS, NumberCapability.VOICE),
                        NumberStatus.READY));
                }
            }
            return result;
        }

        @Override
        public NumberCapabilities lookup(String phoneNumber) {
            return new NumberCapabilities(phoneNumber, "Numbrrs",
                    EnumSet.of(NumberCapability.SMS, NumberCapability.VOICE),
                    "GB", NumberType.MOBILE);
        }
    }
}
```

The constructor no longer takes a `numbers` parameter. `NumbrrsNumberInfo` calls the API instead of wrapping static config.

**Migration: `numbers` credential field**

The old constructor `NumbrrsMobilePlatform(String apiKey, String numbers)` is replaced by `NumbrrsMobilePlatform(String apiKey)`. `ConnectorBeanCreator` reads constructor args from the manifest at startup; with `numbers` removed from `constructor-args`, it uses the new single-arg constructor automatically.

The stored `numbers` value in `ProviderCredentialFacade` becomes an orphaned, unreferenced entry. It causes no error — it is simply never resolved. Deployments that relied on static numbers will now retrieve them from the Numbrrs API instead. If a deployment has numbers that are not on the account, those will silently disappear from the list; this is correct behaviour (the source of truth is the API, not config).

### 7. Goal model: `select-resource` step

A new generic `SelectResourcePlugin` replaces the mobile-specific `SelectNumberPlugin`:

```java
@Plugin(value = "select-resource",
        description = "Select a resource from a configured provider",
        absorbSiblings = true)
public record SelectResourcePlugin(
        @Required String resource,
        Map<String, Object> filter,
        String prefer) {    // optional: preferred connectorId to try first

    @Execute
    public Result execute(ResourceRegistry resourceRegistry) {
        // Build the iteration order: preferred connector first (if specified), then rest
        var all = new java.util.ArrayList<>(resourceRegistry.connectorsProviding(resource));
        if (prefer != null) {
            all.sort((a, b) -> prefer.equals(a.connectorId()) ? -1
                             : prefer.equals(b.connectorId()) ? 1 : 0);
        }

        for (var ci : all) {
            var ops = resourceRegistry.lookup(ci.connectorId(), ci.instanceName(), resource);
            if (ops.isEmpty()) continue;   // invariant violation — should not happen

            for (var entry : ops.get().list()) {
                if (matchesFilter(entry)) {
                    var output = new LinkedHashMap<String, Object>();
                    output.put("id", entry.id());
                    output.put("value", entry.displayName());
                    output.put("provider", ci.connectorId());
                    if (ci.instanceName() != null) output.put("instance", ci.instanceName());
                    return Result.of(output);
                }
            }
        }
        return Result.failed("No " + resource + " matching filter found");
    }

    // Attributes use List<ResourceAttribute>; multi-valued attributes have multiple
    // entries with the same key (e.g. one per capability value).
    private boolean matchesFilter(ResourceEntry entry) {
        if (filter == null || filter.isEmpty()) return true;
        for (var e : filter.entrySet()) {
            var required = e.getValue().toString();
            boolean matched = entry.attributes().stream()
                    .filter(a -> a.key().equals(e.getKey()))
                    .anyMatch(a -> a.value().equalsIgnoreCase(required));
            if (!matched) return false;
        }
        return true;
    }
}
```

**Signal goal migration:**

```yaml
# signal-phone-from-provider.yaml
#@requires(capability: sms, sub: receive)       # unchanged — GoalRequirement has no Resource subtype yet

achieve:
  - select-resource:                             # was: select-number
      resource: phone-number                     # was: capability: number-info
      filter: {capabilities: SMS}
      # prefer: numbrrs           # optional — deterministic when multiple providers
```

The `#@requires` annotation stays as `capability: sms, sub: receive`. The `GoalRequirement` sealed interface in `casehub-desiredstate-goal-api` has only `Named` and `Capability` subtypes — there is no `Resource` subtype, and `GoalYamlParser` does not handle `resource:` in annotation syntax. Adding `GoalRequirement.Resource` is a cross-repo change tracked as a follow-up issue.

**`SelectNumberPlugin` delegation:**

`SelectNumberPlugin` is deprecated. Its implementation is rewritten to delegate via the resource registry — it no longer injects `MobilePlatformService`:

```java
@Plugin("select-number")
@Deprecated
public record SelectNumberPlugin(Map<String, Object> filter) {

    @Execute
    public Result execute(ResourceRegistry registry) {
        // Delegate: same semantics as select-resource with resource=phone-number
        return new SelectResourcePlugin("phone-number", filter, null).execute(registry);
    }
}
```

The only in-tree consumer of `select-number` is `signal-phone-from-provider.yaml`, which is migrated to `select-resource` in this issue. The `@Required String capability` field is removed because: (a) the deprecated plugin delegates to `SelectResourcePlugin` which doesn't use it, and (b) no external consumers exist (internal platform, no end users). The deprecated plugin is kept as a transitional safety net; the follow-up issue tracks its removal.

### 8. Provider admin: resource management

**`ResourceEntry` and GraphQL:** `Map<String, Object>` has no valid SmallRye GraphQL representation. The spec uses `List<ResourceAttribute>` throughout — this serialises naturally as a typed GraphQL list:

```graphql
type ResourceAttribute { key: String!, value: String! }
type ResourceEntry { id: String!, displayName: String!, status: String!, attributes: [ResourceAttribute!]! }
```

**`ProviderConfigOperations` changes:**

`ProviderConfigOperations` gains a `ResourceRegistry` constructor parameter (alongside `ConnectorRegistry` which it already holds). The route from `providerId` (a ProviderManifest key such as `"numbrrs"`) to connector-scoped resources uses `ConnectorRegistry.connectorsByCredentialKey(providerId)` to find connector IDs, then queries `ResourceRegistry` for each:

```java
// New constructor parameter
ProviderConfigOperations(ConnectorRegistry registry,
                          ProviderCredentialFacade credentialFacade,
                          Map<String, ProviderManifest> providerManifests,
                          ResourceRegistry resourceRegistry,
                          Event<CredentialStored> credentialStoredEvent) { ... }

// List resources for a provider (all connectors + instances)
public List<ResourceEntry> providerResources(String providerId, String resourceType) {
    var connectorIds = registry.connectorsByCredentialKey(providerId);
    return connectorIds.stream()
            .flatMap(connectorId -> {
                // include named instances too
                var defaultOps = resourceRegistry.lookup(connectorId, null, resourceType);
                var instanceOps = registry.instances(connectorId).stream()
                        .flatMap(inst -> resourceRegistry.lookup(
                                connectorId, inst.name(), resourceType).stream());
                return java.util.stream.Stream.concat(defaultOps.stream(), instanceOps);
            })
            .flatMap(ops -> ops.list().stream())
            .toList();
}

// What resource types does this provider expose?
public List<ResourceTypeInfo> providerResourceTypes(String providerId) {
    var connectorIds = registry.connectorsByCredentialKey(providerId);
    return connectorIds.stream()
            .flatMap(id -> resourceRegistry.forConnector(id).stream())
            .map(ops -> new ResourceTypeInfo(ops.resourceType(),
                    ops instanceof ResourceProvisioning ? List.of("list","provision","release") : List.of("list"),
                    ops.list().size()))
            .distinct()
            .toList();
}
```

```java
public record ResourceTypeInfo(
        String resourceType,
        List<String> operations,
        int count) {}
```

**Failure modes:** if no READY connector exists for `providerId`, both methods return empty lists (not an error — the UI shows "No resources" until credentials are configured).

The `PagesProviderAdmin` frontend gains a resources section below the credentials form, showing resource entries in a table with status indicators. For providers that support provisioning, an "Add" action is available.

### 9. Twilio validation

Twilio is the complexity test. Its manifest gains resource declarations:

```yaml
connector:
  id: twilio
  resources:
    - resource: phone-number
      operations: [list, provision, release]
```

`TwilioClient` gains three new public methods and one new private helper. The existing `get(String)` and `postForm(String, String)` methods are both private; the new methods follow the same patterns:

```java
// New public methods:

public JsonNode searchAvailableNumbers(String countryCode, String type) {
    return get("/Accounts/" + accountSid + "/AvailablePhoneNumbers/"
        + countryCode + "/" + type + ".json");
}

public JsonNode purchaseNumber(String phoneNumber) {
    // Twilio IncomingPhoneNumbers API uses form-encoded POST
    return postForm("/Accounts/" + accountSid + "/IncomingPhoneNumbers.json",
        "PhoneNumber=" + enc(phoneNumber));
}

public void releaseNumber(String sid) {
    delete("/Accounts/" + accountSid + "/IncomingPhoneNumbers/" + enc(sid) + ".json");
}

// New private helper (same pattern as existing get() and postForm()):

private void delete(String path) {
    try {
        var uri = path.startsWith("http") ? URI.create(path) : URI.create(baseUrl + path);
        var request = HttpRequest.newBuilder()
                .uri(uri)
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Basic " + credentials)
                .DELETE()
                .build();
        var response = HttpHelper.CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
        checkStatus(path, response);
    } catch (RuntimeException e) {
        throw e;
    } catch (Exception e) {
        throw new RuntimeException("Twilio API DELETE failed: " + path + " — " + e.getMessage(), e);
    }
}
```

`TwilioMobilePlatform` implements `NumberProvisioning`:

```java
private record TwilioNumberProvisioning(TwilioClient client)
        implements NumberProvisioning {

    @Override
    public List<PhoneNumber> listNumbers() { /* existing TwilioNumberInfo logic */ }

    @Override
    public List<PhoneNumber> availableNumbers(NumberSearchCriteria criteria) {
        var response = client.searchAvailableNumbers(
            criteria.countryCode(), criteria.type().name().toLowerCase());
        // parse response
    }

    @Override
    public PhoneNumber provision(NumberProvisionRequest request) {
        var available = availableNumbers(new NumberSearchCriteria(
                request.countryCode(), request.type(), request.areaCode()));
        if (available.isEmpty())
            throw new IllegalStateException("No numbers available matching criteria");

        // Iterate candidates to handle TOCTOU: a number returned by search can be
        // purchased by another party between search and purchase.  Twilio returns
        // 400/404 for already-purchased numbers.  Try the next candidate rather than
        // failing the entire provision call.
        Exception lastFailure = null;
        for (var candidate : available) {
            try {
                var response = client.purchaseNumber(candidate.number());
                // parse response, return PhoneNumber with PROVISIONING status
                return mapPurchasedNumber(response);
            } catch (Exception e) {
                lastFailure = e;
                // number already gone — try next candidate
            }
        }
        throw new IllegalStateException(
                "All available numbers were purchased before we could acquire one", lastFailure);
    }

    @Override
    public void release(String numberId) {
        client.releaseNumber(numberId);
    }

    @Override
    public NumberCapabilities lookup(String phoneNumber) { /* existing */ }
}
```

**What Twilio validates:**
- Multiple resource types per provider (phone numbers today, messaging services later)
- Full lifecycle (list + provision + release) vs list-only (Numbrrs)
- Sub-accounts (each with their own number pool) — the three-part registry key `(connectorId, instanceName, resourceType)` is forward-compatible, but per-instance resource registration requires the follow-up (named-instance resource registration). Currently only the default credential set's resources are registered
- Number types (local, toll-free, mobile) — modeled as `NumberSearchCriteria` attributes, not separate resource types

If Twilio works without special-casing in the resource SPI, the pattern is generic.

### 10. Test coverage

The following tests need updating or creation. Existing test suites that break are listed separately from net-new tests.

**Breaking changes in existing tests:**

| Test class | What breaks | Fix |
|-----------|-------------|-----|
| `ConnectorManifestTest` | `RequirementDeclaration` constructor — the null-capability path now throws differently | Update assertions to match exclusive-or validation |
| `ConnectorManifestLoaderTest` | YAML with `resource` requirements in `requires` — previously invalid | Add fixture YAML with resource requirements |
| `NumbrrsMobilePlatformTest` | Constructor `(String apiKey, String numbers)` removed | Update to `(String apiKey)` with a stub `NumbrrsClient` |
| `SelectNumberPluginTest` | Plugin no longer injects `MobilePlatformService` | Update to inject `ResourceRegistry` stub |
| `DependencyResolverTest` | `RequirementDeclaration` with null capability — currently asserts throws | Add tests for resource requirements in `unmetRequirements()` |
| `GoalGraphValidatorTest` | `checkUnresolvableCapabilities()` calls `req.capability()` unconditionally — NPE/spurious warning on resource requirements | Guard on `req.capability() != null`; add test with resource requirement in manifest |

**Net-new tests:**

| Test | What to verify |
|------|---------------|
| `ResourceRegistryTest` | `register/lookup` three-part key; `connectorsProviding` invariant (no entry without matching lookup) |
| `ResourceManifestDeserializationTest` | YAML with `resources:` list deserialises to `ResourceDeclaration` correctly |
| `SelectResourcePluginTest` | Filter matching with `List<ResourceAttribute>`; `prefer` ordering; no-match failure |
| `NumbrrsMobilePlatformApiListTest` | `NumbrrsNumberInfo` calls `client.listNumbers()` and parses response |
| `TwilioNumberProvisioningTest` | TOCTOU retry: first candidate fails (mock 400), second succeeds |
| `NumberInfoAsResourceOperationsTest` | `asResourceOperations().list()` maps `PhoneNumber` to `ResourceEntry` with correct attributes |

## Scope

### This issue

| Item | What changes |
|------|-------------|
| `ResourceOperations` + `ResourceEntry` | New interface + record in `connectors-api` |
| `ResourceProvisioning` | Optional extension in `connectors-api` |
| `ResourceRegistry` | New CDI bean in `connectors-api` |
| `ResourceDeclaration` | New manifest record in `ConnectorManifest` |
| `RequirementDeclaration` | Gains optional `resource` field |
| `DependencyResolver` | Resource-aware matching |
| `NumberInfo` | `asResourceOperations()` adapter |
| `NumberProvisioning` | New sub-interface on `MobilePlatform` |
| `SelectResourcePlugin` | Generic select-resource step |
| `NumbrrsMobilePlatform` | API-based listing, remove static numbers |
| `NumbrrsClient` | `listNumbers()` API call |
| Numbrrs manifest | Remove `numbers` from auth, add `resources` |
| `ProviderConfigOperations` | Resource listing endpoints |
| `PagesProviderAdmin` | Resource section in provider admin |
| Twilio manifest | Add `resources` declaration |
| `TwilioClient` | Search/purchase/release API calls |
| `TwilioMobilePlatform` | `NumberProvisioning` implementation |
| `GoalGraphValidator` | Guard `checkUnresolvableCapabilities()` for resource requirements; add `checkUnresolvableResources()` |
| Signal goal files | Migrate `select-number` → `select-resource` (annotation unchanged — `GoalRequirement.Resource` is a follow-up) |

### Follow-up issues

Each item below must be filed as a GitHub issue on `casehubio/connectors` before this spec is closed. Issue numbers must be added to this table once filed.

| Item | GitHub issue | Description |
|------|-------------|-------------|
| Unified connector DAG | _to be filed_ | Merge `ProviderManifest` into `ConnectorManifest`; credentials as provides/requires |
| DAG-based admin UI | _to be filed_ | Two-view UI (root providers + leaf integrations) on the dependency graph |
| Resource provisioning during consumer setup | _to be filed_ | Inline provisioning in the setup wizard goal flow (was originally in-scope for #477) |
| Resource lifecycle tracking | _to be filed_ | Provenance — which consumer bound which resource from which provider (#477 explicitly calls this out) |
| `SelectNumberPlugin` removal | _to be filed_ | Remove deprecated plugin once all goal files are migrated to `select-resource` |
| Named-instance resource registration | _to be filed_ | Per-instance CDI bean creation or registrar-side platform construction for named credential instances (Twilio sub-accounts); the three-part registry key is forward-compatible |
| `GoalRequirement.Resource` subtype | _to be filed_ | Cross-repo: add `Resource` subtype to `GoalRequirement` sealed interface in `casehub-desiredstate-goal-api`; update `GoalYamlParser` to handle `resource:` in `#@requires` annotations; enables resource-level build-time requirement validation |
| Additional platform resources | _to be filed_ | Bank accounts, mailboxes, calendars as resources; `BankResourceRegistrar`, `EmailResourceRegistrar` following `MobilePlatformResourceRegistrar` pattern |

## References

- `connectors-api/src/main/java/.../ConnectorManifest.java` — existing manifest records
- `connectors-api/src/main/java/.../DependencyResolver.java` — capability matching
- `connectors-api/src/main/java/.../ProviderCredentialFacade.java` — credential storage
- `mobile-spi/src/main/java/.../MobilePlatform.java:88-92` — NumberInfo interface
- `mobile-spi/src/main/java/.../steps/SelectNumberPlugin.java` — current select-number step
- `mobile-numbrrs/src/main/java/.../NumbrrsMobilePlatform.java:74-87` — static NumbrrsNumberInfo
- `mobile-numbrrs/src/main/java/.../NumbrrsClient.java` — API client (no listNumbers yet)
- `mobile-twilio/src/main/java/.../TwilioMobilePlatform.java:176-195` — TwilioNumberInfo (API-driven)
- `chat-signal/src/main/resources/.../goals/signal-phone-from-provider.yaml` — select-number goal step
- `chat-signal/src/main/resources/.../goals/signal-registered.yaml` — registration goal
- `docs/specs/issue-365-manifest-requires/2026-11-25-manifest-requires-design.md` — backward chaining model
- `graphql/src/main/java/.../ProviderConfigOperations.java` — provider admin backend
- casehubio/connectors#477 — issue
- D1–D6 in decisions.md — design decisions
