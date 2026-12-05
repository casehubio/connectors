package io.casehub.connectors.graphql.dto;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SetupStatusResultTest {

    @Test
    void dependencyNode_carries_nested_dependencies() {
        var gateway = new SetupStatusResult.DependencyNode(
                "gateway", "api-routing", "UNCONFIGURED",
                List.of(new SetupStatusResult.GoalNode("credentials:gateway", "Credentials", "active", null)),
                null, List.of());
        var numbrrs = new SetupStatusResult.DependencyNode(
                "numbrrs", "sms/receive", "UNCONFIGURED",
                List.of(new SetupStatusResult.GoalNode("credentials:numbrrs", "Credentials", "active", null)),
                null, List.of(gateway));
        var result = new SetupStatusResult("signal", "SETUP_REQUIRED",
                List.of(new SetupStatusResult.GoalNode("capability:signal-number", "Phone number", "blocked", null)),
                null, List.of(numbrrs));

        assertThat(result.dependencies()).hasSize(1);
        assertThat(result.dependencies().getFirst().connectorId()).isEqualTo("numbrrs");
        assertThat(result.dependencies().getFirst().dependencies()).hasSize(1);
        assertThat(result.dependencies().getFirst().dependencies().getFirst().connectorId()).isEqualTo("gateway");
    }
}
