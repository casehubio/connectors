package io.casehub.connectors.resource;

import java.util.List;

public interface ResourceOperations {

    String resourceType();

    List<ResourceEntry> list();
}
