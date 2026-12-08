package io.casehub.connectors.lifecycle.deployment;

import io.casehub.desiredstate.goal.GoalDefinition;
import io.casehub.desiredstate.goal.GoalRegistry;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class GoalRegistryCreatorTest {

    @Test
    void discovers_signal_goals_from_classpath() {
        List<GoalDefinition> goals = GoalRegistryCreator.discoverGoals();

        assertThat(goals).isNotEmpty();
        assertThat(goals).extracting(GoalDefinition::name)
                .contains("signal-cli-installed", "signal-cli-running", "signal-registered");
    }

    @Test
    void populates_registry_with_discovered_goals() {
        GoalRegistry registry = GoalRegistryCreator.createRegistry();

        assertThat(registry.resolve("signal-registered")).isPresent();
        assertThat(registry.resolve("signal-cli-installed")).isPresent();
        assertThat(registry.resolve("signal-cli-running")).isPresent();
        assertThat(registry.all()).hasSizeGreaterThanOrEqualTo(6);
    }

    @Test
    void capability_lookup_finds_signal_number_providers() {
        GoalRegistry registry = GoalRegistryCreator.createRegistry();

        var candidates = registry.findByCapability("signal-number");
        assertThat(candidates).isNotEmpty();
        assertThat(candidates).extracting(GoalDefinition::name)
                .containsAnyOf("signal-phone-manual", "signal-phone-from-provider");
    }
}
