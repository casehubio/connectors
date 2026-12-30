package io.casehub.connectors.graphql;

import io.casehub.connectors.lifecycle.ConnectorRegistry;
import io.casehub.platform.api.mcp.HandWrittenEndpoint;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.MultivaluedMap;
import jakarta.ws.rs.core.Response;

import java.util.LinkedHashMap;

@HandWrittenEndpoint("Serves HTML credential form -- browser-only, not an MCP/GraphQL operation")
@Path("/api/connectors/lifecycle/credential-form")
@ApplicationScoped
public class CredentialFormEndpoint {
    private static final com.fasterxml.jackson.core.type.TypeReference<java.util.Map<String, String>> MAP_TYPE = new com.fasterxml.jackson.core.type.TypeReference<>() {};


    @Inject
    CredentialFormService        formService;
    @Inject
    ConnectorLifecycleOperations lifecycleOps;
    @Inject
    Instance<ConnectorRegistry>  registryInstance;
    @Inject
    com.fasterxml.jackson.databind.ObjectMapper objectMapper;


    @GET
    @Produces(MediaType.TEXT_HTML)
    public Response getForm(@QueryParam("token") String token,
                            @QueryParam("connector") String connectorId,
                            @QueryParam("returnTo") String returnTo,
                            @QueryParam("wizard") String wizard) {
        if ("true".equals(wizard) && connectorId != null && !connectorId.isBlank()) {
            var registry = registryInstance.isResolvable() ? registryInstance.get() : null;
            if (registry == null) {
                return Response.status(500).type(MediaType.TEXT_PLAIN_TYPE)
                               .entity("Connector registry not available").build();
            }
            if (registry.manifest(connectorId).isEmpty()) {
                return Response.status(404).type(MediaType.TEXT_PLAIN_TYPE)
                               .entity("Unknown connector: " + connectorId).build();
            }
            return Response.ok(formService.setupWizardShell(connectorId)).build();
        }
        if ((token == null || token.isBlank()) && connectorId != null && !connectorId.isBlank()) {
            var registry = registryInstance.isResolvable() ? registryInstance.get() : null;
            if (registry == null) {
                return Response.status(500).type(MediaType.TEXT_PLAIN_TYPE)
                               .entity("Connector registry not available").build();
            }
            var manifest = registry.manifest(connectorId).orElse(null);
            if (manifest == null) {
                return Response.status(404).type(MediaType.TEXT_PLAIN_TYPE)
                               .entity("Unknown connector: " + connectorId).build();
            }
            if (returnTo != null && !returnTo.isBlank() && registry.manifest(returnTo).isEmpty()) {
                returnTo = null;
            }
            token = formService.createSession(connectorId, manifest, returnTo);
        }
        if (token == null || token.isBlank()) {
            return Response.status(400).type(MediaType.TEXT_PLAIN_TYPE)
                           .entity("Missing token or connector parameter").build();
        }
        var session = formService.session(token);
        if (session.isEmpty()) {
            return Response.status(404).type(MediaType.TEXT_PLAIN_TYPE)
                           .entity("Invalid or expired form link").build();
        }
        var setupStatus = lifecycleOps.connectorSetupStatus(session.get().connectorId());
        return Response.ok(formService.generateFormHtml(token, setupStatus)).build();
    }

    @POST
    @Consumes(MediaType.APPLICATION_FORM_URLENCODED)
    @Produces(MediaType.TEXT_HTML)
    public Response submitForm(@QueryParam("token") String token,
                               MultivaluedMap<String, String> formParams) {
        if (token == null || token.isBlank()) {
            return Response.status(400).type(MediaType.TEXT_PLAIN_TYPE)
                           .entity("Missing token parameter").build();
        }

        var session = formService.session(token);
        if (session.isEmpty()) {
            return Response.status(404).type(MediaType.TEXT_PLAIN_TYPE)
                           .entity("Invalid or expired form link").build();
        }

        var values = new LinkedHashMap<String, String>();
        for (var entry : formParams.entrySet()) {
            var value = entry.getValue().isEmpty() ? null : entry.getValue().getFirst();
            if (value != null && !value.isBlank()) {
                values.put(entry.getKey(), value);
            }
        }

        var stored = formService.submitCredentials(token, values);
        if (!stored) {
            return Response.status(409).type(MediaType.TEXT_PLAIN_TYPE)
                           .entity("This form has already been submitted").build();
        }

        var returnTo = session.get().returnTo();
        if (returnTo != null && !returnTo.isBlank()) {
            return Response.seeOther(java.net.URI.create(
                    "/api/connectors/lifecycle/credential-form?connector=" + returnTo)).build();
        }

        return Response.ok(formService.successPage(session.get().connectorId())).build();
    }

