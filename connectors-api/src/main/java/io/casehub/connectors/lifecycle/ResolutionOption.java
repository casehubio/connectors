package io.casehub.connectors.lifecycle;

import java.util.List;

public sealed interface ResolutionOption {
    record ProviderOption(String connectorId, ConnectorStatus status, String setupPlaybook) implements ResolutionOption {}
    record ManualOption(String capability) implements ResolutionOption {}
    record ProviderOAuthOption(String providerId, List<String> memberConnectorIds) implements ResolutionOption {}

    record ProviderClientCredentialsOption(String providerId, String flowName) implements ResolutionOption {}
    record ResourceProviderOption(String connectorId, ConnectorStatus status, List<String> operations) implements ResolutionOption {}

}
