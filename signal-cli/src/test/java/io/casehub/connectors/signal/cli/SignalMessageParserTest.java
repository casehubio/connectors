package io.casehub.connectors.signal.cli;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.casehub.connectors.signal.cli.model.SignalMessage;
import org.junit.jupiter.api.Test;

class SignalMessageParserTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    void parse_direct_message() throws Exception {
        var envelope = MAPPER.readTree("""
                {"source": "+441234567890", "timestamp": 1700000000000,
                 "dataMessage": {"message": "hello", "attachments": []}}
                """);

        var msg = SignalMessageParser.parse(envelope);

        assertThat(msg).isNotNull();
        assertThat(msg.sender()).isEqualTo("+441234567890");
        assertThat(msg.message()).isEqualTo("hello");
        assertThat(msg.timestamp()).isEqualTo(1700000000000L);
        assertThat(msg.groupId()).isNull();
        assertThat(msg.channelRef()).isEqualTo("+441234567890");
    }

    @Test
    void parse_group_message() throws Exception {
        var envelope = MAPPER.readTree("""
                {"source": "+441234567890", "timestamp": 1700000000000,
                 "dataMessage": {"message": "group hello", "attachments": [],
                                 "groupInfo": {"groupId": "abc123"}}}
                """);

        var msg = SignalMessageParser.parse(envelope);

        assertThat(msg).isNotNull();
        assertThat(msg.groupId()).isEqualTo("abc123");
        assertThat(msg.message()).isEqualTo("group hello");
        assertThat(msg.channelRef()).isEqualTo("abc123");
    }

    @Test
    void parse_null_data_message_returns_null() throws Exception {
        var envelope = MAPPER.readTree("""
                {"source": "+441234567890", "timestamp": 1700000000000}
                """);

        assertThat(SignalMessageParser.parse(envelope)).isNull();
    }

    @Test
    void parse_null_envelope_returns_null() {
        assertThat(SignalMessageParser.parse(null)).isNull();
    }

    @Test
    void parse_message_with_attachments() throws Exception {
        var envelope = MAPPER.readTree("""
                {"source": "+441234567890", "timestamp": 1700000000000,
                 "dataMessage": {"message": "see attached",
                                 "attachments": [{"id": "att-1"}, {"id": "att-2"}]}}
                """);

        var msg = SignalMessageParser.parse(envelope);

        assertThat(msg).isNotNull();
        assertThat(msg.attachmentIds()).containsExactly("att-1", "att-2");
    }

    @Test
    void parse_quote_reply() throws Exception {
        var envelope = MAPPER.readTree("""
                {"source": "+441234567890", "timestamp": 1700000000000,
                 "dataMessage": {"message": "replying", "attachments": [],
                                 "quote": {"id": 1699999999000, "author": "+449876543210"}}}
                """);

        var msg = SignalMessageParser.parse(envelope);

        assertThat(msg).isNotNull();
        assertThat(msg.quoteSender()).isEqualTo("+449876543210");
        assertThat(msg.quoteTimestamp()).isEqualTo(1699999999000L);
    }

    @Test
    void parse_typing_indicator_returns_null() throws Exception {
        var envelope = MAPPER.readTree("""
                {"source": "+441234567890", "timestamp": 1700000000000,
                 "typingMessage": {"action": "STARTED"}}
                """);

        assertThat(SignalMessageParser.parse(envelope)).isNull();
    }

    @Test
    void parse_empty_message_text() throws Exception {
        var envelope = MAPPER.readTree("""
                {"source": "+441234567890", "timestamp": 1700000000000,
                 "dataMessage": {"attachments": [{"id": "att-1"}]}}
                """);

        var msg = SignalMessageParser.parse(envelope);

        assertThat(msg).isNotNull();
        assertThat(msg.message()).isEmpty();
        assertThat(msg.attachmentIds()).containsExactly("att-1");
    }
}
