package io.casehub.connectors.fixture;

import io.casehub.connectors.Page;
import io.casehub.connectors.PageRequest;
import io.casehub.connectors.mobile.model.MessageDirection;
import io.casehub.connectors.mobile.model.MessageStatus;
import io.casehub.connectors.mobile.model.NumberCapabilities;
import io.casehub.connectors.mobile.model.NumberCapability;
import io.casehub.connectors.mobile.model.NumberStatus;
import io.casehub.connectors.mobile.model.NumberType;
import io.casehub.connectors.mobile.model.PhoneNumber;
import io.casehub.connectors.mobile.model.SendResult;
import io.casehub.connectors.mobile.model.SmsMessage;
import io.casehub.connectors.mobile.model.SmsOptions;
import io.casehub.connectors.mobile.spi.MobilePlatform;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public class MockSmsPlatform implements MobilePlatform {

    static final String TEST_NUMBER = "+447700900001";
    static final String VERIFICATION_CODE = "123-456";

    private final MobilePlatform delegate;

    public MockSmsPlatform() {
        this.delegate = MobilePlatform.builder("mock-sms")
                .sms(new MockSms())
                .numberInfo(new MockNumberInfo())
                .build();
    }

    @Override public String id() { return "mock-sms"; }
    @Override public boolean supports(Class<?> c) { return delegate.supports(c); }
    @Override public Sms sms() { return delegate.sms(); }
    @Override public VoiceCall voiceCall() { return delegate.voiceCall(); }
    @Override public VoiceCallControl voiceCallControl() { return delegate.voiceCallControl(); }
    @Override public Voicemail voicemail() { return delegate.voicemail(); }
    @Override public Messaging messaging() { return delegate.messaging(); }
    @Override public NumberInfo numberInfo() { return delegate.numberInfo(); }
    @Override public NumberProvisioning numberProvisioning() { return delegate.numberProvisioning(); }

    private static class MockSms implements Sms {
        @Override
        public SendResult send(String to, String body) {
            return SendResult.failure("mock SMS is receive-only");
        }

        @Override
        public SendResult send(String to, String body, SmsOptions options) {
            return SendResult.failure("mock SMS is receive-only");
        }

        @Override
        public Page<SmsMessage> listMessages(PageRequest request) {
            var msg = new SmsMessage(
                    "mock-sms-1",
                    "+1234567890",
                    TEST_NUMBER,
                    "Your Signal verification code: " + VERIFICATION_CODE,
                    MessageStatus.DELIVERED,
                    MessageDirection.INBOUND,
                    Instant.now());
            return Page.of(List.of(msg));
        }
    }

    private static class MockNumberInfo implements NumberInfo {
        private static final Set<NumberCapability> SMS_CAPABLE = EnumSet.of(NumberCapability.SMS);

        @Override
        public List<PhoneNumber> listNumbers() {
            return List.of(new PhoneNumber(
                    "mock-1",
                    TEST_NUMBER,
                    SMS_CAPABLE,
                    NumberStatus.READY));
        }

        @Override
        public NumberCapabilities lookup(String phoneNumber) {
            return new NumberCapabilities(
                    phoneNumber, "Mock Carrier", SMS_CAPABLE, "GB", NumberType.MOBILE);
        }
    }
}
