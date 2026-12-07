package io.casehub.connectors.signal.cli;

import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;

import io.casehub.connectors.signal.cli.model.SignalMessage;

public final class SignalMessageParser {

    private SignalMessageParser() {}

    public static SignalMessage parse(JsonNode envelope) {
        if (envelope == null) return null;

        var dataMessage = envelope.get("dataMessage");
        if (dataMessage == null) return null;

        var sender = envelope.has("source") ? envelope.get("source").asText() : null;
        var timestamp = envelope.has("timestamp") ? envelope.get("timestamp").asLong() : 0;
        var message = dataMessage.has("message") ? dataMessage.get("message").asText() : "";

        String groupId = null;
        if (dataMessage.has("groupInfo") && dataMessage.get("groupInfo").has("groupId")) {
            groupId = dataMessage.get("groupInfo").get("groupId").asText();
        }

        var attachmentIds = new ArrayList<String>();
        if (dataMessage.has("attachments") && dataMessage.get("attachments").isArray()) {
            for (var att : dataMessage.get("attachments")) {
                if (att.has("id")) {
                    attachmentIds.add(att.get("id").asText());
                }
            }
        }

        String quoteSender = null;
        Long quoteTimestamp = null;
        if (dataMessage.has("quote")) {
            var quote = dataMessage.get("quote");
            if (quote.has("author")) quoteSender = quote.get("author").asText();
            if (quote.has("id")) quoteTimestamp = quote.get("id").asLong();
        }

        return new SignalMessage(sender, timestamp, groupId, message,
                List.copyOf(attachmentIds), quoteSender, quoteTimestamp);
    }
}
