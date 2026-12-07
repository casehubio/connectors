package io.casehub.connectors.signal.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.channels.Channels;
import java.nio.channels.ServerSocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.casehub.connectors.signal.cli.model.SignalMessage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SignalClientTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @TempDir Path tempDir;
    private ServerSocketChannel serverChannel;
    private String socketPath;
    private SignalTcpTransport transport;

    @BeforeEach
    void setUp() throws Exception {
        socketPath = tempDir.resolve("signal-test.sock").toString();
        var addr = UnixDomainSocketAddress.of(socketPath);
        serverChannel = ServerSocketChannel.open(StandardProtocolFamily.UNIX);
        serverChannel.bind(addr);
    }

    @AfterEach
    void tearDown() throws Exception {
        if (transport != null) transport.close();
        if (serverChannel != null) serverChannel.close();
    }

    private void stubJsonRpc(String expectedMethod, String resultJson) {
        Thread.startVirtualThread(() -> {
            try {
                var client = serverChannel.accept();
                var reader = new BufferedReader(new InputStreamReader(
                        Channels.newInputStream(client), StandardCharsets.UTF_8));
                var writer = new OutputStreamWriter(
                        Channels.newOutputStream(client), StandardCharsets.UTF_8);

                var line = reader.readLine();
                var req = MAPPER.readTree(line);
                var resp = MAPPER.createObjectNode();
                resp.put("jsonrpc", "2.0");
                resp.set("id", req.get("id"));
                resp.set("result", MAPPER.readTree(resultJson));
                writer.write(resp.toString() + "\n");
                writer.flush();
            } catch (Exception e) { /* test cleanup handles */ }
        });
    }

    private void stubJsonRpcError(String expectedMethod, int code, String message) {
        Thread.startVirtualThread(() -> {
            try {
                var client = serverChannel.accept();
                var reader = new BufferedReader(new InputStreamReader(
                        Channels.newInputStream(client), StandardCharsets.UTF_8));
                var writer = new OutputStreamWriter(
                        Channels.newOutputStream(client), StandardCharsets.UTF_8);

                var line = reader.readLine();
                var req = MAPPER.readTree(line);
                var resp = MAPPER.createObjectNode();
                resp.put("jsonrpc", "2.0");
                resp.set("id", req.get("id"));
                resp.putObject("error").put("code", code).put("message", message);
                writer.write(resp.toString() + "\n");
                writer.flush();
            } catch (Exception e) { /* test cleanup handles */ }
        });
    }

    private SignalClient createClient() {
        transport = new SignalTcpTransport(socketPath);
        return new SignalClient(transport, tempDir.toString());
    }

    @Test
    void send_1to1_message() {
        stubJsonRpc("send", "{\"timestamp\":\"1724025600000\"}");

        var client = createClient();
        var result = client.send("+15551000000", "+15552000000", "Hello", List.of());

        assertThat(result.ok()).isTrue();
        assertThat(result.timestamp()).isEqualTo("1724025600000");
    }

    @Test
    void send_group_message() {
        stubJsonRpc("send", "{\"timestamp\":\"1724025600001\"}");

        var client = createClient();
        var result = client.send("+15551000000", "dGVzdGdyb3VwaWQ=", "Group hello", List.of());

        assertThat(result.ok()).isTrue();
    }

    @Test
    void send_returns_failure_on_error() {
        stubJsonRpcError("send", -1, "Internal error");

        var client = createClient();
        var result = client.send("+15551000000", "+15552000000", "Hello", List.of());

        assertThat(result.ok()).isFalse();
        assertThat(result.timestamp()).isNull();
    }

    @Test
    void health_returns_true_when_healthy() {
        stubJsonRpc("version", "{\"version\":\"0.14.1\"}");

        var client = createClient();
        assertThat(client.health()).isTrue();
    }

    @Test
    void health_returns_false_when_unreachable() {
        var deadTransport = new SignalTcpTransport("/tmp/nonexistent-" + System.nanoTime() + ".sock");
        var client = new SignalClient(deadTransport, tempDir.toString());

        assertThat(client.health()).isFalse();
    }

    @Test
    void listGroups() {
        stubJsonRpc("listGroups", "[{\"id\":\"Z3JvdXAx\",\"name\":\"Test Group\",\"description\":\"A group\",\"members\":[{\"number\":\"+15552000000\"}]}]");

        var client = createClient();
        var groups = client.listGroups("+15551000000");

        assertThat(groups).hasSize(1);
        assertThat(groups.get(0).name()).isEqualTo("Test Group");
        assertThat(groups.get(0).id()).isEqualTo("Z3JvdXAx");
        assertThat(groups.get(0).members()).containsExactly("+15552000000");
    }

    @Test
    void getGroup() {
        stubJsonRpc("listGroups", "[{\"id\":\"Z3JvdXAx\",\"name\":\"Test Group\",\"description\":\"A group\",\"members\":[{\"number\":\"+15552000000\"},{\"number\":\"+15553000000\"}]}]");

        var client = createClient();
        var group = client.getGroup("+15551000000", "Z3JvdXAx");

        assertThat(group).isNotNull();
        assertThat(group.name()).isEqualTo("Test Group");
        assertThat(group.members()).hasSize(2);
    }

    @Test
    void createGroup() {
        stubJsonRpc("updateGroup", "{\"groupId\":\"bmV3Z3JvdXA=\"}");

        var client = createClient();
        var group = client.createGroup("+15551000000", "New Group", List.of("+15552000000"));

        assertThat(group).isNotNull();
        assertThat(group.id()).isEqualTo("bmV3Z3JvdXA=");
    }

    @Test
    void addReaction() {
        stubJsonRpc("sendReaction", "{}");

        var client = createClient();
        client.addReaction("+15551000000", "+15552000000", "👍", "+15552000000", 1724025600000L);
    }

    @Test
    void listContacts() {
        stubJsonRpc("listContacts", "[{\"number\":\"+15553000000\",\"name\":\"Alice\"}]");

        var client = createClient();
        var contacts = client.listContacts("+15551000000");

        assertThat(contacts).hasSize(1);
        assertThat(contacts.get(0).profileName()).isEqualTo("Alice");
        assertThat(contacts.get(0).number()).isEqualTo("+15553000000");
    }

    @Test
    void downloadAttachment_from_filesystem() throws Exception {
        var attDir = tempDir.resolve("data").resolve("attachments");
        Files.createDirectories(attDir);
        var content = new byte[]{1, 2, 3, 4};
        Files.write(attDir.resolve("abc123"), content);

        var client = createClient();
        var result = client.downloadAttachment("abc123");

        assertThat(result).isEqualTo(content);
    }

    @Test
    void downloadAttachment_returns_null_when_missing() {
        var client = createClient();

        assertThat(client.downloadAttachment("nonexistent")).isNull();
    }

    @Test
    void downloadAttachment_matches_by_prefix() throws Exception {
        var attDir = tempDir.resolve("data").resolve("attachments");
        Files.createDirectories(attDir);
        var content = new byte[]{5, 6, 7, 8};
        Files.write(attDir.resolve("abc123.ext"), content);

        var client = createClient();
        var result = client.downloadAttachment("abc123");

        assertThat(result).isEqualTo(content);
    }

    @Test
    void message_listener_receives_notifications() throws Exception {
        var received = new LinkedBlockingQueue<SignalMessage>();

        Thread.startVirtualThread(() -> {
            try {
                var conn = serverChannel.accept();
                var writer = new OutputStreamWriter(
                        Channels.newOutputStream(conn), StandardCharsets.UTF_8);
                Thread.sleep(100);
                var notif = MAPPER.createObjectNode();
                notif.put("jsonrpc", "2.0");
                notif.put("method", "receive");
                var envelope = notif.putObject("params").putObject("envelope");
                envelope.put("source", "+441234567890");
                envelope.put("timestamp", 1700000000000L);
                var dataMsg = envelope.putObject("dataMessage");
                dataMsg.put("message", "hello from transport");
                dataMsg.putArray("attachments");
                writer.write(notif.toString() + "\n");
                writer.flush();
            } catch (Exception e) { /* test cleanup */ }
        });

        transport = new SignalTcpTransport(socketPath);
        var client = new SignalClient(transport, tempDir.toString());
        client.addMessageListener(received::add);
        transport.connect();

        var msg = received.poll(5, TimeUnit.SECONDS);

        assertThat(msg).isNotNull();
        assertThat(msg.sender()).isEqualTo("+441234567890");
        assertThat(msg.message()).isEqualTo("hello from transport");
    }
}
