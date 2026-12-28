package io.casehub.connectors.fixture;

import io.casehub.connectors.PageRequest;
import io.casehub.connectors.mobile.model.NumberCapability;
import io.casehub.connectors.mobile.model.PhoneNumber;
import io.casehub.connectors.mobile.model.SmsMessage;
import io.casehub.connectors.mobile.spi.MobilePlatform;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class MockSmsPlatformTest {

    private MockSmsPlatform platform;

    @BeforeEach
    void setUp() {
        platform = new MockSmsPlatform();
    }

    @Test
    void id_returns_mock_sms() {
        assertThat(platform.id()).isEqualTo("mock-sms");
    }

    @Test
    void supports_sms_and_number_info() {
        assertThat(platform.supports(MobilePlatform.Sms.class)).isTrue();
        assertThat(platform.supports(MobilePlatform.NumberInfo.class)).isTrue();
    }

    @Test
    void does_not_support_voice_or_messaging() {
        assertThat(platform.supports(MobilePlatform.VoiceCall.class)).isFalse();
        assertThat(platform.supports(MobilePlatform.Messaging.class)).isFalse();
        assertThat(platform.supports(MobilePlatform.VoiceCallControl.class)).isFalse();
        assertThat(platform.supports(MobilePlatform.Voicemail.class)).isFalse();
    }

    @Test
    void listNumbers_returns_one_sms_capable_number() {
        List<PhoneNumber> numbers = platform.numberInfo().listNumbers();

        assertThat(numbers).hasSize(1);
        PhoneNumber num = numbers.get(0);
        assertThat(num.number()).isEqualTo("+447700900001");
        assertThat(num.capabilities()).contains(NumberCapability.SMS);
    }

    @Test
    void listMessages_includes_signal_verification_code() {
        var page = platform.sms().listMessages(PageRequest.first(100));

        assertThat(page.items()).isNotEmpty();
        SmsMessage verification = page.items().stream()
                .filter(m -> m.body().contains("Signal"))
                .findFirst().orElseThrow();
        assertThat(verification.to()).isEqualTo("+447700900001");

        var matcher = Pattern.compile("Signal.*?(\\d{3}-\\d{3})").matcher(verification.body());
        assertThat(matcher.find()).isTrue();
        assertThat(matcher.group(1)).isEqualTo("123-456");
    }

    @Test
    void send_returns_failure() {
        var result = platform.sms().send("+447700900002", "Hello");

        assertThat(result.ok()).isFalse();
    }

    @Test
    void send_with_options_returns_failure() {
        var result = platform.sms().send("+447700900002", "Hello",
                new io.casehub.connectors.mobile.model.SmsOptions(null, null));

        assertThat(result.ok()).isFalse();
    }

    @Test
    void number_lookup_returns_sms_capable() {
        var caps = platform.numberInfo().lookup("+447700900001");
        assertThat(caps).isNotNull();
        assertThat(caps.capabilities()).contains(NumberCapability.SMS);
    }
}
