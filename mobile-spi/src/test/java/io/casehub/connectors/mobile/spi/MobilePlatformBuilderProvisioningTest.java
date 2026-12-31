package io.casehub.connectors.mobile.spi;

import io.casehub.connectors.mobile.model.NumberCapabilities;
import io.casehub.connectors.mobile.model.NumberCapability;
import io.casehub.connectors.mobile.model.NumberProvisionRequest;
import io.casehub.connectors.mobile.model.NumberSearchCriteria;
import io.casehub.connectors.mobile.model.NumberStatus;
import io.casehub.connectors.mobile.model.NumberType;
import io.casehub.connectors.mobile.model.PhoneNumber;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class MobilePlatformBuilderProvisioningTest {

    private final MobilePlatform.NumberProvisioning stubProvisioning = new MobilePlatform.NumberProvisioning() {
        @Override public List<PhoneNumber> listNumbers() {
            return List.of(new PhoneNumber("n1", "+44", EnumSet.of(NumberCapability.SMS), NumberStatus.READY));
        }
        @Override public NumberCapabilities lookup(String phone) {
            return new NumberCapabilities(phone, "test", EnumSet.of(NumberCapability.SMS), "GB", NumberType.MOBILE);
        }
        @Override public PhoneNumber provision(NumberProvisionRequest req) {
            return new PhoneNumber("n2", "+44new", EnumSet.of(NumberCapability.SMS), NumberStatus.PROVISIONING);
        }
        @Override public void release(String id) {}
        @Override public List<PhoneNumber> availableNumbers(NumberSearchCriteria criteria) { return List.of(); }
    };

    @Test
    void builderWithProvisioningSupportsBoth() {
        var platform = MobilePlatform.builder("test").numberProvisioning(stubProvisioning).build();
        assertTrue(platform.supports(MobilePlatform.NumberInfo.class));
        assertTrue(platform.supports(MobilePlatform.NumberProvisioning.class));
    }

    @Test
    void builderWithOnlyNumberInfoDoesNotSupportProvisioning() {
        MobilePlatform.NumberInfo infoOnly = new MobilePlatform.NumberInfo() {
            @Override public List<PhoneNumber> listNumbers() { return List.of(); }
            @Override public NumberCapabilities lookup(String phone) { return null; }
        };
        var platform = MobilePlatform.builder("test").numberInfo(infoOnly).build();
        assertTrue(platform.supports(MobilePlatform.NumberInfo.class));
        assertFalse(platform.supports(MobilePlatform.NumberProvisioning.class));
    }

    @Test
    void numberProvisioningReturnsNoOpWhenNotSet() {
        var platform = MobilePlatform.builder("test").build();
        assertNotNull(platform.numberProvisioning());
        assertFalse(platform.supports(MobilePlatform.NumberProvisioning.class));
    }

    @Test
    void numberInfoReturnsProvisioningImplWhenSet() {
        var platform = MobilePlatform.builder("test").numberProvisioning(stubProvisioning).build();
        assertSame(stubProvisioning, platform.numberInfo());
    }
}
