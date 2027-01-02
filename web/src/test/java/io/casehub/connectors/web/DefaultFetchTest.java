package io.casehub.connectors.web;

import com.sun.net.httpserver.HttpServer;
import io.casehub.connectors.web.model.BinaryFetchResult;
import io.casehub.connectors.web.model.FetchOptions;
import io.casehub.connectors.web.model.FetchResult;
import io.casehub.connectors.web.spi.WebPlatform;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.CookieManager;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DefaultFetchTest {

    static HttpServer server;
    static int port;
    static WebPlatform.Fetch fetch;

    @BeforeAll
    static void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(0), 0);
        port = server.getAddress().getPort();

        server.createContext("/binary", exchange -> {
            byte[] body = new byte[]{0x00, 0x01, 0x02, (byte) 0xFF, (byte) 0xFE};
            exchange.getResponseHeaders().set("Content-Type", "application/octet-stream");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        });

        server.createContext("/html", exchange -> {
            byte[] body = "<html><body>hello</body></html>".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        });

        server.createContext("/png", exchange -> {
            byte[] pngHeader = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
            exchange.getResponseHeaders().set("Content-Type", "image/png");
            exchange.getResponseHeaders().set("X-Custom", "test-value");
            exchange.sendResponseHeaders(200, pngHeader.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(pngHeader);
            }
        });

        server.createContext("/echo-cookies", exchange -> {
            String cookieHeader = exchange.getRequestHeaders().getFirst("Cookie");
            byte[] body = (cookieHeader != null ? cookieHeader : "none").getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/plain");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        });

        server.createContext("/echo-headers", exchange -> {
            String custom = exchange.getRequestHeaders().getFirst("X-Api-Key");
            byte[] body = (custom != null ? custom : "missing").getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/plain");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        });

        server.createContext("/redirect", exchange -> {
            exchange.getResponseHeaders().set("Location", "http://localhost:" + port + "/html");
            exchange.sendResponseHeaders(302, -1);
        });

        server.createContext("/not-found", exchange -> {
            byte[] body = "not found".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(404, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        });

        server.createContext("/large-binary", exchange -> {
            byte[] body = new byte[10_000];
            for (int i = 0; i < body.length; i++) {
                body[i] = (byte) (i % 256);
            }
            exchange.getResponseHeaders().set("Content-Type", "video/mp4");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        });

        server.start();

        fetch = new DefaultWebPlatform(null,
                new io.casehub.connectors.intervention.InterventionQueue(Duration.ofMinutes(5)),
                java.util.List.of()).fetch();
    }

    @AfterAll
    static void stopServer() {
        if (server != null) server.stop(0);
    }

    @Test
    void fetchBinaryReturnsByteContent() {
        BinaryFetchResult result = fetch.fetchBinary("http://localhost:" + port + "/binary");

        assertThat(result.body()).containsExactly(0x00, 0x01, 0x02, (byte) 0xFF, (byte) 0xFE);
    }

    @Test
    void fetchBinaryReturnsStatusCode() {
        BinaryFetchResult result = fetch.fetchBinary("http://localhost:" + port + "/binary");

        assertThat(result.statusCode()).isEqualTo(200);
    }

    @Test
    void fetchBinaryReturnsContentType() {
        BinaryFetchResult result = fetch.fetchBinary("http://localhost:" + port + "/png");

        assertThat(result.contentType()).isEqualTo("image/png");
    }

    @Test
    void fetchBinaryReturnsResponseHeaders() {
        BinaryFetchResult result = fetch.fetchBinary("http://localhost:" + port + "/png");

        assertThat(result.headers()).containsKey("x-custom");
        assertThat(result.headers().get("x-custom")).contains("test-value");
    }

    @Test
    void fetchBinaryReturnsNotFoundStatus() {
        BinaryFetchResult result = fetch.fetchBinary("http://localhost:" + port + "/not-found");

        assertThat(result.statusCode()).isEqualTo(404);
        assertThat(result.body()).isNotNull();
    }

    @Test
    void fetchBinaryFollowsRedirects() {
        BinaryFetchResult result = fetch.fetchBinary("http://localhost:" + port + "/redirect");

        assertThat(result.statusCode()).isEqualTo(200);
        assertThat(new String(result.body(), StandardCharsets.UTF_8)).contains("hello");
    }

    @Test
    void fetchBinaryWithCustomHeaders() {
        FetchOptions options = FetchOptions.withHeaders(Map.of("X-Api-Key", "secret-123"));

        BinaryFetchResult result = fetch.fetchBinary("http://localhost:" + port + "/echo-headers", options);

        assertThat(new String(result.body(), StandardCharsets.UTF_8)).isEqualTo("secret-123");
    }

    @Test
    void fetchBinaryWithCookies() {
        FetchOptions options = FetchOptions.withCookies(Map.of("session", "abc123"));

        BinaryFetchResult result = fetch.fetchBinary("http://localhost:" + port + "/echo-cookies", options);

        assertThat(new String(result.body(), StandardCharsets.UTF_8)).contains("session=abc123");
    }

    @Test
    void fetchBinaryReturnsEmptyOnConnectionError() {
        BinaryFetchResult result = fetch.fetchBinary("http://localhost:1/nonexistent");

        assertThat(result.statusCode()).isEqualTo(0);
        assertThat(result.body()).isEmpty();
    }

    @Test
    void fetchBinaryHandlesLargeBodies() {
        BinaryFetchResult result = fetch.fetchBinary("http://localhost:" + port + "/large-binary");

        assertThat(result.body()).hasSize(10_000);
        assertThat(result.contentType()).isEqualTo("video/mp4");
        for (int i = 0; i < result.body().length; i++) {
            assertThat(result.body()[i]).isEqualTo((byte) (i % 256));
        }
    }

    @Test
    void fetchTextStillWorksAfterRefactor() {
        FetchResult result = fetch.fetch("http://localhost:" + port + "/html");

        assertThat(result.statusCode()).isEqualTo(200);
        assertThat(result.html()).contains("hello");
        assertThat(result.contentType()).contains("text/html");
    }

    @Test
    void fetchTextWithCookiesStillWorks() {
        FetchOptions options = FetchOptions.withCookies(Map.of("token", "xyz"));

        FetchResult result = fetch.fetch("http://localhost:" + port + "/echo-cookies", options);

        assertThat(result.html()).contains("token=xyz");
    }

    @Test
    void fetchTextFollowsRedirects() {
        FetchResult result = fetch.fetch("http://localhost:" + port + "/redirect");

        assertThat(result.statusCode()).isEqualTo(200);
        assertThat(result.html()).contains("hello");
    }

    @Test
    void fetchBinaryDefaultOverloadDelegates() {
        BinaryFetchResult withNull = fetch.fetchBinary("http://localhost:" + port + "/binary", null);
        BinaryFetchResult withDefault = fetch.fetchBinary("http://localhost:" + port + "/binary");

        assertThat(withDefault.body()).isEqualTo(withNull.body());
        assertThat(withDefault.statusCode()).isEqualTo(withNull.statusCode());
    }

    @Test
    void sessionCookiesFlowThroughToFetchBinary() {
        var platform = new DefaultWebPlatform(null,
                new io.casehub.connectors.intervention.InterventionQueue(Duration.ofMinutes(5)),
                java.util.List.of());

        platform.sessionTransfer().transferSession(java.util.List.of(
                io.casehub.connectors.web.model.BrowserCookie.of(
                        "sid", "session-value", "localhost")));

        BinaryFetchResult result = platform.fetch()
                .fetchBinary("http://localhost:" + port + "/echo-cookies");

        assertThat(new String(result.body(), StandardCharsets.UTF_8)).contains("sid=session-value");
    }
}
