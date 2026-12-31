package io.casehub.connectors.graphql;

import io.casehub.connectors.lifecycle.ConnectorManifest;
import io.casehub.connectors.lifecycle.ConnectorManifest.AuthDeclaration;
import io.casehub.connectors.lifecycle.ConnectorManifest.BeanDeclaration;
import io.casehub.connectors.lifecycle.ConnectorManifest.ConnectorDeclaration;
import io.casehub.connectors.lifecycle.ConnectorManifest.FieldDeclaration;
import io.casehub.connectors.lifecycle.ConnectorManifest.HealthDeclaration;
import io.casehub.connectors.lifecycle.ConnectorRegistry;
import io.casehub.connectors.lifecycle.ConnectorStatus;
import io.casehub.connectors.lifecycle.InMemoryCredentialFacade;
import io.casehub.yaml.step.runner.PlaybookRunConfig;
import io.casehub.yaml.step.runner.PlaybookRunResult;
import io.casehub.yaml.step.runner.PlaybookRunnerCore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ConnectorSetupExecutorTest {

    private ConnectorRegistry        registry;
    private InMemoryCredentialFacade credentialFacade;
    private PlaybookRunnerCore       playbookRunner;
    private ConnectorSetupExecutor   executor;

    private static ConnectorManifest numbrrsManifest() {
        return new ConnectorManifest(new ConnectorDeclaration(
                "numbrrs", "mobile",
                "Numbrrs — UK mobile SIM numbers", null,
                new AuthDeclaration("api-key", null, null, null, List.of(
                        new FieldDeclaration("api-key", true, "API key", true, null, null, null)), null),
                List.of(new BeanDeclaration("io.casehub.connectors.mobile.numbrrs.NumbrrsMobilePlatform",
                                            null, "platform", null, null)),
                List.of(), List.of(), null, null, null));
    }

    private static ConnectorManifest signalManifest() {
        return new ConnectorManifest(new ConnectorDeclaration(
                "signal", "chat",
                "Signal via signal-cli-rest-api", null,
                new AuthDeclaration("phone-verify", null, null, null, List.of(
                        new FieldDeclaration("api-url", true, "signal-cli API URL", false, null, null, null),
                        new FieldDeclaration("number", true, "Phone number", false, null, null, null)), null),
                List.of(new BeanDeclaration("io.casehub.connectors.chat.signal.SignalChatPlatform",
                                            null, "platform", null, null)),
                List.of(), List.of(), null,
                "playbooks/signal-registration.yaml", null));
    }

    private static ConnectorManifest telegramManifest() {
        return new ConnectorManifest(new ConnectorDeclaration(
                "telegram", "chat",
                "Telegram Bot API", null,
                new AuthDeclaration("bot-token", null, null, null, List.of(
                        new FieldDeclaration("bot-token", true, "Bot token", true, null, null, null),
                        new FieldDeclaration("api-url", false, "API base URL", false,
                                             "https://api.telegram.org", null, null),
                        new FieldDeclaration("webhook-secret", false, "Webhook secret", true, null, null, null)), null),
                List.of(new BeanDeclaration("io.casehub.connectors.chat.telegram.TelegramChatPlatform",
                                            null, "platform", null, null)),
                List.of(), List.of(), null,
                "playbooks/telegram-webhook-setup.yaml",
                new HealthDeclaration("{api-url}/bot{bot-token}/getMe", "30s")));
    }

    @BeforeEach
    void setUp() {
        credentialFacade = new InMemoryCredentialFacade(Map.of(
                "signal", Map.of("api-url", "http://signal:8080", "number", "+447000000001"),
                "numbrrs", Map.of("api-key", "test-key-123"),
                "telegram", Map.of("bot-token", "123:ABC")));
        registry         = new ConnectorRegistry(credentialFacade);
        playbookRunner   = mock(PlaybookRunnerCore.class);
        executor         = new ConnectorSetupExecutor(registry, credentialFacade, playbookRunner) {
            @Override
            Path resolvePlaybookPath(String setupPlaybook) {
                return Path.of("/test/playbooks/" + setupPlaybook);
            }
        };
    }

    @Test
    void execute_skips_when_ready_and_not_forced() {
        registry.register(signalManifest(), ConnectorStatus.READY);

        var result = executor.execute("signal", false, false);

        assertThat(result.success()).isTrue();
        assertThat(result.message()).contains("already configured");
        verifyNoInteractions(playbookRunner);
    }

    @Test
    void execute_returns_missing_credentials_when_not_configured() {
        var emptyFacade   = new InMemoryCredentialFacade(Map.of());
        var emptyRegistry = new ConnectorRegistry(emptyFacade);
        emptyRegistry.register(signalManifest(), ConnectorStatus.UNCONFIGURED);
        var emptyExecutor = new ConnectorSetupExecutor(emptyRegistry, emptyFacade, playbookRunner);

        var result = emptyExecutor.execute("signal", false, false);

        assertThat(result.success()).isFalse();
        assertThat(result.missingFields()).containsExactly("api-url", "number");
        assertThat(emptyRegistry.status("signal")).isEqualTo(ConnectorStatus.UNCONFIGURED);
    }

    @Test
    void execute_sets_ready_when_no_playbook_and_credentials_present() {
        registry.register(numbrrsManifest(), ConnectorStatus.UNCONFIGURED);

        var result = executor.execute("numbrrs", false, false);

        assertThat(result.success()).isTrue();
        assertThat(result.message()).contains("no setup playbook");
        assertThat(registry.status("numbrrs")).isEqualTo(ConnectorStatus.READY);
    }

    @Test
    void execute_reruns_playbook_when_forced() {
        registry.register(signalManifest(), ConnectorStatus.READY);

        var mockResult = new PlaybookRunResult(true, "signal-registration", "signal-registration.yaml",
                                               500L, null, List.of(), Map.of(), null);
        when(playbookRunner.run(any(Path.class), any(PlaybookRunConfig.class))).thenReturn(mockResult);

        var result = executor.execute("signal", true, false);

        assertThat(result.success()).isTrue();
        verify(playbookRunner).run(any(Path.class), any(PlaybookRunConfig.class));
    }

    @Test
    void execute_sets_error_when_playbook_fails() {
        registry.register(signalManifest(), ConnectorStatus.UNCONFIGURED);

        var failResult = new PlaybookRunResult(false, "signal-registration", "signal-registration.yaml",
                                               120000L, null, List.of(), Map.of(), "SMS verification timed out after 120s");
        when(playbookRunner.run(any(Path.class), any(PlaybookRunConfig.class))).thenReturn(failResult);

        var result = executor.execute("signal", false, false);

        assertThat(result.success()).isFalse();
        assertThat(result.message()).contains("SMS verification timed out");
        assertThat(registry.status("signal")).isEqualTo(ConnectorStatus.ERROR);
        assertThat(registry.errorDetail("signal")).isEqualTo("SMS verification timed out after 120s");
    }

    @Test
    void execute_includes_manifest_defaults_in_playbook_vars() {
        registry.register(telegramManifest(), ConnectorStatus.UNCONFIGURED);

        var captor = ArgumentCaptor.forClass(PlaybookRunConfig.class);
        var successResult = new PlaybookRunResult(true, "telegram-webhook", "telegram-webhook-setup.yaml",
                                                  200L, null, List.of(), Map.of(), null);
        when(playbookRunner.run(any(Path.class), captor.capture())).thenReturn(successResult);

        executor.execute("telegram", false, false);

        var vars = captor.getValue().vars();
        assertThat(vars).containsEntry("bot-token", "123:ABC");
        assertThat(vars).containsEntry("api-url", "https://api.telegram.org");
    }

    @Test
    void execute_retries_when_status_is_error() {
        registry.register(signalManifest(), ConnectorStatus.ERROR);
        registry.setStatus("signal", ConnectorStatus.ERROR, "previous failure");

        var successResult = new PlaybookRunResult(true, "signal-registration", "signal-registration.yaml",
                                                  500L, null, List.of(), Map.of(), null);
        when(playbookRunner.run(any(Path.class), any(PlaybookRunConfig.class))).thenReturn(successResult);

        var result = executor.execute("signal", false, false);

        assertThat(result.success()).isTrue();
        assertThat(registry.status("signal")).isEqualTo(ConnectorStatus.READY);
        assertThat(registry.errorDetail("signal")).isNull();
    }

    @Test
    void execute_dryRun_does_not_mutate_registry_status() {
        registry.register(signalManifest(), ConnectorStatus.UNCONFIGURED);

        var mockResult = new PlaybookRunResult(true, "signal-registration", "signal-registration.yaml",
                                               500L, null, List.of(), Map.of(), null);
        when(playbookRunner.run(any(Path.class), any(PlaybookRunConfig.class))).thenReturn(mockResult);

        var result = executor.execute("signal", false, true);

        assertThat(result.success()).isTrue();
        assertThat(result.dryRun()).isTrue();
        assertThat(registry.status("signal")).isEqualTo(ConnectorStatus.UNCONFIGURED);
    }

    @Test
    void execute_skips_when_setting_up_and_not_forced() {
        registry.register(signalManifest(), ConnectorStatus.SETTING_UP);

        var result = executor.execute("signal", false, false);

        assertThat(result.success()).isFalse();
        assertThat(result.message()).contains("setup in progress");
        verifyNoInteractions(playbookRunner);
    }

    @Test
    void execute_sets_setting_up_before_playbook() {
        registry.register(signalManifest(), ConnectorStatus.UNCONFIGURED);

        var statusDuringPlaybook = new ConnectorStatus[1];
        when(playbookRunner.run(any(Path.class), any(PlaybookRunConfig.class))).thenAnswer(inv -> {
            statusDuringPlaybook[0] = registry.status("signal");
            return new PlaybookRunResult(true, "signal-registration", "signal-registration.yaml",
                                         500L, null, List.of(), Map.of(), null);
        });

        executor.execute("signal", false, false);

        assertThat(statusDuringPlaybook[0]).isEqualTo(ConnectorStatus.SETTING_UP);
    }

    @Test
    void execute_fires_event_on_ready_no_playbook() {
        registry.register(numbrrsManifest(), ConnectorStatus.UNCONFIGURED);
        var events        = new java.util.ArrayList<ConnectorSetupCompleted>();
        var eventExecutor = new ConnectorSetupExecutor(registry, credentialFacade, null, events::add);

        eventExecutor.execute("numbrrs", false, false);

        assertThat(events).hasSize(1);
        assertThat(events.getFirst().connectorId()).isEqualTo("numbrrs");
        assertThat(events.getFirst().status()).isEqualTo(ConnectorStatus.READY);
    }

    @Test
    void execute_fires_event_on_playbook_success() {
        registry.register(signalManifest(), ConnectorStatus.UNCONFIGURED);
        var events = new java.util.ArrayList<ConnectorSetupCompleted>();
        var eventExecutor = new ConnectorSetupExecutor(registry, credentialFacade, playbookRunner, events::add) {
            @Override
            Path resolvePlaybookPath(String setupPlaybook) {
                return Path.of("/test/playbooks/" + setupPlaybook);
            }
        };

        var successResult = new PlaybookRunResult(true, "signal-registration", "signal-registration.yaml",
                                                  500L, null, List.of(), Map.of(), null);
        when(playbookRunner.run(any(Path.class), any(PlaybookRunConfig.class))).thenReturn(successResult);

        eventExecutor.execute("signal", false, false);

        assertThat(events).hasSize(1);
        assertThat(events.getFirst().status()).isEqualTo(ConnectorStatus.READY);
    }

    @Test
    void execute_does_not_fire_event_on_playbook_failure() {
        registry.register(signalManifest(), ConnectorStatus.UNCONFIGURED);
        var events = new java.util.ArrayList<ConnectorSetupCompleted>();
        var eventExecutor = new ConnectorSetupExecutor(registry, credentialFacade, playbookRunner, events::add) {
            @Override
            Path resolvePlaybookPath(String setupPlaybook) {
                return Path.of("/test/playbooks/" + setupPlaybook);
            }
        };

        var failResult = new PlaybookRunResult(false, "signal-registration", "signal-registration.yaml",
                                               120000L, null, List.of(), Map.of(), "SMS timeout");
        when(playbookRunner.run(any(Path.class), any(PlaybookRunConfig.class))).thenReturn(failResult);

        eventExecutor.execute("signal", false, false);

        assertThat(events).isEmpty();
    }

    @Test
    void execute_does_not_fire_event_on_dryRun() {
        registry.register(numbrrsManifest(), ConnectorStatus.UNCONFIGURED);
        var events        = new java.util.ArrayList<ConnectorSetupCompleted>();
        var eventExecutor = new ConnectorSetupExecutor(registry, credentialFacade, null, events::add);

        eventExecutor.execute("numbrrs", false, true);

        assertThat(events).isEmpty();
    }


}
