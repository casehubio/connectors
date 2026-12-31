package io.casehub.connectors.resource;

import java.util.List;

public record ResourceEntry(
        String id,
        String displayName,
        String status,
        List<ResourceAttribute> attributes) {}
