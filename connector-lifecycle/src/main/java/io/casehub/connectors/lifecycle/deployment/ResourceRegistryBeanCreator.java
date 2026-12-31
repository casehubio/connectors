package io.casehub.connectors.lifecycle.deployment;

import io.casehub.connectors.resource.ResourceRegistry;
import io.quarkus.arc.BeanCreator;
import io.quarkus.arc.SyntheticCreationalContext;

public class ResourceRegistryBeanCreator implements BeanCreator<ResourceRegistry> {

    @Override
    public ResourceRegistry create(SyntheticCreationalContext<ResourceRegistry> context) {
        return new ResourceRegistry();
    }
}
