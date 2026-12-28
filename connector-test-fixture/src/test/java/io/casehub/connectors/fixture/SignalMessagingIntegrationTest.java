package io.casehub.connectors.fixture;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.casehub.connectors.chat.model.Channel;
import io.casehub.connectors.chat.model.ChatChannelRef;
import io.casehub.connectors.chat.model.ChatContent;
import io.casehub.connectors.chat.model.SendResult;
import io.casehub.connectors.chat.spi.ChatPlatform;
import io.casehub.connectors.chat.spi.Discovery;
import io.casehub.connectors.chat.spi.Messaging;
import io.casehub.connectors.signal.cli.SignalClient;
import io.casehub.connectors.signal.cli.SignalTcpTransport;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
class SignalMessagingIntegrationTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Inject SignalTcpTransport transport;

    @Nested
    class TransportMessaging {

        @Test
        void send_returns_success_with_timestamp() throws Exception {
            var params = MAPPER.createObjectNode();
            params.put("account", "+447700900001");
            params.put("message", "Hello from fixture");
            params.putArray("recipient").add("+447700900002");

            var result = transport.sendRequest("send", params).get(1, TimeUnit.SECONDS);

            assertThat(result).isNotNull();
            assertThat(result.has("timestamp")).isTrue();
        }

        @Test
        void send_fires_loopback_notification() throws Exception {
            var received = new CopyOnWriteArrayList<com.fasterxml.jackson.databind.JsonNode>();
            var latch = new CountDownLatch(1);

            transport.addNotificationListener(notification -> {
                received.add(notification);
                latch.countDown();
            });

            try {
                var params = MAPPER.createObjectNode();
                params.put("account", "+447700900001");
                params.put("message", "Loopback test via transport");
                params.putArray("recipient").add("+447700900002");

                transport.sendRequest("send", params).get(1, TimeUnit.SECONDS);

                assertThat(latch.await(5, TimeUnit.SECONDS))
                        .as("Loopback notification should arrive within 5 seconds")
                        .isTrue();
                assertThat(received).hasSize(1);

                var envelope = received.get(0).path("params").path("envelope");
                assertThat(envelope.path("dataMessage").path("message").asText())
                        .isEqualTo("Loopback test via transport");
                assertThat(envelope.path("sourceNumber").asText())
                        .isEqualTo("+447700900002");
            } finally {
                transport.removeNotificationListener(received::add);
            }
        }

        @Test
        void loopback_message_body_matches_sent_content() throws Exception {
            var received = new CopyOnWriteArrayList<com.fasterxml.jackson.databind.JsonNode>();
            var latch = new CountDownLatch(1);

            transport.addNotificationListener(notification -> {
                received.add(notification);
                latch.countDown();
            });

            try {
                var params = MAPPER.createObjectNode();
                params.put("account", "+447700900001");
                params.put("message", "Content fidelity check: special chars <>&\"'");
                params.putArray("recipient").add("+447700900002");

                transport.sendRequest("send", params).get(1, TimeUnit.SECONDS);

                assertThat(latch.await(5, TimeUnit.SECONDS)).isTrue();

                var body = received.get(0).path("params").path("envelope")
                        .path("dataMessage").path("message").asText();
                assertThat(body).isEqualTo("Content fidelity check: special chars <>&\"'");
            } finally {
                transport.removeNotificationListener(received::add);
            }
        }
    }

    @Nested
    class DiscoveryThroughTransport {

        @Test
        void listGroups_returns_canned_group() throws Exception {
            var groups = transport.sendRequest("listGroups", MAPPER.createObjectNode())
                    .get(1, TimeUnit.SECONDS);

            assertThat(groups).isNotEmpty();
            var group = groups.get(0);
            assertThat(group.get("name").asText()).isEqualTo("Mock Group");
            assertThat(group.get("description").asText()).isEqualTo("Test group for fixture");
            assertThat(group.get("members")).hasSize(2);
        }

        @Test
        void listContacts_returns_canned_contact() throws Exception {
            var contacts = transport.sendRequest("listContacts", MAPPER.createObjectNode())
                    .get(1, TimeUnit.SECONDS);

            assertThat(contacts).isNotEmpty();
            var contact = contacts.get(0);
            assertThat(contact.get("number").asText()).isEqualTo("+447700900002");
            assertThat(contact.get("name").asText()).isEqualTo("Fixture Contact");
        }
    }

    @Nested
    class SignalClientIntegration {

        @Test
        void signal_client_wired_to_mock_transport_via_cdi() {
            assertThat(transport.isConnected()).isTrue();

            var sendResult = new java.util.concurrent.atomic.AtomicBoolean(false);
            try {
                var result = transport.sendRequest("send", MAPPER.createObjectNode()
                                .put("account", "+447700900001")
                                .put("message", "client integration test"))
                        .get(1, TimeUnit.SECONDS);
                sendResult.set(result != null && result.has("timestamp"));
            } catch (Exception e) {
                // transport should not throw
            }
            assertThat(sendResult.get()).isTrue();
        }
    }
}
