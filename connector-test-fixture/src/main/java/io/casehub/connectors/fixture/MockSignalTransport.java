package io.casehub.connectors.fixture;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.casehub.connectors.signal.cli.SignalTcpTransport;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Function;

public class MockSignalTransport extends SignalTcpTransport {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final ConcurrentHashMap<String, Function<ObjectNode, JsonNode>> stubs = new ConcurrentHashMap<>();
    private final CopyOnWriteArrayList<Consumer<JsonNode>> listeners = new CopyOnWriteArrayList<>();
    private final AtomicBoolean registered = new AtomicBoolean(false);
    private volatile String registeredNumber;

    public MockSignalTransport() {
        super("mock");
    }

    public void stub(String method, Function<ObjectNode, JsonNode> handler) {
        stubs.put(method, handler);
    }

    @Override
    public void connect() {
    }

    @Override
    public boolean isConnected() {
        return true;
    }

    @Override
    public CompletableFuture<JsonNode> sendRequest(String method, ObjectNode params) {
        return CompletableFuture.completedFuture(dispatch(method, params));
    }

    @Override
    public void addNotificationListener(Consumer<JsonNode> listener) {
        listeners.add(listener);
    }

    @Override
    public void removeNotificationListener(Consumer<JsonNode> listener) {
        listeners.remove(listener);
    }

    @Override
    public void close() {
    }

    public void fireNotification(JsonNode notification) {
        for (var listener : listeners) {
            listener.accept(notification);
        }
    }

    private JsonNode dispatch(String method, ObjectNode params) {
        switch (method) {
            case "register" -> {
                registeredNumber = params.path("account").asText();
                return MAPPER.createObjectNode();
            }
            case "verify" -> {
                registered.set(true);
                return MAPPER.createObjectNode();
            }
            case "listAccounts" -> {
                var arr = MAPPER.createArrayNode();
                if (registered.get() && registeredNumber != null) {
                    arr.add(registeredNumber);
                }
                return arr;
            }
            case "send" -> {
                var result = MAPPER.createObjectNode();
                result.put("timestamp", String.valueOf(System.currentTimeMillis()));
                fireLoopback(params);
                return result;
            }
            default -> {
                var custom = stubs.get(method);
                if (custom != null) return custom.apply(params);
                return MAPPER.createObjectNode();
            }
        }
    }

    private void fireLoopback(ObjectNode sendParams) {
        String sender = sendParams.path("account").asText();
        String message = sendParams.path("message").asText();
        String recipient;
        var recipientNode = sendParams.path("recipient");
        if (recipientNode.isArray() && !recipientNode.isEmpty()) {
            recipient = recipientNode.get(0).asText();
        } else {
            recipient = sendParams.path("groupId").asText("");
        }

        ObjectNode notification = MAPPER.createObjectNode();
        ObjectNode paramsNode = notification.putObject("params");
        ObjectNode envelope = paramsNode.putObject("envelope");
        envelope.put("source", recipient.isEmpty() ? sender : recipient);
        envelope.put("sourceNumber", recipient.isEmpty() ? sender : recipient);
        envelope.put("timestamp", System.currentTimeMillis());
        ObjectNode dataMessage = envelope.putObject("dataMessage");
        dataMessage.put("message", message);
        dataMessage.put("timestamp", System.currentTimeMillis());

        fireNotification(notification);
    }

    void initDefaultStubs() {
        stub("version", p -> MAPPER.createObjectNode().put("version", "0.14.1"));
        stub("listGroups", p -> {
            var arr = MAPPER.createArrayNode();
            var group = arr.addObject();
            group.put("id", "bW9jay1ncm91cA==");
            group.put("name", "Mock Group");
            group.put("description", "Test group for fixture");
            var members = group.putArray("members");
            members.addObject().put("number", "+447700900001");
            members.addObject().put("number", "+447700900002");
            return arr;
        });
        stub("listContacts", p -> {
            var arr = MAPPER.createArrayNode();
            var contact = arr.addObject();
            contact.put("number", "+447700900002");
            contact.put("name", "Fixture Contact");
            return arr;
        });
    }
}
