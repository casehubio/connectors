package io.casehub.connectors.graphql;

import io.casehub.connectors.resource.ConnectorResourceRegistrar;
import io.casehub.connectors.resource.ResourceOperationsFactory;
import io.quarkus.arc.All;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.event.ObservesAsync;
import jakarta.inject.Inject;

import java.util.List;

@ApplicationScoped
public class ResourceRegistrationTrigger {

    @Inject ConnectorResourceRegistrar registrar;
    @Inject @All List<ResourceOperationsFactory> factories;

    void onStart(@Observes StartupEvent event) {
        for (var factory : factories) {
            registrar.addFactory(factory);
        }
        registrar.registerAll();
    }

    public void onCredentialStored(@ObservesAsync CredentialStored event) {
        if (event.instanceName() == null) return;
        registrar.registerInstance(event.credentialKey(), event.instanceName());
    }
}
