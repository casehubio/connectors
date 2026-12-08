package io.casehub.connectors.mobile.steps;

import io.casehub.connectors.mobile.model.NumberCapability;
import io.casehub.connectors.mobile.model.NumberCapabilities;
import io.casehub.connectors.mobile.model.NumberStatus;
import io.casehub.connectors.mobile.model.PhoneNumber;
import io.casehub.connectors.mobile.spi.MobilePlatform;
import io.casehub.connectors.mobile.spi.MobilePlatformService;
import io.casehub.yaml.plugin.api.Result;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class SelectNumberPluginTest {

    @Test
    void selects_sms_capable_number() {
        var numbers = List.of(
                new PhoneNumber("1", "+447700900001", Set.of(NumberCapability.SMS, NumberCapability.VOICE), NumberStatus.READY),
                new PhoneNumber("2", "+447700900002", Set.of(NumberCapability.VOICE), NumberStatus.READY));
        var service = serviceWith(platformWith("numbrrs", numbers));

        var plugin = new SelectNumberPlugin("number-info", Map.of("capabilities", "SMS"));
        var result = plugin.execute(service);

        assertThat(result).isInstanceOf(Result.Success.class);
        assertThat(result.output().get("number")).isEqualTo("+447700900001");
    }

    @Test
    void fails_when_no_matching_number() {
        var numbers = List.of(
                new PhoneNumber("1", "+447700900001", Set.of(NumberCapability.VOICE), NumberStatus.READY));
        var service = serviceWith(platformWith("numbrrs", numbers));

        var plugin = new SelectNumberPlugin("number-info", Map.of("capabilities", "SMS"));
        var result = plugin.execute(service);

        assertThat(result).isInstanceOf(Result.Failure.class);
    }

    @Test
    void selects_number_without_filter() {
        var numbers = List.of(
                new PhoneNumber("1", "+447700900001", Set.of(NumberCapability.SMS), NumberStatus.READY));
        var service = serviceWith(platformWith("numbrrs", numbers));

        var plugin = new SelectNumberPlugin("number-info", null);
        var result = plugin.execute(service);

        assertThat(result).isInstanceOf(Result.Success.class);
        assertThat(result.output().get("number")).isEqualTo("+447700900001");
    }

    private static MobilePlatform platformWith(String id, List<PhoneNumber> numbers) {
        return MobilePlatform.builder(id)
                .numberInfo(new MobilePlatform.NumberInfo() {
                    @Override public List<PhoneNumber> listNumbers() { return numbers; }
                    @Override public NumberCapabilities lookup(String phoneNumber) { return null; }
                })
                .build();
    }

    private static MobilePlatformService serviceWith(MobilePlatform... platforms) {
        return new MobilePlatformService(List.of(platforms));
    }
}
