package io.casehub.connectors.mobile.steps;

import io.casehub.connectors.resource.ResourceRegistry;
import io.casehub.connectors.resource.SelectResourcePlugin;
import io.casehub.yaml.plugin.api.Execute;
import io.casehub.yaml.plugin.api.Plugin;
import io.casehub.yaml.plugin.api.Result;

import java.util.Map;

@Deprecated
@Plugin(value = "select-number", description = "Select a phone number from a configured telephony provider", absorbSiblings = true)
public record SelectNumberPlugin(Map<String, Object> filter) {

    @Execute
    public Result execute(ResourceRegistry registry) {
        return new SelectResourcePlugin("phone-number", filter, null).execute(registry);
    }
}
