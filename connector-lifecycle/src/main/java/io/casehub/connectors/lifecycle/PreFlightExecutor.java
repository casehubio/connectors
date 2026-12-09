package io.casehub.connectors.lifecycle;

import io.casehub.connectors.intervention.InterventionService;
import io.casehub.desiredstate.goal.GoalRegistry;
import io.casehub.desiredstate.goal.GoalStateEvaluator;
import io.casehub.desiredstate.goal.playbook.PreFlightSequence;
import io.casehub.desiredstate.goal.playbook.PreFlightStep;
import io.casehub.yaml.plugin.api.PluginRegistry;
import io.casehub.yaml.plugin.api.Result;
import io.casehub.yaml.plugin.api.ServiceRegistry;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class PreFlightExecutor {

    private final PluginRegistry pluginRegistry;
    private final ServiceRegistry serviceRegistry;
    private final GoalRegistry goalRegistry;
    private final GoalStateEvaluator evaluator;
    private final InterventionService interventionService;

    public PreFlightExecutor(PluginRegistry pluginRegistry,
                              ServiceRegistry serviceRegistry,
                              GoalRegistry goalRegistry,
                              GoalStateEvaluator evaluator,
                              InterventionService interventionService) {
        this.pluginRegistry = pluginRegistry;
        this.serviceRegistry = serviceRegistry;
        this.goalRegistry = goalRegistry;
        this.evaluator = evaluator;
        this.interventionService = interventionService;
    }

    public ExecutionResult execute(PreFlightSequence sequence, Map<String, Object> seedVariables) {
        return run(sequence.steps(), new VariableContext(seedVariables), 0);
    }

    /**
     * @param resumeFromIndex position of the first remaining step in the original sequence —
     *                        typically {@code interventionResult.stepIndex() + 1}
     */
    public ExecutionResult resume(List<PreFlightStep> remainingSteps, Map<String, Object> variables,
                                  int resumeFromIndex) {
        return run(remainingSteps, new VariableContext(variables), resumeFromIndex);
    }

    private ExecutionResult run(List<PreFlightStep> steps, VariableContext context, int offset) {
        Set<String> satisfiedGoals = new HashSet<>();

        for (int i = 0; i < steps.size(); i++) {
            var step = steps.get(i);
            int globalIndex = offset + i;

            if (step.condition() != null) {
                var interpolated = context.interpolate(Map.of("__cond__", step.condition()));
                var value = (String) interpolated.get("__cond__");
                if (value == null || value.isEmpty() || "false".equals(value)) {
                    continue;
                }
            }

            if (satisfiedGoals.contains(step.goalName())) {
                continue;
            }
            var goalDef = goalRegistry.resolve(step.goalName());
            if (goalDef.isPresent() && evaluator.isSatisfied(goalDef.get())) {
                satisfiedGoals.add(step.goalName());
                continue;
            }

            var interpolatedParams = context.interpolate(step.params());

            var definition = pluginRegistry.resolve(step.stepType());
            if (definition.isEmpty()) {
                return new ExecutionResult.Failed(globalIndex, step,
                        "Unknown step type: " + step.stepType(), context.snapshot());
            }

            Result result;
            try {
                result = definition.get().action().execute(interpolatedParams, serviceRegistry);
            } catch (Exception e) {
                return new ExecutionResult.Failed(globalIndex, step,
                        java.util.Objects.toString(e.getMessage(), e.getClass().getSimpleName()),
                        context.snapshot());
            }

            if (result.isSkipped()) {
                continue;
            }

            if (result.isSuccess()) {
                var capture = step.params().get("capture");
                var namespace = capture instanceof String s ? s : step.stepType();
                context.capture(namespace, result.output());
                reEvaluateGoals(steps.subList(i + 1, steps.size()), satisfiedGoals);
            } else if (result instanceof Result.Failure failure) {
                if (step.failureHandler() != null
                    && "request-intervention".equals(step.failureHandler().stepType())) {
                    var handlerParams = context.interpolate(step.failureHandler().params());
                    var reason = handlerParams.getOrDefault("reason", failure.message()).toString();
                    var intervention = interventionService.submit(
                            step.goalName() + "/" + step.stepType(), reason, null);
                    return new ExecutionResult.InterventionRequired(
                            intervention.id(), reason, globalIndex,
                            context.snapshot(),
                            steps.subList(i + 1, steps.size()));
                }
                return new ExecutionResult.Failed(globalIndex, step,
                        failure.message(), context.snapshot());
            }
        }

        return new ExecutionResult.Completed(context.snapshot());
    }

    private void reEvaluateGoals(List<PreFlightStep> remaining, Set<String> satisfiedGoals) {
        remaining.stream()
                .map(PreFlightStep::goalName)
                .distinct()
                .filter(name -> !satisfiedGoals.contains(name))
                .forEach(name -> goalRegistry.resolve(name)
                        .filter(evaluator::isSatisfied)
                        .ifPresent(g -> satisfiedGoals.add(name)));
    }
}
