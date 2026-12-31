package io.casehub.connectors.resource;

import java.util.Map;

public interface ResourceProvisioning extends ResourceOperations {

    ResourceEntry provision(Map<String, Object> params);

    void release(String resourceId);
}
