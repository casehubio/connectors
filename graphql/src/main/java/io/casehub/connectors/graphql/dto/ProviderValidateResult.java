package io.casehub.connectors.graphql.dto;

import java.util.List;

public record ProviderValidateResult(
        String familyId,
        ProviderConfigStatus status,
        List<ProviderConfigureResult.ConnectorConfigureResult> connectors) {}
