package io.casehub.connectors.lifecycle.deployment;

import io.casehub.connectors.lifecycle.ConnectorManifest;
import io.casehub.desiredstate.goal.GoalDefinition;
import io.casehub.desiredstate.goal.GoalRequirement;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class GoalGraphValidator {

    public record ValidationResult(List<String> errors, List<String> warnings) {
        public boolean hasErrors() { return !errors.isEmpty(); }
    }

    public static ValidationResult validate(List<GoalDefinition> goals,
                                             List<ConnectorManifest> manifests) {
        var errors = new ArrayList<String>();
        var warnings = new ArrayList<String>();

        var goalNames = collectGoalNames(goals, errors);
        checkDanglingNamedRefs(goals, goalNames, errors);
        checkCycles(goals, goalNames, errors);
        checkUnresolvableCapabilities(goals, manifests, warnings);
        checkUnresolvableResources(manifests, warnings);

        return new ValidationResult(List.copyOf(errors), List.copyOf(warnings));
    }

    private static Set<String> collectGoalNames(List<GoalDefinition> goals,
                                                 List<String> errors) {
        var seen = new HashMap<String, String>();
        var names = new HashSet<String>();
        for (var goal : goals) {
            var prev = seen.put(goal.name(), goal.description());
            if (prev != null) {
                errors.add("Duplicate goal name '" + goal.name() + "'");
            }
            names.add(goal.name());
        }
        return Set.copyOf(names);
    }

    private static void checkDanglingNamedRefs(List<GoalDefinition> goals,
                                                Set<String> goalNames,
                                                List<String> errors) {
        for (var goal : goals) {
            for (var req : goal.requires()) {
                if (req instanceof GoalRequirement.Named named) {
                    if (!goalNames.contains(named.goalName())) {
                        errors.add("Goal '" + goal.name() + "' requires goal '"
                                   + named.goalName() + "' which is not on the classpath");
                    }
                }
            }
        }
    }

    private static void checkCycles(List<GoalDefinition> goals,
                                     Set<String> goalNames,
                                     List<String> errors) {
        var adjacency = new HashMap<String, List<String>>();
        for (var goal : goals) {
            var deps = new ArrayList<String>();
            for (var req : goal.requires()) {
                if (req instanceof GoalRequirement.Named named && goalNames.contains(named.goalName())) {
                    deps.add(named.goalName());
                }
            }
            adjacency.put(goal.name(), deps);
        }

        var visited = new HashSet<String>();
        var onStack = new HashSet<String>();
        var path = new ArrayList<String>();

        for (var name : adjacency.keySet()) {
            if (!visited.contains(name)) {
                if (dfsCycleCheck(name, adjacency, visited, onStack, path, errors)) {
                    return;
                }
            }
        }
    }

    private static boolean dfsCycleCheck(String node,
                                          Map<String, List<String>> adjacency,
                                          Set<String> visited,
                                          Set<String> onStack,
                                          List<String> path,
                                          List<String> errors) {
        visited.add(node);
        onStack.add(node);
        path.add(node);

        for (var dep : adjacency.getOrDefault(node, List.of())) {
            if (onStack.contains(dep)) {
                int cycleStart = path.indexOf(dep);
                var cycle = new ArrayList<>(path.subList(cycleStart, path.size()));
                cycle.add(dep);
                errors.add("Cycle in named goal dependencies: " + String.join(" → ", cycle));
                return true;
            }
            if (!visited.contains(dep)) {
                if (dfsCycleCheck(dep, adjacency, visited, onStack, path, errors)) {
                    return true;
                }
            }
        }

        onStack.remove(node);
        path.removeLast();
        return false;
    }

    private static void checkUnresolvableCapabilities(List<GoalDefinition> goals,
                                                       List<ConnectorManifest> manifests,
                                                       List<String> warnings) {
        var providedCapabilities = collectProvidedCapabilities(goals, manifests);
        var providedResources = collectProvidedResources(manifests);

        for (var goal : goals) {
            for (var req : goal.requires()) {
                if (req instanceof GoalRequirement.Capability cap) {
                    var subList = cap.sub() != null ? List.of(cap.sub()) : List.<String>of();
                    if (!capabilityProvided(cap.name(), subList, providedCapabilities)) {
                        var label = cap.sub() != null ? cap.name() + "[" + cap.sub() + "]" : cap.name();
                        warnings.add("Goal '" + goal.name() + "' requires capability '"
                                     + label + "' but no provider found on classpath");
                    }
                } else if (req instanceof GoalRequirement.Resource res) {
                    if (!providedResources.contains(res.resourceType())) {
                        warnings.add("Goal '" + goal.name() + "' requires resource '"
                                     + res.resourceType() + "' but no provider found on classpath");
                    }
                }
            }
        }

        for (var manifest : manifests) {
            var reqs = manifest.connector().requires();
            if (reqs == null) continue;
            for (var req : reqs) {
                if (req.capability() == null) continue;
                if (!capabilityProvided(req.capability(), req.sub(), providedCapabilities)) {
                    var label = req.sub() != null && !req.sub().isEmpty()
                            ? req.capability() + "[" + String.join(", ", req.sub()) + "]"
                            : req.capability();
                    warnings.add("Connector '" + manifest.connector().id() + "' requires capability '"
                                 + label + "' but no provider found on classpath");
                }
            }
        }
    }

    private record ProvidedCapability(String name, List<String> sub) {}

    private static List<ProvidedCapability> collectProvidedCapabilities(
            List<GoalDefinition> goals, List<ConnectorManifest> manifests) {
        var result = new ArrayList<ProvidedCapability>();

        for (var goal : goals) {
            for (var cap : goal.provides()) {
                if (cap.contains("/")) {
                    var parts = cap.split("/", 2);
                    result.add(new ProvidedCapability(parts[0], List.of(parts[1])));
                } else {
                    result.add(new ProvidedCapability(cap, List.of()));
                }
            }
        }

        for (var manifest : manifests) {
            var provides = manifest.connector().provides();
            if (provides == null) continue;
            for (var cap : provides) {
                result.add(new ProvidedCapability(cap.capability(),
                        cap.sub() != null ? cap.sub() : List.of()));
            }
        }

        return List.copyOf(result);
    }

    private static boolean capabilityProvided(String requiredName, List<String> requiredSubList,
                                               List<ProvidedCapability> provided) {
        for (var p : provided) {
            if (!p.name().equals(requiredName)) continue;
            if (requiredSubList.isEmpty()) return true;
            if (p.sub().isEmpty()) return true;
            if (p.sub().containsAll(requiredSubList)) return true;
        }
        return false;
    }

    private static Set<String> collectProvidedResources(List<ConnectorManifest> manifests) {
        var result = new HashSet<String>();
        for (var m : manifests) {
            if (m.connector().resources() != null) {
                m.connector().resources().forEach(r -> result.add(r.resource()));
            }
        }
        return Set.copyOf(result);
    }

    private static void checkUnresolvableResources(List<ConnectorManifest> manifests,
                                                     List<String> warnings) {
        var providedResources = collectProvidedResources(manifests);

        for (var manifest : manifests) {
            var reqs = manifest.connector().requires();
            if (reqs == null) continue;
            for (var req : reqs) {
                if (req.resource() == null) continue;
                if (!providedResources.contains(req.resource())) {
                    warnings.add("Connector '" + manifest.connector().id()
                            + "' requires resource '" + req.resource()
                            + "' but no provider found on classpath");
                }
            }
        }
    }
}
