package io.casehub.connectors.graphql.dto;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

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

    @Test
    void goalNode_carries_dependency_metadata() {
        var node = new SetupStatusResult.GoalNode(
                "signal-registered", "Signal registered", "blocked",
                "Signal number registered and verified",
                List.of(),
                List.of(new SetupStatusResult.RequirementNode("signal-cli-running", "named"),
                        new SetupStatusResult.RequirementNode("signal-number", "capability")),
                List.of("json-rpc", "wait-for-sms", "json-rpc"));

        assertThat(node.provides()).isEmpty();
        assertThat(node.requires()).hasSize(2);
        assertThat(node.requires().get(0).name()).isEqualTo("signal-cli-running");
        assertThat(node.requires().get(0).type()).isEqualTo("named");
        assertThat(node.requires().get(1).type()).isEqualTo("capability");
        assertThat(node.achieveSteps()).containsExactly("json-rpc", "wait-for-sms", "json-rpc");
    }

    @Test
    void goalNode_compat_constructor_defaults_new_fields() {
        var node = new SetupStatusResult.GoalNode("credentials:signal", "Credentials", "active", null);

        assertThat(node.provides()).isEmpty();
        assertThat(node.requires()).isEmpty();
        assertThat(node.achieveSteps()).isEmpty();
    }

    @Test
    void setupEdge_carries_type_and_label() {
        var edge = new SetupStatusResult.SetupEdge(
                "signal-registered", "signal-cli-running", "named", "signal-cli-running");

        assertThat(edge.from()).isEqualTo("signal-registered");
        assertThat(edge.to()).isEqualTo("signal-cli-running");
        assertThat(edge.type()).isEqualTo("named");
        assertThat(edge.label()).isEqualTo("signal-cli-running");
    }

    @Test
    void setupStatusResult_carries_variables() {
        var result = new SetupStatusResult("signal", "SETUP_REQUIRED",
                                           List.of(new SetupStatusResult.GoalNode("credentials:signal", "Credentials", "active", null)),
                                           null, List.of(), List.of(),
                                           Map.of("number", "+447700900000"));

        assertThat(result.variables()).containsEntry("number", "+447700900000");
    }


    @Test
    void wizardStep_carries_ui_params() {
        var step = new SetupStatusResult.WizardStep("prompt-field", "Enter phone number", "pending",
                                                    Map.of("name", "number", "label", "Phone number", "placeholder", "+44..."));

        assertThat(step.uiParams()).containsEntry("name", "number");
        assertThat(step.uiParams()).containsEntry("label", "Phone number");
    }

    @Test
    void wizardStep_compat_constructor_has_empty_params() {
        var step = new SetupStatusResult.WizardStep("json-rpc", "Register", "pending");

        assertThat(step.uiParams()).isEmpty();
    }
}
