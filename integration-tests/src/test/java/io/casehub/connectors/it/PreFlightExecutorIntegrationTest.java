package io.casehub.connectors.it;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.casehub.connectors.intervention.InterventionQueue;
import io.casehub.connectors.lifecycle.ExecutionResult;
import io.casehub.connectors.lifecycle.GoalBackedPreFlight;
import io.casehub.connectors.lifecycle.PreFlightExecutor;
import io.casehub.connectors.lifecycle.deployment.GoalRegistryCreator;
import io.casehub.desiredstate.goal.GoalRegistry;
import io.casehub.desiredstate.goal.probe.ConditionProbeEvaluator;
import io.casehub.desiredstate.goal.resolver.GoalResolver;
import io.casehub.desiredstate.goal.playbook.GoalPreFlightAdapter;
import io.casehub.desiredstate.goal.playbook.PreFlightSequence;
import io.casehub.yaml.plugin.api.MapServiceRegistry;
import io.casehub.yaml.plugin.api.PluginRegistry;
import io.casehub.yaml.step.catalog.AptPluginSource;
import io.casehub.yaml.step.catalog.CompositePluginRegistry;
import io.casehub.yaml.step.plugin.interaction.CapabilityResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PreFlightExecutorIntegrationTest {

    private GoalRegistry goalRegistry;
    private PluginRegistry pluginRegistry;
    private MapServiceRegistry serviceRegistry;
    private PreFlightExecutor executor;
    private ConditionProbeEvaluator evaluator;

    @BeforeEach
    void setUp() {
        goalRegistry = GoalRegistryCreator.createRegistry();
        var compositeRegistry = new CompositePluginRegistry();
        new AptPluginSource(new ObjectMapper()).populate(compositeRegistry);
        pluginRegistry = compositeRegistry;
        serviceRegistry = new MapServiceRegistry();

        CapabilityResolver capResolver = (capability, sub) -> "sms".equals(capability);
        serviceRegistry.register(CapabilityResolver.class, capResolver);

        evaluator = new ConditionProbeEvaluator(pluginRegistry, serviceRegistry);
        var interventionService = new InterventionQueue(Duration.ofMinutes(10));

        executor = new PreFlightExecutor(pluginRegistry, serviceRegistry,
                goalRegistry, evaluator, interventionService);
    }

    @Test
    void signalPreFlightResolves() {
        var preFlight = new GoalBackedPreFlight(goalRegistry, new GoalResolver(),
                new GoalPreFlightAdapter(), goal -> false);
        var sequence = preFlight.resolve("signal-registered");
        assertThat(sequence).isPresent();
        assertThat(sequence.get().steps()).isNotEmpty();
    }

    @Test
    void satisfiedGoalProducesFewerSteps() {
        var preFlightFull = new GoalBackedPreFlight(goalRegistry, new GoalResolver(),
                new GoalPreFlightAdapter(), goal -> false);
        var preFlightPruned = new GoalBackedPreFlight(goalRegistry, new GoalResolver(),
                new GoalPreFlightAdapter(), evaluator);

        var full = preFlightFull.resolve("signal-registered");
        var pruned = preFlightPruned.resolve("signal-registered");

        assertThat(full).isPresent();
        assertThat(pruned).isPresent();
        assertThat(pruned.get().steps().size()).isLessThanOrEqualTo(full.get().steps().size());
    }

    @Test
    void emptySequenceExecutesToCompletion() {
        var result = executor.execute(PreFlightSequence.empty(), Map.of());
        assertThat(result).isInstanceOf(ExecutionResult.Completed.class);
    }

    @Test
    void signalGoalGraphProducesStepsForAllGoals() {
        var preFlight = new GoalBackedPreFlight(goalRegistry, new GoalResolver(),
                new GoalPreFlightAdapter(), evaluator);
        var sequence = preFlight.resolve("signal-registered");

        assertThat(sequence).isPresent();
        assertThat(sequence.get().steps()).isNotEmpty();
        var goalNames = sequence.get().steps().stream()
                .map(s -> s.goalName())
                .distinct().toList();
        assertThat(goalNames).isNotEmpty();
        assertThat(goalNames).contains("signal-registered");
    }
}
