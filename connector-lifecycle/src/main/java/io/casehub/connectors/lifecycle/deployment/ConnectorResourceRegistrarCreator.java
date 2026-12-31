package io.casehub.connectors.lifecycle.deployment;

import io.casehub.connectors.lifecycle.ProviderCredentialFacade;
import io.casehub.connectors.resource.ConnectorResourceRegistrar;
import io.casehub.connectors.resource.ResourceRegistry;
import io.quarkus.arc.BeanCreator;
import io.quarkus.arc.SyntheticCreationalContext;

public class ConnectorResourceRegistrarCreator implements BeanCreator<ConnectorResourceRegistrar> {

    @Override
    public ConnectorResourceRegistrar create(SyntheticCreationalContext<ConnectorResourceRegistrar> context) {
        var registry = context.getInjectedReference(ResourceRegistry.class);
        var facade = context.getInjectedReference(ProviderCredentialFacade.class);
        return new ConnectorResourceRegistrar(registry, facade);
    }
}
