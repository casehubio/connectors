package io.casehub.connectors.lifecycle;

import io.casehub.desiredstate.goal.GoalPlanner;
import io.casehub.desiredstate.goal.GoalRegistry;
import io.casehub.desiredstate.goal.GoalStateEvaluator;
import io.casehub.desiredstate.goal.playbook.GoalPreFlightAdapter;
import io.casehub.desiredstate.goal.playbook.PreFlightSequence;

import java.util.Optional;

public class GoalBackedPreFlight {

    private final GoalRegistry registry;
    private final GoalPlanner planner;
    private final GoalPreFlightAdapter adapter;
    private final GoalStateEvaluator evaluator;

    public GoalBackedPreFlight(GoalRegistry registry, GoalPlanner planner,
                                GoalPreFlightAdapter adapter, GoalStateEvaluator evaluator) {
        this.registry = registry;
        this.planner = planner;
        this.adapter = adapter;
        this.evaluator = evaluator;
    }

    public Optional<PreFlightSequence> resolve(String targetGoal) {
        if (registry.resolve(targetGoal).isEmpty()) {
            return Optional.empty();
        }
        var graph = planner.plan(targetGoal, registry, evaluator);
        return Optional.of(adapter.adapt(graph));
    }
}
