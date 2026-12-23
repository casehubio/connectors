package io.casehub.connectors.email.jmap;

import io.casehub.connectors.email.model.EmailAttachment;
import io.casehub.connectors.email.model.EmailMessage;
import io.casehub.connectors.email.model.EmailSummary;
import io.casehub.connectors.email.model.Mailbox;

import jakarta.json.JsonArray;
import jakarta.json.JsonObject;
import jakarta.json.JsonValue;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

final class JmapMailMapper {

    private JmapMailMapper() {}

    static Mailbox toMailbox(JsonObject json) {
        return new Mailbox(
                json.getString("id"),
                json.getString("name", ""),
                json.getInt("unreadEmails", 0));
    }

    static EmailSummary toEmailSummary(JsonObject json, String mailboxId) {
        String resolvedMailboxId = mailboxId;
        if (resolvedMailboxId == null || resolvedMailboxId.isEmpty()) {
            var mailboxIds = json.getJsonObject("mailboxIds");
            if (mailboxIds != null && !mailboxIds.isEmpty()) {
                resolvedMailboxId = mailboxIds.keySet().iterator().next();
            }
        }
        return new EmailSummary(
                json.getString("id"),
                resolvedMailboxId != null ? resolvedMailboxId : "",
                extractFirstString(json.getJsonArray("messageId")),
                extractEmailAddress(json.getJsonArray("from")),
                json.getString("subject", ""),
                parseInstant(json.getString("receivedAt", null)),
                json.containsKey("keywords") &&
                        json.getJsonObject("keywords").containsKey("$seen"));
    }

    static EmailMessage toEmailMessage(JsonObject json, String mailboxId) {
        var summary = toEmailSummary(json, mailboxId);
        return new EmailMessage(
                summary.id(),
                summary.mailboxId(),
                summary.messageId(),
                summary.from(),
                extractEmailAddresses(json.getJsonArray("to")),
                extractEmailAddresses(json.getJsonArray("cc")),
                summary.subject(),
                extractBodyText(json),
                extractBodyHtml(json),
                summary.receivedAt(),
                summary.read(),
                extractAttachments(json));
    }

    private static String extractEmailAddress(JsonArray addresses) {
        if (addresses == null || addresses.isEmpty()) return "";
        return addresses.getJsonObject(0).getString("email", "");
    }

    private static List<String> extractEmailAddresses(JsonArray addresses) {
        if (addresses == null) return List.of();
        List<String> result = new ArrayList<>();
        for (JsonValue v : addresses) {
            result.add(v.asJsonObject().getString("email", ""));
        }
        return List.copyOf(result);
    }

    private static String extractFirstString(JsonArray arr) {
        if (arr == null || arr.isEmpty()) return "";
        return arr.getString(0);
    }

    private static String extractBodyText(JsonObject json) {
        var textBody = json.getJsonArray("textBody");
        if (textBody == null || textBody.isEmpty()) return "";
        var partId = textBody.getJsonObject(0).getString("partId", null);
        if (partId == null) return "";
        var bodyValues = json.getJsonObject("bodyValues");
        if (bodyValues == null || !bodyValues.containsKey(partId)) return "";
        return bodyValues.getJsonObject(partId).getString("value", "");
    }

    private static String extractBodyHtml(JsonObject json) {
        var htmlBody = json.getJsonArray("htmlBody");
        if (htmlBody == null || htmlBody.isEmpty()) return "";
        var partId = htmlBody.getJsonObject(0).getString("partId", null);
        if (partId == null) return "";
        var bodyValues = json.getJsonObject("bodyValues");
        if (bodyValues == null || !bodyValues.containsKey(partId)) return "";
        return bodyValues.getJsonObject(partId).getString("value", "");
    }

    private static List<EmailAttachment> extractAttachments(JsonObject json) {
        var attachments = json.getJsonArray("attachments");
        if (attachments == null) return List.of();
        List<EmailAttachment> result = new ArrayList<>();
        for (JsonValue v : attachments) {
            var att = v.asJsonObject();
            result.add(new EmailAttachment(
                    att.getString("blobId", att.getString("id", "")),
                    att.getString("name", ""),
                    att.getString("type", ""),
                    att.containsKey("size") ? att.getJsonNumber("size").longValue() : 0L));
        }
        return List.copyOf(result);
    }

    private static Instant parseInstant(String dateTime) {
        if (dateTime == null || dateTime.isBlank()) return null;
        try {
            return Instant.parse(dateTime);
        } catch (Exception e) {
            return null;
        }
    }
}
