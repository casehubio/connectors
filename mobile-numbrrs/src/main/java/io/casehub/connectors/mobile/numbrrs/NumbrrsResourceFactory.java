package io.casehub.connectors.mobile.numbrrs;

import io.casehub.connectors.resource.ResourceOperations;
import io.casehub.connectors.resource.ResourceOperationsFactory;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;

@ApplicationScoped
public class NumbrrsResourceFactory implements ResourceOperationsFactory {

    @Override
    public String connectorId() {
        return "numbrrs";
    }

    @Override
    public List<ResourceOperations> create(Function<String, Optional<String>> credentialResolver) {
        var apiKey = credentialResolver.apply("api-key").orElse(null);
        if (apiKey == null) return List.of();
        var platform = new NumbrrsMobilePlatform(apiKey);
        return List.of(platform.numberInfo().asResourceOperations());
    }
}
