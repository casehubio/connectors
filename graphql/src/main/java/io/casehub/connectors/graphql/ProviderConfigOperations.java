package io.casehub.connectors.graphql;

import io.casehub.connectors.graphql.dto.ProviderConfigStatus;
import io.casehub.connectors.graphql.dto.ProviderConfigureResult;
import io.casehub.connectors.graphql.dto.ProviderDiscoverResult;
import io.casehub.connectors.graphql.dto.ProviderStatusResult;
import io.casehub.connectors.graphql.dto.ProviderValidateResult;
import io.casehub.connectors.lifecycle.ConnectorManifest;
import io.casehub.connectors.lifecycle.ConnectorRegistry;
import io.casehub.connectors.lifecycle.ConnectorStatus;
import io.casehub.connectors.lifecycle.ProviderCredentialFacade;
import io.casehub.connectors.lifecycle.ProviderManifest;
import io.casehub.connectors.resource.ResourceEntry;
import io.casehub.connectors.resource.ResourceOperations;
import io.casehub.connectors.resource.ResourceProvisioning;
import io.casehub.connectors.resource.ResourceRegistry;
import io.casehub.connectors.lifecycle.ProviderManifest.ProviderDeclaration;
import io.casehub.connectors.lifecycle.ProviderManifestLoader;
import io.casehub.platform.api.mcp.McpDomain;
import io.casehub.platform.api.mcp.PlatformMutation;
import io.casehub.platform.api.mcp.PlatformQuery;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;

import java.util.List;
import java.util.Map;

@ApplicationScoped
@McpDomain(value = "connectors/providers", app = "connectors",
        summary = "Provider configuration — family-level credential CRUD, status, and validation")
public class ProviderConfigOperations {

    private final ConnectorRegistry registry;
    private final ProviderCredentialFacade      credentialFacade;
    private final Map<String, ProviderManifest> providerManifests;
    private final Event<CredentialStored>       credentialStoredEvent;
    private final ResourceRegistry              resourceRegistry;

    @Inject
    public ProviderConfigOperations(ConnectorRegistry registry,
                                     ProviderCredentialFacade credentialFacade,
                                     ResourceRegistry resourceRegistry,
                                     Event<CredentialStored> credentialStoredEvent) {
        this(registry, credentialFacade, ProviderManifestLoader.discover(), resourceRegistry, credentialStoredEvent);
    }

    ProviderConfigOperations(ConnectorRegistry registry,
                              ProviderCredentialFacade credentialFacade,
                              Map<String, ProviderManifest> providerManifests) {
        this(registry, credentialFacade, providerManifests, new ResourceRegistry(), null);
    }

    ProviderConfigOperations(ConnectorRegistry registry,
                              ProviderCredentialFacade credentialFacade,
                              Map<String, ProviderManifest> providerManifests,
                              ResourceRegistry resourceRegistry,
                              Event<CredentialStored> credentialStoredEvent) {
        this.registry = registry;
        this.credentialFacade      = credentialFacade;
        this.providerManifests     = providerManifests;
        this.resourceRegistry      = resourceRegistry;
        this.credentialStoredEvent = credentialStoredEvent;
    }

    @PlatformQuery("List all provider families with configuration status and required fields")
    public ProviderDiscoverResult providerDiscover() {
        var providers = providerManifests.entrySet().stream()
                                         .map(e -> toProviderSummary(e.getKey(), e.getValue()))
                                         .toList();
        return new ProviderDiscoverResult(providers);
    }

    @PlatformQuery("Detailed configuration status for a single provider family")
    public ProviderStatusResult providerStatus(String providerId) {
        var manifest = providerManifests.get(providerId);
        if (manifest == null) {
            throw new IllegalArgumentException(
                    "Unknown provider family '" + providerId + "'. Available: " + providerManifests.keySet());
        }
        var family = manifest.provider();
        var fieldDecls = familyFields(family);

        var fields = fieldDecls.stream()
                .map(f -> toFieldInfo(providerId, f))
                .toList();

        var connectors = registry.connectorsByCredentialKey(providerId).stream()
                .map(connectorId -> new ProviderConfigureResult.ConnectorConfigureResult(
                        connectorId,
                        statusName(registry.status(connectorId)),
                        null))
                .toList();

        return new ProviderStatusResult(providerId, family.description(),
                deriveStatus(providerId, fieldDecls), fields, connectors);
    }

