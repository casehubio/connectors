package io.casehub.connectors.lifecycle;

import io.casehub.desiredstate.goal.playbook.PreFlightStep;

import java.util.List;
import java.util.Map;

public sealed interface ExecutionResult
        permits ExecutionResult.Completed, ExecutionResult.Failed, ExecutionResult.InterventionRequired {

    record Completed(Map<String, Object> variables) implements ExecutionResult {
        public Completed {
            variables = Map.copyOf(variables);
        }
    }

    record Failed(int stepIndex, PreFlightStep step,
                  String error, Map<String, Object> variables) implements ExecutionResult {
        public Failed {
            variables = Map.copyOf(variables);
        }
    }

    record InterventionRequired(
            String interventionId,
            String reason,
            int stepIndex,
            Map<String, Object> variables,
            List<PreFlightStep> remainingSteps) implements ExecutionResult {
        public InterventionRequired {
            variables = Map.copyOf(variables);
            remainingSteps = List.copyOf(remainingSteps);
        }
    }
}
