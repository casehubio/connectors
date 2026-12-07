package io.casehub.connectors.lifecycle;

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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConnectivityCheckerJsonRpcTest {

    @TempDir Path tempDir;

    @Test
    void checkJsonRpc_returns_connected_on_valid_response() throws Exception {
        var sockPath = tempDir.resolve("test.sock").toString();
        var addr = UnixDomainSocketAddress.of(sockPath);
        try (var server = ServerSocketChannel.open(StandardProtocolFamily.UNIX)) {
            server.bind(addr);
            Thread.startVirtualThread(() -> {
                try {
                    var client = server.accept();
                    var reader = new BufferedReader(new InputStreamReader(
                            Channels.newInputStream(client), StandardCharsets.UTF_8));
                    var writer = new OutputStreamWriter(
                            Channels.newOutputStream(client), StandardCharsets.UTF_8);
                    reader.readLine();
                    writer.write("{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":{\"version\":\"0.14.10\"}}\n");
                    writer.flush();
                } catch (Exception e) { /* test cleanup */ }
            });

            var result = ConnectivityChecker.checkJsonRpc(sockPath, "version");

            assertThat(result.status()).isEqualTo("connected");
            assertThat(result.endpoint()).isEqualTo(sockPath);
        }
    }

    @Test
    void checkJsonRpc_returns_unreachable_when_no_server() {
        var result = ConnectivityChecker.checkJsonRpc("/tmp/nonexistent-" + System.nanoTime() + ".sock", "version");

        assertThat(result.status()).isEqualTo("unreachable");
        assertThat(result.retryable()).isTrue();
    }

    @Test
    void checkJsonRpc_returns_error_on_jsonrpc_error() throws Exception {
        var sockPath = tempDir.resolve("err.sock").toString();
        var addr = UnixDomainSocketAddress.of(sockPath);
        try (var server = ServerSocketChannel.open(StandardProtocolFamily.UNIX)) {
            server.bind(addr);
            Thread.startVirtualThread(() -> {
                try {
                    var client = server.accept();
                    var reader = new BufferedReader(new InputStreamReader(
                            Channels.newInputStream(client), StandardCharsets.UTF_8));
                    var writer = new OutputStreamWriter(
                            Channels.newOutputStream(client), StandardCharsets.UTF_8);
                    reader.readLine();
                    writer.write("{\"jsonrpc\":\"2.0\",\"id\":1,\"error\":{\"code\":-32601,\"message\":\"Method not found\"}}\n");
                    writer.flush();
                } catch (Exception e) { /* test cleanup */ }
            });

            var result = ConnectivityChecker.checkJsonRpc(sockPath, "version");

            assertThat(result.status()).isEqualTo("error");
            assertThat(result.message()).contains("Method not found");
            assertThat(result.retryable()).isTrue();
        }
    }
}
