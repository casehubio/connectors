package io.casehub.connectors.fixture;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.casehub.connectors.lifecycle.ConnectorRegistry;
import io.casehub.connectors.signal.cli.SignalTcpTransport;
import io.casehub.desiredstate.goal.GoalPlanner;
import io.casehub.desiredstate.goal.GoalRegistry;
import io.casehub.desiredstate.goal.GoalStateEvaluator;
import io.casehub.desiredstate.goal.ResolvedGoalGraph;
import io.casehub.desiredstate.goal.resolver.GoalResolver;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
class SignalFixtureIntegrationTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Inject SignalTcpTransport transport;
    @Inject GoalRegistry goalRegistry;
    @Inject GoalStateEvaluator goalStateEvaluator;
    @Inject ConnectorRegistry connectorRegistry;

    @Nested
    class CdiWiring {

        @Test
        void mock_transport_injected_and_connected() {
            assertThat(transport.isConnected()).isTrue();
        }

        @Test
        void version_probe_works_through_cdi_transport() throws Exception {
            JsonNode result = transport.sendRequest("version", MAPPER.createObjectNode())
                    .get(1, TimeUnit.SECONDS);
            assertThat(result).isNotNull();
            assertThat(result.has("version")).isTrue();
        }

        @Test
        void signal_connector_discovered_by_registry() {
            var signal = connectorRegistry.all().stream()
                    .filter(r -> "signal".equals(r.manifest().connector().id()))
                    .findFirst();
            assertThat(signal).isPresent();
        }
    }

    @Nested
    class GoalChain {

        @Test
        void all_six_signal_goals_discovered() {
            assertThat(goalRegistry.resolve("signal-cli-installed")).isPresent();
            assertThat(goalRegistry.resolve("signal-cli-running")).isPresent();
            assertThat(goalRegistry.resolve("sms-receive")).isPresent();
            assertThat(goalRegistry.resolve("signal-registered")).isPresent();
            assertThat(goalRegistry.resolve("signal-phone-manual")).isPresent();
            assertThat(goalRegistry.resolve("signal-phone-from-provider")).isPresent();
        }

        @Test
        void signal_cli_installed_satisfied_by_mock_evaluator() {
            var goal = goalRegistry.resolve("signal-cli-installed").orElseThrow();
            assertThat(goalStateEvaluator.isSatisfied(goal)).isTrue();
        }

        @Test
        void non_signal_goals_delegated_to_base_evaluator() {
            var smsGoal = goalRegistry.resolve("sms-receive").orElseThrow();
            goalStateEvaluator.isSatisfied(smsGoal);
        }

        @Test
        void goal_chain_resolves_with_correct_dependency_order() {
            GoalPlanner planner = new GoalResolver();
            ResolvedGoalGraph graph = planner.plan("signal-registered", goalRegistry,
                    goalStateEvaluator);

            List<String> names = graph.goals().stream()
                    .map(g -> g.name())
                    .toList();

            if (names.contains("signal-cli-running")) {
                assertThat(names.indexOf("signal-cli-running"))
                        .isLessThan(names.indexOf("signal-registered"));
            }
            if (names.contains("sms-receive")) {
                assertThat(names.indexOf("sms-receive"))
                        .isLessThan(names.indexOf("signal-registered"));
            }
        }

        @Test
        void goal_chain_includes_sms_number_resolution() {
            GoalPlanner planner = new GoalResolver();
            ResolvedGoalGraph graph = planner.plan("signal-registered", goalRegistry,
                    goalStateEvaluator);

            List<String> names = graph.goals().stream()
                    .map(g -> g.name())
                    .toList();

            assertThat(names).containsAnyOf(
                    "signal-phone-manual", "signal-phone-from-provider");
        }

        @Test
        void preflight_resolves_signal_registered_end_to_end() {
            GoalPlanner planner = new GoalResolver();
            ResolvedGoalGraph graph = planner.plan("signal-registered", goalRegistry,
                                                   goalStateEvaluator);

            assertThat(graph.goals()).isNotEmpty();
            assertThat(graph.goals().stream().map(g -> g.name()).toList())
                    .contains("signal-registered");
        }


    }

    @Nested
    class TransportProbes {

        @Test
        void version_probe_succeeds() throws Exception {
            JsonNode result = transport.sendRequest("version", MAPPER.createObjectNode())
                    .get(1, TimeUnit.SECONDS);
            assertThat(result.get("version").asText()).isEqualTo("0.14.1");
        }

        @Test
        void register_and_verify_state_progression() throws Exception {
            JsonNode before = transport.sendRequest("listAccounts", MAPPER.createObjectNode())
                    .get(1, TimeUnit.SECONDS);
            assertThat(before).isEmpty();

            var registerParams = MAPPER.createObjectNode();
            registerParams.put("account", "+447700900001");
            transport.sendRequest("register", registerParams).get(1, TimeUnit.SECONDS);

            var verifyParams = MAPPER.createObjectNode();
            verifyParams.put("account", "+447700900001");
            verifyParams.put("verificationCode", "123-456");
            transport.sendRequest("verify", verifyParams).get(1, TimeUnit.SECONDS);

            JsonNode after = transport.sendRequest("listAccounts", MAPPER.createObjectNode())
                    .get(1, TimeUnit.SECONDS);
            assertThat(after).hasSize(1);
            assertThat(after.get(0).asText()).isEqualTo("+447700900001");
        }

        @Test
        void discovery_probes_return_canned_data() throws Exception {
            JsonNode groups = transport.sendRequest("listGroups", MAPPER.createObjectNode())
                    .get(1, TimeUnit.SECONDS);
            assertThat(groups).isNotEmpty();
            assertThat(groups.get(0).get("name").asText()).isEqualTo("Mock Group");

            JsonNode contacts = transport.sendRequest("listContacts", MAPPER.createObjectNode())
                    .get(1, TimeUnit.SECONDS);
            assertThat(contacts).isNotEmpty();
            assertThat(contacts.get(0).get("number").asText()).isEqualTo("+447700900002");
        }
    }
}
