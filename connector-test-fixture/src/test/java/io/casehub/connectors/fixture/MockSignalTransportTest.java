package io.casehub.connectors.fixture;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;

class MockSignalTransportTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private MockSignalTransport transport;

    @BeforeEach
    void setUp() {
        transport = new MockSignalTransport();
    }

    @Test
    void stubbed_method_returns_expected_response() throws Exception {
        transport.stub("version", params -> MAPPER.createObjectNode().put("version", "0.14.1"));

        CompletableFuture<JsonNode> future = transport.sendRequest("version", MAPPER.createObjectNode());
        JsonNode result = future.get(1, TimeUnit.SECONDS);

        assertThat(result.get("version").asText()).isEqualTo("0.14.1");
    }

    @Test
    void unstubbed_method_returns_empty_object() throws Exception {
        CompletableFuture<JsonNode> future = transport.sendRequest("unknownMethod", MAPPER.createObjectNode());
        JsonNode result = future.get(1, TimeUnit.SECONDS);

        assertThat(result).isNotNull();
    }

    @Test
    void send_fires_loopback_notification_to_listener() throws Exception {
        var received = new CopyOnWriteArrayList<JsonNode>();
        transport.addNotificationListener(received::add);

        ObjectNode params = MAPPER.createObjectNode();
        params.put("account", "+447700900001");
        params.put("message", "Hello from test");
        params.putArray("recipient").add("+447700900002");

        transport.sendRequest("send", params).get(1, TimeUnit.SECONDS);

        assertThat(received).hasSize(1);
        JsonNode envelope = received.get(0).path("params").path("envelope");
        assertThat(envelope.path("dataMessage").path("message").asText()).isEqualTo("Hello from test");
    }

    @Test
    void listener_removal_stops_notifications() throws Exception {
        var received = new CopyOnWriteArrayList<JsonNode>();
        Consumer<JsonNode> listener = received::add;
        transport.addNotificationListener(listener);
        transport.removeNotificationListener(listener);

        ObjectNode params = MAPPER.createObjectNode();
        params.put("account", "+447700900001");
        params.put("message", "Should not arrive");
        params.putArray("recipient").add("+447700900002");

        transport.sendRequest("send", params).get(1, TimeUnit.SECONDS);

        assertThat(received).isEmpty();
    }

    @Test
    void listAccounts_empty_before_register_populated_after() throws Exception {
        JsonNode before = transport.sendRequest("listAccounts", MAPPER.createObjectNode())
                .get(1, TimeUnit.SECONDS);
        assertThat(before).isEmpty();

        ObjectNode registerParams = MAPPER.createObjectNode();
        registerParams.put("account", "+447700900001");
        transport.sendRequest("register", registerParams).get(1, TimeUnit.SECONDS);

        ObjectNode verifyParams = MAPPER.createObjectNode();
        verifyParams.put("account", "+447700900001");
        verifyParams.put("verificationCode", "123-456");
        transport.sendRequest("verify", verifyParams).get(1, TimeUnit.SECONDS);

        JsonNode after = transport.sendRequest("listAccounts", MAPPER.createObjectNode())
                .get(1, TimeUnit.SECONDS);
        assertThat(after).hasSize(1);
        assertThat(after.get(0).asText()).isEqualTo("+447700900001");
    }

    @Test
    void default_stubs_respond_to_version_and_discovery() throws Exception {
        transport.initDefaultStubs();

        JsonNode version = transport.sendRequest("version", MAPPER.createObjectNode())
                .get(1, TimeUnit.SECONDS);
        assertThat(version.get("version").asText()).isEqualTo("0.14.1");

        JsonNode groups = transport.sendRequest("listGroups", MAPPER.createObjectNode())
                .get(1, TimeUnit.SECONDS);
        assertThat(groups).hasSize(1);
        assertThat(groups.get(0).get("name").asText()).isEqualTo("Mock Group");

        JsonNode contacts = transport.sendRequest("listContacts", MAPPER.createObjectNode())
                .get(1, TimeUnit.SECONDS);
        assertThat(contacts).hasSize(1);
        assertThat(contacts.get(0).get("number").asText()).isEqualTo("+447700900002");
    }

    @Test
    void is_connected_always_true() {
        assertThat(transport.isConnected()).isTrue();
    }

    @Test
    void connect_does_not_throw() {
        transport.connect();
    }

    @Test
    void close_does_not_throw() {
        transport.close();
    }
}
