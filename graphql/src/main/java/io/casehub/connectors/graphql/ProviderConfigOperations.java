package io.casehub.connectors.graphql;

import io.casehub.connectors.graphql.dto.ProviderConfigStatus;
import io.casehub.connectors.graphql.dto.ProviderConfigureResult;
import io.casehub.connectors.graphql.dto.ProviderDiscoverResult;
import io.casehub.connectors.graphql.dto.ProviderStatusResult;
import io.casehub.connectors.graphql.dto.ProviderValidateResult;
import io.casehub.connectors.lifecycle.ConnectorManifest;
import io.casehub.connectors.lifecycle.ConnectorRegistry;
import io.casehub.connectors.lifecycle.ConnectorStatus;
import io.casehub.connectors.lifecycle.FamilyManifest;
import io.casehub.connectors.lifecycle.FamilyManifestLoader;
import io.casehub.connectors.lifecycle.ProviderCredentialFacade;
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
    private final ProviderCredentialFacade credentialFacade;
    private final Map<String, FamilyManifest> families;
    private final Event<CredentialStored> credentialStoredEvent;

    @Inject
    public ProviderConfigOperations(ConnectorRegistry registry,
                                     ProviderCredentialFacade credentialFacade,
                                     Event<CredentialStored> credentialStoredEvent) {
        this(registry, credentialFacade, FamilyManifestLoader.discover(), credentialStoredEvent);
    }

    ProviderConfigOperations(ConnectorRegistry registry,
                              ProviderCredentialFacade credentialFacade,
                              Map<String, FamilyManifest> families) {
        this(registry, credentialFacade, families, null);
    }

    ProviderConfigOperations(ConnectorRegistry registry,
                              ProviderCredentialFacade credentialFacade,
                              Map<String, FamilyManifest> families,
                              Event<CredentialStored> credentialStoredEvent) {
        this.registry = registry;
        this.credentialFacade = credentialFacade;
        this.families = families;
        this.credentialStoredEvent = credentialStoredEvent;
    }

    @PlatformQuery("List all provider families with configuration status and required fields")
    public ProviderDiscoverResult providerDiscover() {
        var providers = new java.util.ArrayList<>(families.entrySet().stream()
                                                          .map(e -> toProviderSummary(e.getKey(), e.getValue()))
                                                          .toList());

        var familyKeys = families.keySet();
        registry.all().stream()
                .filter(reg -> {
                    var auth = reg.manifest().connector().auth();
                    return auth != null && auth.family() == null && auth.fields() != null && !auth.fields().isEmpty();
                })
                .filter(reg -> !familyKeys.contains(reg.manifest().connector().id()))
                .forEach(reg -> providers.add(toStandaloneSummary(reg)));

        return new ProviderDiscoverResult(providers);
    }

    @PlatformQuery("Detailed configuration status for a single provider family")
    public ProviderStatusResult providerStatus(String familyId) {
        var manifest = families.get(familyId);
        if (manifest == null) {
            throw new IllegalArgumentException(
                    "Unknown provider family '" + familyId + "'. Available: " + families.keySet());
        }
        var family = manifest.family();
        var fieldDecls = familyFields(family);

        var fields = fieldDecls.stream()
                .map(f -> toFieldInfo(familyId, f))
                .toList();

        var connectors = registry.connectorsByCredentialKey(familyId).stream()
                .map(connectorId -> new ProviderConfigureResult.ConnectorConfigureResult(
                        connectorId,
                        statusName(registry.status(connectorId)),
                        null))
                .toList();

        return new ProviderStatusResult(familyId, family.description(),
                deriveStatus(familyId, fieldDecls), fields, connectors);
    }

    @PlatformMutation("Configure a provider family — stores all required credentials atomically and verifies connectivity")
    @jakarta.annotation.security.RolesAllowed(io.casehub.platform.api.identity.PlatformRoles.ADMIN)
    @io.smallrye.common.annotation.Blocking
    public ProviderConfigureResult providerConfigure(String familyId, Map<String, String> fields) {
        var manifest = families.get(familyId);
        if (manifest == null) {
            throw new IllegalArgumentException(
                    "Unknown provider family '" + familyId + "'. Available: " + families.keySet());
        }
        var family     = manifest.family();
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
                    "Missing required fields for '" + familyId + "': " + missing);
        }

        fields.forEach((field, value) -> credentialFacade.store(familyId, field, value));

        if (credentialStoredEvent != null) {
            credentialStoredEvent.fire(new CredentialStored(familyId));
        }
        registry.updateStatusByCredentialKey(familyId);

        var connectors = buildConnectorResults(familyId);
        var status     = deriveStatus(familyId, fieldDecls);
        return new ProviderConfigureResult(familyId, status, connectors);
    }

    @io.casehub.platform.api.mcp.PlatformMutation("Remove all stored credentials for a provider family")
    @jakarta.annotation.security.RolesAllowed(io.casehub.platform.api.identity.PlatformRoles.ADMIN)
    public ProviderConfigureResult providerUnconfigure(String familyId) {
        var manifest = families.get(familyId);
        if (manifest == null) {
            throw new IllegalArgumentException(
                    "Unknown provider family '" + familyId + "'. Available: " + families.keySet());
        }
        var family     = manifest.family();
        var fieldDecls = familyFields(family);

        for (var field : fieldDecls) {
            if (credentialFacade.source(familyId, field.name())
                == ProviderCredentialFacade.CredentialSource.CREDENTIAL_STORE) {
                credentialFacade.remove(familyId, field.name());
            }
        }

        if (credentialStoredEvent != null) {
            credentialStoredEvent.fire(new CredentialStored(familyId));
        }
        registry.updateStatusByCredentialKey(familyId);

        var connectors = registry.connectorsByCredentialKey(familyId).stream()
                                 .map(connectorId -> new ProviderConfigureResult.ConnectorConfigureResult(
                                         connectorId, statusName(registry.status(connectorId)), null))
                                 .toList();
        var status = deriveStatus(familyId, fieldDecls);
        return new ProviderConfigureResult(familyId, status, connectors);
    }

    @PlatformQuery("Validate connectivity for all connectors in a provider family")
    @io.smallrye.common.annotation.Blocking
    public ProviderValidateResult providerValidate(String familyId) {
        var manifest = families.get(familyId);
        if (manifest == null) {
            throw new IllegalArgumentException(
                    "Unknown provider family '" + familyId + "'. Available: " + families.keySet());
        }
        var family     = manifest.family();
        var fieldDecls = familyFields(family);
        var connectors = buildConnectorResults(familyId);
        var status     = deriveStatus(familyId, fieldDecls);
        return new ProviderValidateResult(familyId, status, connectors);
    }

    public Map<String, String> providerCredentials(String familyId) {
        var manifest = families.get(familyId);
        if (manifest == null) {
            throw new IllegalArgumentException(
                    "Unknown provider family '" + familyId + "'. Available: " + families.keySet());
        }
        var family     = manifest.family();
        var fieldDecls = familyFields(family);
        var result     = new java.util.LinkedHashMap<String, String>();
        for (var f : fieldDecls) {
            credentialFacade.resolve(familyId, f.name()).ifPresent(v -> result.put(f.name(), v));
        }
        return result;
    }


    private ProviderDiscoverResult.ProviderSummary toProviderSummary(
            String familyId, FamilyManifest manifest) {
        var family = manifest.family();
        var fieldDecls = familyFields(family);

        var fields = fieldDecls.stream()
                .map(f -> toFieldInfo(familyId, f))
                .toList();

        var connectors = registry.connectorsByCredentialKey(familyId).stream()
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

        return new ProviderDiscoverResult.ProviderSummary(
                familyId, family.description(), family.iconUrl(), family.consoleUrl(),
                family.consoleLabel(), family.instructions(),
                deriveStatus(familyId, fieldDecls), fields, connectors);
    }

    private ProviderDiscoverResult.ProviderSummary toStandaloneSummary(ConnectorRegistry.RegisteredConnector reg) {
        var decl        = reg.manifest().connector();
        var connectorId = decl.id();
        var fieldDecls = decl.auth() != null && decl.auth().fields() != null
                         ? decl.auth().fields() : List.<ConnectorManifest.FieldDeclaration>of();

        var fields = fieldDecls.stream()
                               .map(f -> toFieldInfo(connectorId, f))
                               .toList();

        var connectors = List.of(new ProviderDiscoverResult.ConnectorMembership(
                connectorId, decl.platform(), decl.description(), decl.iconUrl(),
                statusName(reg.status())));

        return new ProviderDiscoverResult.ProviderSummary(
                connectorId, decl.description(), decl.iconUrl(), null, null, null,
                deriveStatus(connectorId, fieldDecls), fields, connectors);
    }


    private ProviderDiscoverResult.ProviderFieldInfo toFieldInfo(
            String familyId, ConnectorManifest.FieldDeclaration f) {
        var resolved = credentialFacade.resolve(familyId, f.name()).isPresent();
        var source = resolved
                ? credentialFacade.source(familyId, f.name()).name().toLowerCase()
                : null;
        return new ProviderDiscoverResult.ProviderFieldInfo(
                f.name(), f.description(), f.isRequired(), f.isSensitive(),
                f.help(), resolved, source);
    }


    private List<ProviderConfigureResult.ConnectorConfigureResult> buildConnectorResults(String familyId) {
        return registry.connectorsByCredentialKey(familyId).stream()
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

    ProviderConfigStatus deriveStatus(String familyId,
                                       List<ConnectorManifest.FieldDeclaration> fieldDecls) {
        var requiredFields = fieldDecls.stream()
                .filter(ConnectorManifest.FieldDeclaration::isRequired)
                .map(ConnectorManifest.FieldDeclaration::name)
                .toList();
        if (!credentialFacade.isConfigured(familyId, requiredFields)) {
            return ProviderConfigStatus.UNCONFIGURED;
        }
        var memberConnectors = registry.connectorsByCredentialKey(familyId);
        boolean anyReady = memberConnectors.stream()
                .anyMatch(id -> registry.status(id) == ConnectorStatus.READY);
        return anyReady ? ProviderConfigStatus.VERIFIED : ProviderConfigStatus.CONFIGURED;
    }

    static List<ConnectorManifest.FieldDeclaration> familyFields(FamilyManifest.FamilyDeclaration family) {
        return family.fields() != null ? family.fields() : List.of();
    }

    static String statusName(ConnectorStatus status) {
        return status != null ? status.name() : null;
    }
}
