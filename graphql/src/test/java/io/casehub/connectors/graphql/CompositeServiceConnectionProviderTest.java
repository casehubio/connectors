package io.casehub.connectors.graphql;

import io.casehub.platform.api.authn.ServiceAccessToken;
import io.casehub.platform.api.authn.ServiceConnection;
import io.casehub.platform.api.authn.ServiceConnectionException;
import io.casehub.platform.api.authn.ServiceConnectionProvider;
import io.casehub.platform.api.authn.ServiceConnectionStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CompositeServiceConnectionProviderTest {

    @Test
    void platformConnected_returnsPlatformToken() {
        var platform = stubProvider("google", ServiceConnectionStatus.CONNECTED, "platform-token");
        var family = stubProvider("google", ServiceConnectionStatus.CONNECTED, "family-token");
        var composite = new CompositeServiceConnectionProvider(platform, family);

        var token = composite.getAccessToken("user1", "google", "t1");
        assertThat(token.accessToken()).isEqualTo("platform-token");
    }

    @Test
    void platformDisconnected_fallsBackToFamily() {
        var platform = stubProvider("google", ServiceConnectionStatus.DISCONNECTED, null);
        var family = stubProvider("google", ServiceConnectionStatus.CONNECTED, "family-token");
        var composite = new CompositeServiceConnectionProvider(platform, family);

        var token = composite.getAccessToken("user1", "google", "t1");
        assertThat(token.accessToken()).isEqualTo("family-token");
    }

    @Test
    void platformThrows_fallsBackToFamily() {
        var platform = throwingProvider();
        var family = stubProvider("google", ServiceConnectionStatus.CONNECTED, "family-token");
        var composite = new CompositeServiceConnectionProvider(platform, family);

        var token = composite.getAccessToken("user1", "google", "t1");
        assertThat(token.accessToken()).isEqualTo("family-token");
    }

    @Test
    void bothDisconnected_returnsDisconnected() {
        var platform = stubProvider("google", ServiceConnectionStatus.DISCONNECTED, null);
        var family = stubProvider("google", ServiceConnectionStatus.DISCONNECTED, null);
        var composite = new CompositeServiceConnectionProvider(platform, family);

        var conn = composite.getConnection("user1", "google", "t1");
        assertThat(conn.status()).isEqualTo(ServiceConnectionStatus.DISCONNECTED);
    }

    @Test
    void platformAbsent_returnsFamilyResult() {
        var family = stubProvider("google", ServiceConnectionStatus.CONNECTED, "family-token");
        var composite = new CompositeServiceConnectionProvider(null, family);

        var token = composite.getAccessToken("user1", "google", "t1");
        assertThat(token.accessToken()).isEqualTo("family-token");
    }

    @Test
    void bothThrow_rethrowsFamilyException() {
        var platform = throwingProvider();
        var family = throwingProvider();
        var composite = new CompositeServiceConnectionProvider(platform, family);

        assertThatThrownBy(() -> composite.getAccessToken("user1", "unknown", "t1"))
                .isInstanceOf(ServiceConnectionException.class);
    }

    @Test
    void listConnections_mergesWithoutDuplicates() {
        var platformConn = new ServiceConnection("user1", "google", "t1",
                ServiceConnectionStatus.CONNECTED, Set.of("calendar"), Set.of(), Instant.now(), null, false, null);
        var familyConn = new ServiceConnection("user1", "google", "t1",
                ServiceConnectionStatus.DISCONNECTED, Set.of(), Set.of(), null, null, false, null);
        var familyOnlyConn = new ServiceConnection("user1", "microsoft", "t1",
                ServiceConnectionStatus.CONNECTED, Set.of("mail"), Set.of(), Instant.now(), null, false, null);

        var platform = new StubListProvider(List.of(platformConn));
        var family = new StubListProvider(List.of(familyConn, familyOnlyConn));
        var composite = new CompositeServiceConnectionProvider(platform, family);

        var connections = composite.listConnections("user1", "t1");
        assertThat(connections).hasSize(2);
        assertThat(connections).extracting(ServiceConnection::provider)
                .containsExactlyInAnyOrder("google", "microsoft");
        var google = connections.stream()
                .filter(c -> c.provider().equals("google")).findFirst().orElseThrow();
        assertThat(google.status()).isEqualTo(ServiceConnectionStatus.CONNECTED);
    }

    @Test
    void getConnection_prefersConnectedOverDisconnected() {
        var platform = stubProvider("google", ServiceConnectionStatus.DISCONNECTED, null);
        var family = stubProvider("google", ServiceConnectionStatus.CONNECTED, "family-token");
        var composite = new CompositeServiceConnectionProvider(platform, family);

        var conn = composite.getConnection("user1", "google", "t1");
        assertThat(conn.status()).isEqualTo(ServiceConnectionStatus.CONNECTED);
    }

    // --- helpers ---

    static ServiceConnectionProvider stubProvider(String provider,
                                                   ServiceConnectionStatus status,
                                                   String accessToken) {
        return new ServiceConnectionProvider() {
            @Override
            public ServiceConnection getConnection(String actorId, String prov, String tenancyId) {
                return new ServiceConnection(actorId, prov, tenancyId, status,
                        Set.of(), Set.of(), status == ServiceConnectionStatus.CONNECTED ? Instant.now() : null, null, false, null);
            }

            @Override
            public List<ServiceConnection> listConnections(String actorId, String tenancyId) {
                return List.of(getConnection(actorId, provider, tenancyId));
            }

            @Override
            public ServiceAccessToken getAccessToken(String actorId, String prov, String tenancyId) {
                if (accessToken == null) {
                    throw new ServiceConnectionException("No token",
                            prov, actorId, Set.of(), Set.of(), Set.of());
                }
                return new ServiceAccessToken(accessToken, Instant.now().plusSeconds(3600), Set.of());
            }

            @Override
            public Set<String> missingScopes(String actorId, String prov, String tenancyId) {
                return getConnection(actorId, prov, tenancyId).missingScopes();
            }
        };
    }

    static ServiceConnectionProvider throwingProvider() {
        return new ServiceConnectionProvider() {
            @Override
            public ServiceConnection getConnection(String actorId, String provider, String tenancyId) {
                throw new ServiceConnectionException("No connection",
                        provider, actorId, Set.of(), Set.of(), Set.of());
            }

            @Override
            public List<ServiceConnection> listConnections(String actorId, String tenancyId) {
                return List.of();
            }

            @Override
            public ServiceAccessToken getAccessToken(String actorId, String provider, String tenancyId) {
                throw new ServiceConnectionException("No token",
                        provider, actorId, Set.of(), Set.of(), Set.of());
            }

            @Override
            public Set<String> missingScopes(String actorId, String provider, String tenancyId) {
                return Set.of();
            }
        };
    }

    static class StubListProvider implements ServiceConnectionProvider {
        private final List<ServiceConnection> connections;

        StubListProvider(List<ServiceConnection> connections) {
            this.connections = connections;
        }

        @Override
        public ServiceConnection getConnection(String actorId, String provider, String tenancyId) {
            return connections.stream()
                    .filter(c -> c.provider().equals(provider))
                    .findFirst()
                    .orElse(new ServiceConnection(actorId, provider, tenancyId,
                            ServiceConnectionStatus.DISCONNECTED, Set.of(), Set.of(), null, null, false, null));
        }

        @Override
        public List<ServiceConnection> listConnections(String actorId, String tenancyId) {
            return connections;
        }

        @Override
        public ServiceAccessToken getAccessToken(String actorId, String provider, String tenancyId) {
            throw new ServiceConnectionException("No token",
                    provider, actorId, Set.of(), Set.of(), Set.of());
        }

        @Override
        public Set<String> missingScopes(String actorId, String provider, String tenancyId) {
            return Set.of();
        }
    }
}
