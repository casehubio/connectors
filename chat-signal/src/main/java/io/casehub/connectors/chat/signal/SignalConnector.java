package io.casehub.connectors.chat.signal;

import java.util.List;

import io.casehub.connectors.Connector;
import io.casehub.connectors.ConnectorMessage;
import io.casehub.connectors.signal.cli.SignalClient;

public class SignalConnector implements Connector {

    private final SignalClient client;
    private final String number;

    public SignalConnector(SignalClient client, String number) {
        this.client = client;
        this.number = number != null ? number : "";
    }

    @Override
    public String id() {
        return "signal";
    }

    @Override
    public boolean send(ConnectorMessage message) {
        if (number.isBlank()) return false;

        var text = message.title() != null && !message.title().isBlank()
                ? "*" + message.title() + "*\n" + (message.body() != null ? message.body() : "")
                : message.body();

        return client.send(number, message.destination(), text, List.of()).ok();
    }
}
