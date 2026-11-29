package io.casehub.connectors.graphql;

import io.casehub.connectors.lifecycle.ConnectorStatus;

public record ConnectorSetupCompleted(String connectorId, ConnectorStatus status) {}
