package io.casehub.connectors.lifecycle;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class InMemoryCredentialFacadeTest {

    @Test
    void resolves_credential_from_store() {
        var facade = new InMemoryCredentialFacade(Map.of(
                "numbrrs", Map.of("api-key", "test-key-123", "signing-secret", "secret-456")));

        assertThat(facade.resolve("numbrrs", "api-key")).contains("test-key-123");
        assertThat(facade.resolve("numbrrs", "signing-secret")).contains("secret-456");
        assertThat(facade.resolve("numbrrs", "missing")).isEmpty();
        assertThat(facade.resolve("unknown", "api-key")).isEmpty();
    }

    @Test
    void resolveAll_returns_all_fields_for_provider() {
        var facade = new InMemoryCredentialFacade(Map.of(
                "numbrrs", Map.of("api-key", "key", "numbers", "+447700100001")));

        assertThat(facade.resolveAll("numbrrs")).containsEntry("api-key", "key");
        assertThat(facade.resolveAll("numbrrs")).containsEntry("numbers", "+447700100001");
        assertThat(facade.resolveAll("unknown")).isEmpty();
    }

    @Test
    void isConfigured_checks_required_fields() {
        var facade = new InMemoryCredentialFacade(Map.of(
                "numbrrs", Map.of("api-key", "key")));

        assertThat(facade.isConfigured("numbrrs", List.of("api-key"))).isTrue();
        assertThat(facade.isConfigured("numbrrs", List.of("api-key", "signing-secret"))).isFalse();
        assertThat(facade.isConfigured("unknown", List.of("api-key"))).isFalse();
    }

    @Test
    void source_returns_credential_store_when_present() {
        var facade = new InMemoryCredentialFacade(Map.of(
                "numbrrs", Map.of("api-key", "key")));

        assertThat(facade.source("numbrrs", "api-key"))
                .isEqualTo(ProviderCredentialFacade.CredentialSource.CREDENTIAL_STORE);
        assertThat(facade.source("numbrrs", "missing"))
                .isEqualTo(ProviderCredentialFacade.CredentialSource.NONE);
    }

    @Test
    void resolve_with_name_returns_named_instance_value() {
        var facade = new InMemoryCredentialFacade(Map.of(
                "signal/+447700900001", Map.of("number", "+447700900001"),
                "signal", Map.of("number", "+447700900000")));
        assertThat(facade.resolve("signal", "number", "+447700900001"))
                .contains("+447700900001");
    }

    @Test
    void resolve_without_name_defaults_to_default_instance() {
        var facade = new InMemoryCredentialFacade(Map.of(
                "signal", Map.of("number", "+447700900000")));
        assertThat(facade.resolve("signal", "number"))
                .contains("+447700900000");
    }

    @Test
    void store_to_named_instance_does_not_affect_default() {
        var creds = new java.util.HashMap<String, Map<String, String>>();
        creds.put("signal", new java.util.HashMap<>(Map.of("number", "+447700900000")));
        var facade = new InMemoryCredentialFacade(creds);
        facade.store("signal", "number", "+447700900001", "+447700900001");
        assertThat(facade.resolve("signal", "number")).contains("+447700900000");
        assertThat(facade.resolve("signal", "number", "+447700900001")).contains("+447700900001");
    }

    @Test
    void instanceNames_returns_all_distinct_names() {
        var facade = new InMemoryCredentialFacade(Map.of(
                "signal/+447700900001", Map.of("number", "+447700900001"),
                "signal/+447700900002", Map.of("number", "+447700900002"),
                "signal", Map.of("number", "+447700900000")));
        assertThat(facade.instanceNames("signal"))
                .containsExactlyInAnyOrder("default", "+447700900001", "+447700900002");
    }

    @Test
    void instanceNames_returns_default_when_no_named_instances() {
        var facade = new InMemoryCredentialFacade(Map.of(
                "signal", Map.of("number", "+447700900000")));
        assertThat(facade.instanceNames("signal")).containsExactly("default");
    }

    @Test
    void isConfigured_checks_named_instance_fields() {
        var facade = new InMemoryCredentialFacade(Map.of(
                "signal/+447700900001", Map.of("number", "+447700900001"),
                "signal", Map.of("number", "+447700900000")));
        assertThat(facade.isConfigured("signal", List.of("number"), "+447700900001")).isTrue();
        assertThat(facade.isConfigured("signal", List.of("number", "extra"), "+447700900001")).isFalse();
    }
}
