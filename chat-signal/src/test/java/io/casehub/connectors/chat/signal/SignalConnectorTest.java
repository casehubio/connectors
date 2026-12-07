package io.casehub.connectors.chat.signal;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;

import io.casehub.connectors.ConnectorMessage;
import io.casehub.connectors.signal.cli.SignalClient;
import io.casehub.connectors.signal.cli.SignalTcpTransport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SignalConnectorTest {

    @TempDir Path tempDir;
    private MockSignalServer mockServer;
    private SignalTcpTransport transport;

    @BeforeEach
    void setUp() throws Exception {
        mockServer = new MockSignalServer(tempDir);
    }

    @AfterEach
    void tearDown() throws Exception {
        if (transport != null) transport.close();
        if (mockServer != null) mockServer.close();
    }

    @Test
    void id_returns_signal() {
        var connector = new SignalConnector(
                new SignalClient(new SignalTcpTransport("/tmp/x.sock"), "/tmp"), "+15551000000");
        assertThat(connector.id()).isEqualTo("signal");
    }

    @Test
    void send_delegates_to_client() {
        mockServer.stub("send", "{\"timestamp\":\"1724025600000\"}");
        transport = new SignalTcpTransport(mockServer.socketPath());
        var client = new SignalClient(transport, tempDir.toString());
        var connector = new SignalConnector(client, "+15551000000");

        var message = new ConnectorMessage("+15552000000", null, "Hello from connector");
        boolean result = connector.send(message);

        assertThat(result).isTrue();
    }

    @Test
    void send_returns_false_when_unconfigured() {
        var connector = new SignalConnector(
                new SignalClient(new SignalTcpTransport("/tmp/x.sock"), "/tmp"), "");
        var message = new ConnectorMessage("+15552000000", null, "Hello");

        assertThat(connector.send(message)).isFalse();
    }
}
