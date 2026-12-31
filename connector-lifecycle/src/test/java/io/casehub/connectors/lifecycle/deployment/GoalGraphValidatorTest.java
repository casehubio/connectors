package io.casehub.connectors.lifecycle.deployment;

import io.casehub.connectors.lifecycle.ConnectorManifest;
import io.casehub.connectors.lifecycle.ConnectorManifest.CapabilityDeclaration;
import io.casehub.connectors.lifecycle.ConnectorManifest.RequirementDeclaration;
import io.casehub.desiredstate.goal.GoalDefinition;
import io.casehub.desiredstate.goal.GoalRequirement;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class GoalGraphValidatorTest {

    @Test
    void valid_graph_produces_no_errors_or_warnings() {
        var goalA = GoalDefinition.builder("goal-a")
                .provides(Set.of("cap-x"))
                .build();
        var goalB = GoalDefinition.builder("goal-b")
                .requires(List.of(GoalRequirement.named("goal-a")))
                .build();

        var manifest = manifest("connector-1", List.of(new CapabilityDeclaration("cap-y")), null);

        var result = GoalGraphValidator.validate(List.of(goalA, goalB), List.of(manifest));

        assertThat(result.errors()).isEmpty();
        assertThat(result.warnings()).isEmpty();
    }

    @Test
    void dangling_named_ref_is_an_error() {
        var goal = GoalDefinition.builder("goal-a")
                .requires(List.of(GoalRequirement.named("nonexistent-goal")))
                .build();

        var result = GoalGraphValidator.validate(List.of(goal), List.of());

        assertThat(result.hasErrors()).isTrue();
        assertThat(result.errors()).anyMatch(e -> e.contains("nonexistent-goal")
                                                  && e.contains("not on the classpath"));
    }

    @Test
    void duplicate_goal_name_is_an_error() {
        var goal1 = GoalDefinition.builder("same-name").build();
        var goal2 = GoalDefinition.builder("same-name").build();

        var result = GoalGraphValidator.validate(List.of(goal1, goal2), List.of());

        assertThat(result.hasErrors()).isTrue();
        assertThat(result.errors()).anyMatch(e -> e.contains("Duplicate goal name 'same-name'"));
    }

    @Test
    void cycle_in_named_dependencies_is_an_error() {
        var goalA = GoalDefinition.builder("goal-a")
                .requires(List.of(GoalRequirement.named("goal-b")))
                .build();
        var goalB = GoalDefinition.builder("goal-b")
                .requires(List.of(GoalRequirement.named("goal-a")))
                .build();

        var result = GoalGraphValidator.validate(List.of(goalA, goalB), List.of());

        assertThat(result.hasErrors()).isTrue();
        assertThat(result.errors()).anyMatch(e -> e.contains("Cycle"));
    }

    @Test
    void unresolvable_capability_is_a_warning_not_error() {
        var goal = GoalDefinition.builder("goal-a")
                .requires(List.of(GoalRequirement.capability("sms", "receive")))
                .build();

        var result = GoalGraphValidator.validate(List.of(goal), List.of());

        assertThat(result.hasErrors()).isFalse();
        assertThat(result.warnings()).anyMatch(w -> w.contains("sms[receive]")
                                                    && w.contains("no provider"));
    }

    @Test
    void capability_satisfied_by_goal_provides() {
        var provider = GoalDefinition.builder("sms-provider")
                .provides(Set.of("sms", "sms/receive"))
                .build();
        var consumer = GoalDefinition.builder("consumer")
                .requires(List.of(GoalRequirement.capability("sms", "receive")))
                .build();

        var result = GoalGraphValidator.validate(List.of(provider, consumer), List.of());

        assertThat(result.warnings()).isEmpty();
    }

    @Test
    void capability_satisfied_by_manifest_provides() {
        var goal = GoalDefinition.builder("consumer")
                .requires(List.of(GoalRequirement.capability("chat")))
                .build();
        var manifest = manifest("discord", List.of(new CapabilityDeclaration("chat")), null);

        var result = GoalGraphValidator.validate(List.of(goal), List.of(manifest));

        assertThat(result.warnings()).isEmpty();
    }

    @Test
    void unqualified_provider_satisfies_qualified_requirement() {
        var provider = GoalDefinition.builder("sms-provider")
                .provides(Set.of("sms"))
                .build();
        var consumer = GoalDefinition.builder("consumer")
                .requires(List.of(GoalRequirement.capability("sms", "receive")))
                .build();

        var result = GoalGraphValidator.validate(List.of(provider, consumer), List.of());

        assertThat(result.warnings()).isEmpty();
    }

    @Test
    void manifest_requires_with_no_provider_is_a_warning() {
        var manifest = manifest("truelayer", null,
                List.of(new RequirementDeclaration("email", null, List.of("receive"), "PSD2 consent")));

        var result = GoalGraphValidator.validate(List.of(), List.of(manifest));

        assertThat(result.hasErrors()).isFalse();
        assertThat(result.warnings()).anyMatch(w -> w.contains("truelayer")
                                                    && w.contains("email[receive]"));
    }

    @Test
    void resource_requirement_with_no_provider_produces_warning() {
        var manifest = resourceManifest("mindmap-service",
                                        null,
                                        List.of(new ConnectorManifest.RequirementDeclaration(null, "document-store", List.of(), "Needs storage")),
                                        null);

        var result = GoalGraphValidator.validate(List.of(), List.of(manifest));

        assertThat(result.hasErrors()).isFalse();
        assertThat(result.warnings()).anyMatch(w -> w.contains("mindmap-service")
                                                    && w.contains("document-store"));
    }

    @Test
    void resource_requirement_satisfied_when_provider_declares_resource() {
        var consumer = resourceManifest("mindmap-service",
                                        null,
                                        List.of(new ConnectorManifest.RequirementDeclaration(null, "document-store", List.of(), "Needs storage")),
                                        null);
        var provider = resourceManifest("sqlite-store",
                                        null, null,
                                        List.of(new ConnectorManifest.ResourceDeclaration("document-store", List.of("read", "write"))));

        var result = GoalGraphValidator.validate(List.of(), List.of(consumer, provider));

        assertThat(result.warnings()).noneMatch(w -> w.contains("document-store"));
    }

    @Test
    void capability_only_requirements_produce_no_resource_warnings() {
        var manifest = manifest("truelayer",
                                List.of(new CapabilityDeclaration("bank")),
                                List.of(new RequirementDeclaration("email", null, List.of("receive"), "PSD2 consent")));
        var emailProvider = manifest("email-google",
                                     List.of(new CapabilityDeclaration("email", List.of("receive", "send"))), null);

        var result = GoalGraphValidator.validate(List.of(), List.of(manifest, emailProvider));

        assertThat(result.warnings()).noneMatch(w -> w.contains("resource"));
    }

    @Test
    void goal_resource_requirement_with_no_provider_produces_warning() {
        var goal = GoalDefinition.builder("select-number")
                                 .requires(List.of(GoalRequirement.resource("phone-number")))
                                 .build();

        var result = GoalGraphValidator.validate(List.of(goal), List.of());

        assertThat(result.hasErrors()).isFalse();
        assertThat(result.warnings()).anyMatch(w -> w.contains("select-number")
                                                    && w.contains("phone-number"));
    }

    @Test
    void goal_resource_requirement_satisfied_by_manifest_resource() {
        var goal = GoalDefinition.builder("select-number")
                                 .requires(List.of(GoalRequirement.resource("phone-number")))
                                 .build();
        var provider = resourceManifest("numbrrs",
                                        null, null,
                                        List.of(new ConnectorManifest.ResourceDeclaration("phone-number", List.of("list"))));

        var result = GoalGraphValidator.validate(List.of(goal), List.of(provider));

        assertThat(result.warnings()).noneMatch(w -> w.contains("phone-number"));
    }


    private static ConnectorManifest manifest(String id,
                                               List<CapabilityDeclaration> provides,
                                               List<RequirementDeclaration> requires) {
        return new ConnectorManifest(new ConnectorManifest.ConnectorDeclaration(
                id, "test", "Test connector", null, null, null, requires, provides, null, null, null));
    }

    private static ConnectorManifest resourceManifest(String id,
                                                      List<ConnectorManifest.CapabilityDeclaration> provides,
                                                      List<ConnectorManifest.RequirementDeclaration> requires,
                                                      List<ConnectorManifest.ResourceDeclaration> resources) {
        return new ConnectorManifest(new ConnectorManifest.ConnectorDeclaration(
                id, "test", "Test connector", null, null, null, requires, provides, resources, null, null));
    }

}