    @PlatformMutation("Configure a provider family — stores all required credentials atomically and verifies connectivity")
    @jakarta.annotation.security.RolesAllowed(io.casehub.platform.api.identity.PlatformRoles.ADMIN)
    @io.smallrye.common.annotation.Blocking
    public ProviderConfigureResult providerConfigure(String providerId, Map<String, String> fields) {
        var manifest = providerManifests.get(providerId);
        if (manifest == null) {
            throw new IllegalArgumentException(
                    "Unknown provider family '" + providerId + "'. Available: " + providerManifests.keySet());
        }
        var family     = manifest.provider();
        var fieldDecls = familyFields(family);

        var requiredFields = fieldDecls.stream()
                                       .filter(ConnectorManifest.FieldDeclaration::isRequired)
                                       .map(ConnectorManifest.FieldDeclaration::name)
                                       .toList();
        var missing = requiredFields.stream()
                                    .filter(f -> !fields.containsKey(f) || fields.get(f) == null || fields.get(f).isBlank())
                                    .toList();
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException(
                    "Missing required fields for '" + providerId + "': " + missing);
        }

        fields.forEach((field, value) -> credentialFacade.store(providerId, field, value));

        if (credentialStoredEvent != null) {
            credentialStoredEvent.fire(new CredentialStored(providerId));
        }
        registry.updateStatusByCredentialKey(providerId);

