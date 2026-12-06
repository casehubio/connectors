package io.casehub.connectors.lifecycle.deployment;

import io.casehub.desiredstate.goal.GoalDefinition;
import io.quarkus.builder.item.SimpleBuildItem;

import java.util.List;

public final class GoalBuildItem extends SimpleBuildItem {

    private final List<GoalDefinition> goals;

    public GoalBuildItem(List<GoalDefinition> goals) {
        this.goals = List.copyOf(goals);
    }

    public List<GoalDefinition> getGoals() {
        return goals;
    }
}
