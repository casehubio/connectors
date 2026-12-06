package io.casehub.connectors.lifecycle.deployment;

import io.casehub.connectors.lifecycle.ConnectorRegistry;
import io.casehub.connectors.lifecycle.InMemoryCredentialFacade;
import io.casehub.connectors.lifecycle.ProviderCredentialFacade;
import io.quarkus.test.QuarkusUnitTest;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jboss.shrinkwrap.api.asset.StringAsset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class GoalGraphValidationBuildStepTest {

    private static final String TEST_MANIFEST = """
            connector:
              id: test-conn
              platform: test
              description: "Test connector"
              auth:
                type: api-key
                fields:
                  - name: api-key
                    description: "API key"
              provides:
                - capability: chat
            """;

    private static final String GOAL_YAML = """
            playbook: "1.0"
            schema: connector-setup
            ---
            #@goal(test-goal)
            #@description("A test goal")

            satisfied-when:
              - field-present:
                  field: test-field
            """;

    @RegisterExtension
    static final QuarkusUnitTest config = new QuarkusUnitTest()
            .withApplicationRoot(jar -> jar
                    .addClass(TestCredentialProducer.class)
                    .addClass(ConnectorLifecycleProcessor.class)
                    .addClass(ConnectorBeanCreator.class)
                    .addClass(RegistryBeanCreator.class)
                    .addClass(DefaultFacadeCreator.class)
                    .addClass(ManifestBuildItem.class)
                    .addClass(GoalBuildItem.class)
                    .addClass(GoalGraphValidator.class)
                    .addAsResource(new StringAsset(TEST_MANIFEST), "META-INF/connector-manifest.yaml")
                    .addAsResource(new StringAsset(GOAL_YAML), "META-INF/desiredstate/goals/test-goal.yaml")
                    .addAsResource(new StringAsset(
                            "io.casehub.connectors.lifecycle.deployment.ConnectorLifecycleProcessor\n"),
                            "META-INF/quarkus-build-steps.list"));

    @Inject
    ConnectorRegistry registry;

    @Test
    void build_succeeds_with_valid_goal_graph() {
        assertThat(registry).isNotNull();
    }

    public static class TestCredentialProducer {
        @Produces
        @Singleton
        ProviderCredentialFacade facade() {
            return new InMemoryCredentialFacade(Map.of(
                    "test-conn", Map.of("api-key", "key-123")));
        }
    }
}
