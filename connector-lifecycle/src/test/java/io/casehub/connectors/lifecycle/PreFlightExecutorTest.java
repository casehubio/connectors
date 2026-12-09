package io.casehub.connectors.lifecycle;

import io.casehub.connectors.intervention.InterventionQueue;
import io.casehub.connectors.intervention.InterventionService;
import io.casehub.desiredstate.goal.ConditionProbe;
import io.casehub.desiredstate.goal.GoalDefinition;
import io.casehub.desiredstate.goal.InMemoryGoalRegistry;
import io.casehub.desiredstate.goal.playbook.PreFlightSequence;
import io.casehub.desiredstate.goal.playbook.PreFlightStep;
import io.casehub.desiredstate.goal.probe.ConditionProbeEvaluator;
import io.casehub.yaml.plugin.api.Definition;
import io.casehub.yaml.plugin.api.MapServiceRegistry;
import io.casehub.yaml.plugin.api.PluginRegistry;
import io.casehub.yaml.plugin.api.Result;
import io.casehub.yaml.plugin.api.ServiceRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class PreFlightExecutorTest {

    private TestPluginRegistry pluginRegistry;
    private ServiceRegistry serviceRegistry;
    private InMemoryGoalRegistry goalRegistry;
    private ConditionProbeEvaluator evaluator;
    private InterventionService interventionService;
    private PreFlightExecutor executor;

    @BeforeEach
    void setUp() {
        pluginRegistry = new TestPluginRegistry();
        serviceRegistry = new MapServiceRegistry();
        goalRegistry = new InMemoryGoalRegistry();
        evaluator = new ConditionProbeEvaluator(pluginRegistry, serviceRegistry);
        interventionService = new InterventionQueue(Duration.ofMinutes(10));
        executor = new PreFlightExecutor(pluginRegistry, serviceRegistry,
                goalRegistry, evaluator, interventionService);
    }

    @Test
    void happyPathExecutesAllStepsWithVariableFlow() {
        pluginRegistry.register(Definition.of("select-number")
                .description("select")
                .execute((params, svc) -> Result.of(Map.of("number", "+447000000001")))
                .build());
        pluginRegistry.register(Definition.of("wait-for-sms")
                .description("wait")
                .execute((params, svc) -> {
                    assertThat(params.get("to")).isEqualTo("+447000000001");
                    return Result.of(Map.of("code", "123-456"));
                })
                .build());
        pluginRegistry.register(Definition.of("json-rpc")
                .description("rpc")
                .execute((params, svc) -> {
                    assertThat(params.get("verificationCode")).isEqualTo("123-456");
                    return Result.of(Map.of());
                })
                .build());

        var steps = List.of(
                new PreFlightStep("phone-goal", "select-number",
                        Map.of("capability", "number-info"), null),
                new PreFlightStep("register-goal", "wait-for-sms",
                        Map.of("to", "${select-number.number}", "pattern", ".*", "capture", "verification"), null),
                new PreFlightStep("register-goal", "json-rpc",
                        Map.of("verificationCode", "${verification.code}"), null));

        var result = executor.execute(new PreFlightSequence(steps), Map.of());

        assertThat(result).isInstanceOf(ExecutionResult.Completed.class);
        var completed = (ExecutionResult.Completed) result;
        assertThat(completed.variables()).containsEntry("select-number.number", "+447000000001");
        assertThat(completed.variables()).containsEntry("verification.code", "123-456");
    }

    @Test
    void preSatisfiedGoalSkipsItsSteps() {
        pluginRegistry.register(Definition.of("command-check")
                .description("check")
                .execute((params, svc) -> Result.of(Map.of()))
                .build());
        pluginRegistry.register(Definition.of("json-rpc")
                .description("rpc")
                .execute((params, svc) -> Result.of(Map.of("done", "true")))
                .build());

        goalRegistry.register(GoalDefinition.builder("already-done")
                .satisfiedWhen(List.of(ConditionProbe.of("command-check", Map.of())))
                .build());

        var steps = List.of(
                new PreFlightStep("already-done", "command-check", Map.of(), null),
                new PreFlightStep("other-goal", "json-rpc", Map.of(), null));

        var result = executor.execute(new PreFlightSequence(steps), Map.of());

        assertThat(result).isInstanceOf(ExecutionResult.Completed.class);
        var completed = (ExecutionResult.Completed) result;
        assertThat(completed.variables()).containsEntry("json-rpc.done", "true");
        assertThat(completed.variables()).doesNotContainKey("command-check.done");
    }

    @Test
    void failureWithInterventionHandlerReturnsInterventionRequired() {
        pluginRegistry.register(Definition.of("json-rpc")
                .description("rpc")
                .execute((params, svc) -> Result.failed("Connection refused"))
                .build());

        var handler = new PreFlightStep.FailureHandler("request-intervention",
                Map.of("reason", "Signal registration blocked"));
        var steps = List.of(
                new PreFlightStep("register", "json-rpc", Map.of(), null, handler));

        var result = executor.execute(new PreFlightSequence(steps), Map.of());

        assertThat(result).isInstanceOf(ExecutionResult.InterventionRequired.class);
        var intervention = (ExecutionResult.InterventionRequired) result;
        assertThat(intervention.reason()).isEqualTo("Signal registration blocked");
        assertThat(intervention.interventionId()).isNotNull();
        assertThat(intervention.remainingSteps()).isEmpty();
    }

    @Test
    void failureWithoutHandlerReturnsFailed() {
        pluginRegistry.register(Definition.of("json-rpc")
                .description("rpc")
                .execute((params, svc) -> Result.failed("Timeout"))
                .build());

        var steps = List.of(
                new PreFlightStep("goal", "json-rpc", Map.of(), null));

        var result = executor.execute(new PreFlightSequence(steps), Map.of());

        assertThat(result).isInstanceOf(ExecutionResult.Failed.class);
        var failed = (ExecutionResult.Failed) result;
        assertThat(failed.error()).isEqualTo("Timeout");
        assertThat(failed.stepIndex()).isEqualTo(0);
    }

    @Test
    void unknownStepTypeReturnsFailed() {
        var steps = List.of(
                new PreFlightStep("goal", "nonexistent-type", Map.of(), null));

        var result = executor.execute(new PreFlightSequence(steps), Map.of());

        assertThat(result).isInstanceOf(ExecutionResult.Failed.class);
        var failed = (ExecutionResult.Failed) result;
        assertThat(failed.error()).contains("Unknown step type");
    }

    @Test
    void conditionFalseSkipsStep() {
        pluginRegistry.register(Definition.of("json-rpc")
                .description("rpc")
                .execute((params, svc) -> Result.of(Map.of("ran", "true")))
                .build());

        var steps = List.of(
                new PreFlightStep("goal", "json-rpc", Map.of(), "false"),
                new PreFlightStep("goal", "json-rpc", Map.of(), null));

        var result = executor.execute(new PreFlightSequence(steps), Map.of());
        assertThat(result).isInstanceOf(ExecutionResult.Completed.class);
        var completed = (ExecutionResult.Completed) result;
        assertThat(completed.variables()).containsEntry("json-rpc.ran", "true");
    }

    @Test
    void resumeFromInterventionSnapshot() {
        pluginRegistry.register(Definition.of("json-rpc")
                .description("rpc")
                .execute((params, svc) -> {
                    assertThat(params.get("code")).isEqualTo("999");
                    return Result.of(Map.of());
                })
                .build());

        var remainingSteps = List.of(
                new PreFlightStep("goal", "json-rpc",
                        Map.of("code", "${verification.code}"), null));
        var variables = Map.<String, Object>of("verification.code", "999");

        var result = executor.resume(remainingSteps, variables, 0);

        assertThat(result).isInstanceOf(ExecutionResult.Completed.class);
    }

    @Test
    void resumeStepIndexIsRelativeToOriginalSequence() {
        pluginRegistry.register(Definition.of("json-rpc")
                                          .description("rpc")
                                          .execute((params, svc) -> Result.failed("Timeout"))
                                          .build());

        // Simulate: original 4-step sequence, intervention at step 2,
        // so remainingSteps starts at index 3 in the original sequence.
        var remainingSteps = List.of(
                new PreFlightStep("goal", "json-rpc", Map.of(), null));
        var variables       = Map.<String, Object>of();
        int resumeFromIndex = 3;

        var result = executor.resume(remainingSteps, variables, resumeFromIndex);

        assertThat(result).isInstanceOf(ExecutionResult.Failed.class);
        var failed = (ExecutionResult.Failed) result;
        assertThat(failed.stepIndex()).isEqualTo(3);
    }

    @Test
    void resumeAfterInterventionPreservesAbsoluteStepIndex() {
        pluginRegistry.register(Definition.of("setup-step")
                                          .description("setup")
                                          .execute((params, svc) -> Result.of(Map.of("ready", "true")))
                                          .build());
        pluginRegistry.register(Definition.of("failing-step")
                                          .description("fails with intervention")
                                          .execute((params, svc) -> Result.failed("Needs manual action"))
                                          .build());
        pluginRegistry.register(Definition.of("final-step")
                                          .description("final")
                                          .execute((params, svc) -> Result.failed("Also fails"))
                                          .build());

        var handler = new PreFlightStep.FailureHandler("request-intervention",
                                                       Map.of("reason", "Manual action required"));
        var steps = List.of(
                new PreFlightStep("goal-a", "setup-step", Map.of(), null),
                new PreFlightStep("goal-b", "setup-step", Map.of(), null),
                new PreFlightStep("goal-c", "failing-step", Map.of(), null, handler),
                new PreFlightStep("goal-d", "final-step", Map.of(), null));

        var executeResult = executor.execute(new PreFlightSequence(steps), Map.of());
        assertThat(executeResult).isInstanceOf(ExecutionResult.InterventionRequired.class);
        var intervention = (ExecutionResult.InterventionRequired) executeResult;
        assertThat(intervention.stepIndex()).isEqualTo(2);

        var resumeResult = executor.resume(
                intervention.remainingSteps(),
                intervention.variables(),
                intervention.stepIndex() + 1);

        assertThat(resumeResult).isInstanceOf(ExecutionResult.Failed.class);
        var failed = (ExecutionResult.Failed) resumeResult;
        assertThat(failed.stepIndex()).isEqualTo(3);
    }

    @Test
    void emptySequenceReturnsCompleted() {
        var result = executor.execute(PreFlightSequence.empty(), Map.of());
        assertThat(result).isInstanceOf(ExecutionResult.Completed.class);
    }

    @Test
    void midExecutionGoalPruning() {
        pluginRegistry.register(Definition.of("setup-step")
                .description("setup")
                .execute((params, svc) -> Result.of(Map.of("ready", "true")))
                .build());
        pluginRegistry.register(Definition.of("probe-check")
                .description("probe")
                .execute((params, svc) -> Result.of(Map.of()))
                .build());
        pluginRegistry.register(Definition.of("redundant-step")
                .description("redundant")
                .execute((params, svc) -> {
                    throw new AssertionError("Should not be called — goal was pruned");
                })
                .build());

        goalRegistry.register(GoalDefinition.builder("downstream-goal")
                .satisfiedWhen(List.of(ConditionProbe.of("probe-check", Map.of())))
                .build());

        var steps = List.of(
                new PreFlightStep("upstream-goal", "setup-step", Map.of(), null),
                new PreFlightStep("downstream-goal", "redundant-step", Map.of(), null));

        var result = executor.execute(new PreFlightSequence(steps), Map.of());

        assertThat(result).isInstanceOf(ExecutionResult.Completed.class);
    }

    static class TestPluginRegistry implements PluginRegistry {
        private final Map<String, Definition> definitions = new LinkedHashMap<>();

        @Override
        public void register(Definition definition) {
            definitions.put(definition.name(), definition);
        }

        @Override
        public Optional<Definition> unregister(String actionName) {
            return Optional.ofNullable(definitions.remove(actionName));
        }

        @Override
        public Optional<Definition> resolve(String actionName) {
            return Optional.ofNullable(definitions.get(actionName));
        }

        @Override
        public Set<String> availableActions() {
            return Set.copyOf(definitions.keySet());
        }
    }
}
