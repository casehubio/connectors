package io.casehub.connectors.fixture;

import io.casehub.connectors.signal.cli.SignalTcpTransport;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SignalFixtureBeansTest {

    @Test
    void mock_mode_produces_mock_transport() {
        var beans = new SignalFixtureBeans();
        beans.mockMode = true;
        SignalTcpTransport transport = beans.signalTransport();

        assertThat(transport).isInstanceOf(MockSignalTransport.class);
        assertThat(transport.isConnected()).isTrue();
    }

    @Test
    void mock_mode_transport_has_default_stubs() throws Exception {
        var beans = new SignalFixtureBeans();
        beans.mockMode = true;
        MockSignalTransport transport = (MockSignalTransport) beans.signalTransport();

        var result = transport.sendRequest("version",
                new com.fasterxml.jackson.databind.ObjectMapper().createObjectNode())
                .get(1, java.util.concurrent.TimeUnit.SECONDS);
        assertThat(result.get("version").asText()).isEqualTo("0.14.1");
    }

    @Test
    void mock_mode_produces_mock_sms_platform() {
        var beans = new SignalFixtureBeans();
        beans.mockMode = true;
        var platform = beans.mockSmsPlatform();

        assertThat(platform).isInstanceOf(MockSmsPlatform.class);
        assertThat(platform.id()).isEqualTo("mock-sms");
    }
}
