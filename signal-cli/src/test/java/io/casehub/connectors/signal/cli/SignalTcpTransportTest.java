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
import java.nio.file.Path;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SignalTcpTransportTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @TempDir Path tempDir;
    private ServerSocketChannel serverChannel;
    private String socketPath;

    @BeforeEach
    void startMockServer() throws Exception {
        socketPath = tempDir.resolve("signal-test.sock").toString();
        var addr = UnixDomainSocketAddress.of(socketPath);
        serverChannel = ServerSocketChannel.open(StandardProtocolFamily.UNIX);
        serverChannel.bind(addr);
    }

    @AfterEach
    void stopMockServer() throws Exception {
        if (serverChannel != null) serverChannel.close();
    }

    @Test
    void sendRequest_receives_response() throws Exception {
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
                resp.putObject("result").put("version", "0.14.10");
                writer.write(resp.toString() + "\n");
                writer.flush();
            } catch (Exception e) { /* test cleanup handles */ }
        });

        var transport = new SignalTcpTransport(socketPath);
        try {
            var params = MAPPER.createObjectNode();
            var result = transport.sendRequest("version", params)
                    .get(5, TimeUnit.SECONDS);

            assertThat(result).isNotNull();
            assertThat(result.path("version").asText()).isEqualTo("0.14.10");
        } finally {
            transport.close();
        }
    }

    @Test
    void sendRequest_includes_jsonrpc_fields() throws Exception {
        var received = new LinkedBlockingQueue<JsonNode>();

        Thread.startVirtualThread(() -> {
            try {
                var client = serverChannel.accept();
                var reader = new BufferedReader(new InputStreamReader(
                        Channels.newInputStream(client), StandardCharsets.UTF_8));
                var writer = new OutputStreamWriter(
                        Channels.newOutputStream(client), StandardCharsets.UTF_8);

                var line = reader.readLine();
                var req = MAPPER.readTree(line);
                received.add(req);

                var resp = MAPPER.createObjectNode();
                resp.put("jsonrpc", "2.0");
                resp.set("id", req.get("id"));
                resp.putObject("result");
                writer.write(resp.toString() + "\n");
                writer.flush();
            } catch (Exception e) { /* test cleanup handles */ }
        });

        var transport = new SignalTcpTransport(socketPath);
        try {
            var params = MAPPER.createObjectNode();
            params.put("account", "+441234567890");
            transport.sendRequest("listGroups", params).get(5, TimeUnit.SECONDS);

            var req = received.poll(5, TimeUnit.SECONDS);
            assertThat(req).isNotNull();
            assertThat(req.get("jsonrpc").asText()).isEqualTo("2.0");
            assertThat(req.get("method").asText()).isEqualTo("listGroups");
            assertThat(req.get("params").get("account").asText()).isEqualTo("+441234567890");
            assertThat(req.has("id")).isTrue();
        } finally {
            transport.close();
        }
    }

    @Test
    void notification_dispatched_to_listener() throws Exception {
        var received = new LinkedBlockingQueue<JsonNode>();

        Thread.startVirtualThread(() -> {
            try {
                var client = serverChannel.accept();
                var writer = new OutputStreamWriter(
                        Channels.newOutputStream(client), StandardCharsets.UTF_8);
                Thread.sleep(100);
                var notif = MAPPER.createObjectNode();
                notif.put("jsonrpc", "2.0");
                notif.put("method", "receive");
                notif.putObject("params").putObject("envelope")
                        .put("source", "+441234567890");
                writer.write(notif.toString() + "\n");
                writer.flush();
            } catch (Exception e) { /* test cleanup handles */ }
        });

        var transport = new SignalTcpTransport(socketPath);
        transport.addNotificationListener(received::add);
        try {
            transport.connect();
            var notification = received.poll(5, TimeUnit.SECONDS);

            assertThat(notification).isNotNull();
            assertThat(notification.path("params").path("envelope")
                    .path("source").asText()).isEqualTo("+441234567890");
        } finally {
            transport.close();
        }
    }

    @Test
    void disconnect_completes_pending_futures_exceptionally() throws Exception {
        Thread.startVirtualThread(() -> {
            try {
                var client = serverChannel.accept();
                var reader = new BufferedReader(new InputStreamReader(
                        Channels.newInputStream(client), StandardCharsets.UTF_8));
                reader.readLine();
                client.close();
            } catch (Exception e) { /* expected */ }
        });

        var transport = new SignalTcpTransport(socketPath);
        try {
            var future = transport.sendRequest("version", MAPPER.createObjectNode());
            assertThat(future).failsWithin(5, TimeUnit.SECONDS);
        } finally {
            transport.close();
        }
    }

    @Test
    void jsonrpc_error_completes_future_exceptionally() throws Exception {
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
                resp.putObject("error").put("code", -32601).put("message", "Method not found");
                writer.write(resp.toString() + "\n");
                writer.flush();
            } catch (Exception e) { /* test cleanup handles */ }
        });

        var transport = new SignalTcpTransport(socketPath);
        try {
            var future = transport.sendRequest("nonexistent", MAPPER.createObjectNode());
            assertThat(future).failsWithin(5, TimeUnit.SECONDS);
        } finally {
            transport.close();
        }
    }

    @Test
    void isConnected_reflects_state() throws Exception {
        Thread.startVirtualThread(() -> {
            try { serverChannel.accept(); } catch (Exception e) { /* cleanup */ }
        });

        var transport = new SignalTcpTransport(socketPath);
        assertThat(transport.isConnected()).isFalse();

        transport.connect();
        assertThat(transport.isConnected()).isTrue();

        transport.close();
        assertThat(transport.isConnected()).isFalse();
    }
}
