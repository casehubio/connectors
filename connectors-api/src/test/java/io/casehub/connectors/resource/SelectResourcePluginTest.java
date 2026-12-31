package io.casehub.connectors.resource;

import io.casehub.yaml.plugin.api.Result;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SelectResourcePluginTest {

    private ResourceRegistry registryWithNumbers() {
        var registry = new ResourceRegistry();
        registry.register("numbrrs", new ResourceOperations() {
            @Override public String resourceType() { return "phone-number"; }
            @Override public List<ResourceEntry> list() {
                return List.of(new ResourceEntry("n1", "+447700900001", "READY",
                        List.of(new ResourceAttribute("capabilities", "SMS"),
                                new ResourceAttribute("capabilities", "VOICE"))));
            }
        });
        return registry;
    }

    @Test
    void findsMatchingResource() {
        var plugin = new SelectResourcePlugin("phone-number", Map.of("capabilities", "SMS"), null);
        var result = plugin.execute(registryWithNumbers());
        assertTrue(result.isSuccess());
        assertEquals("+447700900001", result.output().get("value"));
        assertEquals("numbrrs", result.output().get("provider"));
    }

    @Test
    void noMatchReturnsFailure() {
        var plugin = new SelectResourcePlugin("bank-account", null, null);
        var result = plugin.execute(registryWithNumbers());
        assertFalse(result.isSuccess());
    }

    @Test
    void filterByAttributeMatches() {
        var plugin = new SelectResourcePlugin("phone-number", Map.of("capabilities", "VOICE"), null);
        var result = plugin.execute(registryWithNumbers());
        assertTrue(result.isSuccess());
    }

    @Test
    void emptyFilterMatchesAny() {
        var plugin = new SelectResourcePlugin("phone-number", Map.of(), null);
        var result = plugin.execute(registryWithNumbers());
        assertTrue(result.isSuccess());
    }

    @Test
    void filterNoMatchReturnsFailure() {
        var plugin = new SelectResourcePlugin("phone-number", Map.of("capabilities", "WHATSAPP"), null);
        var result = plugin.execute(registryWithNumbers());
        assertFalse(result.isSuccess());
    }
}
