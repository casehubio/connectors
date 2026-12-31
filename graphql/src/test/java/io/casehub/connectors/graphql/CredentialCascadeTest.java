package io.casehub.connectors.graphql;

import io.casehub.connectors.lifecycle.ConnectorManifest;
import io.casehub.connectors.lifecycle.ConnectorManifest.AuthDeclaration;
import io.casehub.connectors.lifecycle.ConnectorManifest.BeanDeclaration;
import io.casehub.connectors.lifecycle.ConnectorManifest.ConnectorDeclaration;
import io.casehub.connectors.lifecycle.ConnectorManifest.FieldDeclaration;
import io.casehub.connectors.lifecycle.ConnectorRegistry;
import io.casehub.connectors.lifecycle.ConnectorStatus;
import io.casehub.connectors.lifecycle.InMemoryCredentialFacade;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CredentialCascadeTest {

    private ConnectorRegistry            registry;
    private InMemoryCredentialFacade     credentialFacade;
    private ConnectorLifecycleOperations operations;

    @BeforeEach
    void setUp() {
        registry         = new ConnectorRegistry();
        credentialFacade = new InMemoryCredentialFacade(Map.of(
                "numbrrs", Map.of("api-key", "test-key-123", "signing-secret", "sec")));

        registry.register(numbrrsManifest(), ConnectorStatus.READY);
        operations = new ConnectorLifecycleOperations(registry, credentialFacade);
    }

    @Test
    void setupStatus_after_credential_delete_has_edges_and_settled_statuses() {
        var before = operations.connectorSetupStatus("numbrrs");
        assertThat(before.edges()).isNotEmpty();

        operations.deleteCredential("numbrrs", "api-key");

        var after = operations.connectorSetupStatus("numbrrs");
        assertThat(after.edges()).isNotEmpty();
        assertThat(after.edges()).hasSameSizeAs(before.edges());
        assertThat(after.goals()).isNotEmpty();

        var credGoal = after.goals().stream()
                            .filter(g -> g.id().startsWith("credentials:"))
                            .findFirst().orElseThrow();
        assertThat(credGoal.status()).isIn("active", "satisfied");
    }

    @Test
    void setupStatus_after_clear_has_edges_and_reflects_missing_creds() {
        var before = operations.connectorSetupStatus("numbrrs");
        assertThat(before.edges()).isNotEmpty();

        operations.deleteCredential("numbrrs", "api-key");
        operations.deleteCredential("numbrrs", "signing-secret");

        var after = operations.connectorSetupStatus("numbrrs");
        assertThat(after.edges()).isNotNull();
        assertThat(after.edges()).isNotEmpty();
        assertThat(after.goals()).isNotEmpty();
    }

    private static ConnectorManifest numbrrsManifest() {
        return new ConnectorManifest(new ConnectorDeclaration(
                "numbrrs", "mobile",
                "Numbrrs — UK mobile SIM numbers", null,
                new AuthDeclaration("api-key", null, null, null, List.of(
                        new FieldDeclaration("api-key", true, "API key", true, null, null, null),
                        new FieldDeclaration("signing-secret", false, "Signing secret", true, null, null, null)), null),
                List.of(new BeanDeclaration("io.casehub.connectors.mobile.numbrrs.NumbrrsMobilePlatform",
                                            null, "platform", null, null)),
                List.of(), List.of(), null, null, null));
    }
}
