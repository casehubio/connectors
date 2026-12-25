package io.casehub.connectors.fixture;

import io.casehub.connectors.graphql.ConnectorLifecycleOperations;
import io.casehub.connectors.graphql.dto.ConnectorDiscoverResult.DiscoveredConnector;
import io.casehub.connectors.lifecycle.ConnectorRegistry;
import io.casehub.connectors.mobile.spi.MobilePlatformService;
import io.casehub.platform.api.authn.StaticCredentialStore;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Path("/api/fixture/connectors")
@Produces(MediaType.APPLICATION_JSON)
public class FixtureResource {

    @Inject ConnectorLifecycleOperations lifecycle;
    @Inject ConnectorRegistry registry;
    @Inject Instance<MobilePlatformService> mobilePlatformService;
    @Inject
            Instance<StaticCredentialStore> credentialStoreInstance;


    @GET
    public List<DiscoveredConnector> listConnectors() {
        return lifecycle.connectorDiscover(null).connectors();
    }

    @GET
    @Path("{id}/setup-status")
    public Response setupStatus(@PathParam("id") String id) {
        var manifest = resolveManifest(id);
        if (manifest.isEmpty()) {
            return Response.status(404)
                           .entity(Map.of("error", "Unknown connector: " + id))
                           .build();
        }
        var connectorId = manifest.get().connector().id();
        return Response.ok(lifecycle.connectorSetupStatus(connectorId)).build();
    }

    @GET
    @Path("{id}/data")
    public Response connectorData(@PathParam("id") String id) {
        var manifest = resolveManifest(id);
        if (manifest.isEmpty()) {
            return Response.status(404)
                    .entity(Map.of("error", "Unknown connector: " + id))
                    .build();
        }
        var platform = manifest.get().connector().platform();
        try {
            var data = switch (platform) {
                case "mobile" -> {
                    if (mobilePlatformService.isResolvable()) {
                        var svc = mobilePlatformService.get();
                        if (svc.supports(id)) {
                            yield Map.of("type", "numbers",
                                    "items", svc.platform(id).numberInfo().listNumbers());
                        }
                    }
                    yield Map.of("type", "unsupported",
                            "message", "Mobile platform not available for " + id);
                }
                default -> Map.of("type", "placeholder",
                        "message", "Data panel not implemented for platform: " + platform);
            };
            return Response.ok(data).build();
        } catch (Exception e) {
            return Response.status(503)
                    .entity(Map.of("error", "Failed to fetch data: " + e.getMessage()))
                    .build();
        }
    }

    @GET
    @Path("{id}/credentials")
    public Response connectorCredentials(@PathParam("id") String id) {
        var manifest = resolveManifest(id);
        if (manifest.isEmpty()) {
            return Response.status(404)
                           .entity(Map.of("error", "Unknown connector: " + id))
                           .build();
        }
        var credentialKey = manifest.get().connector().credentialKey();

        if (!credentialStoreInstance.isResolvable()) {
            return Response.ok(List.of()).build();
        }

        var store      = credentialStoreInstance.get();
        var allRecords = store.findAll("system", "default");
        var prefix     = credentialKey + ".";

        var entries = allRecords.stream()
                                .filter(r -> r.provider().startsWith(prefix))
                                .map(r -> {
                                    var fieldName = r.provider().substring(prefix.length());
                                    var credPrefix = r.credential() != null && r.credential().length() >= 4
                                                     ? r.credential().substring(0, 4) + "..."
                                                     : "***";
                                    var cred = new LinkedHashMap<String, Object>();
                                    cred.put("credentialId", fieldName);
                                    cred.put("name", fieldName);
                                    cred.put("prefix", credPrefix);
                                    cred.put("credentialType", r.type() != null ? r.type().name() : "API_KEY");
                                    cred.put("credentialState", r.state() != null ? r.state().name() : "ACTIVE");
                                    cred.put("createdAt", r.createdAt() != null ? r.createdAt().toString() : null);
                                    if (r.expiresAt() != null) {
                                        cred.put("expiresAt", r.expiresAt().toString());
                                    }
                                    return Map.of("kind", (Object) "generated", "credential", (Object) cred);
                                })
                                .toList();

        return Response.ok(entries).build();
    }


    private java.util.Optional<io.casehub.connectors.lifecycle.ConnectorManifest> resolveManifest(String idOrFamily) {
        var direct = registry.manifest(idOrFamily);
        if (direct.isPresent()) {return direct;}
        return registry.all().stream()
                       .filter(r -> idOrFamily.equals(r.manifest().connector().credentialKey()))
                       .map(r -> r.manifest())
                       .findFirst();
    }
}
