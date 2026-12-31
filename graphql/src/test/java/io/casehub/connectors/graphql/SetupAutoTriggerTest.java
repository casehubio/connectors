package io.casehub.connectors.graphql;

import io.casehub.connectors.graphql.dto.ConnectorSetupResult;
import io.casehub.connectors.lifecycle.ConnectorManifest;
import io.casehub.connectors.lifecycle.ConnectorManifest.AuthDeclaration;
import io.casehub.connectors.lifecycle.ConnectorManifest.ConnectorDeclaration;
import io.casehub.connectors.lifecycle.ConnectorManifest.FieldDeclaration;
import io.casehub.connectors.lifecycle.ConnectorRegistry;
import io.casehub.connectors.lifecycle.ConnectorStatus;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SetupAutoTriggerTest {

    @Test
    void triggers_setup_for_matching_connector() {
        var registry = new ConnectorRegistry();
        registry.register(telegramManifest(), ConnectorStatus.UNCONFIGURED);

        var executedIds = new ArrayList<String>();
        var trigger = new SetupAutoTrigger(registry,
                (id, force, dry) -> { executedIds.add(id); return successResult(id); });

        trigger.onCredentialStored(new CredentialStored("telegram"));

        assertThat(executedIds).containsExactly("telegram");
    }

    @Test
    void triggers_setup_for_all_connectors_in_family() {
        var registry = new ConnectorRegistry();
        registry.register(googleManifest("email-google"), ConnectorStatus.UNCONFIGURED);
        registry.register(googleManifest("calendar-google"), ConnectorStatus.UNCONFIGURED);

        var executedIds = new ArrayList<String>();
        var trigger = new SetupAutoTrigger(registry,
                (id, force, dry) -> { executedIds.add(id); return successResult(id); });

        trigger.onCredentialStored(new CredentialStored("google"));

        assertThat(executedIds).hasSize(2);
        assertThat(executedIds).containsExactlyInAnyOrder("email-google", "calendar-google");
    }

    @Test
    void does_not_trigger_for_unmatched_key() {
        var registry = new ConnectorRegistry();
        registry.register(telegramManifest(), ConnectorStatus.UNCONFIGURED);

        var executedIds = new ArrayList<String>();
        var trigger = new SetupAutoTrigger(registry,
                (id, force, dry) -> { executedIds.add(id); return successResult(id); });

        trigger.onCredentialStored(new CredentialStored("slack"));

        assertThat(executedIds).isEmpty();
    }

    private static ConnectorSetupResult successResult(String id) {
        return new ConnectorSetupResult(id, true, false, "ok", List.of());
    }

    private static ConnectorManifest telegramManifest() {
        return new ConnectorManifest(new ConnectorDeclaration(
                "telegram", "chat", "Telegram Bot", null,
                new AuthDeclaration("bot-token", null, null, null, List.of(
                        new FieldDeclaration("bot-token", true, "Bot token", true, null, null, null)), null),
                List.of(), List.of(), List.of(), null, null, null));
    }

    private static ConnectorManifest googleManifest(String id) {
        return new ConnectorManifest(new ConnectorDeclaration(
                id, "calendar", "Google " + id, null,
                new AuthDeclaration("oauth2", "google", null, null, List.of(), null),
                List.of(), List.of(), List.of(), null, null, null));
    }
}
