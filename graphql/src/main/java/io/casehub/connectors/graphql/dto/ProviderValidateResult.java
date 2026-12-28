package io.casehub.connectors.graphql.dto;

import java.util.List;

public record ProviderValidateResult(
        String providerId,
        ProviderConfigStatus status,
        List<ProviderConfigureResult.ConnectorConfigureResult> connectors) {}
