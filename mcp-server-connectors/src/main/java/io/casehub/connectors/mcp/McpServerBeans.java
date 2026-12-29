package io.casehub.connectors.mcp;

import io.casehub.connectors.document.spi.DocumentPlatform;
import io.casehub.connectors.document.spi.DocumentPlatformService;
import io.casehub.connectors.lifecycle.ConnectorRegistry;
import io.casehub.connectors.voice.spi.RoutingVoicePlatformService;
import io.casehub.connectors.voice.spi.VoicePlatform;
import io.casehub.connectors.voice.spi.VoicePlatformService;
import io.casehub.connectors.voice.spi.VoiceRegistry;
import io.casehub.qhorus.api.delivery.DeliveryChannelDescriptor;
import io.casehub.qhorus.api.delivery.DeliveryChannelRegistry;
import io.casehub.qhorus.api.delivery.NotificationDeliverer;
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
        return new DeliveryChannelRegistry() {
            @Override public void register(DeliveryChannelDescriptor d, NotificationDeliverer del) {}
            @Override public java.util.Optional<DeliveryChannelDescriptor> resolve(String id) { return java.util.Optional.empty(); }
            @Override public java.util.Optional<NotificationDeliverer> resolveDeliverer(String id) { return java.util.Optional.empty(); }
            @Override public java.util.Set<DeliveryChannelDescriptor> discover() { return java.util.Set.of(); }
        };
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

    @Produces
    @DefaultBean
    @ApplicationScoped
    public io.casehub.desiredstate.goal.GoalRegistry goalRegistry() {
        var registry = new io.casehub.desiredstate.goal.InMemoryGoalRegistry();
        var parser   = new io.casehub.desiredstate.goal.yaml.GoalYamlParser();
        var cl       = Thread.currentThread().getContextClassLoader();
        try {
            java.util.Enumeration<java.net.URL> urls = cl.getResources("META-INF/desiredstate/goals/");
            while (urls.hasMoreElements()) {
                java.net.URL url = urls.nextElement();
                if ("jar".equals(url.getProtocol())) {
                    var jarConn = (java.net.JarURLConnection) url.openConnection();
                    var jar     = jarConn.getJarFile();
                    var entries = jar.entries();
                    while (entries.hasMoreElements()) {
                        var entry = entries.nextElement();
                        if (entry.getName().startsWith("META-INF/desiredstate/goals/")
                            && (entry.getName().endsWith(".yaml") || entry.getName().endsWith(".yml"))) {
                            try (var is = cl.getResourceAsStream(entry.getName())) {
                                if (is != null) {registry.register(parser.parse(is).goal());}
                            }
                        }
                    }
                } else if ("file".equals(url.getProtocol())) {
                    var discovery = new io.casehub.desiredstate.goal.yaml.GoalDiscovery(null, null);
                    for (var goal : discovery.discover(cl)) {
                        registry.register(goal);
                    }
                    break;
                }
            }
        } catch (java.io.IOException e) {
            throw new RuntimeException("Failed to discover goal definitions", e);
        }
        return registry;
    }

    @Produces
    @DefaultBean
    @ApplicationScoped
    public io.casehub.desiredstate.goal.GoalStateEvaluator goalStateEvaluator(
            ConnectorRegistry registry,
            io.casehub.connectors.lifecycle.ProviderCredentialFacade credentialFacade) {
        return goal -> {
            // Check 1: a READY connector provides this goal's capability
            for (String capability : goal.provides()) {
                boolean provided = registry.all().stream()
                                           .filter(r -> r.status() == io.casehub.connectors.lifecycle.ConnectorStatus.READY)
                                           .anyMatch(r -> r.manifest().connector().provides() != null
                                                          && r.manifest().connector().provides().stream()
                                                              .anyMatch(p -> p.capability().equals(capability)
                                                                             || (p.sub() != null && p.sub().stream()
                                                                                                     .anyMatch(s -> (p.capability() + "/" + s).equals(capability)))));
                if (provided) {return true;}
            }
            // Check 2: satisfied-when probes pass
            for (var probe : goal.satisfiedWhen()) {
                if ("field-present".equals(probe.stepType())) {
                    var field = (String) probe.params().get("field");
                    if (field != null) {
                        boolean found = registry.all().stream()
                                                .anyMatch(r -> credentialFacade.resolve(r.manifest().connector().id(), field).isPresent());
                        if (found) {return true;}
                    }
                } else if ("credential-check".equals(probe.stepType())) {
                    var connector = (String) probe.params().get("connector");
                    var field     = (String) probe.params().get("field");
                    if (connector != null && field != null && credentialFacade.resolve(connector, field).isPresent()) {
                        return true;
                    }
                }
            }
            return false;
        };
    }


}
