package io.casehub.connectors.mobile.spi;

import io.casehub.connectors.resource.ResourceEntry;
import io.casehub.connectors.resource.ResourceProvisioning;
import io.casehub.connectors.resource.ResourceRegistry;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import io.quarkus.arc.All;
import jakarta.inject.Inject;

import java.util.List;
import java.util.Map;

@ApplicationScoped
public class MobilePlatformResourceRegistrar {

    @Inject @All List<MobilePlatform> platforms;
    @Inject ResourceRegistry resourceRegistry;

    void onStart(@Observes StartupEvent event) {
        for (var platform : platforms) {
            if ("none".equals(platform.id())) continue;
            if (platform.supports(MobilePlatform.NumberProvisioning.class)) {
                resourceRegistry.register(
                        platform.id(),
                        adaptProvisioning(platform.numberProvisioning()));
            } else if (platform.supports(MobilePlatform.NumberInfo.class)) {
                resourceRegistry.register(
                        platform.id(),
                        platform.numberInfo().asResourceOperations());
            }
        }
    }

    private static ResourceProvisioning adaptProvisioning(MobilePlatform.NumberProvisioning np) {
        return new ResourceProvisioning() {
            @Override public String resourceType() { return "phone-number"; }
            @Override public List<ResourceEntry> list() { return np.asResourceOperations().list(); }
            @Override public ResourceEntry provision(Map<String, Object> params) {
                var cc = params.getOrDefault("countryCode", "US").toString();
                var request = new io.casehub.connectors.mobile.model.NumberProvisionRequest(
                        cc, null, null);
                var number = np.provision(request);
                return np.asResourceOperations().list().stream()
                        .filter(e -> number.id().equals(e.id()))
                        .findFirst()
                        .orElse(new ResourceEntry(number.id(), number.number(), number.status().name(), List.of()));
            }
            @Override public void release(String resourceId) { np.release(resourceId); }
        };
    }
}
