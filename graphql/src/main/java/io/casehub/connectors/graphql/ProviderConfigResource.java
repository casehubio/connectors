package io.casehub.connectors.graphql;

import io.casehub.connectors.graphql.dto.ProviderDiscoverResult;
import io.casehub.platform.api.mcp.HandWrittenEndpoint;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.Map;

@HandWrittenEndpoint("Provider config REST adapter — providerConfigure requires JSON body for Map<String, String> fields which the generated REST surface cannot model as query params")
@Path("/api/connectors/providers")
@Produces(MediaType.APPLICATION_JSON)
public class ProviderConfigResource {

    @Inject ProviderConfigOperations operations;

    @GET
    @Path("/discover")
    public ProviderDiscoverResult discover() {
        return operations.providerDiscover();
    }

    @GET
    @Path("/status")
    public Response status(@QueryParam("providerId") String providerId) {
        return Response.ok(operations.providerStatus(providerId)).build();
    }

    @POST
    @Path("/configure")
    @Consumes(MediaType.APPLICATION_JSON)
    public Response configure(@QueryParam("providerId") String providerId, Map<String, String> fields) {
        return Response.ok(operations.providerConfigure(providerId, fields)).build();
    }

    @POST
    @Path("/unconfigure")
    public Response unconfigure(@QueryParam("providerId") String providerId) {
        return Response.ok(operations.providerUnconfigure(providerId)).build();
    }

    @GET
    @Path("/validate")
    public Response validate(@QueryParam("providerId") String providerId) {
        return Response.ok(operations.providerValidate(providerId)).build();
    }

    @GET
    @Path("/credentials")
    public Response credentials(@QueryParam("providerId") String providerId) {
        return Response.ok(operations.providerCredentials(providerId)).build();
    }

}
