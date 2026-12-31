package io.casehub.connectors.lifecycle;

import io.casehub.connectors.lifecycle.ResolutionOption.ProviderClientCredentialsOption;
import io.casehub.connectors.lifecycle.ResolutionOption.ProviderOAuthOption;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DependencyResolver {

    private final Map<String, ConnectorManifest> manifestsById;
    private final Map<String, List<ProviderEntry>> providersByCapability;
    private final Map<String, List<String>> familyMembers;
    private final ProviderCredentialFacade      credentialFacade;
    private final Map<String, ProviderManifest> families;
    private final java.util.Set<String>         availableUserResolvers;


    private record ProviderEntry(String connectorId, List<String> sub, String setupPlaybook) {}

    public DependencyResolver(List<ConnectorManifest> manifests) {
        this(manifests, null, Map.of());
    }

    public DependencyResolver(List<ConnectorManifest> manifests, ProviderCredentialFacade credentialFacade) {
        this(manifests, credentialFacade, Map.of());
    }

    public DependencyResolver(List<ConnectorManifest> manifests, ProviderCredentialFacade credentialFacade,
                              Map<String, ProviderManifest> families) {
        this(manifests, credentialFacade, families, java.util.Set.of());
    }

    public DependencyResolver(List<ConnectorManifest> manifests, ProviderCredentialFacade credentialFacade,
                              Map<String, ProviderManifest> families, java.util.Set<String> availableUserResolvers) {
        this.credentialFacade       = credentialFacade;
        this.families               = families != null ? Map.copyOf(families) : Map.of();
        this.availableUserResolvers = availableUserResolvers != null ? java.util.Set.copyOf(availableUserResolvers) : java.util.Set.of();
        this.manifestsById          = new HashMap<>();
        this.providersByCapability  = new HashMap<>();
        this.familyMembers          = new HashMap<>();
        for (var m : manifests) {
            var decl = m.connector();
            manifestsById.put(decl.id(), m);
            if (decl.provides() != null) {
                for (var cap : decl.provides()) {
                    providersByCapability
                            .computeIfAbsent(cap.capability(), k -> new ArrayList<>())
                            .add(new ProviderEntry(decl.id(), cap.sub(), decl.setupPlaybook()));
                }
            }
            var auth = decl.auth();
            if (auth != null && "oauth2".equals(auth.type()) && auth.family() != null) {
                familyMembers.computeIfAbsent(auth.family(), k -> new ArrayList<>()).add(decl.id());
            }
        }
    }


    public List<UnmetRequirement> unmetRequirements(String connectorId, ConnectorRegistry registry) {
        var manifest = manifestsById.get(connectorId);
        if (manifest == null) return List.of();

        var result = new ArrayList<UnmetRequirement>();

        if (manifest.connector().requires() != null) {
            for (var req : manifest.connector().requires()) {
                if (req.resource() != null) {
                    var options = resourceOptions(req.resource(), registry);
                    boolean satisfied = options.stream()
                            .filter(o -> o instanceof ResolutionOption.ResourceProviderOption)
                            .map(o -> (ResolutionOption.ResourceProviderOption) o)
                            .anyMatch(p -> p.status() == ConnectorStatus.READY);
                    if (!satisfied) {
                        result.add(new UnmetRequirement(null, req.resource(), req.sub(), req.reason(), options));
                    }
                } else {
                    var options = resolutionOptions(req.capability(), req.sub(), registry);
                    boolean satisfied = options.stream()
                            .filter(o -> o instanceof ResolutionOption.ProviderOption)
                            .map(o -> (ResolutionOption.ProviderOption) o)
                            .anyMatch(p -> p.status() == ConnectorStatus.READY);
                    if (!satisfied) {
                        result.add(new UnmetRequirement(req.capability(), null, req.sub(), req.reason(), options));
                    }
                }
            }
        }

        var auth = manifest.connector().auth();
        if (credentialFacade != null && auth != null && "oauth2".equals(auth.type()) && auth.family() != null) {
            var providerId = auth.family();
            var family = families.get(providerId);
            var declaredFlows = auth.flows();

            if (declaredFlows != null && family != null && family.provider().flows() != null) {
                var flowEntries = family.provider().flows();
                for (var flowName : declaredFlows) {
                    var flow = flowEntries.get(flowName);
                    if (flow == null) continue;
                    var providerKey = flow.grant() == ProviderManifest.GrantType.AUTHORIZATION_CODE
                            ? providerId : providerId + "-" + flowName;
                    if (flow.grant() == ProviderManifest.GrantType.AUTHORIZATION_CODE) {
                        if (flow.isPerUser()) {
                            if (!availableUserResolvers.contains(providerKey) &&
                                    !availableUserResolvers.contains(providerId)) {
                                var members = familyMembers.getOrDefault(providerId, List.of());
                                result.add(new UnmetRequirement("oauth2", null, List.of(flowName),
                                        "Per-user consent resolver required for " + providerId + " " + flowName + " flow",
                                        List.of(new ProviderOAuthOption(providerId, List.copyOf(members)))));
                            }
                        } else {
                            boolean hasToken = credentialFacade.resolve(providerKey, "access-token").isPresent();
                            if (!hasToken) {
                                var members = familyMembers.getOrDefault(providerId, List.of());
                                result.add(new UnmetRequirement("oauth2", null, List.of(flowName),
                                        "OAuth consent required for " + providerId + " " + flowName + " flow",
                                        List.of(new ProviderOAuthOption(providerId, List.copyOf(members)))));
                            }
                        }
                    } else {
                        boolean hasCreds = credentialFacade.resolve(providerId, "client-id").isPresent()
                                && credentialFacade.resolve(providerId, "client-secret").isPresent();
                        if (!hasCreds) {
                            result.add(new UnmetRequirement("oauth2", null, List.of(flowName),
                                    "Client credentials required for " + providerId + " " + flowName + " flow",
                                    List.of(new ProviderClientCredentialsOption(providerId, flowName))));
                        }
                    }
                }
            } else {
                boolean hasToken = credentialFacade.resolve(providerId, "access-token").isPresent();
                if (!hasToken) {
                    var members = familyMembers.getOrDefault(providerId, List.of());
                    result.add(new UnmetRequirement("oauth2", null, List.of(providerId),
                            "OAuth consent required for " + providerId + " family",
                            List.of(new ProviderOAuthOption(providerId, List.copyOf(members)))));
                }
            }
        }

        return List.copyOf(result);
    }

    public List<ResolutionOption> resolutionOptions(String capability, List<String> sub, ConnectorRegistry registry) {
        var options = new ArrayList<ResolutionOption>();
        var providers = providersByCapability.getOrDefault(capability, List.of());
        for (var entry : providers) {
            if (matches(entry.sub(), sub)) {
                var status = registry.status(entry.connectorId());
                options.add(new ResolutionOption.ProviderOption(
                        entry.connectorId(),
                        status != null ? status : ConnectorStatus.UNCONFIGURED,
                        entry.setupPlaybook()));
            }
        }
        options.add(new ResolutionOption.ManualOption(capability));
        return List.copyOf(options);
    }

    public List<ResolutionOption> resourceOptions(String resourceType, ConnectorRegistry registry) {
        return manifestsById.values().stream()
                .filter(m -> m.connector().resources() != null &&
                        m.connector().resources().stream()
                                .anyMatch(r -> resourceType.equals(r.resource())))
                .map(m -> {
                    var connectorId = m.connector().id();
                    var status = registry.status(connectorId);
                    var ops = m.connector().resources().stream()
                            .filter(r -> resourceType.equals(r.resource()))
                            .findFirst().get().operations();
                    return (ResolutionOption) new ResolutionOption.ResourceProviderOption(
                            connectorId,
                            status != null ? status : ConnectorStatus.UNCONFIGURED,
                            ops);
                })
                .toList();
    }

    // Unqualified (empty sub) means full capability — satisfies any qualified requirement
    private static boolean matches(List<String> providerSub, List<String> requiredSub) {
        if (requiredSub == null || requiredSub.isEmpty()) return true;
        if (providerSub == null || providerSub.isEmpty()) return true;
        return providerSub.containsAll(requiredSub);
    }
}
