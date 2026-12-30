package io.casehub.connectors.graphql;

import io.casehub.connectors.graphql.dto.SetupStatusResult;
import io.casehub.connectors.intervention.InterventionQueue;
import io.casehub.connectors.lifecycle.ConnectorManifest;
import io.casehub.connectors.lifecycle.ConnectorManifestLoader;
import io.casehub.connectors.lifecycle.ConnectorRegistry;
import io.casehub.connectors.lifecycle.ConnectorStatus;
import io.casehub.connectors.lifecycle.InMemoryCredentialFacade;
import io.casehub.desiredstate.goal.GoalStateEvaluator;
import io.casehub.desiredstate.goal.InMemoryGoalRegistry;
import io.casehub.desiredstate.goal.yaml.GoalYamlParser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class GoalGraphSetupStatusIntegrationTest {

    private ConnectorRegistry connectorRegistry;
    private InMemoryCredentialFacade credentialFacade;
    private InMemoryGoalRegistry goalRegistry;
    private ConnectorLifecycleOperations operations;

    @BeforeEach
    void setUp() throws IOException {
        credentialFacade = new InMemoryCredentialFacade(Map.of());
        connectorRegistry = new ConnectorRegistry(credentialFacade);

        List<ConnectorManifest> manifests = ConnectorManifestLoader.discoverFromClasspath();
        for (var m : manifests) {
            connectorRegistry.register(m, ConnectorStatus.UNCONFIGURED);
        }

        goalRegistry = new InMemoryGoalRegistry();
        var parser = new GoalYamlParser();
        String[] goalFiles = {
                "signal-cli-installed.yaml",
                "signal-cli-running.yaml",
                "sms-receive.yaml",
                "signal-phone-manual.yaml",
                "signal-phone-from-provider.yaml",
                "signal-registered.yaml"
        };
        for (String file : goalFiles) {
            try (InputStream in = getClass().getClassLoader()
                    .getResourceAsStream("META-INF/desiredstate/goals/" + file)) {
                assertThat(in).as("Goal file %s must be on classpath", file).isNotNull();
                goalRegistry.register(parser.parse(in).goal());
            }
        }

        GoalStateEvaluator evaluator = goal -> false;

        operations = new ConnectorLifecycleOperations(
                connectorRegistry, credentialFacade, null, null, null,
                new InterventionQueue(Duration.ofMinutes(10)), null,
                goalRegistry, evaluator,
                new io.casehub.desiredstate.goal.resolver.GoalResolver());
    }

    @Test
    void signal_setup_discovers_signal_number_capability_via_backward_chaining() {
        var result = operations.connectorSetupStatus("signal");

        assertThat(result.connectorId()).isEqualTo("signal");
        assertThat(result.status()).isEqualTo("SETUP_REQUIRED");

        assertThat(result.goals()).anyMatch(g -> g.id().equals("signal-phone-manual"));

        var manualGoal = result.goals().stream()
                               .filter(g -> g.id().equals("signal-phone-manual"))
                               .findFirst().orElseThrow();
        assertThat(manualGoal.provides()).contains("signal-number");
    }

    @Test
    void signal_setup_produces_resolution_candidates_from_goal_registry() {
        var result = operations.connectorSetupStatus("signal");

        assertThat(result.activeGoal()).isNotNull();
        assertThat(result.activeGoal().id()).isEqualTo("signal-cli-installed");
        assertThat(result.activeGoal().type()).isEqualTo("setup");
        assertThat(result.activeGoal().steps()).isNotEmpty();
    }

    @Test
    void signal_setup_no_manifest_requires_after_goal_graph_migration() {
        var manifest = connectorRegistry.manifest("signal").orElseThrow();
        assertThat(manifest.connector().requires()).isNullOrEmpty();
    }

    @Test
    void signal_setup_full_goal_chain_has_four_nodes() {
        var result = operations.connectorSetupStatus("signal");

        var goalIds = result.goals().stream().map(SetupStatusResult.GoalNode::id).toList();
        assertThat(goalIds).contains(
                "signal-cli-installed",
                "signal-cli-running",
                "signal-registered",
                "credentials:signal",
                "connectivity:signal",
                "setup:signal",
                "ready:signal");
    }

    @Test
    void connectorSetupStatus_includes_dependency_graph_for_unconfigured_providers() {
        var result = operations.connectorSetupStatus("signal");

        assertThat(result.dependencies()).isNotEmpty();
        var numbrrs = result.dependencies().stream()
                            .filter(d -> d.connectorId().equals("numbrrs"))
                            .findFirst();
        assertThat(numbrrs).as("numbrrs should appear as a dependency of signal").isPresent();
        assertThat(numbrrs.get().reason()).isNotBlank();
        assertThat(numbrrs.get().status()).isEqualTo("SETUP_REQUIRED");
        assertThat(numbrrs.get().goals()).isNotEmpty();
    }

    @Test
    void connectorSetupStatus_returns_full_json_serializable_graph() throws Exception {
        var result = operations.connectorSetupStatus("signal");

        // Verify the result is JSON-serializable (would be served by the endpoint)
        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        var json   = mapper.writeValueAsString(result);
        assertThat(json).contains("\"connectorId\":\"signal\"");
        assertThat(json).contains("\"dependencies\"");
        assertThat(json).contains("\"goals\"");

        // Round-trip: deserialize back
        var deserialized = mapper.readValue(json, SetupStatusResult.class);
        assertThat(deserialized.connectorId()).isEqualTo("signal");
        assertThat(deserialized.goals()).hasSameSizeAs(result.goals());
        assertThat(deserialized.dependencies()).hasSameSizeAs(result.dependencies());
    }

    @Test
    void dependency_graph_clears_when_provider_becomes_ready() {
        // Before: numbrrs is unconfigured, so signal has a dependency on it
        var before = operations.connectorSetupStatus("signal");
        assertThat(before.dependencies()).isNotEmpty();
        assertThat(before.dependencies().stream()
                         .anyMatch(d -> d.connectorId().equals("numbrrs"))).isTrue();

        // Simulate: numbrrs becomes READY (credentials provided externally)
        var numbrrsManifest = connectorRegistry.manifest("numbrrs").orElseThrow();
        connectorRegistry.register(numbrrsManifest, ConnectorStatus.READY);

        // After: signal's dependency on numbrrs is gone (it's now satisfied)
        var after = operations.connectorSetupStatus("signal");
        assertThat(after.dependencies().stream()
                        .noneMatch(d -> d.connectorId().equals("numbrrs")))
                .as("numbrrs should no longer appear as a dependency when READY").isTrue();
    }


    @Test
    void signal_setup_renders_html_with_candidate_cards() {
        var store = new io.casehub.platform.api.authn.StaticCredentialStore() {
            public void store(io.casehub.platform.api.authn.StaticCredentialRecord r)                                          {}

            public java.util.Optional<io.casehub.platform.api.authn.StaticCredentialRecord> find(String a, String p, String t) {return java.util.Optional.empty();}

            public List<io.casehub.platform.api.authn.StaticCredentialRecord> findAll(String a, String t)                      {return List.of();}

            public void delete(String a, String p, String t)                                                                   {}
        };
        var formService = new CredentialFormService(store);
        var manifest    = connectorRegistry.manifest("signal").orElseThrow();
        var token       = formService.createSession("signal", manifest);

        var result = operations.connectorSetupStatus("signal");
        var html   = formService.generateFormHtml(token, result);

        assertThat(html).contains("signal-cli-installed");
        assertThat(html).contains("signal-registered");

        try (var writer = new java.io.FileWriter("/tmp/signal-setup-e2e.html")) {
            writer.write(html);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    void setupStatus_includes_edges_between_goal_nodes() {
        var result = operations.connectorSetupStatus("signal");

        assertThat(result.edges()).isNotNull();
        assertThat(result.edges()).isNotEmpty();

        // With planner, edges are real dependencies (named/capability) plus lifecycle edges
        for (var edge : result.edges()) {
            assertThat(edge.type()).isIn("named", "capability", "lifecycle");
        }

        // Should have lifecycle edges connecting to credentials/connectivity/setup/ready
        assertThat(result.edges().stream().filter(e -> "lifecycle".equals(e.type())).toList())
                .isNotEmpty();
    }

    @Test
    void setupStatus_edges_serialise_in_json() throws Exception {
        var result = operations.connectorSetupStatus("signal");
        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        var json = mapper.writeValueAsString(result);

        assertThat(json).contains("\"edges\"");
        assertThat(json).contains("\"type\"");

        var deserialized = mapper.readValue(json, SetupStatusResult.class);
        assertThat(deserialized.edges()).hasSameSizeAs(result.edges());
    }

    @Test
    void credentials_goal_shows_source_for_manifest_default_fields() {
        var result = operations.connectorSetupStatus("signal");

        // signal's number and api-url are both required and not configured — goal should be active
        var credGoal = result.goals().stream()
                             .filter(g -> g.id().startsWith("credentials:"))
                             .findFirst().orElseThrow();
        assertThat(credGoal.status()).isIn("active", "pending");

        // api-url has no config and no manifest default — should need user input
        if (result.activeGoal() != null && result.activeGoal().fields() != null) {
            var apiUrlField = result.activeGoal().fields().stream()
                                    .filter(f -> f.name().equals("api-url"))
                                    .findFirst().orElse(null);
            if (apiUrlField != null) {
                assertThat(apiUrlField.source()).isNull();
                assertThat(apiUrlField.readOnly()).isFalse();
            }

            // number has no default — should also need user input
            var numberField = result.activeGoal().fields().stream()
                                    .filter(f -> f.name().equals("number"))
                                    .findFirst().orElse(null);
            if (numberField != null) {
                assertThat(numberField.source()).isNull();
                assertThat(numberField.readOnly()).isFalse();
            }
        }
    }

    @Test
    void setupStatus_goal_nodes_come_from_planner_with_metadata() {
        var result = operations.connectorSetupStatus("signal");

        var goalGraphNodes = result.goals().stream()
                                   .filter(g -> !g.id().startsWith("credentials:") && !g.id().startsWith("connectivity:")
                                                && !g.id().startsWith("setup:") && !g.id().startsWith("ready:"))
                                   .toList();

        assertThat(goalGraphNodes).anyMatch(g -> g.id().equals("signal-registered"));
        assertThat(goalGraphNodes).anyMatch(g -> g.id().equals("signal-cli-running"));
        assertThat(goalGraphNodes).anyMatch(g -> g.id().equals("signal-cli-installed"));

        var registered = goalGraphNodes.stream()
                                       .filter(g -> g.id().equals("signal-registered"))
                                       .findFirst().orElseThrow();
        assertThat(registered.requires()).isNotEmpty();
        assertThat(registered.requires()).anyMatch(r -> r.name().equals("signal-cli-running") && r.type().equals("named"));
        assertThat(registered.achieveSteps()).contains("json-rpc");
    }

    @Test
    void setupStatus_edges_are_real_dependencies_from_planner() {
        var result = operations.connectorSetupStatus("signal");

        var namedEdges = result.edges().stream()
                               .filter(e -> "named".equals(e.type()))
                               .toList();
        assertThat(namedEdges).isNotEmpty();

        assertThat(namedEdges).anyMatch(e ->
                e.from().equals("signal-cli-running") && e.to().equals("signal-registered"));

        var lifecycleEdges = result.edges().stream()
                                   .filter(e -> "lifecycle".equals(e.type()))
                                   .toList();
        assertThat(lifecycleEdges).isNotEmpty();
    }

    @Test
    void setupStatus_falls_back_when_planner_unavailable() {
        var noPlannerOps = new ConnectorLifecycleOperations(
                connectorRegistry,
                new InMemoryCredentialFacade(Map.of()),
                null, null, null,
                new InterventionQueue(Duration.ofMinutes(10)), null,
                goalRegistry, goal -> false, null);

        var result = noPlannerOps.connectorSetupStatus("signal");

        assertThat(result.connectorId()).isEqualTo("signal");
        assertThat(result.goals()).isNotEmpty();
        assertThat(result.edges()).isNotEmpty();
    }

    @Test
    void enriched_setupStatus_serialises_with_goal_metadata() throws Exception {
        var result = operations.connectorSetupStatus("signal");
        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        var json   = mapper.writeValueAsString(result);

        assertThat(json).contains("\"provides\"");
        assertThat(json).contains("\"requires\"");
        assertThat(json).contains("\"achieveSteps\"");

        var deserialized = mapper.readValue(json, SetupStatusResult.class);
        var graphNodes = deserialized.goals().stream()
                                     .filter(g -> !g.requires().isEmpty())
                                     .toList();
        assertThat(graphNodes).isNotEmpty();

        var registered = graphNodes.stream()
                                   .filter(g -> g.id().equals("signal-registered"))
                                   .findFirst().orElseThrow();
        assertThat(registered.requires()).isNotEmpty();
        assertThat(registered.achieveSteps()).isNotEmpty();
    }

    @Test
    void setupStatus_variables_contain_instance_data_for_multi_instance_connectors() throws Exception {
        var result = operations.connectorSetupStatus("signal");
        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        var json   = mapper.writeValueAsString(result);

        var deserialized = mapper.readValue(json, SetupStatusResult.class);
        assertThat(deserialized.variables()).isNotNull();
        assertThat(deserialized.variables()).containsKey("instances");
        assertThat(deserialized.variables()).containsKey("nameFieldLabel");
        assertThat(deserialized.variables()).containsKey("addInstanceFields");
        assertThat(deserialized.variables().get("nameFieldLabel")).isEqualTo("Signal phone number");
    }

    @Test
    @SuppressWarnings("unchecked")
    void setupStatus_instances_populated_after_credential_submit() {
        credentialFacade.store("signal", "number", "+447700900001", "+447700900001");
        connectorRegistry.registerInstance("signal", "+447700900001",
                io.casehub.connectors.lifecycle.ConnectorStatus.READY);

        var result = operations.connectorSetupStatus("signal");
        assertThat(result.variables()).isNotNull();
        var instances = (List<SetupStatusResult.InstanceSummary>) result.variables().get("instances");
        assertThat(instances).hasSize(1);
        assertThat(instances.getFirst().name()).isEqualTo("+447700900001");
        assertThat(instances.getFirst().status()).isEqualTo("READY");
    }

    @Test
    void removeInstance_clears_instance_from_registry_and_credentials() {
        credentialFacade.store("signal", "number", "+447700900001", "+447700900001");
        connectorRegistry.registerInstance("signal", "+447700900001",
                io.casehub.connectors.lifecycle.ConnectorStatus.READY);

        operations.removeInstance("signal", "+447700900001");

        assertThat(connectorRegistry.instances("signal")).isEmpty();
        assertThat(credentialFacade.resolve("signal", "number", "+447700900001")).isEmpty();
    }


    @Test
    void setupStatus_wizard_steps_carry_filtered_ui_params() {
        var result = operations.connectorSetupStatus("signal");

        assertThat(result.activeGoal()).isNotNull();
        assertThat(result.activeGoal().steps()).isNotNull();
        assertThat(result.activeGoal().steps()).isNotEmpty();

        for (var step : result.activeGoal().steps()) {
            if ("json-rpc".equals(step.id()) || "process".equals(step.id())) {
                assertThat(step.uiParams()).as("step %s should have empty uiParams", step.id()).isEmpty();
            }
        }
    }
}
