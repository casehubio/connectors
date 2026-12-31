package io.casehub.connectors.mobile.twilio;

import io.casehub.connectors.mobile.model.NumberProvisionRequest;
import io.casehub.connectors.mobile.spi.MobilePlatform;
import io.casehub.connectors.resource.ResourceEntry;
import io.casehub.connectors.resource.ResourceOperations;
import io.casehub.connectors.resource.ResourceOperationsFactory;
import io.casehub.connectors.resource.ResourceProvisioning;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

@ApplicationScoped
public class TwilioResourceFactory implements ResourceOperationsFactory {

    @Override
    public String connectorId() {
        return "twilio";
    }

    @Override
    public List<ResourceOperations> create(Function<String, Optional<String>> credentialResolver) {
        var accountSid = credentialResolver.apply("account-sid").orElse(null);
        var authToken = credentialResolver.apply("auth-token").orElse(null);
        if (accountSid == null || authToken == null) return List.of();
        var from = credentialResolver.apply("from").orElse("");
        var client = new TwilioClient(accountSid, authToken);
        var platform = new TwilioMobilePlatform(client, from);
        return List.of(adaptProvisioning(platform.numberProvisioning()));
    }

    private static ResourceProvisioning adaptProvisioning(MobilePlatform.NumberProvisioning np) {
        return new ResourceProvisioning() {
            @Override public String resourceType() { return "phone-number"; }
            @Override public List<ResourceEntry> list() { return np.asResourceOperations().list(); }
            @Override public ResourceEntry provision(Map<String, Object> params) {
                var cc = params.getOrDefault("countryCode", "US").toString();
                var request = new NumberProvisionRequest(cc, null, null);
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
