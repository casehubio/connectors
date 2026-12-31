package io.casehub.connectors.mobile.spi;

import io.casehub.connectors.resource.ResourceRegistry;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.inject.All;
import jakarta.inject.Inject;

import java.util.List;

@ApplicationScoped
public class MobilePlatformResourceRegistrar {

    @Inject @All List<MobilePlatform> platforms;
    @Inject ResourceRegistry resourceRegistry;

    void onStart(@Observes StartupEvent event) {
        for (var platform : platforms) {
            if ("none".equals(platform.id())) continue;
            if (platform.supports(MobilePlatform.NumberInfo.class)) {
                resourceRegistry.register(
                        platform.id(),
                        platform.numberInfo().asResourceOperations());
            }
        }
    }
}
