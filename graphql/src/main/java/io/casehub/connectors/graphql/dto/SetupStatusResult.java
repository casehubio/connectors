package io.casehub.connectors.graphql.dto;

import java.util.List;

public record SetupStatusResult(String connectorId, String status, List<GoalNode> goals, ActiveGoalContent activeGoal,
                                List<DependencyNode> dependencies, List<SetupEdge> edges,
                                java.util.Map<String, Object> variables) {

    public SetupStatusResult(String connectorId, String status, List<GoalNode> goals, ActiveGoalContent activeGoal,
                             List<DependencyNode> dependencies) {
        this(connectorId, status, goals, activeGoal, dependencies, List.of(), null);
    }

    public SetupStatusResult(String connectorId, String status, List<GoalNode> goals, ActiveGoalContent activeGoal,
                             List<DependencyNode> dependencies, List<SetupEdge> edges) {
        this(connectorId, status, goals, activeGoal, dependencies, edges, null);
    }

    public record RequirementNode(String name, String type) {}

    public record SetupEdge(String from, String to, String type, String label) {}

    public record DependencyNode(String connectorId, String reason, String status,
                                 List<GoalNode> goals, ActiveGoalContent activeGoal,
                                 List<DependencyNode> dependencies) {}

    public record GoalNode(String id, String label, String status, String description,
                           List<String> provides, List<RequirementNode> requires,
                           List<String> achieveSteps) {
        public GoalNode(String id, String label, String status, String description) {
            this(id, label, status, description, List.of(), List.of(), List.of());
        }
    }

    public record ActiveGoalContent(String id, String type,
                                    List<FormField> fields,
                                    List<ProviderOption> providers,
                                    List<GoalCandidate> candidates,
                                    List<WizardStep> steps,
                                    ConnectivityResult connectivity) {
        public static ActiveGoalContent credentials(String id, List<FormField> fields) {
            return new ActiveGoalContent(id, "credentials", fields, null, null, null, null);
        }

        public static ActiveGoalContent capability(String id, List<ProviderOption> providers) {
            return new ActiveGoalContent(id, "capability", null, providers, null, null, null);
        }

        public static ActiveGoalContent capabilityWithCandidates(String id, List<GoalCandidate> candidates) {
            return new ActiveGoalContent(id, "capability", null, null, candidates, null, null);
        }

        public static ActiveGoalContent setup(String id, List<WizardStep> steps) {
            return new ActiveGoalContent(id, "setup", null, null, null, steps, null);
        }

        public static ActiveGoalContent ready(String id) {
            return new ActiveGoalContent(id, "ready", null, null, null, null, null);
        }

        public static ActiveGoalContent connectivity(String id, ConnectivityResult result) {
            return new ActiveGoalContent(id, "connectivity", null, null, null, null, result);
        }
    }

    public record ConnectivityResult(String endpoint, String status, String message, boolean retryable) {}

    public record FormField(String name, String label, String type, boolean required,
                            String help, String placeholder, String value,
                            String source, boolean readOnly,
                            List<ProviderOption> providerOptions) {
        public FormField(String name, String label, String type, boolean required,
                         String help, String placeholder, String value,
                         String source, boolean readOnly) {
            this(name, label, type, required, help, placeholder, value, source, readOnly, null);
        }
    }

    public record ProviderOption(String connectorId, String label, String status, String setupUrl) {}

    public record GoalCandidate(String goalName, String description, boolean available,
                                List<String> unmetRequires, String achieveType,
                                List<ProviderOption> providers) {}

    public record WizardStep(String id, String label, String status, java.util.Map<String, Object> uiParams) {
        public WizardStep(String id, String label, String status) {
            this(id, label, status, java.util.Map.of());
        }
    }

    public record InstanceSummary(String name, String status) {}

}
