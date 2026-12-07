package io.casehub.connectors.chat.signal;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.channels.Channels;
import java.nio.channels.ServerSocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.concurrent.ConcurrentHashMap;

import com.fasterxml.jackson.databind.ObjectMapper;

class MockSignalServer implements AutoCloseable {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final ServerSocketChannel serverChannel;
    private final String socketPath;
    private final ConcurrentHashMap<String, String> stubs = new ConcurrentHashMap<>();
    private volatile boolean running = true;

    MockSignalServer(Path tempDir) throws Exception {
        socketPath = tempDir.resolve("signal-mock.sock").toString();
        var addr = UnixDomainSocketAddress.of(socketPath);
        serverChannel = ServerSocketChannel.open(StandardProtocolFamily.UNIX);
        serverChannel.bind(addr);

        Thread.startVirtualThread(() -> {
            while (running) {
                try {
                    var client = serverChannel.accept();
                    Thread.startVirtualThread(() -> {
                        try {
                            var reader = new BufferedReader(new InputStreamReader(
                                    Channels.newInputStream(client), StandardCharsets.UTF_8));
                            var writer = new OutputStreamWriter(
                                    Channels.newOutputStream(client), StandardCharsets.UTF_8);

                            String line;
                            while ((line = reader.readLine()) != null) {
                                var req = MAPPER.readTree(line);
                                var method = req.get("method").asText();
                                var resultJson = stubs.getOrDefault(method, "{}");

                                var resp = MAPPER.createObjectNode();
                                resp.put("jsonrpc", "2.0");
                                resp.set("id", req.get("id"));
                                resp.set("result", MAPPER.readTree(resultJson));
                                writer.write(resp.toString() + "\n");
                                writer.flush();
                            }
                        } catch (Exception e) {
                            if (running) { /* expected on shutdown */ }
                        }
                    });
                } catch (Exception e) {
                    if (running) { /* expected on shutdown */ }
                }
            }
        });
    }

    String socketPath() {
        return socketPath;
    }

    void stub(String method, String resultJson) {
        stubs.put(method, resultJson);
    }

    @Override
    public void close() throws Exception {
        running = false;
        serverChannel.close();
    }
}
