package io.casehub.connectors.mobile.spi;

import io.casehub.connectors.mobile.model.NumberCapabilities;
import io.casehub.connectors.mobile.model.NumberCapability;
import io.casehub.connectors.mobile.model.NumberStatus;
import io.casehub.connectors.mobile.model.PhoneNumber;
import io.casehub.connectors.resource.ResourceOperations;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class NumberInfoAsResourceOperationsTest {

    @Test
    void mapsPhoneNumberToResourceEntry() {
        MobilePlatform.NumberInfo info = new MobilePlatform.NumberInfo() {
            @Override public List<PhoneNumber> listNumbers() {
                return List.of(new PhoneNumber("n1", "+447700900001",
                        EnumSet.of(NumberCapability.SMS, NumberCapability.VOICE), NumberStatus.READY));
            }
            @Override public NumberCapabilities lookup(String phone) { return null; }
        };

        ResourceOperations ops = info.asResourceOperations();
        assertEquals("phone-number", ops.resourceType());
        var entries = ops.list();
        assertEquals(1, entries.size());
        var entry = entries.get(0);
        assertEquals("n1", entry.id());
        assertEquals("+447700900001", entry.displayName());
        assertEquals("READY", entry.status());
        assertEquals(2, entry.attributes().size());
        assertTrue(entry.attributes().stream().anyMatch(a -> "SMS".equals(a.value())));
        assertTrue(entry.attributes().stream().anyMatch(a -> "VOICE".equals(a.value())));
        assertTrue(entry.attributes().stream().allMatch(a -> "capabilities".equals(a.key())));
    }

    @Test
    void emptyNumberListReturnsEmpty() {
        MobilePlatform.NumberInfo info = new MobilePlatform.NumberInfo() {
            @Override public List<PhoneNumber> listNumbers() { return List.of(); }
            @Override public NumberCapabilities lookup(String phone) { return null; }
        };
        assertTrue(info.asResourceOperations().list().isEmpty());
    }

    @Test
    void resourceTypeIsPhoneNumber() {
        MobilePlatform.NumberInfo info = new MobilePlatform.NumberInfo() {
            @Override public List<PhoneNumber> listNumbers() { return List.of(); }
            @Override public NumberCapabilities lookup(String phone) { return null; }
        };
        assertEquals("phone-number", info.asResourceOperations().resourceType());
    }
}
