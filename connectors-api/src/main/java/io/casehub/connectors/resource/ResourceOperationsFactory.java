package io.casehub.connectors.resource;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;

public interface ResourceOperationsFactory {

    String connectorId();

    List<ResourceOperations> create(Function<String, Optional<String>> credentialResolver);
}
