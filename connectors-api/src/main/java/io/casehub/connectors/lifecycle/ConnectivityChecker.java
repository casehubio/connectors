package io.casehub.connectors.lifecycle;

import io.casehub.connectors.http.HttpHelper;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.StandardProtocolFamily;
import java.net.URI;
import java.net.UnixDomainSocketAddress;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.channels.Channels;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ConnectivityChecker {

    private static final Pattern FIELD_PATTERN = Pattern.compile("\\{([a-zA-Z0-9_-]+)}");
    private static final Pattern CONFIG_PATTERN = Pattern.compile("\\$\\{([^:$}]+)(?::([^$}]*))?}");
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);

    public record ConnectivityResult(String endpoint, String status, String message, boolean retryable) {}

    public static ConnectivityResult check(String endpointTemplate, Map<String, String> fieldValues,
                                           Function<String, Optional<String>> configLookup) {
        String resolved = resolveConfigExpressions(interpolateFields(endpointTemplate, fieldValues), configLookup);

        if (resolved.contains("{") || resolved.contains("${")) {
            return new ConnectivityResult(resolved, "error",
                    "Health endpoint contains unresolved placeholders: " + resolved, false);
        }

        try {
            var request = HttpRequest.newBuilder()
                    .uri(URI.create(resolved))
                    .timeout(READ_TIMEOUT)
                    .GET()
                    .build();
            var response = HttpHelper.CLIENT.send(request, HttpResponse.BodyHandlers.discarding());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                return new ConnectivityResult(resolved, "connected",
                        "Connected to " + resolved, false);
            }
            return new ConnectivityResult(resolved, "error",
                    "Service returned HTTP " + response.statusCode(), true);
        } catch (java.net.ConnectException e) {
            return new ConnectivityResult(resolved, "unreachable",
                    "Service not reachable at " + resolved, true);
        } catch (java.net.http.HttpTimeoutException e) {
            return new ConnectivityResult(resolved, "timeout",
                    "Connection timed out for " + resolved, true);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new ConnectivityResult(resolved, "error",
                    "Health check interrupted", false);
        } catch (Exception e) {
            return new ConnectivityResult(resolved, "error",
                    e.getClass().getSimpleName() + ": " + e.getMessage(), true);
        }
    }

    private static final ObjectMapper JSON_MAPPER = new ObjectMapper();

    public static ConnectivityResult checkJsonRpc(String socketPath, String method) {
        try {
            var addr = UnixDomainSocketAddress.of(socketPath);
            try (var channel = SocketChannel.open(StandardProtocolFamily.UNIX)) {
                channel.connect(addr);
                var out = new OutputStreamWriter(Channels.newOutputStream(channel), StandardCharsets.UTF_8);
                var in = new BufferedReader(new InputStreamReader(
                        Channels.newInputStream(channel), StandardCharsets.UTF_8));

                var request = JSON_MAPPER.createObjectNode();
                request.put("jsonrpc", "2.0");
                request.put("method", method);
                request.put("id", 1);
                out.write(JSON_MAPPER.writeValueAsString(request) + "\n");
                out.flush();

                var readFuture = java.util.concurrent.CompletableFuture.supplyAsync(() -> {
                    try { return in.readLine(); } catch (Exception e) { return null; }
                });
                String line;
                try {
                    line = readFuture.get(READ_TIMEOUT.toMillis(), java.util.concurrent.TimeUnit.MILLISECONDS);
                } catch (java.util.concurrent.TimeoutException e) {
                    return new ConnectivityResult(socketPath, "timeout",
                            "Service timed out at " + socketPath, true);
                }
                if (line == null) {
                    return new ConnectivityResult(socketPath, "error", "No response from daemon", true);
                }
                var resp = JSON_MAPPER.readTree(line);
                if (resp.has("error") && !resp.get("error").isNull()) {
                    return new ConnectivityResult(socketPath, "error",
                            "JSON-RPC error: " + resp.path("error").path("message").asText(), true);
                }
                return new ConnectivityResult(socketPath, "connected",
                        "Connected to " + socketPath, false);
            }
        } catch (java.net.ConnectException | java.nio.file.NoSuchFileException e) {
            return new ConnectivityResult(socketPath, "unreachable",
                    "Service not reachable at " + socketPath, true);
        } catch (Exception e) {
            return new ConnectivityResult(socketPath, "unreachable",
                    "Service not reachable at " + socketPath + ": " + e.getMessage(), true);
        }
    }

    public static String interpolateFields(String template, Map<String, String> fieldValues) {
        Matcher m = FIELD_PATTERN.matcher(template);
        var sb = new StringBuilder();
        while (m.find()) {
            String fieldName = m.group(1);
            String replacement = fieldValues.getOrDefault(fieldName, m.group(0));
            m.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    public static String resolveConfigExpressions(String template, Function<String, Optional<String>> configLookup) {
        String result = template;
        for (int i = 0; i < 10; i++) {
            Matcher m = CONFIG_PATTERN.matcher(result);
            if (!m.find()) break;
            m.reset();
            var sb = new StringBuilder();
            while (m.find()) {
                String configKey = m.group(1);
                String defaultValue = m.group(2);
                String resolved = configLookup.apply(configKey)
                        .or(() -> java.util.Optional.ofNullable(System.getProperty(configKey)))
                        .orElse(defaultValue != null ? defaultValue : m.group(0));
                m.appendReplacement(sb, Matcher.quoteReplacement(resolved));
            }
            m.appendTail(sb);
            result = sb.toString();
        }
        return result;
    }
}
