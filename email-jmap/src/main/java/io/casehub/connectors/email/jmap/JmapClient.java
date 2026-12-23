package io.casehub.connectors.email.jmap;

import io.casehub.connectors.ProviderErrorMapping;
import io.casehub.connectors.http.HttpHelper;

import jakarta.json.Json;
import jakarta.json.JsonArray;
import java.io.StringReader;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Base64;
import java.util.List;
import java.util.function.Function;

class JmapClient {

    private final String baseUrl;
    private final Function<HttpRequest, HttpResponse<String>> httpSender;

    JmapClient(String baseUrl) {
        this(baseUrl, null);
    }

    JmapClient(String baseUrl, Function<HttpRequest, HttpResponse<String>> httpSender) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.httpSender = httpSender;
    }

    JmapSession discoverSession(String username, String password) {
        var request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/.well-known/jmap"))
                .header("Authorization", basicAuth(username, password))
                .GET().build();

        var response = send(request);
        checkStatus(response);

        try (var reader = Json.createReader(new StringReader(response.body()))) {
            var json = reader.readObject();
            var apiUrl = json.getString("apiUrl");
            var downloadUrl = json.getString("downloadUrl");
            var primaryAccounts = json.getJsonObject("primaryAccounts");
            var accountId = primaryAccounts.getString("urn:ietf:params:jmap:mail");
            return new JmapSession(apiUrl, downloadUrl, accountId);
        }
    }

    List<JsonArray> execute(JmapSession session, String username, String password,
                            List<JsonArray> methodCalls) {
        var body = Json.createObjectBuilder()
                .add("using", Json.createArrayBuilder()
                        .add("urn:ietf:params:jmap:core")
                        .add("urn:ietf:params:jmap:mail"))
                .add("methodCalls", Json.createArrayBuilder(methodCalls))
                .build();

        var request = HttpRequest.newBuilder()
                .uri(URI.create(session.apiUrl()))
                .header("Authorization", basicAuth(username, password))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build();

        var response = send(request);
        checkStatus(response);

        try (var reader = Json.createReader(new StringReader(response.body()))) {
            var json = reader.readObject();
            return json.getJsonArray("methodResponses").stream()
                    .map(v -> v.asJsonArray()).toList();
        }
    }

    byte[] downloadBlob(JmapSession session, String username, String password,
                         String blobId, String name, String type) {
        var url = session.downloadUrl()
                .replace("{accountId}", session.accountId())
                .replace("{blobId}", blobId)
                .replace("{name}", name)
                .replace("{type}", type != null ? type : "application/octet-stream");

        var request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Authorization", basicAuth(username, password))
                .GET().build();

        if (httpSender != null) {
            return send(request).body().getBytes();
        }
        try {
            return HttpHelper.CLIENT.send(request, HttpResponse.BodyHandlers.ofByteArray()).body();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private HttpResponse<String> send(HttpRequest request) {
        try {
            if (httpSender != null) {
                return httpSender.apply(request);
            }
            return HttpHelper.CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private void checkStatus(HttpResponse<String> response) {
        if (response.statusCode() >= 400) {
            throw ProviderErrorMapping.mapStatusCode(
                    response.statusCode(), response.body(), "jmap", null);
        }
    }

    private static String basicAuth(String username, String password) {
        return "Basic " + Base64.getEncoder().encodeToString(
                (username + ":" + password).getBytes());
    }
}
