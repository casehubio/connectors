package io.casehub.connectors.fixture;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.casehub.connectors.lifecycle.ConnectorRegistry;
import io.casehub.connectors.lifecycle.ProviderCredentialFacade;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.logging.Logger;

@ApplicationScoped
public class OAuthProviderBridge {

    private static final Logger LOG = Logger.getLogger(OAuthProviderBridge.class.getName());
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Map<String, String> FIELD_MAP = Map.of(
            "clientId", "client-id",
            "clientSecret", "client-secret",
            "redirectUri", "redirect-uri"
    );

    @Inject ProviderCredentialFacade credentialFacade;
    @Inject ConnectorRegistry registry;

    void onStartup(@Observes StartupEvent event) {
        var path = Path.of(System.getProperty("user.home"), ".casehub", "oauth-providers.json");
        if (!Files.isReadable(path)) return;

        try {
            var root = MAPPER.readTree(path.toFile());
            var fields = root.fields();
            int count = 0;
            while (fields.hasNext()) {
                var entry = fields.next();
                var family = entry.getKey();
                var provider = entry.getValue();
                if (!provider.isObject()) continue;

                var providerFields = provider.fields();
                while (providerFields.hasNext()) {
                    var field = providerFields.next();
                    var manifestKey = FIELD_MAP.getOrDefault(field.getKey(), field.getKey());
                    if (field.getValue().isTextual()) {
                        credentialFacade.store(family, manifestKey, field.getValue().asText());
                    }
                }
                count++;
            }

            registry.all().forEach(r -> registry.updateStatus(r.manifest().connector().id()));
            LOG.info("oauth-provider-bridge: loaded " + count + " providers from " + path);
        } catch (Exception e) {
            LOG.warning("oauth-provider-bridge: failed to load " + path + ": " + e.getMessage());
        }
    }
}
