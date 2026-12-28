package io.casehub.connectors.graphql.dto;

import java.util.List;

public record ProviderConfigureResult(
        String providerId,
        ProviderConfigStatus status,
        List<ConnectorConfigureResult> connectors) {

    public record ConnectorConfigureResult(
            String connectorId,
            String status,
            ConnectivityResult connectivity) {}

    public record ConnectivityResult(
            String endpoint,
            String status,
            String message,
            boolean retryable) {}
}
