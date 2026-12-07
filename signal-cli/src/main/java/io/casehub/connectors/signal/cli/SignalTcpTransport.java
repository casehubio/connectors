package io.casehub.connectors.signal.cli;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.channels.Channels;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

public class SignalTcpTransport implements AutoCloseable {

    private static final Logger LOG = Logger.getLogger(SignalTcpTransport.class.getName());
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final String socketPath;
    private final AtomicLong idSeq = new AtomicLong(1);
    private final ConcurrentHashMap<Long, CompletableFuture<JsonNode>> pending = new ConcurrentHashMap<>();
    private final CopyOnWriteArrayList<Consumer<JsonNode>> notificationListeners = new CopyOnWriteArrayList<>();
    private final ReentrantLock writeLock = new ReentrantLock();
    private final AtomicBoolean closed = new AtomicBoolean(false);

    private volatile SocketChannel channel;
    private volatile Writer writer;

    public SignalTcpTransport(String socketPath) {
        this.socketPath = socketPath;
    }

    public void connect() throws IOException {
        writeLock.lock();
        try {
            if (channel != null && channel.isOpen()) return;
            var addr = UnixDomainSocketAddress.of(socketPath);
            channel = SocketChannel.open(StandardProtocolFamily.UNIX);
            channel.connect(addr);
            writer = new OutputStreamWriter(Channels.newOutputStream(channel), StandardCharsets.UTF_8);
            startReader();
        } finally {
            writeLock.unlock();
        }
    }

    public CompletableFuture<JsonNode> sendRequest(String method, ObjectNode params) {
        var id = idSeq.getAndIncrement();
        var future = new CompletableFuture<JsonNode>();
        pending.put(id, future);

        try {
            ensureConnected();
            var request = MAPPER.createObjectNode();
            request.put("jsonrpc", "2.0");
            request.put("method", method);
            request.set("params", params);
            request.put("id", id);

            writeLock.lock();
            try {
                writer.write(MAPPER.writeValueAsString(request) + "\n");
                writer.flush();
            } finally {
                writeLock.unlock();
            }
        } catch (Exception e) {
            pending.remove(id);
            future.completeExceptionally(e);
        }

        return future;
    }

    public void addNotificationListener(Consumer<JsonNode> listener) {
        notificationListeners.add(listener);
    }

    public void removeNotificationListener(Consumer<JsonNode> listener) {
        notificationListeners.remove(listener);
    }

    public boolean isConnected() {
        return channel != null && channel.isOpen();
    }

    @Override
    public void close() {
        closed.set(true);
        closeChannel();
    }

    private void ensureConnected() throws IOException {
        if (!isConnected()) connect();
    }

    private void startReader() {
        Thread.startVirtualThread(() -> {
            try {
                var reader = new BufferedReader(new InputStreamReader(
                        Channels.newInputStream(channel), StandardCharsets.UTF_8));
                String line;
                while ((line = reader.readLine()) != null) {
                    handleMessage(MAPPER.readTree(line));
                }
            } catch (Exception e) {
                if (!closed.get()) {
                    LOG.log(Level.WARNING, "signal-cli transport read error", e);
                }
            } finally {
                closeChannel();
                completeAllPending();
            }
        });
    }

    private void handleMessage(JsonNode msg) {
        var idNode = msg.get("id");
        if (idNode != null && !idNode.isNull()) {
            var future = pending.remove(idNode.asLong());
            if (future != null) {
                var error = msg.get("error");
                if (error != null && !error.isNull()) {
                    future.completeExceptionally(new IOException(
                            "JSON-RPC error: " + error.path("message").asText()));
                } else {
                    future.complete(msg.get("result"));
                }
            }
        } else {
            for (var listener : notificationListeners) {
                try {
                    listener.accept(msg);
                } catch (Exception e) {
                    LOG.log(Level.WARNING, "notification listener error", e);
                }
            }
        }
    }

    private void completeAllPending() {
        var ex = new IOException("Transport connection closed");
        for (var entry : pending.entrySet()) {
            var future = pending.remove(entry.getKey());
            if (future != null) future.completeExceptionally(ex);
        }
    }

    private void closeChannel() {
        try {
            if (channel != null) channel.close();
        } catch (IOException e) {
            LOG.log(Level.FINE, "close error", e);
        }
    }
}
