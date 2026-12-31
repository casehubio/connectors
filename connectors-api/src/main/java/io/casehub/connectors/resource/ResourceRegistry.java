package io.casehub.connectors.resource;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class ResourceRegistry {

    public record ConnectorInstance(String connectorId, String instanceName) {}

    private record RegistryKey(String connectorId, String instanceName, String resourceType) {}

    private final Map<RegistryKey, ResourceOperations> entries = new ConcurrentHashMap<>();

    public void register(String connectorId, ResourceOperations ops) {
        register(connectorId, null, ops);
    }

    public void register(String connectorId, String instanceName, ResourceOperations ops) {
        entries.put(new RegistryKey(connectorId, instanceName, ops.resourceType()), ops);
    }

    public Optional<ResourceOperations> lookup(String connectorId, String instanceName, String resourceType) {
        return Optional.ofNullable(entries.get(new RegistryKey(connectorId, instanceName, resourceType)));
    }

    public List<ResourceOperations> forConnector(String connectorId) {
        return entries.entrySet().stream()
                .filter(e -> connectorId.equals(e.getKey().connectorId()))
                .map(Map.Entry::getValue)
                .toList();
    }

    public List<ConnectorInstance> connectorsProviding(String resourceType) {
        return entries.entrySet().stream()
                .filter(e -> resourceType.equals(e.getKey().resourceType()))
                .map(e -> new ConnectorInstance(e.getKey().connectorId(), e.getKey().instanceName()))
                .toList();
    }

    public void unregisterAll(String connectorId, String instanceName) {
        entries.keySet().removeIf(k -> connectorId.equals(k.connectorId())
                                       && java.util.Objects.equals(instanceName, k.instanceName()));
    }

}
