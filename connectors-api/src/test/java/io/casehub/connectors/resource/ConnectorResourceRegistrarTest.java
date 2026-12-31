package io.casehub.connectors.resource;

import io.casehub.connectors.lifecycle.InMemoryCredentialFacade;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;

class ConnectorResourceRegistrarTest {

    @Test
    void default_instance_registered_at_startup() {
        var facade = new InMemoryCredentialFacade(Map.of(
                "numbrrs", Map.of("api-key", "test-key")));
        var registry = new ResourceRegistry();
        var registrar = new ConnectorResourceRegistrar(registry, facade);
        registrar.addFactory(stubFactory("numbrrs", "api-key"));
        registrar.registerAll();

        var ops = registry.lookup("numbrrs", null, "phone-number");
        assertThat(ops).isPresent();
        assertThat(ops.get().list()).hasSize(1);
        assertThat(ops.get().list().getFirst().id()).isEqualTo("test-key");
    }

    @Test
    void named_instance_registered_at_startup_when_credentials_exist() {
        var facade = new InMemoryCredentialFacade(Map.of(
                "twilio", Map.of("account-sid", "default-sid"),
                "twilio/sub-acct-1", Map.of("account-sid", "sub-sid-1")));
        var registry = new ResourceRegistry();
        var registrar = new ConnectorResourceRegistrar(registry, facade);
        registrar.addFactory(stubFactory("twilio", "account-sid"));
        registrar.registerAll();

        assertThat(registry.lookup("twilio", null, "phone-number")).isPresent();
        assertThat(registry.lookup("twilio", "sub-acct-1", "phone-number")).isPresent();

        var defaultOps = registry.lookup("twilio", null, "phone-number").orElseThrow();
        assertThat(defaultOps.list().getFirst().id()).isEqualTo("default-sid");

        var namedOps = registry.lookup("twilio", "sub-acct-1", "phone-number").orElseThrow();
        assertThat(namedOps.list().getFirst().id()).isEqualTo("sub-sid-1");
    }

    @Test
    void dynamic_instance_registration_via_registerInstance() {
        var facade = new InMemoryCredentialFacade(Map.of(
                "numbrrs", Map.of("api-key", "default-key")));
        var registry = new ResourceRegistry();
        var registrar = new ConnectorResourceRegistrar(registry, facade);
        registrar.addFactory(stubFactory("numbrrs", "api-key"));
        registrar.registerAll();

        assertThat(registry.lookup("numbrrs", "acct-2", "phone-number")).isEmpty();

        facade.store("numbrrs", "api-key", "new-key", "acct-2");
        registrar.registerInstance("numbrrs", "acct-2");

        var ops = registry.lookup("numbrrs", "acct-2", "phone-number");
        assertThat(ops).isPresent();
        assertThat(ops.get().list().getFirst().id()).isEqualTo("new-key");
    }

    @Test
    void unregisterInstance_removes_all_resource_types() {
        var facade = new InMemoryCredentialFacade(Map.of(
                "twilio/sub-1", Map.of("account-sid", "sid-1")));
        var registry = new ResourceRegistry();
        var registrar = new ConnectorResourceRegistrar(registry, facade);
        registrar.addFactory(stubFactory("twilio", "account-sid"));
        registrar.registerInstance("twilio", "sub-1");

        assertThat(registry.lookup("twilio", "sub-1", "phone-number")).isPresent();

        registrar.unregisterInstance("twilio", "sub-1");

        assertThat(registry.lookup("twilio", "sub-1", "phone-number")).isEmpty();
    }

    @Test
    void factory_with_missing_credentials_registers_nothing() {
        var facade = new InMemoryCredentialFacade(Map.of());
        var registry = new ResourceRegistry();
        var registrar = new ConnectorResourceRegistrar(registry, facade);
        registrar.addFactory(stubFactory("numbrrs", "api-key"));
        registrar.registerAll();

        assertThat(registry.forConnector("numbrrs")).isEmpty();
    }

    @Test
    void multiple_factories_register_independently() {
        var facade = new InMemoryCredentialFacade(Map.of(
                "numbrrs", Map.of("api-key", "n-key"),
                "twilio", Map.of("account-sid", "t-sid")));
        var registry = new ResourceRegistry();
        var registrar = new ConnectorResourceRegistrar(registry, facade);
        registrar.addFactory(stubFactory("numbrrs", "api-key"));
        registrar.addFactory(stubFactory("twilio", "account-sid"));
        registrar.registerAll();

        assertThat(registry.lookup("numbrrs", null, "phone-number")).isPresent();
        assertThat(registry.lookup("twilio", null, "phone-number")).isPresent();

        var providers = registry.connectorsProviding("phone-number");
        assertThat(providers).hasSize(2);
    }

    @Test
    void registerInstance_with_unknown_connector_is_a_noop() {
        var facade = new InMemoryCredentialFacade(Map.of());
        var registry = new ResourceRegistry();
        var registrar = new ConnectorResourceRegistrar(registry, facade);

        registrar.registerInstance("unknown", "some-instance");

        assertThat(registry.forConnector("unknown")).isEmpty();
    }

    private static ResourceOperationsFactory stubFactory(String connectorId, String credentialField) {
        return new ResourceOperationsFactory() {
            @Override
            public String connectorId() { return connectorId; }

            @Override
            public List<ResourceOperations> create(Function<String, Optional<String>> credentialResolver) {
                var value = credentialResolver.apply(credentialField).orElse(null);
                if (value == null) return List.of();
                return List.of(new ResourceOperations() {
                    @Override public String resourceType() { return "phone-number"; }
                    @Override public List<ResourceEntry> list() {
                        return List.of(new ResourceEntry(value, "+" + value, "active", List.of()));
                    }
                });
            }
        };
    }
}
