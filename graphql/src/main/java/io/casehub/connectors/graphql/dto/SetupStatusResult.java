package io.casehub.connectors.graphql.dto;

import java.util.List;

public record SetupStatusResult(String connectorId, String status, List<GoalNode> goals) {

    public record GoalNode(String id, String label, String status, String description) {}
}
