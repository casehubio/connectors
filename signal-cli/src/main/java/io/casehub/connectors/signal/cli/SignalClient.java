package io.casehub.connectors.signal.cli;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.casehub.connectors.signal.cli.model.SendResponse;
import io.casehub.connectors.signal.cli.model.SignalContact;
import io.casehub.connectors.signal.cli.model.SignalGroup;
import io.casehub.connectors.signal.cli.model.SignalMessage;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SignalClient {

    private static final Logger LOG = Logger.getLogger(SignalClient.class.getName());
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    private final SignalTcpTransport transport;
    private final String configDir;
    private final CopyOnWriteArrayList<Consumer<SignalMessage>> messageListeners = new CopyOnWriteArrayList<>();

    public SignalClient(SignalTcpTransport transport, String configDir) {
        this.transport = transport;
        this.configDir = configDir;

        transport.addNotificationListener(notification -> {
            var envelope = notification.path("params").path("envelope");
            if (!envelope.isMissingNode()) {
                var msg = SignalMessageParser.parse(envelope);
                if (msg != null) {
                    for (var listener : messageListeners) {
                        try {
                            listener.accept(msg);
                        } catch (Exception e) {
                            LOG.log(Level.WARNING, "message listener error", e);
                        }
                    }
                }
            }
        });
    }

    public void addMessageListener(Consumer<SignalMessage> listener) {
        messageListeners.add(listener);
    }

    public void removeMessageListener(Consumer<SignalMessage> listener) {
        messageListeners.remove(listener);
    }

    public SendResponse send(final String number, final String recipient,
                             final String message, final List<String> base64Attachments) {
        try {
            final ObjectNode params = MAPPER.createObjectNode();
            params.put("account", number);
            params.put("message", message);

            final ArrayNode recipients = params.putArray("recipient");
            if (recipient.startsWith("+")) {
                recipients.add(recipient);
            } else {
                params.put("groupId", recipient);
            }

            if (base64Attachments != null && !base64Attachments.isEmpty()) {
                final ArrayNode atts = params.putArray("attachments");
                base64Attachments.forEach(atts::add);
            }

            final JsonNode result = jsonRpc("send", params);
            if (result != null && result.has("timestamp")) {
                return SendResponse.success(result.get("timestamp").asText());
            }
            return SendResponse.failure();
        } catch (final Exception e) {
            LOG.log(Level.WARNING, "signal-cli send error", e);
            return SendResponse.failure();
        }
    }

    public boolean health() {
        try {
            final JsonNode result = jsonRpc("version", MAPPER.createObjectNode());
            return result != null;
        } catch (final Exception e) {
            return false;
        }
    }

    public List<SignalGroup> listGroups(final String number) {
        try {
            final ObjectNode params = MAPPER.createObjectNode();
            params.put("account", number);
            final JsonNode result = jsonRpc("listGroups", params);
            if (result == null) return List.of();

            final List<SignalGroup> groups = new ArrayList<>();
            for (final JsonNode node : result) {
                groups.add(parseGroup(node));
            }
            return groups;
        } catch (final Exception e) {
            LOG.log(Level.WARNING, "signal-cli listGroups error", e);
            return List.of();
        }
    }

    public SignalGroup getGroup(final String number, final String groupId) {
        try {
            final ObjectNode params = MAPPER.createObjectNode();
            params.put("account", number);
            params.put("groupId", groupId);
            final JsonNode result = jsonRpc("listGroups", params);
            if (result == null || !result.isArray() || result.isEmpty()) return null;
            for (final JsonNode node : result) {
                if (groupId.equals(node.path("id").asText())) {
                    return parseGroup(node);
                }
            }
            return null;
        } catch (final Exception e) {
            LOG.log(Level.WARNING, "signal-cli getGroup error", e);
            return null;
        }
    }

    public SignalGroup createGroup(final String number, final String name,
                                   final List<String> members) {
        try {
            final ObjectNode params = MAPPER.createObjectNode();
            params.put("account", number);
            params.put("name", name);
            final ArrayNode membersArray = params.putArray("member");
            members.forEach(membersArray::add);
            final JsonNode result = jsonRpc("updateGroup", params);
            if (result == null) return null;
            return new SignalGroup(
                    result.has("groupId") ? result.get("groupId").asText() : null,
                    name, null, members);
        } catch (final Exception e) {
            LOG.log(Level.WARNING, "signal-cli createGroup error", e);
            return null;
        }
    }

    public void deleteGroup(final String number, final String groupId) {
        try {
            final ObjectNode params = MAPPER.createObjectNode();
            params.put("account", number);
            params.put("groupId", groupId);
            jsonRpc("quitGroup", params);
        } catch (final Exception e) {
            LOG.log(Level.WARNING, "signal-cli deleteGroup error", e);
        }
    }

    public void addMembers(final String number, final String groupId,
                           final List<String> members) {
        try {
            final ObjectNode params = MAPPER.createObjectNode();
            params.put("account", number);
            params.put("groupId", groupId);
            final ArrayNode arr = params.putArray("member");
            members.forEach(arr::add);
            jsonRpc("updateGroup", params);
        } catch (final Exception e) {
            LOG.log(Level.WARNING, "signal-cli addMembers error", e);
        }
    }

    public void removeMembers(final String number, final String groupId,
                              final List<String> members) {
        try {
            final ObjectNode params = MAPPER.createObjectNode();
            params.put("account", number);
            params.put("groupId", groupId);
            final ArrayNode arr = params.putArray("removeMember");
            members.forEach(arr::add);
            jsonRpc("updateGroup", params);
        } catch (final Exception e) {
            LOG.log(Level.WARNING, "signal-cli removeMembers error", e);
        }
    }

    public void addReaction(final String number, final String recipient,
                            final String emoji, final String targetAuthor,
                            final long targetTimestamp) {
        try {
            final ObjectNode params = MAPPER.createObjectNode();
            params.put("account", number);
            params.put("recipient", recipient);
            params.put("emoji", emoji);
            params.put("targetAuthor", targetAuthor);
            params.put("targetTimestamp", targetTimestamp);
            jsonRpc("sendReaction", params);
        } catch (final Exception e) {
            LOG.log(Level.WARNING, "signal-cli addReaction error", e);
        }
    }

    public void removeReaction(final String number, final String recipient,
                               final String emoji, final String targetAuthor,
                               final long targetTimestamp) {
        try {
            final ObjectNode params = MAPPER.createObjectNode();
            params.put("account", number);
            params.put("recipient", recipient);
            params.put("emoji", emoji);
            params.put("targetAuthor", targetAuthor);
            params.put("targetTimestamp", targetTimestamp);
            params.put("remove", true);
            jsonRpc("sendReaction", params);
        } catch (final Exception e) {
            LOG.log(Level.WARNING, "signal-cli removeReaction error", e);
        }
    }

    public List<SignalContact> listContacts(final String number) {
        try {
            final ObjectNode params = MAPPER.createObjectNode();
            params.put("account", number);
            final JsonNode result = jsonRpc("listContacts", params);
            if (result == null) return List.of();
            final List<SignalContact> contacts = new ArrayList<>();
            for (final JsonNode node : result) {
                contacts.add(new SignalContact(
                        node.has("number") ? node.get("number").asText() : null,
                        node.has("name") ? node.get("name").asText() : null));
            }
            return contacts;
        } catch (final Exception e) {
            LOG.log(Level.WARNING, "signal-cli listContacts error", e);
            return List.of();
        }
    }

    public byte[] downloadAttachment(final String attachmentId) {
        try {
            var path = Path.of(configDir, "data", "attachments", attachmentId);
            if (Files.exists(path)) return Files.readAllBytes(path);
            var dir = Path.of(configDir, "data", "attachments");
            if (Files.isDirectory(dir)) {
                try (var stream = Files.list(dir)) {
                    var match = stream
                            .filter(p -> p.getFileName().toString().startsWith(attachmentId))
                            .findFirst();
                    if (match.isPresent()) return Files.readAllBytes(match.get());
                }
            }
            return null;
        } catch (final Exception e) {
            LOG.log(Level.WARNING, "signal-cli downloadAttachment error", e);
            return null;
        }
    }

    private JsonNode jsonRpc(final String method, final ObjectNode params) throws Exception {
        return transport.sendRequest(method, params)
                .get(TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
    }

    private static SignalGroup parseGroup(final JsonNode node) {
        final List<String> members = new ArrayList<>();
        if (node.has("members")) {
            for (final JsonNode m : node.get("members")) {
                members.add(m.has("number") ? m.get("number").asText() : m.asText());
            }
        }
        return new SignalGroup(
                node.path("id").asText(),
                node.has("name") ? node.get("name").asText() : null,
                node.has("description") ? node.get("description").asText() : null,
                List.copyOf(members));
    }
}
