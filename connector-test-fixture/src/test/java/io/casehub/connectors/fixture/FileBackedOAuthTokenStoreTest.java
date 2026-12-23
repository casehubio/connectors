package io.casehub.connectors.fixture;

import io.casehub.platform.api.authn.OAuthTokenRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Instant;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FileBackedOAuthTokenStoreTest {

    @TempDir Path tempDir;
    FileBackedOAuthTokenStore store;

    @BeforeEach
    void setUp() {
        store = new FileBackedOAuthTokenStore(tempDir);
    }

    @Test
    void storeAndFind_roundTrips() {
        var now = Instant.now();
        var record = new OAuthTokenRecord("alice", "fixture", "google",
                "access-123", "refresh-456", Set.of("email", "profile"),
                now.plusSeconds(3600), now, "default", true, "alice@example.com");
        store.store(record);

        var found = store.findByActorId("alice", "google", "fixture");
        assertThat(found).isPresent();
        assertThat(found.get().accessToken()).isEqualTo("access-123");
        assertThat(found.get().email()).isEqualTo("alice@example.com");
    }

    @Test
    void find_wrongActor_returnsEmpty() {
        var now = Instant.now();
        store.store(new OAuthTokenRecord("alice", "fixture", "google",
                "access", "refresh", Set.of(), now, now, "default", true, null));

        assertThat(store.findByActorId("bob", "google", "fixture")).isEmpty();
    }

    @Test
    void findAllByActorId_returnsAll() {
        var now = Instant.now();
        store.store(new OAuthTokenRecord("alice", "fixture", "google",
                "a1", "r1", Set.of(), now, now, "default", true, null));
        store.store(new OAuthTokenRecord("alice", "fixture", "microsoft",
                "a2", "r2", Set.of(), now, now, "default", true, null));

        assertThat(store.findAllByActorId("alice", "fixture")).hasSize(2);
    }

    @Test
    void delete_removesToken() {
        var now = Instant.now();
        store.store(new OAuthTokenRecord("alice", "fixture", "google",
                "access", "refresh", Set.of(), now, now, "default", true, null));
        store.delete("alice", "google", "fixture");

        assertThat(store.findByActorId("alice", "google", "fixture")).isEmpty();
    }

    @Test
    void updateTokens_updatesExisting() {
        var now = Instant.now();
        store.store(new OAuthTokenRecord("alice", "fixture", "google",
                "old-access", "old-refresh", Set.of(), now, now, "default", true, null));
        var newExpiry = now.plusSeconds(7200);
        store.updateTokens("alice", "google", "fixture", "new-access", "new-refresh", newExpiry);

        var found = store.findByActorId("alice", "google", "fixture");
        assertThat(found).isPresent();
        assertThat(found.get().accessToken()).isEqualTo("new-access");
        assertThat(found.get().refreshToken()).isEqualTo("new-refresh");
    }

    @Test
    void store_rejectsAppName() {
        var now = Instant.now();
        assertThatThrownBy(() -> new OAuthTokenRecord("alice", "fixture", "google",
                "a", "r", Set.of(), now, now, "app", true, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void persistence_surviveNewInstance() {
        var now = Instant.now();
        store.store(new OAuthTokenRecord("alice", "fixture", "google",
                "access", "refresh", Set.of(), now, now, "default", true, null));

        var store2 = new FileBackedOAuthTokenStore(tempDir);
        assertThat(store2.findByActorId("alice", "google", "fixture")).isPresent();
    }
}
