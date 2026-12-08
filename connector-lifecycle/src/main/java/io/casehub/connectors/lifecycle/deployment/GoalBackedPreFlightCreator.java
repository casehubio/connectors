package io.casehub.connectors.lifecycle.deployment;

import io.casehub.connectors.lifecycle.GoalBackedPreFlight;
import io.casehub.desiredstate.goal.GoalRegistry;
import io.casehub.desiredstate.goal.GoalStateEvaluator;
import io.casehub.desiredstate.goal.playbook.GoalPreFlightAdapter;
import io.casehub.desiredstate.goal.probe.ConditionProbeEvaluator;
import io.casehub.desiredstate.goal.resolver.GoalResolver;
import io.casehub.yaml.plugin.api.MapServiceRegistry;
import io.casehub.yaml.plugin.api.PluginRegistry;
import io.casehub.yaml.plugin.api.ServiceRegistry;
import io.casehub.yaml.step.catalog.AptPluginSource;
import io.casehub.yaml.step.catalog.CompositePluginRegistry;
import io.quarkus.arc.BeanCreator;
import io.quarkus.arc.SyntheticCreationalContext;

public class GoalBackedPreFlightCreator implements BeanCreator<GoalBackedPreFlight> {

    @Override
    public GoalBackedPreFlight create(SyntheticCreationalContext<GoalBackedPreFlight> context) {
        var goalRegistry = io.quarkus.arc.Arc.container().select(GoalRegistry.class).get();

        PluginRegistry     pluginRegistry  = resolvePluginRegistry();
        ServiceRegistry    serviceRegistry = resolveServiceRegistry();
        GoalStateEvaluator evaluator       = new ConditionProbeEvaluator(pluginRegistry, serviceRegistry);

        return new GoalBackedPreFlight(
                goalRegistry,
                new GoalResolver(),
                new GoalPreFlightAdapter(),
                evaluator);
    }

    private PluginRegistry resolvePluginRegistry() {
        try {
            var instance = io.quarkus.arc.Arc.container().select(PluginRegistry.class);
            if (instance.isResolvable()) {
                return instance.get();
            }
        } catch (Exception ignored) {}
        var registry = new CompositePluginRegistry();
        new AptPluginSource(new com.fasterxml.jackson.databind.ObjectMapper()).populate(registry);
        return registry;
    }

    private ServiceRegistry resolveServiceRegistry() {
        try {
            var instance = io.quarkus.arc.Arc.container().select(ServiceRegistry.class);
            if (instance.isResolvable()) {
                return instance.get();
            }
        } catch (Exception ignored) {}
        return new MapServiceRegistry();
    }

}
