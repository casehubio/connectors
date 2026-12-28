package io.casehub.connectors.fixture;

import io.casehub.connectors.mobile.spi.MobilePlatform;
import io.casehub.connectors.signal.cli.SignalTcpTransport;
import io.quarkus.arc.properties.IfBuildProperty;
import jakarta.annotation.Priority;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Alternative;
import jakarta.enterprise.inject.Produces;
import org.eclipse.microprofile.config.ConfigProvider;
import org.eclipse.microprofile.config.inject.ConfigProperty;

@ApplicationScoped
public class SignalFixtureBeans {

    @ConfigProperty(name = "casehub.signal.mock", defaultValue = "true")
    boolean mockMode;

    @Produces
    @Alternative
    @Priority(1)
    @ApplicationScoped
    public SignalTcpTransport signalTransport() {
        if (mockMode) {
            var transport = new MockSignalTransport();
            transport.initDefaultStubs();
            return transport;
        }
        String socketPath = ConfigProvider.getConfig()
                .getValue("casehub.signal.socket-path", String.class);
        return new SignalTcpTransport(socketPath);
    }

    @Produces
    @ApplicationScoped
    @IfBuildProperty(name = "casehub.signal.mock", stringValue = "true")
    public MobilePlatform mockSmsPlatform() {
        return new MockSmsPlatform();
    }

    @Produces
    @ApplicationScoped
    public io.casehub.connectors.chat.spi.ChatPlatform signalChatPlatform(
            io.casehub.connectors.chat.signal.SignalChatPlatform platform) {
        return platform;
    }

    @Produces
    @ApplicationScoped
    public io.casehub.connectors.InboundConnector signalInboundConnector(
            io.casehub.connectors.chat.signal.SignalInboundConnector connector) {
        return connector;
    }


}
