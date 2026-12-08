package io.casehub.connectors.mobile.steps;

import io.casehub.connectors.mobile.model.NumberCapability;
import io.casehub.connectors.mobile.model.PhoneNumber;
import io.casehub.connectors.mobile.spi.MobilePlatform;
import io.casehub.connectors.mobile.spi.MobilePlatformService;
import io.casehub.yaml.plugin.api.Execute;
import io.casehub.yaml.plugin.api.Plugin;
import io.casehub.yaml.plugin.api.Required;
import io.casehub.yaml.plugin.api.Result;

import java.util.LinkedHashMap;
import java.util.Map;

@Plugin(value = "select-number", description = "Select a phone number from a configured telephony provider", absorbSiblings = true)
public record SelectNumberPlugin(@Required String capability, Map<String, Object> filter) {

    @Execute
    public Result execute(MobilePlatformService platformService) {
        if (!"number-info".equals(capability)) {
            return Result.failed("Unsupported capability: " + capability + ". Only 'number-info' is supported.");
        }
        for (var id : platformService.ids()) {
            var platform = platformService.platform(id);
            if (!platform.supports(MobilePlatform.NumberInfo.class)) continue;

            var numbers = platform.numberInfo().listNumbers();
            for (var number : numbers) {
                if (matchesFilter(number)) {
                    var output = new LinkedHashMap<String, Object>();
                    output.put("number", number.number());
                    output.put("provider", id);
                    return Result.of(output);
                }
            }
        }
        return Result.failed("No phone number matching filter found across configured providers");
    }

    private boolean matchesFilter(PhoneNumber number) {
        if (filter == null || filter.isEmpty()) return true;
        var capsFilter = filter.get("capabilities");
        if (capsFilter instanceof String s) {
            try {
                var required = NumberCapability.valueOf(s.toUpperCase());
                return number.capabilities().contains(required);
            } catch (IllegalArgumentException e) {
                return false;
            }
        }
        return true;
    }
}
