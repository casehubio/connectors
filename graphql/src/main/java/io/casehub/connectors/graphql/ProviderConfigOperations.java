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
        var providers = families.entrySet().stream()
                .map(e -> toProviderSummary(e.getKey(), e.getValue()))
                .toList();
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
                            statusName(registry.status(connectorId)));
                })
                .toList();

        return new ProviderDiscoverResult.ProviderSummary(
                familyId, family.description(), family.consoleUrl(),
                family.consoleLabel(), family.instructions(),
                deriveStatus(familyId, fieldDecls), fields, connectors);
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
