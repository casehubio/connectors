package io.casehub.connectors.resource;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResourceRegistryTest {

    private final ResourceRegistry registry = new ResourceRegistry();

    private ResourceOperations phoneNumberOps() {
        return new ResourceOperations() {
            @Override public String resourceType() { return "phone-number"; }
            @Override public List<ResourceEntry> list() {
                return List.of(new ResourceEntry("n1", "+44", "READY", List.of()));
            }
        };
    }

    @Test
    void registerAndLookupDefaultInstance() {
        registry.register("numbrrs", phoneNumberOps());
        var ops = registry.lookup("numbrrs", null, "phone-number");
        assertTrue(ops.isPresent());
        assertEquals("phone-number", ops.get().resourceType());
    }

    @Test
    void lookupUnregisteredReturnsEmpty() {
        assertTrue(registry.lookup("unknown", null, "phone-number").isEmpty());
    }

    @Test
    void connectorsProvidingReturnsAll() {
        registry.register("numbrrs", phoneNumberOps());
        registry.register("twilio", phoneNumberOps());
        var providers = registry.connectorsProviding("phone-number");
        assertEquals(2, providers.size());
    }

    @Test
    void forConnectorReturnsAllOps() {
        registry.register("numbrrs", phoneNumberOps());
        var ops = registry.forConnector("numbrrs");
        assertEquals(1, ops.size());
    }

    @Test
    void registerNamedInstance() {
        registry.register("twilio", "sub-account-1", phoneNumberOps());
        var ops = registry.lookup("twilio", "sub-account-1", "phone-number");
        assertTrue(ops.isPresent());
        assertTrue(registry.lookup("twilio", null, "phone-number").isEmpty());
    }

    @Test
    void unregisterAllRemovesNamedInstance() {
        registry.register("twilio", "sub-1", phoneNumberOps());
        registry.register("twilio", phoneNumberOps());
        assertTrue(registry.lookup("twilio", "sub-1", "phone-number").isPresent());

        registry.unregisterAll("twilio", "sub-1");

        assertTrue(registry.lookup("twilio", "sub-1", "phone-number").isEmpty());
        assertTrue(registry.lookup("twilio", null, "phone-number").isPresent());
    }

    @Test
    void unregisterAllDefaultInstance() {
        registry.register("numbrrs", phoneNumberOps());
        assertTrue(registry.lookup("numbrrs", null, "phone-number").isPresent());

        registry.unregisterAll("numbrrs", null);

        assertTrue(registry.lookup("numbrrs", null, "phone-number").isEmpty());
    }

}
