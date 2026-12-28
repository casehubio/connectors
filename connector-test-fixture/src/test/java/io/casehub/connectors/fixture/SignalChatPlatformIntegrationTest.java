package io.casehub.connectors.fixture;

import io.casehub.connectors.chat.ChatPlatformService;
import io.casehub.connectors.chat.model.ChatChannelRef;
import io.casehub.connectors.chat.model.ChatContent;
import io.casehub.connectors.chat.spi.ChatPlatform;
import io.casehub.connectors.chat.spi.Discovery;
import io.casehub.connectors.chat.spi.Messaging;
import io.casehub.connectors.signal.cli.SignalTcpTransport;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

// Test cases for SignalChatPlatform integration (#450):
// 1. signal_platform_registered_in_service — correctness           [x]
// 2. signal_platform_supports_messaging — correctness              [x]
// 3. signal_platform_supports_discovery — correctness              [x]
// 4. send_via_chat_platform_returns_success — correctness          [x]
// 5. discovery_returns_groups_and_contacts — correctness           [x]
// 6. send_via_chat_platform_fires_loopback — end-to-end           [x]
// 7. loopback_message_content_matches — end-to-end                [x]
@QuarkusTest
class SignalChatPlatformIntegrationTest {

    @Inject ChatPlatformService chatPlatformService;
    @Inject SignalTcpTransport transport;

    @Nested
    class PlatformRegistration {

        @Test
        void signal_platform_registered_in_service() {
            assertThat(chatPlatformService.supports("signal")).isTrue();
        }

        @Test
        void signal_platform_supports_messaging() {
            ChatPlatform signal = chatPlatformService.platform("signal");
            assertThat(signal.supports(Messaging.class)).isTrue();
        }

        @Test
        void signal_platform_supports_discovery() {
            ChatPlatform signal = chatPlatformService.platform("signal");
            assertThat(signal.supports(Discovery.class)).isTrue();
        }
    }

    @Nested
    class ChatPlatformMessaging {

        @Test
        void send_via_chat_platform_returns_success() {
            ChatPlatform signal = chatPlatformService.platform("signal");
            ChatChannelRef channel = new ChatChannelRef("+447700900002");
            ChatContent content = new ChatContent("Hello from ChatPlatform test");

            var result = signal.messaging().send(channel, content);

            assertThat(result.ok()).isTrue();
        }

        @Test
        void send_via_chat_platform_fires_loopback() throws Exception {
            var received = new CopyOnWriteArrayList<com.fasterxml.jackson.databind.JsonNode>();
            var latch = new CountDownLatch(1);

            java.util.function.Consumer<com.fasterxml.jackson.databind.JsonNode> listener = notification -> {
                received.add(notification);
                latch.countDown();
            };
            transport.addNotificationListener(listener);

            try {
                ChatPlatform signal = chatPlatformService.platform("signal");
                ChatChannelRef channel = new ChatChannelRef("+447700900002");
                ChatContent content = new ChatContent("Loopback via ChatPlatform");

                signal.messaging().send(channel, content);

                assertThat(latch.await(5, TimeUnit.SECONDS))
                        .as("Loopback notification should arrive within 5 seconds")
                        .isTrue();
                assertThat(received).hasSize(1);
            } finally {
                transport.removeNotificationListener(listener);
            }
        }

        @Test
        void loopback_message_content_matches() throws Exception {
            var received = new CopyOnWriteArrayList<com.fasterxml.jackson.databind.JsonNode>();
            var latch = new CountDownLatch(1);

            java.util.function.Consumer<com.fasterxml.jackson.databind.JsonNode> listener = notification -> {
                received.add(notification);
                latch.countDown();
            };
            transport.addNotificationListener(listener);

            try {
                ChatPlatform signal = chatPlatformService.platform("signal");
                ChatChannelRef channel = new ChatChannelRef("+447700900002");
                ChatContent content = new ChatContent("Content fidelity through ChatPlatform");

                signal.messaging().send(channel, content);

                assertThat(latch.await(5, TimeUnit.SECONDS)).isTrue();

                var body = received.get(0).path("params").path("envelope")
                        .path("dataMessage").path("message").asText();
                assertThat(body).isEqualTo("Content fidelity through ChatPlatform");
            } finally {
                transport.removeNotificationListener(listener);
            }
        }
    }

    @Nested
    class ChatPlatformDiscovery {

        @Test
        void discovery_returns_groups_and_contacts() {
            ChatPlatform signal = chatPlatformService.platform("signal");
            var channels = signal.discovery().listChannels();

            assertThat(channels).isNotEmpty();
            assertThat(channels).anyMatch(c -> "Mock Group".equals(c.name()));
            assertThat(channels).anyMatch(c -> c.isPrivate());
        }
    }
}
