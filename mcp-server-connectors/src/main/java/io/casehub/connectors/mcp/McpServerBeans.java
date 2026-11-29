package io.casehub.connectors.mcp;

import io.casehub.connectors.document.spi.DocumentPlatform;
import io.casehub.connectors.document.spi.DocumentPlatformService;
import io.casehub.connectors.lifecycle.ConnectorRegistry;
import io.casehub.connectors.voice.spi.RoutingVoicePlatformService;
import io.casehub.connectors.voice.spi.VoicePlatform;
import io.casehub.connectors.voice.spi.VoicePlatformService;
import io.casehub.connectors.voice.spi.VoiceRegistry;
import io.casehub.platform.api.delivery.DeliveryChannelRegistry;
import io.casehub.platform.delivery.NoOpDeliveryChannelRegistry;
import io.quarkus.arc.All;
import io.quarkus.arc.DefaultBean;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;

import java.util.List;

@ApplicationScoped
public class McpServerBeans {

    @Produces @DefaultBean @ApplicationScoped
    public DocumentPlatformService documentPlatformService(@All List<DocumentPlatform> platforms) {
        return new DocumentPlatformService(platforms);
    }

    @Produces @ApplicationScoped
    public RoutingVoicePlatformService routingVoicePlatformService() {
        return new RoutingVoicePlatformService();
    }

    @Produces @ApplicationScoped
    public VoiceRegistry voiceRegistry(RoutingVoicePlatformService routing) {
        return routing.voiceRegistry();
    }

    @Produces @DefaultBean @ApplicationScoped
    public VoicePlatformService voicePlatformService(@All List<VoicePlatform> platforms) {
        return new VoicePlatformService(platforms);
    }

    @Produces @DefaultBean @ApplicationScoped
    public DeliveryChannelRegistry deliveryChannelRegistry() {
        return new NoOpDeliveryChannelRegistry();
    }

    @Produces
    @DefaultBean
    @ApplicationScoped
    public ConnectorRegistry connectorRegistry() {
        return new ConnectorRegistry();
    }

    @Produces
    @DefaultBean
    @ApplicationScoped
    public io.casehub.platform.api.authn.StaticCredentialStore staticCredentialStore() {
        return new io.casehub.platform.api.authn.StaticCredentialStore() {
            @Override
            public void store(io.casehub.platform.api.authn.StaticCredentialRecord record) {}

            @Override
            public java.util.Optional<io.casehub.platform.api.authn.StaticCredentialRecord> find(
                    String actorId, String provider, String tenancyId) {
                return java.util.Optional.empty();
            }

            @Override
            public java.util.List<io.casehub.platform.api.authn.StaticCredentialRecord> findAll(
                    String actorId, String tenancyId) {
                return java.util.List.of();
            }

            @Override
            public void delete(String actorId, String provider, String tenancyId) {}
        };
    }


}
