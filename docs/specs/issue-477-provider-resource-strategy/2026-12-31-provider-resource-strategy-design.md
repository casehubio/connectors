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

`RequirementDeclaration` gains an optional `resource` field:

```java
public record RequirementDeclaration(
        String capability,
        String resource,       // new — mutually exclusive with capability
        List<String> sub,
        String reason) {}
```

A requirement references either a capability or a resource, not both. The parser validates this.

### 3. Generic resource SPI

A new interface in `connectors-api`:

```java
package io.casehub.connectors.resource;

public interface ResourceOperations {
    String resourceType();
    List<ResourceEntry> list();
}
```

```java
public record ResourceEntry(
        String id,
        String displayName,
        String status,
        Map<String, Object> attributes) {}
```

Optional provisioning extension:

```java
public interface ResourceProvisioning extends ResourceOperations {
    ResourceEntry provision(Map<String, Object> params);
    void release(String resourceId);
}
```

**`ResourceRegistry`** — CDI bean that maps `(connectorId, resourceType)` → `ResourceOperations`:

```java
@ApplicationScoped
public class ResourceRegistry {
    public void register(String connectorId, ResourceOperations ops) { ... }
    public Optional<ResourceOperations> lookup(String connectorId, String resourceType) { ... }
    public List<ResourceOperations> forConnector(String connectorId) { ... }
    public List<String> connectorsProviding(String resourceType) { ... }
}
```

**Registration:** The lifecycle processor reads `resources` declarations from manifests and creates placeholder entries in the registry. Platform modules register the actual `ResourceOperations` implementations during CDI startup — the lifecycle processor creates a `@Startup` observer that calls `resourceRegistry.register(connectorId, platform.numberInfo().asResourceOperations())` for each platform that supports `NumberInfo`. This is the same pattern used for `ConnectorRegistry` population.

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
                    .map(n -> new ResourceEntry(
                        n.id(), n.number(), n.status().name(),
                        Map.of("capabilities", n.capabilities().stream()
                            .map(Enum::name).toList())))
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

Capability-checked via `supports()`:

```java
var platform = mobilePlatformService.platform("twilio");
if (platform.supports(MobilePlatform.NumberProvisioning.class)) {
    var available = platform.numberProvisioning().availableNumbers(criteria);
    var provisioned = platform.numberProvisioning().provision(request);
}
```

The builder gains a `.numberProvisioning(NumberProvisioning)` method. When set, it also satisfies `NumberInfo` (since `NumberProvisioning extends NumberInfo`).

### 5. DependencyResolver changes

The resolver gains resource-aware matching:

```java
public List<ResourceResolutionOption> resourceOptions(
        String resourceType, ConnectorRegistry registry) {
    // Find all connectors that declare this resource type in their manifest
    // Check their status via registry
    // Return options with supported operations
}
```

```java
public record ResourceResolutionOption(
        String connectorId,
        ConnectorStatus status,
        List<String> operations) {}
```

`unmetRequirements()` checks resource requirements alongside capability requirements.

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
    - capability: number-info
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

### 7. Goal model: `select-resource` step

A new generic `SelectResourcePlugin` replaces the mobile-specific `SelectNumberPlugin`:

```java
@Plugin(value = "select-resource",
        description = "Select a resource from a configured provider",
        absorbSiblings = true)
public record SelectResourcePlugin(
        @Required String resource,
        Map<String, Object> filter) {

    @Execute
    public Result execute(ResourceRegistry resourceRegistry) {
        for (var connectorId : resourceRegistry.connectorsProviding(resource)) {
            var ops = resourceRegistry.lookup(connectorId, resource);
            if (ops.isEmpty()) continue;

            for (var entry : ops.get().list()) {
                if (matchesFilter(entry)) {
                    var output = new LinkedHashMap<String, Object>();
                    output.put("id", entry.id());
                    output.put("value", entry.displayName());
                    output.put("provider", connectorId);
                    return Result.of(output);
                }
            }
        }
        return Result.failed("No " + resource + " matching filter found");
    }

    private boolean matchesFilter(ResourceEntry entry) {
        if (filter == null || filter.isEmpty()) return true;
        for (var e : filter.entrySet()) {
            var attr = entry.attributes().get(e.getKey());
            if (attr == null) return false;
            if (attr instanceof Collection<?> c) {
                if (!c.contains(e.getValue().toString())) return false;
            } else if (!attr.toString().equalsIgnoreCase(e.getValue().toString())) {
                return false;
            }
        }
        return true;
    }
}
```

**Signal goal migration:**

```yaml
# signal-phone-from-provider.yaml
#@requires(capability: sms, sub: receive)
achieve:
  - select-resource:
      resource: phone-number
      filter: {capabilities: SMS}
```

`SelectNumberPlugin` is deprecated — kept for backward compatibility but delegates to `SelectResourcePlugin` internally. It can be removed once all goal files are migrated.

### 8. Provider admin: resource management

The `ProviderConfigOperations` backend gains resource endpoints:

```java
// List resources for a provider
public List<ResourceEntry> providerResources(String providerId, String resourceType) {
    var ops = resourceRegistry.lookup(providerId, resourceType);
    return ops.map(ResourceOperations::list).orElse(List.of());
}

// What resource types does this provider have?
public List<ResourceTypeInfo> providerResourceTypes(String providerId) {
    return resourceRegistry.forConnector(providerId).stream()
        .map(ops -> new ResourceTypeInfo(ops.resourceType(), ...))
        .toList();
}
```

```java
public record ResourceTypeInfo(
        String resourceType,
        List<String> operations,
        int count) {}
```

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

`TwilioClient` gains:

```java
public JsonNode searchAvailableNumbers(String countryCode, String type) {
    return get("/Accounts/" + accountSid + "/AvailablePhoneNumbers/"
        + countryCode + "/" + type + ".json");
}

public JsonNode purchaseNumber(String phoneNumber) {
    return post("/Accounts/" + accountSid + "/IncomingPhoneNumbers.json",
        Map.of("PhoneNumber", phoneNumber));
}

public void releaseNumber(String sid) {
    delete("/Accounts/" + accountSid + "/IncomingPhoneNumbers/" + sid + ".json");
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
        var response = client.purchaseNumber(available.get(0).number());
        // parse response, return PhoneNumber with PROVISIONING status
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
- Sub-accounts (each with their own number pool) — handled by named credential instances, each producing its own `TwilioMobilePlatform`
- Number types (local, toll-free, mobile) — modeled as `NumberSearchCriteria` attributes, not separate resource types

If Twilio works without special-casing in the resource SPI, the pattern is generic.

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
| Signal goal files | Migrate `select-number` → `select-resource` |

### Follow-up issues

| Item | Description |
|------|-------------|
| Unified connector DAG | Merge `ProviderManifest` into `ConnectorManifest`; credentials as provides/requires |
| DAG-based admin UI | Two-view UI (root providers + leaf integrations) on the dependency graph |
| Resource provisioning during consumer setup | Inline provisioning in the setup wizard goal flow |
| Resource lifecycle tracking | Provenance — which consumer bound which resource from which provider |
| Additional platform resources | Bank accounts, mailboxes, calendars as resources |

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
