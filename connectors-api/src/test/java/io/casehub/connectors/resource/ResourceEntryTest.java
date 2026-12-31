package io.casehub.connectors.resource;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ResourceEntryTest {

    @Test
    void entryPreservesAllFields() {
        var attrs = List.of(new ResourceAttribute("capabilities", "SMS"));
        var entry = new ResourceEntry("n1", "+447700900001", "READY", attrs);
        assertEquals("n1", entry.id());
        assertEquals("+447700900001", entry.displayName());
        assertEquals("READY", entry.status());
        assertEquals(1, entry.attributes().size());
        assertEquals("SMS", entry.attributes().get(0).value());
    }

    @Test
    void entryWithEmptyAttributes() {
        var entry = new ResourceEntry("n1", "+447700900001", "READY", List.of());
        assertTrue(entry.attributes().isEmpty());
    }

    @Test
    void attributePreservesKeyValue() {
        var attr = new ResourceAttribute("capabilities", "VOICE");
        assertEquals("capabilities", attr.key());
        assertEquals("VOICE", attr.value());
    }
}
