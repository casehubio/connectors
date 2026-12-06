package io.casehub.connectors.graphql.dto;

import java.util.List;

public record SetupStatusResult(String connectorId, String status, List<GoalNode> goals, ActiveGoalContent activeGoal,
                                List<DependencyNode> dependencies) {
    public record DependencyNode(String connectorId, String reason, String status,
                                 List<GoalNode> goals, ActiveGoalContent activeGoal,
                                 List<DependencyNode> dependencies) {}


    public record GoalNode(String id, String label, String status, String description) {}

    public record ActiveGoalContent(String id, String type,
                                    List<FormField> fields,
                                    List<ProviderOption> providers,
                                    List<GoalCandidate> candidates,
                                    List<WizardStep> steps) {
        public static ActiveGoalContent credentials(String id, List<FormField> fields) {
            return new ActiveGoalContent(id, "credentials", fields, null, null, null);
        }

        public static ActiveGoalContent capability(String id, List<ProviderOption> providers) {
            return new ActiveGoalContent(id, "capability", null, providers, null, null);
        }

        public static ActiveGoalContent capabilityWithCandidates(String id, List<GoalCandidate> candidates) {
            return new ActiveGoalContent(id, "capability", null, null, candidates, null);
        }

        public static ActiveGoalContent setup(String id, List<WizardStep> steps) {
            return new ActiveGoalContent(id, "setup", null, null, null, steps);
        }

        public static ActiveGoalContent ready(String id) {
            return new ActiveGoalContent(id, "ready", null, null, null, null);
        }
    }

    public record FormField(String name, String label, String type, boolean required,
                            String help, String placeholder, String value,
                            String source, boolean readOnly) {}

    public record ProviderOption(String connectorId, String label, String status, String setupUrl) {}

    public record GoalCandidate(String goalName, String description, boolean available,
                                List<String> unmetRequires, String achieveType,
                                List<ProviderOption> providers) {}


    public record WizardStep(String id, String label, String status) {}
}
