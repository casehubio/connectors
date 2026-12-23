package io.casehub.connectors.fixture;

import io.casehub.connectors.document.spi.DocumentPlatform;
import io.casehub.connectors.document.spi.DocumentPlatformService;
import io.casehub.connectors.lifecycle.ConnectorRegistry;
import io.casehub.connectors.lifecycle.ConnectorStatus;
import io.casehub.connectors.lifecycle.ProviderCredentialFacade;
import io.casehub.connectors.mobile.spi.MobilePlatform;
import io.casehub.connectors.mobile.spi.MobilePlatformService;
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
public class FixtureBeans {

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
    public MobilePlatformService mobilePlatformService(@All List<MobilePlatform> platforms) {
        return new MobilePlatformService(platforms);
    }

    @Produces @DefaultBean @ApplicationScoped
    public DeliveryChannelRegistry deliveryChannelRegistry() {
        return new NoOpDeliveryChannelRegistry();
    }


    @Produces
    @DefaultBean
    @ApplicationScoped
    public io.casehub.platform.api.identity.CurrentPrincipal currentPrincipal() {
        return new io.casehub.platform.mock.MockCurrentPrincipal();
    }

    @Produces @DefaultBean @ApplicationScoped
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

    @Produces @DefaultBean @ApplicationScoped
    public io.casehub.desiredstate.goal.GoalStateEvaluator goalStateEvaluator(
            ConnectorRegistry registry, ProviderCredentialFacade credentialFacade) {
        return goal -> {
            for (String capability : goal.provides()) {
                boolean provided = registry.all().stream()
                        .filter(r -> r.status() == ConnectorStatus.READY)
                        .anyMatch(r -> r.manifest().connector().provides() != null
                                && r.manifest().connector().provides().stream()
                                    .anyMatch(p -> p.capability().equals(capability)
                                            || (p.sub() != null && p.sub().stream()
                                                .anyMatch(s -> (p.capability() + "/" + s).equals(capability)))));
                if (provided) return true;
            }
            for (var probe : goal.satisfiedWhen()) {
                if ("field-present".equals(probe.stepType())) {
                    var field = (String) probe.params().get("field");
                    if (field != null) {
                        boolean found = registry.all().stream()
                                .anyMatch(r -> credentialFacade.resolve(
                                        r.manifest().connector().id(), field).isPresent());
                        if (found) return true;
                    }
                } else if ("credential-check".equals(probe.stepType())) {
                    var connector = (String) probe.params().get("connector");
                    var field = (String) probe.params().get("field");
                    if (connector != null && field != null
                            && credentialFacade.resolve(connector, field).isPresent())
                        return true;
                }
            }
            return false;
        };
    }
}
