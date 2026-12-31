package io.casehub.connectors.lifecycle;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class ConfigAwareCredentialFacadeTest {

    @Test
    void resolve_returns_delegate_value_when_present() {
        var delegate = new InMemoryCredentialFacade(Map.of("signal", Map.of("number", "+447700900001")));
        var facade = new ConfigAwareCredentialFacade(delegate);

        assertThat(facade.resolve("signal", "number")).hasValue("+447700900001");
    }

    @Test
    void resolve_returns_empty_when_no_source_has_value() {
        var delegate = new InMemoryCredentialFacade(Map.of());
        var facade = new ConfigAwareCredentialFacade(delegate);

        assertThat(facade.resolve("signal", "number")).isEmpty();
    }

    @Test
    void source_returns_credential_store_when_delegate_has_value() {
        var delegate = new InMemoryCredentialFacade(Map.of("signal", Map.of("number", "+447700900001")));
        var facade = new ConfigAwareCredentialFacade(delegate);

        assertThat(facade.source("signal", "number"))
                .isEqualTo(ProviderCredentialFacade.CredentialSource.CREDENTIAL_STORE);
    }

    @Test
    void source_returns_none_when_no_source_has_value() {
        var delegate = new InMemoryCredentialFacade(Map.of());
        var facade = new ConfigAwareCredentialFacade(delegate);

        assertThat(facade.source("signal", "number"))
                .isEqualTo(ProviderCredentialFacade.CredentialSource.NONE);
    }

    @Test
    void isConfigured_true_when_delegate_has_all_fields() {
        var delegate = new InMemoryCredentialFacade(Map.of("signal", Map.of("number", "+447700900001")));
        var facade = new ConfigAwareCredentialFacade(delegate);

        assertThat(facade.isConfigured("signal", List.of("number"))).isTrue();
    }

    @Test
    void isConfigured_false_when_no_source_has_field() {
        var delegate = new InMemoryCredentialFacade(Map.of());
        var facade = new ConfigAwareCredentialFacade(delegate);

        assertThat(facade.isConfigured("signal", List.of("number"))).isFalse();
    }

    @Test
    void store_delegates_to_underlying_facade() {
        var delegate = new InMemoryCredentialFacade(Map.of());
        var facade = new ConfigAwareCredentialFacade(delegate);

        facade.store("signal", "number", "+447700900001");
    }

    @Test
    void resolveAll_delegates_to_underlying_facade() {
        var delegate = new InMemoryCredentialFacade(Map.of("signal", Map.of("number", "+447700900001")));
        var facade = new ConfigAwareCredentialFacade(delegate);

        assertThat(facade.resolveAll("signal")).containsEntry("number", "+447700900001");
    }

    @Test
    void toConfigKey_derives_from_provider_and_field() {
        assertThat(ConfigAwareCredentialFacade.toConfigKey("signal", "api-url"))
                .isEqualTo("casehub.signal.api-url");
    }

    @Test
    void toEnvKey_uppercases_and_replaces_hyphens() {
        assertThat(ConfigAwareCredentialFacade.toEnvKey("signal", "api-url"))
                .isEqualTo("CASEHUB_SIGNAL_API_URL");
    }

    @Test
    void resolve_falls_back_to_config_lookup() {
        var delegate = new InMemoryCredentialFacade(Map.of());
        var facade = new ConfigAwareCredentialFacade(delegate,
                                                     key -> "casehub.signal.api-url".equals(key)
                                                            ? Optional.of("http://localhost:7583") : Optional.empty());

        assertThat(facade.resolve("signal", "api-url")).hasValue("http://localhost:7583");
    }

    @Test
    void source_returns_config_when_config_lookup_resolves() {
        var delegate = new InMemoryCredentialFacade(Map.of());
        var facade = new ConfigAwareCredentialFacade(delegate,
                                                     key -> "casehub.signal.api-url".equals(key)
                                                            ? Optional.of("http://localhost:7583") : Optional.empty());

        assertThat(facade.source("signal", "api-url"))
                .isEqualTo(ProviderCredentialFacade.CredentialSource.CONFIG);
    }

    @Test
    void isConfigured_true_when_config_lookup_resolves_all_fields() {
        var delegate = new InMemoryCredentialFacade(Map.of());
        var facade = new ConfigAwareCredentialFacade(delegate,
                                                     key -> "casehub.signal.api-url".equals(key)
                                                            ? Optional.of("http://localhost:7583") : Optional.empty());

        assertThat(facade.isConfigured("signal", List.of("api-url"))).isTrue();
    }

    @Test
    void credential_store_takes_precedence_over_config() {
        var delegate = new InMemoryCredentialFacade(Map.of("signal", Map.of("api-url", "http://custom:9999")));
        var facade = new ConfigAwareCredentialFacade(delegate,
                                                     key -> Optional.of("http://localhost:7583"));

        assertThat(facade.resolve("signal", "api-url")).hasValue("http://custom:9999");
        assertThat(facade.source("signal", "api-url"))
                .isEqualTo(ProviderCredentialFacade.CredentialSource.CREDENTIAL_STORE);
    }


// --- named instances ---

    @Test
    void named_instance_resolves_from_store_only() {
        var delegate = new InMemoryCredentialFacade(Map.of(
                "signal/+447700900001", Map.of("number", "+447700900001")));
        var facade = new ConfigAwareCredentialFacade(delegate);
        assertThat(facade.resolve("signal", "number", "+447700900001"))
                .hasValue("+447700900001");
        assertThat(facade.source("signal", "number", "+447700900001"))
                .isEqualTo(ProviderCredentialFacade.CredentialSource.CREDENTIAL_STORE);
    }

    @Test
    void named_instance_does_not_fallback_to_config() {
        var delegate = new InMemoryCredentialFacade(Map.of());
        var facade = new ConfigAwareCredentialFacade(delegate,
                                                     key -> Optional.of("from-config"));
        assertThat(facade.resolve("signal", "number", "+447700900001")).isEmpty();
    }

    @Test
    void instanceNames_delegates_to_underlying() {
        var delegate = new InMemoryCredentialFacade(Map.of(
                "signal/+447700900001", Map.of("number", "+447700900001"),
                "signal", Map.of("number", "+447700900000")));
        var facade = new ConfigAwareCredentialFacade(delegate);
        assertThat(facade.instanceNames("signal"))
                .containsExactlyInAnyOrder("default", "+447700900001");
    }

    @Test
    void remove_stores_sentinel_when_config_source_exists() {
        var delegate = new InMemoryCredentialFacade(Map.of("signal", Map.of("api-url", "http://old")));
        var facade = new ConfigAwareCredentialFacade(delegate,
                                                     key -> "casehub.signal.api-url".equals(key)
                                                            ? Optional.of("http://from-config") : Optional.empty());

        facade.remove("signal", "api-url");

        assertThat(facade.resolve("signal", "api-url")).isEmpty();
        assertThat(delegate.resolve("signal", "api-url")).hasValue("__DELETED__");
    }

    @Test
    void remove_delegates_removal_when_no_config_source() {
        var delegate = new InMemoryCredentialFacade(Map.of("signal", Map.of("number", "+447700900001")));
        var facade   = new ConfigAwareCredentialFacade(delegate);

        facade.remove("signal", "number");

        assertThat(facade.resolve("signal", "number")).isEmpty();
        assertThat(delegate.resolve("signal", "number")).isEmpty();
    }

    @Test
    void store_overwrites_sentinel() {
        var delegate = new InMemoryCredentialFacade(Map.of("signal", Map.of("api-url", "http://old")));
        var facade = new ConfigAwareCredentialFacade(delegate,
                                                     key -> "casehub.signal.api-url".equals(key)
                                                            ? Optional.of("http://from-config") : Optional.empty());

        facade.remove("signal", "api-url");
        assertThat(facade.resolve("signal", "api-url")).isEmpty();

        facade.store("signal", "api-url", "http://new-value");
        assertThat(facade.resolve("signal", "api-url")).hasValue("http://new-value");
    }

    @Test
    void resolve_returns_empty_for_deleted_sentinel() {
        var delegate = new InMemoryCredentialFacade(Map.of("signal", Map.of("api-url", "__DELETED__")));
        var facade = new ConfigAwareCredentialFacade(delegate,
                                                     key -> "casehub.signal.api-url".equals(key)
                                                            ? Optional.of("http://from-config") : Optional.empty());

        assertThat(facade.resolve("signal", "api-url")).isEmpty();
    }

    @Test
    void source_returns_none_for_deleted_field() {
        var delegate = new InMemoryCredentialFacade(Map.of("signal", Map.of("api-url", "__DELETED__")));
        var facade = new ConfigAwareCredentialFacade(delegate,
                                                     key -> "casehub.signal.api-url".equals(key)
                                                            ? Optional.of("http://from-config") : Optional.empty());

        assertThat(facade.source("signal", "api-url"))
                .isEqualTo(ProviderCredentialFacade.CredentialSource.NONE);
    }
}