    @GET
    @Path("/setup-graph")
    @Produces(MediaType.APPLICATION_JSON)
    public Response setupGraph(@QueryParam("connector") String connectorId) {
        if (connectorId == null || connectorId.isBlank()) {
            return Response.status(400).entity(java.util.Map.of("error", "Missing connector parameter")).build();
        }
        var registry = registryInstance.isResolvable() ? registryInstance.get() : null;
        if (registry == null) {
            return Response.status(500).entity(java.util.Map.of("error", "Connector registry not available")).build();
        }
        if (registry.manifest(connectorId).isEmpty()) {
            return Response.status(404).entity(java.util.Map.of("error", "Unknown connector: " + connectorId)).build();
        }
        return jsonResponse(lifecycleOps.connectorSetupStatus(connectorId));
    }

    @POST
    @Path("/submit-credentials")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Response submitCredentialsJson(@QueryParam("token") String token, String body) {
        if (token == null || token.isBlank()) {
            return Response.status(400).entity(java.util.Map.of("error", "Missing token")).build();
        }
        java.util.Map<String, String> values;
        try {
            values = objectMapper.readValue(body, MAP_TYPE);
        } catch (Exception e) {
            return Response.status(400).entity(java.util.Map.of("error", "Invalid JSON body")).build();
        }
        var session = formService.session(token);
        if (session.isEmpty()) {
            return Response.status(404).entity(java.util.Map.of("error", "Invalid or expired token")).build();
        }
        var stored = formService.submitCredentials(token, values);
        if (!stored) {
            return Response.status(409).entity(java.util.Map.of("error", "Already submitted")).build();
        }
        var updatedStatus = lifecycleOps.connectorSetupStatus(session.get().connectorId());
        return jsonResponse(updatedStatus);
    }

    @POST
    @Path("/submit-credentials-for")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Response submitCredentialsFor(@QueryParam("connector") String connectorId, String body) {
        if (connectorId == null || connectorId.isBlank()) {
            return Response.status(400).entity(java.util.Map.of("error", "Missing connector parameter")).build();
        }
        java.util.Map<String, String> values;
        try {
            values = objectMapper.readValue(body, MAP_TYPE);
        } catch (Exception e) {
            return Response.status(400).entity(java.util.Map.of("error", "Invalid JSON body")).build();
        }
        var registry = registryInstance.isResolvable() ? registryInstance.get() : null;
        if (registry == null) {
            return Response.status(500).entity(java.util.Map.of("error", "Connector registry not available")).build();
        }
        var manifest = registry.manifest(connectorId).orElse(null);
        if (manifest == null) {
            return Response.status(404).entity(java.util.Map.of("error", "Unknown connector: " + connectorId)).build();
        }
        var token  = formService.createSession(connectorId, manifest);
        var stored = formService.submitCredentials(token, values);
        if (!stored) {
            return Response.status(409).entity(java.util.Map.of("error", "Already submitted")).build();
        }
        var updatedStatus = lifecycleOps.connectorSetupStatus(connectorId);
        return jsonResponse(updatedStatus);
    }

    @POST
    @Path("/delete-credential")
    @Produces(MediaType.APPLICATION_JSON)
    public Response deleteCredential(@QueryParam("connector") String connectorId,
                                     @QueryParam("field") String field) {
        if (connectorId == null || field == null) {
            return Response.status(400).entity(java.util.Map.of("error", "Missing connector or field")).build();
        }
        lifecycleOps.deleteCredential(connectorId, field);
        return jsonResponse(lifecycleOps.connectorSetupStatus(connectorId));
    }

    @POST
    @Path("/clear-credentials")
    @Produces(MediaType.APPLICATION_JSON)
    public Response clearCredentials(@QueryParam("connector") String connectorId) {
        if (connectorId == null || connectorId.isBlank()) {
            return Response.status(400).entity(java.util.Map.of("error", "Missing connector parameter")).build();
        }
        var registry = registryInstance.isResolvable() ? registryInstance.get() : null;
        if (registry == null) {
            return Response.status(500).entity(java.util.Map.of("error", "Connector registry not available")).build();
        }
        var manifest = registry.manifest(connectorId).orElse(null);
        if (manifest == null) {
            return Response.status(404).entity(java.util.Map.of("error", "Unknown connector: " + connectorId)).build();
        }
        var auth = manifest.connector().auth();
        if (auth != null) {
            for (var f : auth.fields()) {
                lifecycleOps.deleteCredential(connectorId, f.name());
            }
        }
        return jsonResponse(lifecycleOps.connectorSetupStatus(connectorId));
    }

    @POST
    @Path("/remove-instance")
    @Produces(MediaType.APPLICATION_JSON)
    public Response removeInstance(@QueryParam("connector") String connectorId,
                                   @QueryParam("instance") String instanceName) {
        if (connectorId == null || instanceName == null) {
            return Response.status(400).entity(java.util.Map.of("error", "Missing connector or instance")).build();
        }
        lifecycleOps.removeInstance(connectorId, instanceName);
        return jsonResponse(lifecycleOps.connectorSetupStatus(connectorId));
    }


    private Response jsonResponse(Object entity) {
        try {
            return Response.ok(objectMapper.writeValueAsString(entity))
                           .type(MediaType.APPLICATION_JSON_TYPE).build();
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            return Response.status(500).entity("{\"error\":\"Serialization failed\"}").build();
        }
    }
}
