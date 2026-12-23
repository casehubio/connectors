package io.casehub.connectors.email.jmap;

import io.casehub.connectors.ProviderAuthException;
import jakarta.json.Json;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

class JmapClientTest {

    static final String SESSION_JSON = """
            {"apiUrl":"http://localhost/api",
             "downloadUrl":"http://localhost/download/{accountId}/{blobId}/{name}",
             "accounts":{"acc-1":{"name":"test","isPersonal":true}},
             "primaryAccounts":{"urn:ietf:params:jmap:mail":"acc-1"}}""";

    @Test
    void discoverSession_parsesWellKnownResponse() {
        var client = new JmapClient("http://localhost",
                request -> new StubHttpResponse(200, SESSION_JSON));

        var session = client.discoverSession("user", "pass");

        assertThat(session.apiUrl()).isEqualTo("http://localhost/api");
        assertThat(session.downloadUrl()).isEqualTo("http://localhost/download/{accountId}/{blobId}/{name}");
        assertThat(session.accountId()).isEqualTo("acc-1");
    }

    @Test
    void discoverSession_throwsOnAuth401() {
        var client = new JmapClient("http://localhost",
                request -> new StubHttpResponse(401, "Unauthorized"));

        assertThatThrownBy(() -> client.discoverSession("user", "bad"))
                .isInstanceOf(ProviderAuthException.class);
    }

    @Test
    void execute_sendsMethodCallsAndReturnsResponses() {
        var client = new JmapClient("http://localhost", request -> {
            if (request.uri().toString().contains(".well-known")) {
                return new StubHttpResponse(200, SESSION_JSON);
            }
            return new StubHttpResponse(200, """
                    {"methodResponses":[
                        ["Mailbox/get",{"accountId":"acc-1","list":[
                            {"id":"mb-1","name":"Inbox","unreadEmails":5}
                        ],"state":"s1"},"0"]
                    ]}""");
        });

        var session = client.discoverSession("user", "pass");
        var call = Json.createArrayBuilder()
                .add("Mailbox/get")
                .add(Json.createObjectBuilder().add("accountId", session.accountId()))
                .add("0").build();

        var results = client.execute(session, "user", "pass", List.of(call));

        assertThat(results).hasSize(1);
        assertThat(results.get(0).getString(0)).isEqualTo("Mailbox/get");
    }

    @Test
    void execute_throwsOnAuth401() {
        var client = new JmapClient("http://localhost", request -> {
            if (request.uri().toString().contains(".well-known")) {
                return new StubHttpResponse(200, SESSION_JSON);
            }
            return new StubHttpResponse(401, "Unauthorized");
        });

        var session = client.discoverSession("user", "pass");
        var call = Json.createArrayBuilder()
                .add("Mailbox/get")
                .add(Json.createObjectBuilder())
                .add("0").build();

        assertThatThrownBy(() -> client.execute(session, "user", "pass", List.of(call)))
                .isInstanceOf(ProviderAuthException.class);
    }

    @Test
    void trailingSlashOnBaseUrlIsStripped() {
        var client = new JmapClient("http://localhost/",
                request -> {
                    assertThat(request.uri().toString()).doesNotContain("//.");
                    return new StubHttpResponse(200, SESSION_JSON);
                });

        client.discoverSession("user", "pass");
    }
}
