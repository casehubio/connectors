# Signal Zero-Config Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use
> subagent-driven-development (recommended) or executing-plans to
> implement this plan task-by-task. Each task follows TDD
> (test-driven-development) and uses ide-tooling for structural
> editing. Steps use checkbox (`- [ ]`) syntax for tracking.

**Focal issue:** #412 — Signal zero-config dev experience
**Issue group:** #412

**Goal:** Replace HTTP/REST transport with Unix socket JSON-RPC, simplify manifest to phone-number-only, and wire health checks for socket-based connectors.

**Architecture:** The connector connects to signal-cli's native daemon via Unix socket JSON-RPC (newline-delimited). The goal system handles daemon lifecycle and installation — the connector assumes the endpoint exists. `HealthDeclaration` gains a `type` field for JSON-RPC health checks. `SignalWebSocket` is replaced by push notifications on the same socket connection.

**Tech Stack:** Java 21 (`UnixDomainSocketAddress`, `SocketChannel`), Quarkus 3.32.2, signal-cli 0.14.x native daemon

## Global Constraints

- Java 21 source, Java 26 JVM
- All casehubio artifacts are `0.2-SNAPSHOT` / `0.4-SNAPSHOT`
- Build: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn clean install`
- Connector library rule: no business logic, orchestration, or domain knowledge (ARC42 §1)
- Newline-delimited JSON framing for all socket communication
- Unix socket default, TCP fallback via config

---

## Batch 1: Transport Foundation

After this batch: `signal-cli` module has a working Unix socket JSON-RPC transport with message parsing, fully tested against an in-process mock server.

### Task 1: SignalMessageParser — extract envelope parsing

Extract `SignalWebSocket.parseEvent()` (lines 89–133) into a standalone utility class for reuse by the new transport layer.

**Files:**
- Create: `signal-cli/src/main/java/io/casehub/connectors/signal/cli/SignalMessageParser.java`
- Test: `signal-cli/src/test/java/io/casehub/connectors/signal/cli/SignalMessageParserTest.java`

**Interfaces:**
- Consumes: `SignalMessage`, `SignalContact`, `SignalGroup` model classes (existing)
- Produces: `SignalMessageParser.parse(JsonNode envelope) → SignalMessage` (used by Task 3)

- [ ] **Step 1: Write failing test for direct message parsing**

```java
package io.casehub.connectors.signal.cli;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import io.casehub.connectors.signal.cli.model.SignalMessage;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class SignalMessageParserTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    void parse_direct_message() throws Exception {
        var envelope = MAPPER.readTree("""
            {"source": "+441234567890", "timestamp": 1700000000000,
             "dataMessage": {"message": "hello", "timestamp": 1700000000000}}
            """);

        var msg = SignalMessageParser.parse(envelope);

        assertThat(msg).isNotNull();
        assertThat(msg.sender()).isEqualTo("+441234567890");
        assertThat(msg.text()).isEqualTo("hello");
        assertThat(msg.timestamp()).isEqualTo(1700000000000L);
        assertThat(msg.groupId()).isNull();
    }

    @Test
    void parse_group_message() throws Exception {
        var envelope = MAPPER.readTree("""
            {"source": "+441234567890", "timestamp": 1700000000000,
             "dataMessage": {"message": "group hello", "timestamp": 1700000000000,
                             "groupInfo": {"groupId": "abc123"}}}
            """);

        var msg = SignalMessageParser.parse(envelope);

        assertThat(msg).isNotNull();
        assertThat(msg.groupId()).isEqualTo("abc123");
        assertThat(msg.text()).isEqualTo("group hello");
    }

    @Test
    void parse_null_data_message_returns_null() throws Exception {
        var envelope = MAPPER.readTree("""
            {"source": "+441234567890", "timestamp": 1700000000000}
            """);

        var msg = SignalMessageParser.parse(envelope);

        assertThat(msg).isNull();
    }

    @Test
    void parse_message_with_attachments() throws Exception {
        var envelope = MAPPER.readTree("""
            {"source": "+441234567890", "timestamp": 1700000000000,
             "dataMessage": {"message": "see attached", "timestamp": 1700000000000,
                             "attachments": [{"id": "att-1", "contentType": "image/png", "size": 1024}]}}
            """);

        var msg = SignalMessageParser.parse(envelope);

        assertThat(msg).isNotNull();
        assertThat(msg.attachments()).hasSize(1);
    }

    @Test
    void parse_quote_reply() throws Exception {
        var envelope = MAPPER.readTree("""
            {"source": "+441234567890", "timestamp": 1700000000000,
             "dataMessage": {"message": "replying", "timestamp": 1700000000000,
                             "quote": {"id": 1699999999000, "author": "+449876543210", "text": "original"}}}
            """);

        var msg = SignalMessageParser.parse(envelope);

        assertThat(msg).isNotNull();
        assertThat(msg.quote()).isNotNull();
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl signal-cli -Dtest=SignalMessageParserTest -q`
Expected: FAIL — `SignalMessageParser` class does not exist

- [ ] **Step 3: Implement SignalMessageParser**

Extract the parsing logic from `SignalWebSocket.parseEvent()` (lines 89–133). The method is static and has no dependencies on WebSocket state.

```java
package io.casehub.connectors.signal.cli;

import com.fasterxml.jackson.databind.JsonNode;
import io.casehub.connectors.signal.cli.model.SignalMessage;
import java.util.ArrayList;
import java.util.List;

public final class SignalMessageParser {

    private SignalMessageParser() {}

    public static SignalMessage parse(JsonNode envelope) {
        if (envelope == null) return null;
        var dataMessage = envelope.path("dataMessage");
        if (dataMessage.isMissingNode()) return null;

        var source = envelope.path("source").asText(null);
        var timestamp = envelope.path("timestamp").asLong(0);
        var text = dataMessage.path("message").asText(null);
        var msgTimestamp = dataMessage.path("timestamp").asLong(timestamp);

        String groupId = null;
        var groupInfo = dataMessage.path("groupInfo");
        if (!groupInfo.isMissingNode()) {
            groupId = groupInfo.path("groupId").asText(null);
        }

        List<SignalMessage.Attachment> attachments = List.of();
        var attsNode = dataMessage.path("attachments");
        if (attsNode.isArray() && !attsNode.isEmpty()) {
            var list = new ArrayList<SignalMessage.Attachment>();
            for (var att : attsNode) {
                list.add(new SignalMessage.Attachment(
                    att.path("id").asText(null),
                    att.path("contentType").asText(null),
                    att.path("size").asLong(0)));
            }
            attachments = List.copyOf(list);
        }

        SignalMessage.Quote quote = null;
        var quoteNode = dataMessage.path("quote");
        if (!quoteNode.isMissingNode()) {
            quote = new SignalMessage.Quote(
                quoteNode.path("id").asLong(0),
                quoteNode.path("author").asText(null),
                quoteNode.path("text").asText(null));
        }

        return new SignalMessage(source, text, msgTimestamp, groupId, attachments, quote);
    }
}
```

Note: The exact field names and `SignalMessage` constructor must match the existing model in `signal-cli/src/main/java/io/casehub/connectors/signal/cli/model/SignalMessage.java`. Read the model class first and adjust the parser to match its actual record shape. The code above assumes a reasonable shape — adapt to what exists.

- [ ] **Step 4: Run tests to verify they pass**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl signal-cli -Dtest=SignalMessageParserTest -q`
Expected: PASS (all 5 tests)

- [ ] **Step 5: Commit**

```bash
git add signal-cli/src/main/java/io/casehub/connectors/signal/cli/SignalMessageParser.java
git add signal-cli/src/test/java/io/casehub/connectors/signal/cli/SignalMessageParserTest.java
git commit -m "feat: extract SignalMessageParser from WebSocket for transport reuse

Refs #412"
```

### Task 2: SignalTcpTransport — Unix socket JSON-RPC transport

The core transport layer: persistent Unix socket (or TCP fallback) connection with newline-delimited JSON-RPC, request/response correlation, and notification dispatch.

**Files:**
- Create: `signal-cli/src/main/java/io/casehub/connectors/signal/cli/SignalTcpTransport.java`
- Create: `signal-cli/src/test/java/io/casehub/connectors/signal/cli/SignalTcpTransportTest.java`

**Interfaces:**
- Consumes: nothing (standalone transport)
- Produces: `SignalTcpTransport(String socketPath)`, `CompletableFuture<JsonNode> sendRequest(String method, ObjectNode params)`, `void addNotificationListener(Consumer<JsonNode>)`, `void close()` (used by Task 3: SignalClient)

- [ ] **Step 1: Write failing test for request/response over local server socket**

```java
package io.casehub.connectors.signal.cli;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.*;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class SignalTcpTransportTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @TempDir Path tempDir;
    private ServerSocketChannel serverChannel;
    private String socketPath;

    @BeforeEach
    void startMockServer() throws Exception {
        socketPath = tempDir.resolve("signal-test.sock").toString();
        var addr = UnixDomainSocketAddress.of(socketPath);
        serverChannel = ServerSocketChannel.open(StandardProtocolFamily.UNIX);
        serverChannel.bind(addr);
    }

    @AfterEach
    void stopMockServer() throws Exception {
        if (serverChannel != null) serverChannel.close();
    }

    @Test
    void sendRequest_receives_response() throws Exception {
        // Start mock echo server in background
        Thread.startVirtualThread(() -> {
            try {
                var client = serverChannel.accept();
                var reader = new BufferedReader(new InputStreamReader(
                    java.nio.channels.Channels.newInputStream(client), StandardCharsets.UTF_8));
                var writer = new OutputStreamWriter(
                    java.nio.channels.Channels.newOutputStream(client), StandardCharsets.UTF_8);

                var line = reader.readLine();
                var req = MAPPER.readTree(line);
                var resp = MAPPER.createObjectNode();
                resp.put("jsonrpc", "2.0");
                resp.set("id", req.get("id"));
                resp.putObject("result").put("version", "0.14.10");
                writer.write(resp.toString() + "\n");
                writer.flush();
            } catch (Exception e) { /* test cleanup handles */ }
        });

        var transport = new SignalTcpTransport(socketPath);
        try {
            var params = MAPPER.createObjectNode();
            var result = transport.sendRequest("version", params)
                                   .get(5, TimeUnit.SECONDS);

            assertThat(result).isNotNull();
            assertThat(result.path("version").asText()).isEqualTo("0.14.10");
        } finally {
            transport.close();
        }
    }

    @Test
    void notification_dispatched_to_listener() throws Exception {
        var received = new java.util.concurrent.LinkedBlockingQueue<JsonNode>();

        Thread.startVirtualThread(() -> {
            try {
                var client = serverChannel.accept();
                var writer = new OutputStreamWriter(
                    java.nio.channels.Channels.newOutputStream(client), StandardCharsets.UTF_8);
                Thread.sleep(100);
                // Send a notification (no id field)
                var notif = MAPPER.createObjectNode();
                notif.put("jsonrpc", "2.0");
                notif.put("method", "receive");
                notif.putObject("params").putObject("envelope")
                     .put("source", "+441234567890");
                writer.write(notif.toString() + "\n");
                writer.flush();
            } catch (Exception e) { /* test cleanup handles */ }
        });

        var transport = new SignalTcpTransport(socketPath);
        transport.addNotificationListener(received::add);
        try {
            // Trigger connection by sending a no-op
            transport.connect();
            var notification = received.poll(5, TimeUnit.SECONDS);

            assertThat(notification).isNotNull();
            assertThat(notification.path("params").path("envelope")
                                    .path("source").asText()).isEqualTo("+441234567890");
        } finally {
            transport.close();
        }
    }

    @Test
    void disconnect_completes_pending_futures_exceptionally() throws Exception {
        // Server accepts but never responds
        Thread.startVirtualThread(() -> {
            try {
                var client = serverChannel.accept();
                var reader = new BufferedReader(new InputStreamReader(
                    java.nio.channels.Channels.newInputStream(client), StandardCharsets.UTF_8));
                reader.readLine(); // read request but don't respond
                client.close(); // disconnect
            } catch (Exception e) { /* expected */ }
        });

        var transport = new SignalTcpTransport(socketPath);
        try {
            var future = transport.sendRequest("version", MAPPER.createObjectNode());
            assertThat(future).failsWithin(5, TimeUnit.SECONDS);
        } finally {
            transport.close();
        }
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl signal-cli -Dtest=SignalTcpTransportTest -q`
Expected: FAIL — `SignalTcpTransport` class does not exist

- [ ] **Step 3: Implement SignalTcpTransport**

```java
package io.casehub.connectors.signal.cli;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.*;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.channels.Channels;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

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
    private volatile Thread readerThread;

    public SignalTcpTransport(String socketPath) {
        this.socketPath = socketPath;
    }

    public void connect() throws IOException {
        if (channel != null && channel.isOpen()) return;
        var addr = UnixDomainSocketAddress.of(socketPath);
        channel = SocketChannel.open(StandardProtocolFamily.UNIX);
        channel.connect(addr);
        writer = new OutputStreamWriter(Channels.newOutputStream(channel), StandardCharsets.UTF_8);
        startReader();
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
        readerThread = Thread.startVirtualThread(() -> {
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
```

- [ ] **Step 4: Run tests to verify they pass**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl signal-cli -Dtest=SignalTcpTransportTest -q`
Expected: PASS (all 3 tests)

- [ ] **Step 5: Commit**

```bash
git add signal-cli/src/main/java/io/casehub/connectors/signal/cli/SignalTcpTransport.java
git add signal-cli/src/test/java/io/casehub/connectors/signal/cli/SignalTcpTransportTest.java
git commit -m "feat: add SignalTcpTransport — Unix socket JSON-RPC transport

Persistent connection with newline-delimited JSON framing,
request/response correlation, and notification dispatch.

Refs #412"
```

### Task 3: SignalClient — rewrite from HTTP to transport

Rewrite `SignalClient` to use `SignalTcpTransport` instead of HTTP. Add listener API for inbound messages. Rewrite `downloadAttachment()` to filesystem read.

**Files:**
- Modify: `signal-cli/src/main/java/io/casehub/connectors/signal/cli/SignalClient.java`
- Modify: `signal-cli/src/test/java/io/casehub/connectors/signal/cli/SignalClientTest.java`

**Interfaces:**
- Consumes: `SignalTcpTransport` (Task 2), `SignalMessageParser` (Task 1)
- Produces: `SignalClient(SignalTcpTransport, String configDir)`, `addMessageListener(Consumer<SignalMessage>)`, `removeMessageListener(Consumer<SignalMessage>)` (used by Task 6: SignalInboundConnector)

- [ ] **Step 1: Read existing SignalClient and SignalClientTest**

Read `signal-cli/src/main/java/io/casehub/connectors/signal/cli/SignalClient.java` and the test file to understand the exact API surface and test patterns.

- [ ] **Step 2: Write failing test for transport-based client**

Update `SignalClientTest` to construct `SignalClient` with a mock `SignalTcpTransport` instead of an HTTP URL. Test `health()`, `send()`, and the listener API.

The test should create a `SignalTcpTransport` connected to a local mock server socket (same pattern as Task 2 tests), then verify `SignalClient` methods work through it.

- [ ] **Step 3: Rewrite SignalClient constructor and jsonRpc()**

Change constructor from `SignalClient(String apiUrl)` to `SignalClient(SignalTcpTransport transport, String configDir)`.

Rewrite `jsonRpc()` (lines 247–275):
```java
private JsonNode jsonRpc(String method, ObjectNode params) throws Exception {
    var result = transport.sendRequest(method, params)
                          .get(TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
    return result;
}
```

Delete `rpcUrl` field (line 27), `idSeq` field (line 28 — now in transport).

Add `configDir` field for attachment resolution.

- [ ] **Step 4: Rewrite downloadAttachment()**

Change from HTTP GET (lines 230–245) to filesystem read:
```java
public byte[] downloadAttachment(String attachmentId) {
    try {
        var path = Path.of(configDir, "data", "attachments", attachmentId);
        if (Files.exists(path)) return Files.readAllBytes(path);
        // Fallback: scan for files matching ID prefix
        var dir = Path.of(configDir, "data", "attachments");
        if (Files.isDirectory(dir)) {
            try (var stream = Files.list(dir)) {
                var match = stream.filter(p -> p.getFileName().toString().startsWith(attachmentId))
                                   .findFirst();
                if (match.isPresent()) return Files.readAllBytes(match.get());
            }
        }
        return null;
    } catch (Exception e) {
        LOG.log(Level.WARNING, "signal-cli downloadAttachment error", e);
        return null;
    }
}
```

- [ ] **Step 5: Add message listener API**

```java
private final List<Consumer<SignalMessage>> messageListeners = new CopyOnWriteArrayList<>();

public void addMessageListener(Consumer<SignalMessage> listener) {
    messageListeners.add(listener);
}

public void removeMessageListener(Consumer<SignalMessage> listener) {
    messageListeners.remove(listener);
}
```

In the constructor, register a notification listener on the transport:
```java
transport.addNotificationListener(notification -> {
    var envelope = notification.path("params").path("envelope");
    if (!envelope.isMissingNode()) {
        var msg = SignalMessageParser.parse(envelope);
        if (msg != null) {
            for (var listener : messageListeners) {
                try { listener.accept(msg); }
                catch (Exception e) { LOG.log(Level.WARNING, "listener error", e); }
            }
        }
    }
});
```

- [ ] **Step 6: Run all signal-cli tests**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl signal-cli -q`
Expected: PASS

- [ ] **Step 7: Commit**

```bash
git add signal-cli/src/main/java/io/casehub/connectors/signal/cli/SignalClient.java
git add signal-cli/src/test/java/io/casehub/connectors/signal/cli/SignalClientTest.java
git commit -m "feat: rewrite SignalClient from HTTP to SignalTcpTransport

Constructor takes (SignalTcpTransport, configDir) instead of apiUrl.
jsonRpc() uses transport.sendRequest() instead of HttpHelper.
downloadAttachment() reads from filesystem instead of REST endpoint.
Added listener API for inbound message notifications.

Refs #412"
```

---

## Batch 2: Health Check Infrastructure

After this batch: `HealthDeclaration` supports JSON-RPC health checks, and `ConnectorLifecycleOperations` dispatches to them. Any connector can declare `type: json-rpc` health checks.

### Task 4: HealthDeclaration extension + ConnectivityChecker.checkJsonRpc()

Extend the health check infrastructure to support JSON-RPC over Unix socket.

**Files:**
- Modify: `connectors-api/src/main/java/io/casehub/connectors/lifecycle/ConnectorManifest.java:76-78` — extend `HealthDeclaration` record
- Modify: `connectors-api/src/main/java/io/casehub/connectors/ConnectivityChecker.java` — add `checkJsonRpc()` method
- Modify: `graphql/src/main/java/io/casehub/connectors/graphql/ConnectorLifecycleOperations.java:380-409` — update dispatch
- Modify: `graphql/src/test/java/io/casehub/connectors/graphql/ConnectorLifecycleOperationsTest.java` — update HealthDeclaration constructors
- Test: `connectors-api/src/test/java/io/casehub/connectors/ConnectivityCheckerJsonRpcTest.java`

**Interfaces:**
- Consumes: existing `HealthDeclaration`, `ConnectivityChecker`, `ConnectivityResult`
- Produces: `HealthDeclaration(endpoint, type, socket, method, interval)`, `ConnectivityChecker.checkJsonRpc(socketPath, method)` (used by Task 6: manifest wiring)

- [ ] **Step 1: Write failing test for checkJsonRpc()**

```java
package io.casehub.connectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.channels.ServerSocketChannel;
import java.io.*;
import java.nio.channels.Channels;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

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
                    reader.readLine(); // consume request
                    writer.write("{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":{\"version\":\"0.14.10\"}}\n");
                    writer.flush();
                } catch (Exception e) { /* test cleanup */ }
            });

            var result = ConnectivityChecker.checkJsonRpc(sockPath, "version");

            assertThat(result.status()).isEqualTo("connected");
        }
    }

    @Test
    void checkJsonRpc_returns_unreachable_when_no_server() {
        var result = ConnectivityChecker.checkJsonRpc("/tmp/nonexistent.sock", "version");

        assertThat(result.status()).isEqualTo("unreachable");
        assertThat(result.retryable()).isTrue();
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl connectors-api -Dtest=ConnectivityCheckerJsonRpcTest -q`
Expected: FAIL — `checkJsonRpc` method does not exist

- [ ] **Step 3: Extend HealthDeclaration record**

Read the current record at `ConnectorManifest.java:76-78`, then extend:

```java
public record HealthDeclaration(String endpoint, String type, String socket, String method, String interval) {
    public HealthDeclaration(String endpoint, String interval) {
        this(endpoint, null, null, null, interval);
    }
}
```

The two-arg constructor preserves backward compatibility for existing call sites.

- [ ] **Step 4: Implement ConnectivityChecker.checkJsonRpc()**

Add to `ConnectivityChecker`:
```java
public static ConnectivityResult checkJsonRpc(String socketPath, String method) {
    try {
        var addr = UnixDomainSocketAddress.of(socketPath);
        try (var channel = SocketChannel.open(StandardProtocolFamily.UNIX)) {
            channel.connect(addr);
            var out = new OutputStreamWriter(Channels.newOutputStream(channel), StandardCharsets.UTF_8);
            var in = new BufferedReader(new InputStreamReader(
                Channels.newInputStream(channel), StandardCharsets.UTF_8));

            var request = "{\"jsonrpc\":\"2.0\",\"method\":\"" + method + "\",\"id\":1}\n";
            out.write(request);
            out.flush();

            channel.socket().setSoTimeout(10_000);
            var line = in.readLine();
            if (line == null) {
                return new ConnectivityResult(socketPath, "error", "No response from daemon", true);
            }
            var resp = new com.fasterxml.jackson.databind.ObjectMapper().readTree(line);
            if (resp.has("error")) {
                return new ConnectivityResult(socketPath, "error",
                    "JSON-RPC error: " + resp.path("error").path("message").asText(), true);
            }
            return new ConnectivityResult(socketPath, "connected",
                "Connected to " + socketPath, false);
        }
    } catch (java.net.ConnectException | java.nio.file.NoSuchFileException e) {
        return new ConnectivityResult(socketPath, "unreachable",
            "Service not reachable at " + socketPath, true);
    } catch (java.net.SocketTimeoutException e) {
        return new ConnectivityResult(socketPath, "timeout",
            "Service timed out at " + socketPath, true);
    } catch (Exception e) {
        return new ConnectivityResult(socketPath, "unreachable",
            "Service not reachable at " + socketPath + ": " + e.getMessage(), true);
    }
}
```

- [ ] **Step 5: Update ConnectorLifecycleOperations health dispatch**

At lines 380–409, update the health check block to dispatch based on `type`:

```java
if (decl.health() != null) {
    boolean credsSatisfied = missingFields.isEmpty();
    String connectivityStatus;
    if (!credsSatisfied || goals.stream().anyMatch(g -> "blocked".equals(g.status()))) {
        connectivityStatus = "pending";
        connectivitySatisfied = false;
    } else if ("json-rpc".equals(decl.health().type())) {
        var resolvedSocket = resolveConfigValue(decl.health().socket(), resolvedFields, configLookup);
        cachedConnectivityResult = ConnectivityChecker.checkJsonRpc(resolvedSocket, decl.health().method());
        connectivityStatus = "connected".equals(cachedConnectivityResult.status()) ? "satisfied" : "active";
        if (!"satisfied".equals(connectivityStatus)) connectivitySatisfied = false;
    } else {
        // existing HTTP check logic
        ...
    }
}
```

- [ ] **Step 6: Fix HealthDeclaration constructor calls in tests**

Search for `new HealthDeclaration(` or `HealthDeclaration(` two-arg calls in test files and verify they compile with the new record shape (the two-arg constructor should handle this, but verify).

- [ ] **Step 7: Run full test suite for affected modules**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl connectors-api,graphql -q`
Expected: PASS

- [ ] **Step 8: Commit**

```bash
git add connectors-api/src/main/java/io/casehub/connectors/lifecycle/ConnectorManifest.java
git add connectors-api/src/main/java/io/casehub/connectors/ConnectivityChecker.java
git add connectors-api/src/test/java/io/casehub/connectors/ConnectivityCheckerJsonRpcTest.java
git add graphql/src/main/java/io/casehub/connectors/graphql/ConnectorLifecycleOperations.java
git commit -m "feat: HealthDeclaration JSON-RPC type + ConnectivityChecker socket support

HealthDeclaration extended with type/socket/method fields (backward-
compatible two-arg constructor preserved). ConnectivityChecker.checkJsonRpc()
opens one-shot Unix socket for health probes. ConnectorLifecycleOperations
dispatches to JSON-RPC check when type=json-rpc.

Refs #412"
```

---

## Batch 3: Platform Wiring

After this batch: Signal connector fully wired to Unix socket transport, manifest simplified, old code deleted.

### Task 5: Manifest + platform + connector migration

Update the manifest, rewire `SignalChatPlatform` and `SignalInboundConnector`, move `SignalConnector` from core to chat-signal, delete `SignalWebSocket`.

**Files:**
- Modify: `chat-signal/src/main/resources/META-INF/connector-manifest.yaml`
- Modify: `chat-signal/src/main/java/io/casehub/connectors/chat/signal/SignalChatPlatform.java`
- Modify: `chat-signal/src/main/java/io/casehub/connectors/chat/signal/SignalInboundConnector.java`
- Create: `chat-signal/src/main/java/io/casehub/connectors/chat/signal/SignalConnector.java`
- Delete: `core/src/main/java/io/casehub/connectors/signal/SignalConnector.java` (use `ide_refactor_safe_delete`)
- Delete: `core/src/test/java/io/casehub/connectors/signal/SignalConnectorTest.java`
- Delete: `signal-cli/src/main/java/io/casehub/connectors/signal/cli/SignalWebSocket.java` (use `ide_refactor_safe_delete`)
- Delete: `signal-cli/src/test/java/io/casehub/connectors/signal/cli/SignalWebSocketTest.java`
- Modify: `chat-signal/src/test/java/io/casehub/connectors/chat/signal/SignalChatPlatformTest.java`
- Modify: `chat-signal/src/test/java/io/casehub/connectors/chat/signal/SignalInboundConnectorTest.java`

**Interfaces:**
- Consumes: `SignalTcpTransport` (Task 2), `SignalClient` with listener API (Task 3), `HealthDeclaration` with type field (Task 4)
- Produces: working Signal connector with Unix socket transport

- [ ] **Step 1: Update connector-manifest.yaml**

Replace the manifest with the spec version: remove `api-url` field, add `SignalTcpTransport` to produces, update health to `type: json-rpc`, add `SignalConnector` to produces. See spec lines 140–188 for exact YAML.

- [ ] **Step 2: Update SignalChatPlatform constructor**

Remove `apiUrl` parameter (line 65). Change constructor from `(SignalClient, String, String)` to `(SignalClient, String)`. Update `init()` (line 78): change `apiUrl.isBlank() || number.isBlank()` to `number.isBlank()`.

- [ ] **Step 3: Update SignalInboundConnector**

Remove `apiUrl` parameter (line 33). Change constructor from `(SignalClient, String, String)` to `(SignalClient, String)`. Replace `SignalWebSocket` usage in `start()` (lines 51–59) with `client.addMessageListener()`. Replace `webSocket.disconnect()` in `stop()` (lines 63–69) with `client.removeMessageListener()`.

```java
private Consumer<SignalMessage> messageHandler;

@Override
public void start() {
    if (number.isBlank()) return;
    messageHandler = this::handleMessage;
    client.addMessageListener(messageHandler);
}

@Override
public void stop() {
    if (messageHandler != null) {
        client.removeMessageListener(messageHandler);
        messageHandler = null;
    }
}
```

- [ ] **Step 4: Create SignalConnector in chat-signal**

```java
package io.casehub.connectors.chat.signal;

import io.casehub.connectors.Connector;
import io.casehub.connectors.ConnectorMessage;
import io.casehub.connectors.signal.cli.SignalClient;
import java.util.List;

public class SignalConnector implements Connector {
    private final SignalClient client;
    private final String number;

    public SignalConnector(SignalClient client, String number) {
        this.client = client;
        this.number = number;
    }

    @Override public String id() { return "signal"; }

    @Override public boolean send(ConnectorMessage message) {
        if (number == null || number.isBlank()) return false;
        return client.send(number, message.destination(),
            message.text(), List.of()).ok();
    }
}
```

- [ ] **Step 5: Delete old files**

Use `ide_refactor_safe_delete` for:
- `core/src/main/java/io/casehub/connectors/signal/SignalConnector.java`
- `signal-cli/src/main/java/io/casehub/connectors/signal/cli/SignalWebSocket.java`

Delete test files:
- `core/src/test/java/io/casehub/connectors/signal/SignalConnectorTest.java`
- `signal-cli/src/test/java/io/casehub/connectors/signal/cli/SignalWebSocketTest.java`

- [ ] **Step 6: Update tests**

Update `SignalChatPlatformTest` and `SignalInboundConnectorTest` to match new constructors (remove apiUrl parameter). Write a new test for `SignalConnector` in `chat-signal/src/test/`.

- [ ] **Step 7: Run full test suite**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl signal-cli,chat-signal,core -q`
Expected: PASS

- [ ] **Step 8: Commit**

```bash
git add chat-signal/ signal-cli/ core/
git commit -m "feat: wire Signal to Unix socket transport, migrate SignalConnector

Manifest simplified to phone-number-only. SignalChatPlatform and
SignalInboundConnector rewired to SignalClient listener API.
SignalConnector moved from core to chat-signal as manifest-produced bean.
SignalWebSocket deleted — notifications via transport connection.

Refs #412"
```

---

## Batch 4: Goal YAML + Documentation

After this batch: goal YAMLs reference socket transport, docs updated.

### Task 6: Goal YAML updates + ARC42STORIES.MD

Update goal YAML files for socket transport and fix incorrect Linux install command. Update architecture docs.

**Files:**
- Modify: `chat-signal/src/main/resources/META-INF/desiredstate/goals/signal-cli-installed.yaml`
- Modify: `chat-signal/src/main/resources/META-INF/desiredstate/goals/signal-cli-running.yaml`
- Modify: `chat-signal/src/main/resources/META-INF/desiredstate/goals/signal-registered.yaml`
- Modify: `ARC42STORIES.MD` — add Signal Unix socket JSON-RPC to external interfaces

**Interfaces:**
- Consumes: shared config properties from spec (socket-path, config-dir)
- Produces: updated goal YAMLs referencing socket transport

- [ ] **Step 1: Update signal-cli-installed.yaml**

Fix the incorrect `apt install signal-cli` command. Replace with `manual:` instruction for Linux. See spec lines 200–215 for exact YAML.

- [ ] **Step 2: Update signal-cli-running.yaml**

Change from HTTP health check to socket JSON-RPC. Change achieve from `--tcp` to `--socket`. See spec lines 217–228 for exact YAML.

- [ ] **Step 3: Update signal-registered.yaml**

Change `json-rpc` steps from `url:` to `socket:` parameter. See spec lines 230–237 for exact YAML.

Note: the `socket:` parameter in goal YAML requires a desiredstate change (json-rpc step type extended with socket support). If this hasn't landed yet, use `url:` with a TODO comment referencing the desiredstate issue.

- [ ] **Step 4: Update ARC42STORIES.MD**

Add Signal to the External Interfaces table (§3):

| System | Direction | Protocol | Auth |
|---|---|---|---|
| Signal (via signal-cli) | Outbound + ChatPlatform + Inbound | Unix socket JSON-RPC (newline-delimited) | Phone number + SMS verification |

- [ ] **Step 5: Run build-time goal graph validation**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl mcp-server-connectors -Dtest=GoalGraphSetupStatusIntegrationTest -q`
Expected: PASS (goal graph is valid)

- [ ] **Step 6: Commit**

```bash
git add chat-signal/src/main/resources/META-INF/desiredstate/goals/
git add ARC42STORIES.MD
git commit -m "feat: update goal YAMLs for Unix socket transport, fix Linux install

signal-cli-running uses --socket instead of --tcp.
signal-cli-installed fixes incorrect apt command with manual instruction.
signal-registered uses socket parameter for JSON-RPC steps.
ARC42STORIES.MD updated with Unix socket JSON-RPC protocol.

Refs #412"
```

---

## References

- [2026-12-07-signal-zero-config-design.md](../specs/issue-412-signal-zero-config/2026-12-07-signal-zero-config-design.md) — design spec
- [decisions.md](../specs/issue-412-signal-zero-config/decisions.md) — 10 decisions (D1–D10)
- `signal-cli/src/main/java/io/casehub/connectors/signal/cli/SignalClient.java` — HTTP transport (rewrite target)
- `signal-cli/src/main/java/io/casehub/connectors/signal/cli/SignalWebSocket.java:89-133` — parseEvent() extraction source
- `connectors-api/src/main/java/io/casehub/connectors/lifecycle/ConnectorManifest.java:76-78` — HealthDeclaration record
- `connectors-api/src/main/java/io/casehub/connectors/ConnectivityChecker.java:23-59` — HTTP check (extend)
- `graphql/src/main/java/io/casehub/connectors/graphql/ConnectorLifecycleOperations.java:380-409` — health dispatch
- `core/src/main/java/io/casehub/connectors/signal/SignalConnector.java` — migration source
- GitHub #412, #390, #391
