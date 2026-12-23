package io.casehub.connectors.email.jmap;

import io.casehub.connectors.PageRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.*;

class JmapEmailPlatformTest {

    private JmapEmailPlatform platform;

    @BeforeEach
    void setUp() {
        Function<HttpRequest, HttpResponse<String>> sender = request -> {
            String uri = request.uri().toString();
            if (uri.contains(".well-known")) {
                return new StubHttpResponse(200, SESSION_JSON);
            }
            String body = extractBody(request);
            if (body.contains("Mailbox/get")) {
                return new StubHttpResponse(200, MAILBOX_RESPONSE);
            }
            if (body.contains("Email/get") && !body.contains("Email/query")) {
                return new StubHttpResponse(200, SINGLE_EMAIL_RESPONSE);
            }
            if (body.contains("Email/query")) {
                return new StubHttpResponse(200, EMAIL_QUERY_RESPONSE);
            }
            return new StubHttpResponse(200, """
                    {"methodResponses":[]}""");
        };
        var client = new JmapClient("http://localhost", sender);
        platform = new JmapEmailPlatform(client, "http://localhost", "user", "pass");
    }

    @Test
    void idReturnsJmap() {
        assertThat(platform.id()).isEqualTo("jmap");
    }

    @Test
    void listMailboxesReturnsMappedMailboxes() {
        var mailboxes = platform.emailOps("test-user").listMailboxes();
        assertThat(mailboxes).hasSize(2);
        assertThat(mailboxes.get(0).name()).isEqualTo("Inbox");
        assertThat(mailboxes.get(0).unreadCount()).isEqualTo(5);
        assertThat(mailboxes.get(1).name()).isEqualTo("Sent");
        assertThat(mailboxes.get(1).unreadCount()).isEqualTo(0);
    }

    @Test
    void listMessagesReturnsPage() {
        var page = platform.emailOps("test-user").listMessages("mb-1",
                Instant.parse("2026-12-01T00:00:00Z"),
                Instant.parse("2026-12-31T00:00:00Z"),
                PageRequest.first(10));
        assertThat(page.items()).hasSize(1);
        assertThat(page.items().get(0).from()).isEqualTo("alice@example.com");
        assertThat(page.items().get(0).subject()).isEqualTo("Hello");
        assertThat(page.items().get(0).mailboxId()).isEqualTo("mb-1");
    }

    @Test
    void getMessageReturnsFullMessage() {
        var msg = platform.emailOps("test-user").getMessage("mb-1", "e-1");
        assertThat(msg.id()).isEqualTo("e-1");
        assertThat(msg.from()).isEqualTo("alice@example.com");
        assertThat(msg.subject()).isEqualTo("Hello");
        assertThat(msg.bodyText()).isEqualTo("Hello body");
        assertThat(msg.to()).containsExactly("bob@example.com");
    }

    @Test
    void searchReturnsPage() {
        var page = platform.emailOps("test-user").search("Hello", PageRequest.first(10));
        assertThat(page.items()).hasSize(1);
        assertThat(page.items().get(0).subject()).isEqualTo("Hello");
    }

    @Test
    void getAttachmentContentReturnsBlobBytes() {
        Function<HttpRequest, HttpResponse<String>> sender = request -> {
            String uri = request.uri().toString();
            if (uri.contains(".well-known")) {
                return new StubHttpResponse(200, SESSION_JSON);
            }
            if (uri.contains("/download/")) {
                return new StubHttpResponse(200, "file-content-bytes");
            }
            return new StubHttpResponse(200, """
                    {"methodResponses":[]}""");
        };
        var client = new JmapClient("http://localhost", sender);
        var p = new JmapEmailPlatform(client, "http://localhost", "user", "pass");

        var content = p.emailOps("test-user").getAttachmentContent("mb-1", "e-1", "blob-1");
        assertThat(new String(content)).isEqualTo("file-content-bytes");
    }

    @Test
    void listMessages_unreadDetectedFromKeywords() {
        var page = platform.emailOps("test-user").listMessages("mb-1",
                null, null, PageRequest.first(10));
        assertThat(page.items().get(0).read()).isFalse();
    }

    private static String extractBody(HttpRequest request) {
        return request.bodyPublisher()
                .map(p -> {
                    var sb = new StringBuilder();
                    p.subscribe(new java.util.concurrent.Flow.Subscriber<>() {
                        public void onSubscribe(java.util.concurrent.Flow.Subscription s) { s.request(Long.MAX_VALUE); }
                        public void onNext(java.nio.ByteBuffer b) {
                            var arr = new byte[b.remaining()];
                            b.get(arr);
                            sb.append(new String(arr));
                        }
                        public void onError(Throwable t) {}
                        public void onComplete() {}
                    });
                    return sb.toString();
                }).orElse("");
    }

    static final String SESSION_JSON = """
            {"apiUrl":"http://localhost/api",
             "downloadUrl":"http://localhost/download/{accountId}/{blobId}/{name}",
             "accounts":{"acc-1":{"name":"test","isPersonal":true}},
             "primaryAccounts":{"urn:ietf:params:jmap:mail":"acc-1"}}""";

    static final String MAILBOX_RESPONSE = """
            {"methodResponses":[
                ["Mailbox/get",{"accountId":"acc-1","list":[
                    {"id":"mb-1","name":"Inbox","unreadEmails":5,"totalEmails":10},
                    {"id":"mb-2","name":"Sent","unreadEmails":0,"totalEmails":3}
                ],"state":"s1"},"0"]
            ]}""";

    static final String EMAIL_QUERY_RESPONSE = """
            {"methodResponses":[
                ["Email/query",{"accountId":"acc-1","ids":["e-1"],"position":0,"total":1,"queryState":"qs1"},"0"],
                ["Email/get",{"accountId":"acc-1","list":[
                    {"id":"e-1","mailboxIds":{"mb-1":true},"messageId":["msg-id-1"],
                     "from":[{"email":"alice@example.com"}],
                     "subject":"Hello","receivedAt":"2026-12-01T10:00:00Z",
                     "keywords":{},"to":[{"email":"bob@example.com"}],"cc":[],
                     "bodyValues":{"1":{"value":"Hello body"}},
                     "textBody":[{"partId":"1"}],
                     "htmlBody":[],
                     "attachments":[]}
                ],"state":"s2"},"1"]
            ]}""";

    static final String SINGLE_EMAIL_RESPONSE = """
            {"methodResponses":[
                ["Email/get",{"accountId":"acc-1","list":[
                    {"id":"e-1","mailboxIds":{"mb-1":true},"messageId":["msg-id-1"],
                     "from":[{"email":"alice@example.com"}],
                     "subject":"Hello","receivedAt":"2026-12-01T10:00:00Z",
                     "keywords":{},"to":[{"email":"bob@example.com"}],"cc":[],
                     "bodyValues":{"1":{"value":"Hello body"}},
                     "textBody":[{"partId":"1"}],
                     "htmlBody":[],
                     "attachments":[]}
                ],"state":"s2"},"0"]
            ]}""";
}
