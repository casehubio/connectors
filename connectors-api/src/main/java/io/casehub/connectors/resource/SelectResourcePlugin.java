package io.casehub.connectors.resource;

import io.casehub.yaml.plugin.api.Execute;
import io.casehub.yaml.plugin.api.Plugin;
import io.casehub.yaml.plugin.api.Required;
import io.casehub.yaml.plugin.api.Result;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

@Plugin(value = "select-resource",
        description = "Select a resource from a configured provider",
        absorbSiblings = true)
public record SelectResourcePlugin(
        @Required String resource,
        Map<String, Object> filter,
        String prefer) {

    @Execute
    public Result execute(ResourceRegistry resourceRegistry) {
        var all = new java.util.ArrayList<>(resourceRegistry.connectorsProviding(resource));
        if (prefer != null) {
            all.sort((a, b) -> prefer.equals(a.connectorId()) ? -1
                    : prefer.equals(b.connectorId()) ? 1 : 0);
        }

        for (var ci : all) {
            var ops = resourceRegistry.lookup(ci.connectorId(), ci.instanceName(), resource);
            if (ops.isEmpty()) continue;

            for (var entry : ops.get().list()) {
                if (matchesFilter(entry)) {
                    var output = new LinkedHashMap<String, Object>();
                    output.put("id", entry.id());
                    output.put("value", entry.displayName());
                    output.put("provider", ci.connectorId());
                    if (ci.instanceName() != null) output.put("instance", ci.instanceName());
                    return Result.of(output);
                }
            }
        }
        return Result.failed("No " + resource + " matching filter found");
    }

    private boolean matchesFilter(ResourceEntry entry) {
        if (filter == null || filter.isEmpty()) return true;
        for (var e : filter.entrySet()) {
            var required = e.getValue().toString();
            boolean matched = entry.attributes().stream()
                    .filter(a -> a.key().equals(e.getKey()))
                    .anyMatch(a -> a.value().equalsIgnoreCase(required));
            if (!matched) return false;
        }
        return true;
    }
}
