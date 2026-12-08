package io.casehub.connectors.lifecycle.deployment;

import io.casehub.desiredstate.goal.GoalDefinition;
import io.casehub.desiredstate.goal.GoalRegistry;
import io.casehub.desiredstate.goal.InMemoryGoalRegistry;
import io.casehub.desiredstate.goal.yaml.GoalDiscovery;
import io.casehub.desiredstate.goal.yaml.GoalYamlParser;
import io.quarkus.arc.BeanCreator;
import io.quarkus.arc.SyntheticCreationalContext;

import java.io.IOException;
import java.net.JarURLConnection;
import java.util.ArrayList;
import java.util.List;

public class GoalRegistryCreator implements BeanCreator<GoalRegistry> {

    @Override
    public GoalRegistry create(SyntheticCreationalContext<GoalRegistry> context) {
        return createRegistry();
    }

    public static GoalRegistry createRegistry() {
        var registry = new InMemoryGoalRegistry();
        for (var goal : discoverGoals()) {
            registry.register(goal);
        }
        return registry;
    }

    static List<GoalDefinition> discoverGoals() {
        var parser = new GoalYamlParser();
        var cl = Thread.currentThread().getContextClassLoader();
        var goals = new ArrayList<GoalDefinition>();
        try {
            var urls = cl.getResources("META-INF/desiredstate/goals/");
            while (urls.hasMoreElements()) {
                var url = urls.nextElement();
                if ("jar".equals(url.getProtocol())) {
                    var jarConn = (JarURLConnection) url.openConnection();
                    try (var jar = jarConn.getJarFile()) {
                        var entries = jar.entries();
                        while (entries.hasMoreElements()) {
                            var entry = entries.nextElement();
                            if (entry.getName().startsWith("META-INF/desiredstate/goals/")
                                && (entry.getName().endsWith(".yaml") || entry.getName().endsWith(".yml"))) {
                                try (var is = cl.getResourceAsStream(entry.getName())) {
                                    if (is != null) { goals.add(parser.parse(is).goal()); }
                                }
                            }
                        }
                    }
                } else if ("file".equals(url.getProtocol())) {
                    goals.addAll(new GoalDiscovery().discover(cl));
                    break;
                }
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed to discover goal definitions", e);
        }
        return goals;
    }
}
