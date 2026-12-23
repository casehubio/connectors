package io.casehub.connectors.fixture;

import io.casehub.platform.api.authn.CredentialType;
import io.casehub.platform.api.authn.StaticCredentialRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class FileBackedStaticCredentialStoreTest {

    @TempDir Path tempDir;
    FileBackedStaticCredentialStore store;

    @BeforeEach
    void setUp() {
        store = new FileBackedStaticCredentialStore(tempDir);
    }

    @Test
    void storeAndFind_roundTrips() {
        var now = Instant.now();
        var record = new StaticCredentialRecord("alice", "fixture", "slack",
                "xoxb-token", CredentialType.API_KEY, now, now);
        store.store(record);

        var found = store.find("alice", "slack", "fixture");
        assertThat(found).isPresent();
        assertThat(found.get().credential()).isEqualTo("xoxb-token");
        assertThat(found.get().actorId()).isEqualTo("alice");
    }

    @Test
    void find_wrongActor_returnsEmpty() {
        var now = Instant.now();
        store.store(new StaticCredentialRecord("alice", "fixture", "slack",
                "token", CredentialType.API_KEY, now, now));

        assertThat(store.find("bob", "slack", "fixture")).isEmpty();
    }

    @Test
    void findAll_returnsAllForActor() {
        var now = Instant.now();
        store.store(new StaticCredentialRecord("alice", "fixture", "slack",
                "t1", CredentialType.API_KEY, now, now));
        store.store(new StaticCredentialRecord("alice", "fixture", "discord",
                "t2", CredentialType.API_KEY, now, now));
        store.store(new StaticCredentialRecord("bob", "fixture", "slack",
                "t3", CredentialType.API_KEY, now, now));

        assertThat(store.findAll("alice", "fixture")).hasSize(2);
        assertThat(store.findAll("bob", "fixture")).hasSize(1);
    }

    @Test
    void delete_removesCredential() {
        var now = Instant.now();
        store.store(new StaticCredentialRecord("alice", "fixture", "slack",
                "token", CredentialType.API_KEY, now, now));
        store.delete("alice", "slack", "fixture");

        assertThat(store.find("alice", "slack", "fixture")).isEmpty();
    }

    @Test
    void findAllForProvider_returnsAllNamesForProvider() {
        var now = Instant.now();
        store.store(new StaticCredentialRecord("alice", "fixture", "slack",
                "t1", CredentialType.API_KEY, now, now, null, null, "default", true));
        store.store(new StaticCredentialRecord("alice", "fixture", "slack",
                "t2", CredentialType.API_KEY, now, now, null, null, "work", false));

        assertThat(store.findAllForProvider("alice", "slack", "fixture")).hasSize(2);
    }

    @Test
    void findByName_returnsSpecificCredential() {
        var now = Instant.now();
        store.store(new StaticCredentialRecord("alice", "fixture", "slack",
                "t1", CredentialType.API_KEY, now, now, null, null, "default", true));
        store.store(new StaticCredentialRecord("alice", "fixture", "slack",
                "t2", CredentialType.API_KEY, now, now, null, null, "work", false));

        var found = store.findByName("alice", "slack", "fixture", "work");
        assertThat(found).isPresent();
        assertThat(found.get().credential()).isEqualTo("t2");
    }

    @Test
    void persistence_surviveNewInstance() {
        var now = Instant.now();
        store.store(new StaticCredentialRecord("alice", "fixture", "slack",
                "token", CredentialType.API_KEY, now, now));

        var store2 = new FileBackedStaticCredentialStore(tempDir);
        assertThat(store2.find("alice", "slack", "fixture")).isPresent();
    }
}
