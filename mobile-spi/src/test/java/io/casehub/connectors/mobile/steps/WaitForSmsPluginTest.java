package io.casehub.connectors.mobile.steps;

import io.casehub.connectors.Page;
import io.casehub.connectors.PageRequest;
import io.casehub.connectors.mobile.model.SmsMessage;
import io.casehub.connectors.mobile.spi.MobilePlatform;
import io.casehub.connectors.mobile.spi.MobilePlatformService;
import io.casehub.yaml.plugin.api.Result;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class WaitForSmsPluginTest {

    @Test
    void matches_sms_with_provider_specified() {
        var msg = new SmsMessage("1", "+44sender", "+447700900001",
                "Signal code: 123-456", null, null, Instant.now());
        var service = serviceWith(platformWith("numbrrs", List.of(msg)));

        var plugin = new WaitForSmsPlugin("numbrrs", "+447700900001",
                "Signal.*?(\\d{3}-\\d{3})", "5s", null);
        var result = plugin.execute(service);

        assertThat(result).isInstanceOf(Result.Success.class);
        assertThat(result.output().get("code")).isEqualTo("123-456");
    }

    @Test
    void auto_discovers_provider_when_not_specified() {
        var msg = new SmsMessage("1", "+44sender", "+447700900001",
                "Signal code: 789-012", null, null, Instant.now());
        var service = serviceWith(platformWith("numbrrs", List.of(msg)));

        var plugin = new WaitForSmsPlugin(null, "+447700900001",
                "Signal.*?(\\d{3}-\\d{3})", "5s", null);
        var result = plugin.execute(service);

        assertThat(result).isInstanceOf(Result.Success.class);
        assertThat(result.output().get("code")).isEqualTo("789-012");
    }

    @Test
    void times_out_when_no_match() {
        var service = serviceWith(platformWith("numbrrs", List.of()));

        var plugin = new WaitForSmsPlugin(null, "+447700900001",
                "Signal.*?(\\d{3}-\\d{3})", "1s", null);
        var result = plugin.execute(service);

        assertThat(result).isInstanceOf(Result.Failure.class);
    }

    private static MobilePlatform platformWith(String id, List<SmsMessage> messages) {
        return MobilePlatform.builder(id)
                .sms(new MobilePlatform.Sms() {
                    @Override public io.casehub.connectors.mobile.model.SendResult send(String to, String body) { return null; }
                    @Override public io.casehub.connectors.mobile.model.SendResult send(String to, String body, io.casehub.connectors.mobile.model.SmsOptions o) { return null; }
                    @Override public Page<SmsMessage> listMessages(PageRequest p) { return Page.of(messages); }
                })
                .build();
    }

    private static MobilePlatformService serviceWith(MobilePlatform... platforms) {
        return new MobilePlatformService(List.of(platforms));
    }
}
