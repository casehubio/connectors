package io.casehub.connectors.it;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.casehub.connectors.lifecycle.ConnectorManifestLoader;
import io.casehub.connectors.lifecycle.ConnectorRegistry;
import io.casehub.connectors.lifecycle.ConnectorStatus;
import io.casehub.connectors.lifecycle.DependencyResolver;
import io.casehub.connectors.lifecycle.GoalBackedPreFlight;
import io.casehub.connectors.lifecycle.deployment.GoalRegistryCreator;
import io.casehub.desiredstate.goal.GoalRegistry;
import io.casehub.desiredstate.goal.GoalStateEvaluator;
import io.casehub.desiredstate.goal.playbook.GoalPreFlightAdapter;
import io.casehub.desiredstate.goal.playbook.PreFlightSequence;
import io.casehub.desiredstate.goal.playbook.PreFlightStep;
import io.casehub.desiredstate.goal.probe.ConditionProbeEvaluator;
import io.casehub.desiredstate.goal.resolver.GoalResolver;
import io.casehub.yaml.plugin.api.MapServiceRegistry;
import io.casehub.yaml.plugin.api.PluginRegistry;
import io.casehub.yaml.step.catalog.AptPluginSource;
import io.casehub.yaml.step.catalog.CompositePluginRegistry;
import io.casehub.yaml.step.plugin.interaction.CapabilityResolver;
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

    private static PluginRegistry populatedPluginRegistry() {
        var registry = new CompositePluginRegistry();
        new AptPluginSource(new ObjectMapper()).populate(registry);
        return registry;
    }

    @Test
    void apt_plugin_source_discovers_signal_goal_step_types() {
        var registry = populatedPluginRegistry();

        assertThat(registry.resolve("command-check")).isPresent();
        assertThat(registry.resolve("json-rpc")).isPresent();
        assertThat(registry.resolve("capability-check")).isPresent();
        assertThat(registry.resolve("wait-for-sms")).isPresent();
        assertThat(registry.resolve("select-number")).isPresent();
    }

    @Test
    void condition_evaluator_resolves_step_types_from_populated_registry() {
        var                pluginRegistry  = populatedPluginRegistry();
        var                serviceRegistry = new MapServiceRegistry();
        CapabilityResolver resolver        = (capability, sub) -> "sms".equals(capability);
        serviceRegistry.register(CapabilityResolver.class, resolver);

        var evaluator    = new ConditionProbeEvaluator(pluginRegistry, serviceRegistry);
        var goalRegistry = GoalRegistryCreator.createRegistry();

        var smsGoal = goalRegistry.resolve("sms-receive").orElseThrow();
        assertThat(evaluator.isSatisfied(smsGoal)).isTrue();
    }

    @Test
    void satisfied_goal_produces_shorter_sequence() {
        var                pluginRegistry  = populatedPluginRegistry();
        var                serviceRegistry = new MapServiceRegistry();
        CapabilityResolver resolver        = (capability, sub) -> "sms".equals(capability);
        serviceRegistry.register(CapabilityResolver.class, resolver);

        var evaluator    = new ConditionProbeEvaluator(pluginRegistry, serviceRegistry);
        var goalRegistry = GoalRegistryCreator.createRegistry();

        var withEvaluation    = new GoalBackedPreFlight(goalRegistry, new GoalResolver(), new GoalPreFlightAdapter(), evaluator);
        var withoutEvaluation = new GoalBackedPreFlight(goalRegistry, new GoalResolver(), new GoalPreFlightAdapter(), goal -> false);

        var fullResult  = withoutEvaluation.resolve("sms-receive");
        var shortResult = withEvaluation.resolve("sms-receive");

        assertThat(fullResult).isPresent();
        assertThat(fullResult.get().steps()).isNotEmpty();

        assertThat(shortResult).isPresent();
        assertThat(shortResult.get().steps()).isEmpty();
    }

}
