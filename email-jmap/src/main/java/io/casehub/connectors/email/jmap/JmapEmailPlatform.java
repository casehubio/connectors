package io.casehub.connectors.email.jmap;

import io.casehub.connectors.Page;
import io.casehub.connectors.PageRequest;
import io.casehub.connectors.ProviderAuthException;
import io.casehub.connectors.email.model.EmailMessage;
import io.casehub.connectors.email.model.EmailSummary;
import io.casehub.connectors.email.model.Mailbox;
import io.casehub.connectors.email.spi.EmailPlatform;
import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonObject;

import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;

public class JmapEmailPlatform implements EmailPlatform {

    private final JmapClient client;
    private final String url;
    private final String username;
    private final String password;
    private volatile JmapSession session;

    public JmapEmailPlatform(JmapClient client, String url,
                              String username, String password) {
        this.client = client;
        this.url = url;
        this.username = username;
        this.password = password;
    }

    JmapEmailPlatform(JmapClient client) {
        this(client, "http://localhost", "test", "test");
    }

    @Override
    public String id() { return "jmap"; }

    @Override
    public EmailOperations emailOps(String userId) {return new JmapEmailOperations(userId);}

    private JmapSession session() {
        var s = session;
        if (s == null) {
            synchronized (this) {
                s = session;
                if (s == null) {
                    s       = client.discoverSession(username, password);
                    session = s;
                }
            }
        }
        return s;
    }

    private List<JsonArray> call(List<JsonArray> methodCalls) {
        try {
            return client.execute(session(), username, password, methodCalls);
        } catch (ProviderAuthException e) {
            synchronized (this) {session = null;}
            return client.execute(session(), username, password, methodCalls);
        }
    }

    private static void checkMethodError(JsonArray response) {
        if ("error".equals(response.getString(0))) {
            var error = response.getJsonObject(1);
            var type  = error.getString("type", "unknown");
            if ("notFound".equals(type)) {
                throw new NoSuchElementException(error.getString("description", "Not found"));
            }
            throw new IllegalArgumentException("JMAP error: " + type + " — " + error.getString("description", ""));
        }
    }


    private class JmapEmailOperations implements EmailOperations {

        private final String userId;

        JmapEmailOperations(String userId) {
            this.userId = userId;
        }

        @Override
        public List<Mailbox> listMailboxes() {
            var methodCall = Json.createArrayBuilder()
                    .add("Mailbox/get")
                    .add(Json.createObjectBuilder()
                            .add("accountId", session().accountId()))
                    .add("0").build();

            var results = call(List.of(methodCall));
            checkMethodError(results.get(0));
            var response = results.get(0).getJsonObject(1);
            return response.getJsonArray("list").stream()
                    .map(v -> JmapMailMapper.toMailbox(v.asJsonObject()))
                    .toList();
        }

        @Override
        public Page<EmailSummary> listMessages(String mailboxId, Instant from,
                                                Instant to, PageRequest pagination) {
            var filter = Json.createObjectBuilder()
                    .add("inMailbox", mailboxId);
            if (from != null) filter.add("after", from.toString());
            if (to != null) filter.add("before", to.toString());

            return queryEmails(filter.build(), mailboxId, pagination);
        }

        @Override
        public EmailMessage getMessage(String mailboxId, String messageId) {
            var methodCall = Json.createArrayBuilder()
                    .add("Email/get")
                    .add(Json.createObjectBuilder()
                            .add("accountId", session().accountId())
                            .add("ids", Json.createArrayBuilder().add(messageId))
                            .add("properties", Json.createArrayBuilder()
                                    .add("id").add("mailboxIds").add("messageId")
                                    .add("from").add("to").add("cc")
                                    .add("subject").add("receivedAt").add("keywords")
                                    .add("textBody").add("htmlBody").add("bodyValues")
                                    .add("attachments"))
                            .add("fetchTextBodyValues", true)
                            .add("fetchHTMLBodyValues", true))
                    .add("0").build();

            var results = call(List.of(methodCall));
            checkMethodError(results.get(0));
            var list = results.get(0).getJsonObject(1).getJsonArray("list");
            if (list.isEmpty()) {
                throw new NoSuchElementException("Email not found: " + messageId);
            }
            return JmapMailMapper.toEmailMessage(list.getJsonObject(0), mailboxId);
        }

        @Override
        public byte[] getAttachmentContent(String mailboxId, String messageId,
                                            String attachmentId) {
            return client.downloadBlob(session(), username, password,
                    attachmentId, "attachment", "application/octet-stream");
        }

        @Override
        public Page<EmailSummary> search(String query, PageRequest pagination) {
            var filter = Json.createObjectBuilder()
                    .add("text", query).build();
            return queryEmails(filter, "search", pagination);
        }

        private Page<EmailSummary> queryEmails(JsonObject filter,
                                                String mailboxId,
                                                PageRequest pagination) {
            var queryCall = Json.createArrayBuilder()
                    .add("Email/query")
                    .add(Json.createObjectBuilder()
                            .add("accountId", session().accountId())
                            .add("filter", filter)
                            .add("sort", Json.createArrayBuilder()
                                    .add(Json.createObjectBuilder()
                                            .add("property", "receivedAt")
                                            .add("isAscending", false)))
                            .add("limit", pagination.pageSize())
                            .add("position", pagination.cursor() != null
                                    ? Integer.parseInt(pagination.cursor()) : 0))
                    .add("0").build();

            var getCall = Json.createArrayBuilder()
                    .add("Email/get")
                    .add(Json.createObjectBuilder()
                            .add("accountId", session().accountId())
                            .add("#ids", Json.createObjectBuilder()
                                    .add("resultOf", "0")
                                    .add("name", "Email/query")
                                    .add("path", "/ids"))
                            .add("properties", Json.createArrayBuilder()
                                    .add("id").add("mailboxIds").add("messageId")
                                    .add("from").add("subject").add("receivedAt")
                                    .add("keywords")))
                    .add("1").build();

            var results = call(List.of(queryCall, getCall));
            checkMethodError(results.get(0));
            checkMethodError(results.get(1));

            var queryResponse = results.get(0).getJsonObject(1);
            var total = queryResponse.getInt("total", 0);
            var position = queryResponse.getInt("position", 0);

            var getResponse = results.get(1).getJsonObject(1);
            var items = getResponse.getJsonArray("list").stream()
                    .map(v -> JmapMailMapper.toEmailSummary(v.asJsonObject(), mailboxId))
                    .toList();

            var nextPosition = position + items.size();
            var hasMore = nextPosition < total;
            return new Page<>(items, hasMore ? String.valueOf(nextPosition) : null, hasMore);
        }
    }
}
