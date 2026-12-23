package io.casehub.connectors.fixture;

import io.casehub.connectors.graphql.ConnectorLifecycleOperations;
import io.casehub.connectors.graphql.dto.ConnectorDiscoverResult.DiscoveredConnector;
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
    @Path("{id}/provider")
    public Response providerInfo(@PathParam("id") String id) {
        var manifest = resolveManifest(id);
        if (manifest.isEmpty()) {
            return Response.status(404)
                           .entity(Map.of("error", "Unknown connector: " + id))
                           .build();
        }
        var decl          = manifest.get().connector();
        var auth          = decl.auth();
        var family        = auth != null ? auth.family() : null;
        var credentialKey = decl.credentialKey();

        var configured = false;
        if (auth != null && auth.fields() != null) {
            var requiredFields = auth.fields().stream()
                                     .filter(io.casehub.connectors.lifecycle.ConnectorManifest.FieldDeclaration::isRequired)
                                     .map(io.casehub.connectors.lifecycle.ConnectorManifest.FieldDeclaration::name)
                                     .toList();
            configured = credentialFacade.isConfigured(credentialKey, requiredFields);
        }

        var result = new java.util.LinkedHashMap<String, Object>();
        result.put("providerId", family != null ? family : id);
        result.put("displayName", decl.description());
        result.put("type", auth != null && auth.oauth() != null ? "oauth" : "api-key");
        result.put("configured", configured);

        if (auth != null && auth.oauth() != null) {
            var setupInfo = new java.util.LinkedHashMap<String, Object>();
            var oauth     = auth.oauth();
            if (family != null) {
                var consoleUrls = Map.of(
                        "google", "https://console.cloud.google.com/apis/credentials",
                        "microsoft", "https://portal.azure.com/#view/Microsoft_AAD_RegisteredApps",
                        "github", "https://github.com/settings/developers",
                        "discord", "https://discord.com/developers/applications",
                        "slack", "https://api.slack.com/apps"
                                        );
                var consoleLabels = Map.of(
                        "google", "Google Cloud Console",
                        "microsoft", "Azure Portal",
                        "github", "GitHub Developer Settings",
                        "discord", "Discord Developer Portal",
                        "slack", "Slack API Dashboard"
                                          );
                setupInfo.put("consoleUrl", consoleUrls.getOrDefault(family, null));
                setupInfo.put("consoleLabel", consoleLabels.getOrDefault(family, "Developer Console"));
            }
            if (oauth.redirectUri() != null) {
                setupInfo.put("redirectUri", oauth.redirectUri());
            }
            result.put("setupInfo", setupInfo);
        }

        if (auth != null && auth.fields() != null) {
            var credentials  = new java.util.LinkedHashMap<String, Object>();
            var clientId     = credentialFacade.resolve(credentialKey, "client-id").orElse(null);
            var clientSecret = credentialFacade.resolve(credentialKey, "client-secret").orElse(null);
            var redirectUri  = credentialFacade.resolve(credentialKey, "redirect-uri").orElse(null);
            if (clientId != null) {credentials.put("clientId", clientId);}
            if (clientSecret != null) {credentials.put("clientSecret", clientSecret);}
            if (redirectUri != null) {credentials.put("redirectUri", redirectUri);}
            result.put("credentials", credentials);
        }

        var fields = new java.util.ArrayList<Map<String, Object>>();
        if (auth != null && auth.fields() != null) {
            for (var f : auth.fields()) {
                var field = new java.util.LinkedHashMap<String, Object>();
                field.put("name", f.name());
                field.put("required", f.isRequired());
                if (f.description() != null) {field.put("description", f.description());}
                if (f.help() != null) {field.put("help", f.help());}
                fields.add(field);
            }
        }
        result.put("fields", fields);

        return Response.ok(result).build();
    }


    @PUT
    @Path("{id}/credentials/{field}")
    @Consumes(MediaType.TEXT_PLAIN)
    public Response storeCredential(@PathParam("id") String id,
                                    @PathParam("field") String field,
                                    String value) {
        var manifest = resolveManifest(id);
        if (manifest.isEmpty()) {
            return Response.status(404)
                           .entity(Map.of("error", "Unknown connector: " + id))
                           .build();
        }
        var credKey     = manifest.get().connector().credentialKey();
        var connectorId = manifest.get().connector().id();
        credentialFacade.store(credKey, field, value);
        registry.updateStatus(connectorId);
        return Response.ok(lifecycle.connectorSetupStatus(connectorId)).build();
    }

    @DELETE
    @Path("{id}/credentials/{field}")
    public Response deleteCredential(@PathParam("id") String id,
                                     @PathParam("field") String field) {
        var manifest = resolveManifest(id);
        if (manifest.isEmpty()) {
            return Response.status(404)
                           .entity(Map.of("error", "Unknown connector: " + id))
                           .build();
        }
        var credKey     = manifest.get().connector().credentialKey();
        var connectorId = manifest.get().connector().id();
        credentialFacade.remove(credKey, field);
        registry.updateStatus(connectorId);
        return Response.noContent().build();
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

    private java.util.Optional<io.casehub.connectors.lifecycle.ConnectorManifest> resolveManifest(String idOrFamily) {
        var direct = registry.manifest(idOrFamily);
        if (direct.isPresent()) {return direct;}
        return registry.all().stream()
                       .filter(r -> idOrFamily.equals(r.manifest().connector().credentialKey()))
                       .map(r -> r.manifest())
                       .findFirst();
    }
}
