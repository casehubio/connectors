package io.casehub.connectors.lifecycle.deployment;

import io.casehub.connectors.lifecycle.InMemoryCredentialFacade;
import io.casehub.connectors.lifecycle.ProviderCredentialFacade;
import io.quarkus.test.QuarkusUnitTest;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;
import org.jboss.shrinkwrap.api.asset.StringAsset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class GoalGraphValidationStrictModeTest {

    private static final String GOAL_WITH_UNRESOLVABLE_CAPABILITY = """
            playbook: "1.0"
            schema: connector-setup
            ---
            #@goal(needs-nonexistent)
            #@description("Requires a capability that no provider on the classpath offers")
            #@requires(capability: quantum-entanglement, sub: teleport)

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
                    .addAsResource(new StringAsset(GOAL_WITH_UNRESOLVABLE_CAPABILITY),
                            "META-INF/desiredstate/goals/needs-nonexistent.yaml")
                    .addAsResource(new StringAsset(
                            "io.casehub.connectors.lifecycle.deployment.ConnectorLifecycleProcessor\n"),
                            "META-INF/quarkus-build-steps.list")
                    .addAsResource(new StringAsset(
                            "casehub.goal-graph.validation=strict\n"),
                            "application.properties"))
            .overrideConfigKey("casehub.goal-graph.validation", "strict")
            .assertException(t -> assertThat(t).hasMessageContaining("quantum-entanglement[teleport]")
                                                .hasMessageContaining("no provider"));

    @Test
    void strict_mode_promotes_capability_warnings_to_errors() {
    }

    public static class TestCredentialProducer {
        @Produces
        @Singleton
        ProviderCredentialFacade facade() {
            return new InMemoryCredentialFacade(Map.of());
        }
    }
}
