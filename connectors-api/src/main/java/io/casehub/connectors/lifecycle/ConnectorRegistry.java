package io.casehub.connectors.lifecycle;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class ConnectorRegistry {

    private final Map<String, RegisteredConnector> connectors = new ConcurrentHashMap<>();
    private final Map<String, List<InstanceInfo>>  instances  = new ConcurrentHashMap<>();

    private final ProviderCredentialFacade credentialFacade;

    public record RegisteredConnector(ConnectorManifest manifest, ConnectorStatus status, String errorDetail) {
        public RegisteredConnector(ConnectorManifest manifest, ConnectorStatus status) {
            this(manifest, status, null);
        }
    }

    public record InstanceInfo(String name, ConnectorStatus status, String errorDetail) {
        public InstanceInfo(String name, ConnectorStatus status) {
            this(name, status, null);
        }
    }


    public ConnectorRegistry(ProviderCredentialFacade credentialFacade) {
        this.credentialFacade = credentialFacade;
    }

    public ConnectorRegistry() {
        this.credentialFacade = null;
    }

    public void register(ConnectorManifest manifest, ConnectorStatus status) {
        connectors.put(manifest.connector().id(), new RegisteredConnector(manifest, status));
    }

    public ConnectorStatus status(String connectorId) {
        var reg = connectors.get(connectorId);
        return reg != null ? reg.status() : null;
    }

    public Optional<ConnectorManifest> manifest(String connectorId) {
        var reg = connectors.get(connectorId);
        return reg != null ? Optional.of(reg.manifest()) : Optional.empty();
    }

    public List<RegisteredConnector> all() {
        return List.copyOf(connectors.values());
    }

    public List<RegisteredConnector> configured() {
        return all().stream().filter(r -> r.status() == ConnectorStatus.READY).toList();
    }

    public List<RegisteredConnector> unconfigured() {
        return all().stream().filter(r -> r.status() == ConnectorStatus.UNCONFIGURED).toList();
    }

    public void setStatus(String connectorId, ConnectorStatus status, String errorDetail) {
        connectors.computeIfPresent(connectorId, (id, reg) ->
                                                         new RegisteredConnector(reg.manifest(), status, errorDetail));
    }

    public String errorDetail(String connectorId) {
        var reg = connectors.get(connectorId);
        return reg != null ? reg.errorDetail() : null;
    }


    public void updateStatus(String connectorId) {
        if (credentialFacade == null) {return;}
        connectors.computeIfPresent(connectorId, (id, reg) -> {
            if (reg.status() == ConnectorStatus.SETTING_UP) {return reg;}
            var decl           = reg.manifest().connector();
            var requiredFields = requiredFieldNames(decl);
            var configured     = credentialFacade.isConfigured(decl.credentialKey(), requiredFields);
            var newStatus      = configured ? ConnectorStatus.READY : ConnectorStatus.UNCONFIGURED;
            return new RegisteredConnector(reg.manifest(), newStatus);
        });
    }

    public void updateStatusByCredentialKey(String credentialKey) {
        connectors.forEach((id, reg) -> {
            if (credentialKey.equals(reg.manifest().connector().credentialKey())) {
                updateStatus(id);
            }
        });
    }

    public List<String> connectorsByCredentialKey(String credentialKey) {
        return connectors.entrySet().stream()
                         .filter(e -> credentialKey.equals(e.getValue().manifest().connector().credentialKey()))
                         .map(Map.Entry::getKey)
                         .toList();
    }

    public void registerInstance(String connectorId, String instanceName, ConnectorStatus status) {
        var list = instances.computeIfAbsent(connectorId, k -> new java.util.concurrent.CopyOnWriteArrayList<>());
        for (int i = 0; i < list.size(); i++) {
            if (instanceName.equals(list.get(i).name())) {
                list.set(i, new InstanceInfo(instanceName, status));
                return;
            }
        }
        list.add(new InstanceInfo(instanceName, status));
    }

    public List<InstanceInfo> instances(String connectorId) {
        return instances.getOrDefault(connectorId, List.of());
    }

    public void updateInstanceStatus(String connectorId, String instanceName) {
        if (credentialFacade == null) {return;}
        var reg = connectors.get(connectorId);
        if (reg == null) {return;}
        var decl           = reg.manifest().connector();
        var requiredFields = requiredFieldNames(decl);

        var list = instances.get(connectorId);
        if (list == null) {return;}
        for (int i = 0; i < list.size(); i++) {
            var info = list.get(i);
            if (instanceName.equals(info.name())) {
                var configured = credentialFacade.isConfigured(decl.credentialKey(), requiredFields, instanceName);
                var newStatus  = configured ? ConnectorStatus.READY : ConnectorStatus.UNCONFIGURED;
                list.set(i, new InstanceInfo(instanceName, newStatus, info.errorDetail()));
                break;
            }
        }
    }

    public void removeInstance(String connectorId, String instanceName) {
        var list = instances.get(connectorId);
        if (list != null) {
            list.removeIf(i -> instanceName.equals(i.name()));
        }
    }


    private static List<String> requiredFieldNames(ConnectorManifest.ConnectorDeclaration decl) {
        if (decl.auth() == null || decl.auth().fields() == null) return List.of();
        return decl.auth().fields().stream()
                .filter(ConnectorManifest.FieldDeclaration::isRequired)
                .map(ConnectorManifest.FieldDeclaration::name)
                .toList();
    }
}
