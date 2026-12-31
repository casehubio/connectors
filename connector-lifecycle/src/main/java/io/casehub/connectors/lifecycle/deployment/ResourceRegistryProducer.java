package io.casehub.connectors.lifecycle.deployment;

import io.casehub.connectors.resource.ResourceRegistry;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;

@ApplicationScoped
public class ResourceRegistryProducer {

    @Produces
    @Singleton
    public ResourceRegistry resourceRegistry() {
        return new ResourceRegistry();
    }
}
