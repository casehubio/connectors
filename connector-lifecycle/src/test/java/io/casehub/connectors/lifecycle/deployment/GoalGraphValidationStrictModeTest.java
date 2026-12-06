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
            #@goal(needs-sms)
            #@description("Requires SMS but no provider exists")
            #@requires(capability: sms, sub: receive)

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
                            "META-INF/desiredstate/goals/needs-sms.yaml")
                    .addAsResource(new StringAsset(
                            "io.casehub.connectors.lifecycle.deployment.ConnectorLifecycleProcessor\n"),
                            "META-INF/quarkus-build-steps.list"))
            .overrideConfigKey("casehub.goal-graph.validation", "strict")
            .assertException(t -> assertThat(t).hasMessageContaining("sms[receive]")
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
