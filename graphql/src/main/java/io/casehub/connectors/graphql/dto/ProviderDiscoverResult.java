package io.casehub.connectors.graphql.dto;

import java.util.List;

public record ProviderDiscoverResult(List<ProviderSummary> providers) {

    public record ProviderSummary(
            String providerId,
            String description,
            String iconUrl,
            String consoleUrl,
            String consoleLabel,
            String instructions,
            ProviderConfigStatus status,
            List<ProviderFieldInfo> fields,
            List<ConnectorMembership> connectors,
            List<InstanceSummary> instances) {}

    public record ProviderFieldInfo(
            String name,
            String description,
            boolean required,
            boolean sensitive,
            String help,
            boolean configured,
            String source) {}

    public record ConnectorMembership(
            String connectorId,
            String platform,
            String description,
            String iconUrl,
            String status) {}

    public record InstanceSummary(String name, String status) {}
}
