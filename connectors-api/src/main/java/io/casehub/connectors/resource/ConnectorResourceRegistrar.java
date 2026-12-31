package io.casehub.connectors.resource;

import io.casehub.connectors.lifecycle.ProviderCredentialFacade;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

public class ConnectorResourceRegistrar {

    private final ResourceRegistry resourceRegistry;
    private final ProviderCredentialFacade credentialFacade;
    private final Map<String, ResourceOperationsFactory> factoryMap = new ConcurrentHashMap<>();

    public ConnectorResourceRegistrar(ResourceRegistry resourceRegistry,
                                       ProviderCredentialFacade credentialFacade) {
        this.resourceRegistry = resourceRegistry;
        this.credentialFacade = credentialFacade;
    }

    public void addFactory(ResourceOperationsFactory factory) {
        factoryMap.put(factory.connectorId(), factory);
    }

    public void registerAll() {
        for (var factory : factoryMap.values()) {
            for (var instanceName : credentialFacade.instanceNames(factory.connectorId())) {
                registerInstanceResources(factory, instanceName);
            }
        }
    }

    public void registerInstance(String connectorId, String instanceName) {
        var factory = factoryMap.get(connectorId);
        if (factory == null) return;
        registerInstanceResources(factory, instanceName);
    }

    public void unregisterInstance(String connectorId, String instanceName) {
        var registryInstance = "default".equals(instanceName) ? null : instanceName;
        resourceRegistry.unregisterAll(connectorId, registryInstance);
    }

    private void registerInstanceResources(ResourceOperationsFactory factory, String instanceName) {
        var registryInstance = "default".equals(instanceName) ? null : instanceName;
        Function<String, Optional<String>> resolver = field ->
                credentialFacade.resolve(factory.connectorId(), field, instanceName);

        var opsList = factory.create(resolver);
        for (var ops : opsList) {
            resourceRegistry.register(factory.connectorId(), registryInstance, ops);
        }
    }
}