        var connectors = buildConnectorResults(providerId);
        var status     = deriveStatus(providerId, fieldDecls);
        return new ProviderConfigureResult(providerId, status, connectors);
    }

    @PlatformMutation("Configure a named instance of a provider family")
    @jakarta.annotation.security.RolesAllowed(io.casehub.platform.api.identity.PlatformRoles.ADMIN)
    @io.smallrye.common.annotation.Blocking
    public ProviderConfigureResult providerConfigureInstance(String providerId, Map<String, String> fields, String instanceName) {
        var manifest = providerManifests.get(providerId);
        if (manifest == null) {
            throw new IllegalArgumentException(
                    "Unknown provider family '" + providerId + "'. Available: " + providerManifests.keySet());
        }
        var family     = manifest.provider();
        var fieldDecls = familyFields(family);

        var requiredFields = fieldDecls.stream()
                                       .filter(ConnectorManifest.FieldDeclaration::isRequired)
                                       .map(ConnectorManifest.FieldDeclaration::name)
                                       .toList();
        var missing = requiredFields.stream()
                                    .filter(f -> !fields.containsKey(f) || fields.get(f) == null || fields.get(f).isBlank())
                                    .toList();
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException(
                    "Missing required fields for '" + providerId + "': " + missing);
        }

        fields.forEach((field, value) -> credentialFacade.store(providerId, field, value, instanceName));

        var memberConnectors = registry.connectorsByCredentialKey(providerId);
        for (var connectorId : memberConnectors) {
            registry.registerInstance(connectorId, instanceName, ConnectorStatus.UNCONFIGURED);
            registry.updateInstanceStatus(connectorId, instanceName);
        }
        registry.updateStatusByCredentialKey(providerId);

        if (credentialStoredEvent != null) {
            credentialStoredEvent.fire(new CredentialStored(providerId, instanceName));
        }

        var connectors = buildConnectorResults(providerId);
        var status     = deriveStatus(providerId, fieldDecls);
        return new ProviderConfigureResult(providerId, status, connectors);
    }


    @io.casehub.platform.api.mcp.PlatformMutation("Remove all stored credentials for a provider family")
    @jakarta.annotation.security.RolesAllowed(io.casehub.platform.api.identity.PlatformRoles.ADMIN)
    public ProviderConfigureResult providerUnconfigure(String providerId) {
        var manifest = providerManifests.get(providerId);
        if (manifest == null) {
            throw new IllegalArgumentException(
                    "Unknown provider family '" + providerId + "'. Available: " + providerManifests.keySet());
        }
        var family     = manifest.provider();
        var fieldDecls = familyFields(family);

        for (var field : fieldDecls) {
            if (credentialFacade.source(providerId, field.name())
                == ProviderCredentialFacade.CredentialSource.CREDENTIAL_STORE) {
                credentialFacade.remove(providerId, field.name());
            }
        }

        if (credentialStoredEvent != null) {
            credentialStoredEvent.fire(new CredentialStored(providerId));
        }
        registry.updateStatusByCredentialKey(providerId);

        var connectors = registry.connectorsByCredentialKey(providerId).stream()
                                 .map(connectorId -> new ProviderConfigureResult.ConnectorConfigureResult(
                                         connectorId, statusName(registry.status(connectorId)), null))
                                 .toList();
        var status = deriveStatus(providerId, fieldDecls);
        return new ProviderConfigureResult(providerId, status, connectors);
    }

    @io.casehub.platform.api.mcp.PlatformMutation("Remove stored credentials for a named instance of a provider family")
    @jakarta.annotation.security.RolesAllowed(io.casehub.platform.api.identity.PlatformRoles.ADMIN)
    public ProviderConfigureResult providerUnconfigureInstance(String providerId, String instanceName) {
        var manifest = providerManifests.get(providerId);
        if (manifest == null) {
            throw new IllegalArgumentException(
                    "Unknown provider family '" + providerId + "'. Available: " + providerManifests.keySet());
        }
        var family     = manifest.provider();
        var fieldDecls = familyFields(family);

        for (var field : fieldDecls) {
            credentialFacade.remove(providerId, field.name(), instanceName);
        }

        var memberConnectors = registry.connectorsByCredentialKey(providerId);
        for (var connectorId : memberConnectors) {
            registry.removeInstance(connectorId, instanceName);
        }

        if (credentialStoredEvent != null) {
            credentialStoredEvent.fire(new CredentialStored(providerId, instanceName));
        }
        registry.updateStatusByCredentialKey(providerId);

        var connectors = registry.connectorsByCredentialKey(providerId).stream()
                                 .map(connectorId -> new ProviderConfigureResult.ConnectorConfigureResult(
                                         connectorId, statusName(registry.status(connectorId)), null))
                                 .toList();
        var status = deriveStatus(providerId, fieldDecls);
        return new ProviderConfigureResult(providerId, status, connectors);
    }

    @PlatformQuery("List all configured instances for a provider family")
    public List<ProviderDiscoverResult.InstanceSummary> providerInstances(String providerId) {
        return credentialFacade.instanceNames(providerId).stream()
                               .map(name -> {
                                   var manifest   = providerManifests.get(providerId);
                                   var fieldDecls = manifest != null ? familyFields(manifest.provider()) : List.<ConnectorManifest.FieldDeclaration>of();
                                   var status     = deriveStatusForInstance(providerId, fieldDecls, name);
                                   return new ProviderDiscoverResult.InstanceSummary(name, status.name());
                               })
                               .toList();
    }


    @PlatformQuery("Validate connectivity for all connectors in a provider family")
    @io.smallrye.common.annotation.Blocking
    public ProviderValidateResult providerValidate(String providerId) {
        var manifest = providerManifests.get(providerId);
        if (manifest == null) {
            throw new IllegalArgumentException(
                    "Unknown provider family '" + providerId + "'. Available: " + providerManifests.keySet());
        }
        var family     = manifest.provider();
        var fieldDecls = familyFields(family);
        var connectors = buildConnectorResults(providerId);
        var status     = deriveStatus(providerId, fieldDecls);
        return new ProviderValidateResult(providerId, status, connectors);
    }

    public Map<String, String> providerCredentials(String providerId) {
        var manifest = providerManifests.get(providerId);
        if (manifest == null) {
            throw new IllegalArgumentException(
                    "Unknown provider family '" + providerId + "'. Available: " + providerManifests.keySet());
        }
        var family     = manifest.provider();
        var fieldDecls = familyFields(family);
        var result     = new java.util.LinkedHashMap<String, String>();
        for (var f : fieldDecls) {
            credentialFacade.resolve(providerId, f.name()).ifPresent(v -> result.put(f.name(), v));
        }
        return result;
    }


    private ProviderDiscoverResult.ProviderSummary toProviderSummary(
            String providerId, ProviderManifest manifest) {
        var family     = manifest.provider();
        var fieldDecls = familyFields(family);

        var fields = fieldDecls.stream()
                               .map(f -> toFieldInfo(providerId, f))
                               .toList();

        var connectors = registry.connectorsByCredentialKey(providerId).stream()
                                 .map(connectorId -> {
                                     var reg = registry.manifest(connectorId).orElse(null);
                                     return new ProviderDiscoverResult.ConnectorMembership(
                                             connectorId,
                                             reg != null ? reg.connector().platform() : null,
                                             reg != null ? reg.connector().description() : null,
                                             reg != null ? reg.connector().iconUrl() : null,
                                             statusName(registry.status(connectorId)));
                                 })
                                 .toList();

        var instances = credentialFacade.instanceNames(providerId).stream()
                                        .map(name -> new ProviderDiscoverResult.InstanceSummary(
                                                name, deriveStatusForInstance(providerId, fieldDecls, name).name()))
                                        .toList();

        return new ProviderDiscoverResult.ProviderSummary(
                providerId, family.description(), family.iconUrl(), family.consoleUrl(),
                family.consoleLabel(), family.instructions(),
                deriveStatus(providerId, fieldDecls), fields, connectors, instances);
    }


    private ProviderDiscoverResult.ProviderFieldInfo toFieldInfo(
            String providerId, ConnectorManifest.FieldDeclaration f) {
        var resolved = credentialFacade.resolve(providerId, f.name()).isPresent();
        var source = resolved
                ? credentialFacade.source(providerId, f.name()).name().toLowerCase()
                : null;
        return new ProviderDiscoverResult.ProviderFieldInfo(
                f.name(), f.description(), f.isRequired(), f.isSensitive(),
                f.help(), resolved, source);
    }


    private List<ProviderConfigureResult.ConnectorConfigureResult> buildConnectorResults(String providerId) {
        return registry.connectorsByCredentialKey(providerId).stream()
                       .map(connectorId -> {
                           var                                        connectorStatus   = registry.status(connectorId);
                           var                                        connectorManifest = registry.manifest(connectorId).orElse(null);
                           ProviderConfigureResult.ConnectivityResult connectivity      = null;
                           if (connectorManifest != null && connectorManifest.connector().health() != null
                               && connectorManifest.connector().health().endpoint() != null) {
                               var fieldDecls = connectorManifest.connector().auth() != null
                                                && connectorManifest.connector().auth().fields() != null
                                                ? connectorManifest.connector().auth().fields()
                                                : List.<ConnectorManifest.FieldDeclaration>of();
                               var resolvedFields = new java.util.LinkedHashMap<String, String>();
                               for (var f : fieldDecls) {
                                   credentialFacade.resolve(connectorManifest.connector().credentialKey(), f.name())
                                                   .or(() -> java.util.Optional.ofNullable(f.defaultValue()))
                                                   .ifPresent(v -> resolvedFields.put(f.name(), v));
                               }
                               var configLookup = (credentialFacade instanceof io.casehub.connectors.lifecycle.ConfigAwareCredentialFacade caf)
                                                  ? caf.configLookup()
                                                  : (java.util.function.Function<String, java.util.Optional<String>>) k -> java.util.Optional.empty();
                               var check = io.casehub.connectors.lifecycle.ConnectivityChecker.check(
                                       connectorManifest.connector().health().endpoint(), resolvedFields, configLookup);
                               connectivity = new ProviderConfigureResult.ConnectivityResult(
                                       check.endpoint(), check.status(), check.message(), check.retryable());
                           }
                           return new ProviderConfigureResult.ConnectorConfigureResult(
                                   connectorId, statusName(connectorStatus), connectivity);
                       })
                       .toList();
    }

    ProviderConfigStatus deriveStatus(String providerId,
                                       List<ConnectorManifest.FieldDeclaration> fieldDecls) {
        var requiredFields = fieldDecls.stream()
                .filter(ConnectorManifest.FieldDeclaration::isRequired)
                .map(ConnectorManifest.FieldDeclaration::name)
                .toList();
        if (!credentialFacade.isConfigured(providerId, requiredFields)) {
            return ProviderConfigStatus.UNCONFIGURED;
        }
        var memberConnectors = registry.connectorsByCredentialKey(providerId);
        boolean anyReady = memberConnectors.stream()
                .anyMatch(id -> registry.status(id) == ConnectorStatus.READY);
        return anyReady ? ProviderConfigStatus.VERIFIED : ProviderConfigStatus.CONFIGURED;
    }

    ProviderConfigStatus deriveStatusForInstance(String providerId,
                                                 List<ConnectorManifest.FieldDeclaration> fieldDecls,
                                                 String instanceName) {
        var requiredFields = fieldDecls.stream()
                                       .filter(ConnectorManifest.FieldDeclaration::isRequired)
                                       .map(ConnectorManifest.FieldDeclaration::name)
                                       .toList();
        if (!credentialFacade.isConfigured(providerId, requiredFields, instanceName)) {
            return ProviderConfigStatus.UNCONFIGURED;
        }
        return ProviderConfigStatus.CONFIGURED;
    }


    static List<ConnectorManifest.FieldDeclaration> familyFields(ProviderDeclaration family) {
        return family.fields() != null ? family.fields() : List.of();
    }

    static String statusName(ConnectorStatus status) {
        return status != null ? status.name() : null;
    }

    @PlatformQuery("List resources of a given type for a provider")
    public List<ResourceEntry> providerResources(String providerId, String resourceType) {
        return resourceRegistry.forConnector(providerId).stream()
                .filter(ops -> resourceType.equals(ops.resourceType()))
                .flatMap(ops -> ops.list().stream())
                .toList();
    }

    @PlatformQuery("List resource types available from a provider")
    public List<ResourceTypeInfo> providerResourceTypes(String providerId) {
        return resourceRegistry.forConnector(providerId).stream()
                .map(ops -> new ResourceTypeInfo(ops.resourceType(),
                        ops instanceof ResourceProvisioning
                                ? List.of("list", "provision", "release")
                                : List.of("list"),
                        ops.list().size()))
                .toList();
    }

    public record ResourceTypeInfo(String resourceType, List<String> operations, int count) {}
}
