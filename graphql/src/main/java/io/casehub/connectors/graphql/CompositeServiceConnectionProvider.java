package io.casehub.connectors.graphql;

import io.casehub.platform.api.authn.ServiceAccessToken;
import io.casehub.platform.api.authn.ServiceConnection;
import io.casehub.platform.api.authn.ServiceConnectionException;
import io.casehub.platform.api.authn.ServiceConnectionProvider;
import io.casehub.platform.api.authn.ServiceConnectionStatus;

import jakarta.annotation.Priority;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Alternative;
import jakarta.enterprise.inject.Any;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;

@Alternative
@Priority(1)
@ApplicationScoped
public class CompositeServiceConnectionProvider implements ServiceConnectionProvider {

    private final ServiceConnectionProvider platform;
    private final ServiceConnectionProvider family;

    public CompositeServiceConnectionProvider(ServiceConnectionProvider platform,
                                              ServiceConnectionProvider family) {
        this.platform = platform;
        this.family = family;
    }

    @Inject
    public CompositeServiceConnectionProvider(@Any Instance<ServiceConnectionProvider> allProviders,
                                              ProviderConnectionProvider family) {
        this.family = family;
        ServiceConnectionProvider found = null;
        for (var provider : allProviders) {
            if (!(provider instanceof ProviderConnectionProvider)
                    && !(provider instanceof CompositeServiceConnectionProvider)) {
                found = provider;
                break;
            }
        }
        this.platform = found;
    }

    @Override
    public ServiceAccessToken getAccessToken(String actorId, String provider, String tenancyId) {
        if (platform != null) {
            try {
                return platform.getAccessToken(actorId, provider, tenancyId);
            } catch (ServiceConnectionException ignored) {
            }
        }
        return family.getAccessToken(actorId, provider, tenancyId);
    }

    @Override
    public ServiceConnection getConnection(String actorId, String provider, String tenancyId) {
        ServiceConnection platformConn = null;
        if (platform != null) {
            try {
                platformConn = platform.getConnection(actorId, provider, tenancyId);
                if (platformConn.status() != ServiceConnectionStatus.DISCONNECTED) {
                    return platformConn;
                }
            } catch (ServiceConnectionException ignored) {
            }
        }
        try {
            var familyConn = family.getConnection(actorId, provider, tenancyId);
            if (familyConn.status() != ServiceConnectionStatus.DISCONNECTED) {
                return familyConn;
            }
        } catch (ServiceConnectionException ignored) {
        }
        return platformConn != null ? platformConn
                : new ServiceConnection(actorId, provider, tenancyId,
                        ServiceConnectionStatus.DISCONNECTED, Set.of(), Set.of(), null, null, false, null);
    }

    @Override
    public List<ServiceConnection> listConnections(String actorId, String tenancyId) {
        var byProvider = new LinkedHashMap<String, ServiceConnection>();

        if (platform != null) {
            for (var conn : platform.listConnections(actorId, tenancyId)) {
                byProvider.put(conn.provider(), conn);
            }
        }
        for (var conn : family.listConnections(actorId, tenancyId)) {
            byProvider.merge(conn.provider(), conn, (existing, incoming) ->
                    existing.status() != ServiceConnectionStatus.DISCONNECTED ? existing : incoming);
        }
        return List.copyOf(byProvider.values());
    }

    @Override
    public void disconnect(String actorId, String provider, String tenancyId) {
        if (platform != null) {
            platform.disconnect(actorId, provider, tenancyId);
        }
    }

    @Override
    public Set<String> missingScopes(String actorId, String provider, String tenancyId) {
        return getConnection(actorId, provider, tenancyId).missingScopes();
    }
}
