package io.casehub.connectors.graphql;

import io.casehub.connectors.graphql.dto.ProviderConfigStatus;
import io.casehub.connectors.lifecycle.ConnectorManifest;
import io.casehub.connectors.lifecycle.ConnectorManifest.AuthDeclaration;
import io.casehub.connectors.lifecycle.ConnectorManifest.ConnectorDeclaration;
import io.casehub.connectors.lifecycle.ConnectorManifest.FieldDeclaration;
import io.casehub.connectors.lifecycle.ConnectorRegistry;
import io.casehub.connectors.lifecycle.ConnectorStatus;
import io.casehub.connectors.lifecycle.PersistentCredentialFacade;
import io.casehub.connectors.lifecycle.ProviderCredentialFacade;
import io.casehub.connectors.lifecycle.ConnectorManifestLoader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProviderConfigOperationsTest {

    @TempDir Path tempDir;
    private ProviderCredentialFacade credentialFacade;
    private ConnectorRegistry registry;
    private ProviderConfigOperations operations;

    private static final Map<String, ConnectorManifest> FAMILIES = Map.of(
            "google", new ConnectorManifest(new ConnectorDeclaration(
                    "google", null, "Google Workspace", null,
                    new AuthDeclaration("oauth2", null, null, null,
                            List.of(
                                    new FieldDeclaration("client-id", true, "Google OAuth2 client ID", false, null,
                                            "Google Cloud Console → APIs & Services", null),
                                    new FieldDeclaration("client-secret", true, "Google OAuth2 client secret", true, null,
                                            null, null)),
                            null,
                            ConnectorManifest.ConsentStrategy.INCREMENTAL,
                            "https://console.cloud.google.com/apis/credentials",
                            "Google Cloud Console",
                            "Create an OAuth 2.0 Client ID",
                            null),
                    null, null, null, null, null, null)));

    private static ConnectorManifest googleCalendarManifest() {
        return new ConnectorManifest(new ConnectorDeclaration(
                "calendar-google", "calendar",
                "Google Calendar", null,
                new AuthDeclaration("oauth2", "google", null, null, null, null),
                null, null, List.of(), null, null, null));
    }

    private static ConnectorManifest googleEmailManifest() {
        return new ConnectorManifest(new ConnectorDeclaration(
                "email-google", "email",
                "Google Gmail", null,
                new AuthDeclaration("oauth2", "google", null, null, null, null),
                null, null, List.of(), null, null, null));
    }

    @BeforeEach
    void setUp() {
        credentialFacade = new PersistentCredentialFacade(tempDir.resolve("credentials.yaml"));
        registry = new ConnectorRegistry(credentialFacade);
        registry.register(googleCalendarManifest(), ConnectorStatus.UNCONFIGURED);
        registry.register(googleEmailManifest(), ConnectorStatus.UNCONFIGURED);
        operations = new ProviderConfigOperations(registry, credentialFacade, FAMILIES);
    }

    @Test
    void discover_returns_all_families_with_fields_and_members() {
        var result = operations.providerDiscover();

        assertThat(result.providers()).hasSize(1);
        var google = result.providers().getFirst();
        assertThat(google.providerId()).isEqualTo("google");
        assertThat(google.description()).isEqualTo("Google Workspace");
        assertThat(google.consoleUrl()).isEqualTo("https://console.cloud.google.com/apis/credentials");
        assertThat(google.status()).isEqualTo(ProviderConfigStatus.UNCONFIGURED);
        assertThat(google.fields()).hasSize(2);
        assertThat(google.fields().getFirst().name()).isEqualTo("client-id");
        assertThat(google.fields().getFirst().configured()).isFalse();
        assertThat(google.connectors()).hasSize(2);
        assertThat(google.connectors().stream().map(c -> c.connectorId()).toList())
                .containsExactlyInAnyOrder("calendar-google", "email-google");
    }

    @Test
    void discover_shows_configured_status_when_credentials_stored() {
        credentialFacade.store("google", "client-id", "test-id");
        credentialFacade.store("google", "client-secret", "test-secret");

        var result = operations.providerDiscover();
        var google = result.providers().getFirst();

        assertThat(google.status()).isIn(ProviderConfigStatus.CONFIGURED, ProviderConfigStatus.VERIFIED);
        assertThat(google.fields().stream().allMatch(f -> f.configured())).isTrue();
    }

    @Test
    void status_returns_field_details_without_values() {
        credentialFacade.store("google", "client-id", "secret-value");

        var result = operations.providerStatus("google");

        assertThat(result.providerId()).isEqualTo("google");
        assertThat(result.status()).isEqualTo(ProviderConfigStatus.UNCONFIGURED);
        assertThat(result.fields()).hasSize(2);

        var clientIdField = result.fields().stream()
                .filter(f -> "client-id".equals(f.name())).findFirst().orElseThrow();
        assertThat(clientIdField.configured()).isTrue();
        assertThat(clientIdField.source()).isEqualTo("credential_store");

        var clientSecretField = result.fields().stream()
                .filter(f -> "client-secret".equals(f.name())).findFirst().orElseThrow();
        assertThat(clientSecretField.configured()).isFalse();
        assertThat(clientSecretField.source()).isNull();
    }

    @Test
    void status_unknown_family_throws() {
        assertThatThrownBy(() -> operations.providerStatus("unknown"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unknown");
    }

    @Test
    void configure_stores_all_fields_and_updates_status() {
        var result = operations.providerConfigure("google",
                Map.of("client-id", "test-id", "client-secret", "test-secret"));

        assertThat(result.providerId()).isEqualTo("google");
        assertThat(result.status()).isIn(ProviderConfigStatus.CONFIGURED, ProviderConfigStatus.VERIFIED);
        assertThat(credentialFacade.resolve("google", "client-id")).hasValue("test-id");
        assertThat(credentialFacade.resolve("google", "client-secret")).hasValue("test-secret");
    }

    @Test
    void configure_rejects_missing_required_field() {
        assertThatThrownBy(() -> operations.providerConfigure("google",
                Map.of("client-id", "test-id")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("client-secret");

        assertThat(credentialFacade.resolve("google", "client-id")).isEmpty();
    }

    @Test
    void configure_unknown_family_throws() {
        assertThatThrownBy(() -> operations.providerConfigure("unknown", Map.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unknown");
    }

    @Test
    void unconfigure_removes_stored_credentials() {
        credentialFacade.store("google", "client-id", "test-id");
        credentialFacade.store("google", "client-secret", "test-secret");
        registry.updateStatusByCredentialKey("google");

        var result = operations.providerUnconfigure("google");

        assertThat(result.providerId()).isEqualTo("google");
        assertThat(result.status()).isEqualTo(ProviderConfigStatus.UNCONFIGURED);
        assertThat(credentialFacade.resolve("google", "client-id")).isEmpty();
        assertThat(credentialFacade.resolve("google", "client-secret")).isEmpty();
    }

    @Test
    void validate_returns_status_without_modifying_credentials() {
        credentialFacade.store("google", "client-id", "test-id");
        credentialFacade.store("google", "client-secret", "test-secret");
        registry.updateStatusByCredentialKey("google");

        var result = operations.providerValidate("google");

        assertThat(result.providerId()).isEqualTo("google");
        assertThat(result.status()).isIn(ProviderConfigStatus.CONFIGURED, ProviderConfigStatus.VERIFIED);
        assertThat(credentialFacade.resolve("google", "client-id")).hasValue("test-id");
    }

    @Test
    void discover_with_real_classpath_families() {
        var realFamilies = ConnectorManifestLoader.discoverProviders();
        var realOps = new ProviderConfigOperations(registry, credentialFacade, realFamilies);

        var result = realOps.providerDiscover();

        assertThat(result.providers().stream().map(p -> p.providerId()).toList())
                .contains("google", "microsoft", "twilio");
        var google = result.providers().stream()
                .filter(p -> "google".equals(p.providerId())).findFirst().orElseThrow();
        assertThat(google.consoleUrl()).isNotNull();
        assertThat(google.fields()).isNotEmpty();
        assertThat(google.fields().stream().map(f -> f.name()).toList())
                .contains("client-id", "client-secret");
    }

    @Test
    void full_lifecycle_configure_then_unconfigure() {
        var result = operations.providerConfigure("google",
                Map.of("client-id", "lifecycle-id", "client-secret", "lifecycle-secret"));
        assertThat(result.status()).isIn(ProviderConfigStatus.CONFIGURED, ProviderConfigStatus.VERIFIED);

        var status = operations.providerStatus("google");
        assertThat(status.fields().stream().allMatch(f -> f.configured())).isTrue();

        var unconfigured = operations.providerUnconfigure("google");
        assertThat(unconfigured.status()).isEqualTo(ProviderConfigStatus.UNCONFIGURED);

        var afterUnconfigure = operations.providerStatus("google");
        assertThat(afterUnconfigure.fields().stream().noneMatch(f -> f.configured())).isTrue();
    }

// --- named instances ---

    @Test
    void configure_instance_stores_named_credentials() {
        operations.providerConfigureInstance("google",
                                             Map.of("client-id", "id-work", "client-secret", "secret-work"), "work-account");
        assertThat(credentialFacade.resolve("google", "client-id", "work-account"))
                .hasValue("id-work");
        assertThat(credentialFacade.resolve("google", "client-id")).isEmpty();
    }

    @Test
    void unconfigure_instance_removes_only_that_instance() {
        operations.providerConfigure("google",
                                     Map.of("client-id", "id-default", "client-secret", "s1"));
        operations.providerConfigureInstance("google",
                                             Map.of("client-id", "id-work", "client-secret", "s2"), "work");
        operations.providerUnconfigureInstance("google", "work");
        assertThat(credentialFacade.resolve("google", "client-id")).hasValue("id-default");
        assertThat(credentialFacade.resolve("google", "client-id", "work")).isEmpty();
    }

    @Test
    void providerInstances_lists_all_instances() {
        operations.providerConfigure("google",
                                     Map.of("client-id", "id-default", "client-secret", "s1"));
        operations.providerConfigureInstance("google",
                                             Map.of("client-id", "id-work", "client-secret", "s2"), "work");
        var instances = operations.providerInstances("google");
        assertThat(instances).extracting(io.casehub.connectors.graphql.dto.ProviderDiscoverResult.InstanceSummary::name)
                             .containsExactlyInAnyOrder("default", "work");
    }

    @Test
    void discover_includes_instances_in_summary() {
        operations.providerConfigure("google",
                                     Map.of("client-id", "id-1", "client-secret", "s1"));
        var result = operations.providerDiscover();
        var googleSummary = result.providers().stream()
                                  .filter(p -> "google".equals(p.providerId())).findFirst().orElseThrow();
        assertThat(googleSummary.instances()).isNotNull();
        assertThat(googleSummary.instances()).extracting(io.casehub.connectors.graphql.dto.ProviderDiscoverResult.InstanceSummary::name)
                                             .contains("default");
    }
}
