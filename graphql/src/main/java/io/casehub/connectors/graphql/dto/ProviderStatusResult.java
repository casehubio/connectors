package io.casehub.connectors.graphql.dto;

import java.util.List;

public record ProviderStatusResult(
        String familyId,
        String description,
        ProviderConfigStatus status,
        List<ProviderDiscoverResult.ProviderFieldInfo> fields,
        List<ProviderConfigureResult.ConnectorConfigureResult> connectors) {}
