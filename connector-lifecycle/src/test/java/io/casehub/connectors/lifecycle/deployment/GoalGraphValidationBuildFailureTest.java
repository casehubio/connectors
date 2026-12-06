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

class GoalGraphValidationBuildFailureTest {

    private static final String BAD_GOAL_YAML = """
            playbook: "1.0"
            schema: connector-setup
            ---
            #@goal(broken-goal)
            #@description("References a non-existent goal")
            #@requires(does-not-exist)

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
                    .addAsResource(new StringAsset(BAD_GOAL_YAML),
                            "META-INF/desiredstate/goals/broken-goal.yaml")
                    .addAsResource(new StringAsset(
                            "io.casehub.connectors.lifecycle.deployment.ConnectorLifecycleProcessor\n"),
                            "META-INF/quarkus-build-steps.list"))
            .assertException(t -> assertThat(t).hasMessageContaining("does-not-exist")
                                                .hasMessageContaining("not on the classpath"));

    @Test
    void build_fails_on_dangling_named_ref() {
    }

    public static class TestCredentialProducer {
        @Produces
        @Singleton
        ProviderCredentialFacade facade() {
            return new InMemoryCredentialFacade(Map.of());
        }
    }
}
