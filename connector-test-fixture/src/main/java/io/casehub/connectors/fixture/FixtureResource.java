package io.casehub.connectors.fixture;

import io.casehub.connectors.graphql.ConnectorLifecycleOperations;
import io.casehub.connectors.graphql.dto.ConnectorDiscoverResult.DiscoveredConnector;
import io.casehub.connectors.graphql.dto.SetupStatusResult;
import io.casehub.connectors.lifecycle.ConnectorRegistry;
import io.casehub.connectors.lifecycle.ProviderCredentialFacade;
import io.casehub.connectors.mobile.spi.MobilePlatformService;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.List;
import java.util.Map;

@Path("/api/fixture/connectors")
@Produces(MediaType.APPLICATION_JSON)
public class FixtureResource {

    @Inject ConnectorLifecycleOperations lifecycle;
    @Inject ConnectorRegistry registry;
    @Inject ProviderCredentialFacade credentialFacade;
    @Inject Instance<MobilePlatformService> mobilePlatformService;

    @GET
    public List<DiscoveredConnector> listConnectors() {
        return lifecycle.connectorDiscover(null).connectors();
    }

    @GET
    @Path("{id}/setup-status")
    public Response setupStatus(@PathParam("id") String id) {
        if (registry.manifest(id).isEmpty()) {
            return Response.status(404)
                    .entity(Map.of("error", "Unknown connector: " + id))
                    .build();
        }
        return Response.ok(lifecycle.connectorSetupStatus(id)).build();
    }

    @PUT
    @Path("{id}/credentials/{field}")
    @Consumes(MediaType.TEXT_PLAIN)
    public Response storeCredential(@PathParam("id") String id,
                                    @PathParam("field") String field,
                                    String value) {
        if (registry.manifest(id).isEmpty()) {
            return Response.status(404)
                    .entity(Map.of("error", "Unknown connector: " + id))
                    .build();
        }
        credentialFacade.store(id, field, value);
        registry.updateStatus(id);
        return Response.ok(lifecycle.connectorSetupStatus(id)).build();
    }

    @DELETE
    @Path("{id}/credentials/{field}")
    public Response deleteCredential(@PathParam("id") String id,
                                     @PathParam("field") String field) {
        if (registry.manifest(id).isEmpty()) {
            return Response.status(404)
                    .entity(Map.of("error", "Unknown connector: " + id))
                    .build();
        }
        credentialFacade.remove(id, field);
        registry.updateStatus(id);
        return Response.noContent().build();
    }

    @GET
    @Path("{id}/data")
    public Response connectorData(@PathParam("id") String id) {
        var manifest = registry.manifest(id);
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
}
