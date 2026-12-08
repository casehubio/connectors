package io.casehub.connectors.it;

import io.casehub.connectors.lifecycle.GoalBackedPreFlight;
import io.casehub.connectors.lifecycle.ConnectorManifestLoader;
import io.casehub.connectors.lifecycle.ConnectorRegistry;
import io.casehub.connectors.lifecycle.ConnectorStatus;
import io.casehub.connectors.lifecycle.DependencyResolver;
import io.casehub.connectors.lifecycle.deployment.GoalRegistryCreator;
import io.casehub.desiredstate.goal.GoalRegistry;
import io.casehub.desiredstate.goal.GoalStateEvaluator;
import io.casehub.desiredstate.goal.playbook.GoalPreFlightAdapter;
import io.casehub.desiredstate.goal.playbook.PreFlightSequence;
import io.casehub.desiredstate.goal.playbook.PreFlightStep;
import io.casehub.desiredstate.goal.resolver.GoalResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class GoalPreFlightIntegrationTest {

    private GoalBackedPreFlight preFlight;

    @BeforeEach
    void setUp() {
        GoalRegistry registry = GoalRegistryCreator.createRegistry();
        GoalStateEvaluator evaluator = goal -> false;
        var planner = new GoalResolver();
        var adapter = new GoalPreFlightAdapter();

        preFlight = new GoalBackedPreFlight(registry, planner, adapter, evaluator);
    }

    @Test
    void resolves_signal_registered_goal_chain() {
        var result = preFlight.resolve("signal-registered");

        assertThat(result).isPresent();
        PreFlightSequence sequence = result.get();
        assertThat(sequence.steps()).isNotEmpty();

        List<String> goalNames = sequence.steps().stream()
                .map(PreFlightStep::goalName)
                .distinct()
                .toList();

        assertThat(goalNames).contains("signal-cli-installed", "signal-registered");

        int cliInstalledIdx = goalNames.indexOf("signal-cli-installed");
        int registeredIdx = goalNames.indexOf("signal-registered");
        assertThat(cliInstalledIdx).isLessThan(registeredIdx);
    }

    @Test
    void returns_empty_for_unknown_goal() {
        var result = preFlight.resolve("nonexistent-goal");

        assertThat(result).isEmpty();
    }

    @Test
    void existing_setup_playbook_path_unaffected() {
        var manifests = ConnectorManifestLoader.discoverFromClasspath();
        var resolver = new DependencyResolver(manifests);
        var registry = new ConnectorRegistry();
        for (var m : manifests) {
            registry.register(m, ConnectorStatus.UNCONFIGURED);
        }

        var unmet = resolver.unmetRequirements("truelayer", registry);
        assertThat(unmet).isNotEmpty();
    }
}
