package io.casehub.connectors.email.jmap;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.Optional;
import javax.net.ssl.SSLSession;

class StubHttpResponse implements HttpResponse<String> {

    private final int status;
    private final String body;

    StubHttpResponse(int status, String body) {
        this.status = status;
        this.body = body;
    }

    @Override public int statusCode() { return status; }
    @Override public String body() { return body; }
    @Override public HttpRequest request() { return null; }
    @Override public Optional<HttpResponse<String>> previousResponse() { return Optional.empty(); }
    @Override public HttpHeaders headers() { return HttpHeaders.of(Map.of(), (a, b) -> true); }
    @Override public URI uri() { return URI.create("http://stub"); }
    @Override public HttpClient.Version version() { return HttpClient.Version.HTTP_1_1; }
    @Override public Optional<SSLSession> sslSession() { return Optional.empty(); }
}
