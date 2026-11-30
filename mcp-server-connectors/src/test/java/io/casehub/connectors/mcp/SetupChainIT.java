package io.casehub.connectors.mcp;

import io.casehub.connectors.graphql.ConnectorLifecycleOperations;
import io.casehub.connectors.lifecycle.ConnectorManifest;
import io.casehub.connectors.lifecycle.ConnectorManifest.AuthDeclaration;
import io.casehub.connectors.lifecycle.ConnectorManifest.ConnectorDeclaration;
import io.casehub.connectors.lifecycle.ConnectorManifest.FieldDeclaration;
import io.casehub.connectors.lifecycle.ConnectorRegistry;
import io.casehub.connectors.lifecycle.ConnectorStatus;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
class SetupChainIT {

    @Inject ConnectorLifecycleOperations lifecycle;
    @Inject ConnectorRegistry registry;


    @BeforeEach
    void ensureConnectorsRegistered() {
        if (registry.all().isEmpty()) {
            registry.register(new ConnectorManifest(new ConnectorDeclaration(
                    "numbrrs", "mobile",
                    "Numbrrs — UK mobile SIM numbers",
                    new AuthDeclaration("api-key", null, null, null, List.of(
                            new FieldDeclaration("api-key", true, "API key", true, null, null, null),
                            new FieldDeclaration("signing-secret", false, "Signing secret", true, null, null, null),
                            new FieldDeclaration("numbers", false, "Phone numbers", false, null, null, null))),
                    List.of(), List.of(),
                    List.of(new ConnectorManifest.CapabilityDeclaration("sms", List.of("receive")),
                            new ConnectorManifest.CapabilityDeclaration("number-info", List.of())),
                    null, null)), ConnectorStatus.UNCONFIGURED);

            registry.register(new ConnectorManifest(new ConnectorDeclaration(
                    "signal", "chat",
                    "Signal via signal-cli-rest-api",
                    new AuthDeclaration("phone-verify", null, null, null, List.of(
                            new FieldDeclaration("api-url", true, "signal-cli API URL", false, null, null, null),
                            new FieldDeclaration("number", true, "Phone number", false, null, null, null))),
                    List.of(), List.of(),
                    List.of(new ConnectorManifest.CapabilityDeclaration("chat",
                                                                        List.of("messaging", "discovery", "members", "reactions", "channel-management", "member-management"))),
                    "playbooks/signal-registration.yaml", null)), ConnectorStatus.UNCONFIGURED);
        }
    }

    @Test
    void discover_shows_numbrrs_and_signal() {
        var result = lifecycle.connectorDiscover(null);
        var ids = result.connectors().stream()
                .map(c -> c.id())
                .toList();
        assertThat(ids).contains("numbrrs", "signal");
    }

    @Test
    void numbrrs_starts_unconfigured() {
        var status = lifecycle.connectorStatus("numbrrs");
        assertThat(status).isNotEmpty();
        assertThat(status.get(0).status()).isEqualTo(ConnectorStatus.UNCONFIGURED);
    }

    @Test
    void credentialInput_returns_form_url_for_numbrrs() {
        var result = lifecycle.credentialInput("numbrrs");
        assertThat(result.connectorId()).isEqualTo("numbrrs");
        assertThat(result.formUrl()).isNotNull();
        assertThat(result.formUrl()).contains("credential-form");
    }

    @Test
    void intervention_round_trip() {
        var submitted = lifecycle.setupRequestIntervention(
                "https://accounts.google.com/captcha", "CAPTCHA challenge", null);
        assertThat(submitted.id()).startsWith("intv-");

        var pending = lifecycle.setupPendingInterventions();
        assertThat(pending.interventions()).anyMatch(i -> i.id().equals(submitted.id()));

        var resolved = lifecycle.setupResolveIntervention(submitted.id());
        assertThat(resolved.resolved()).isTrue();

        var afterResolve = lifecycle.setupPendingInterventions();
        assertThat(afterResolve.interventions()).noneMatch(i -> i.id().equals(submitted.id()));
    }

    @Test
    void setupAwaitCallback_times_out_and_creates_intervention() {
        var result = lifecycle.setupAwaitCallback("numbrrs", 1, "https://oauth.example.com");
        assertThat(result.status()).isEqualTo("intervention_requested");
        assertThat(result.interventionId()).startsWith("intv-");
        assertThat(result.url()).isEqualTo("https://oauth.example.com");
    }

    @Test
    void signal_discover_shows_setup_playbook() {
        var result = lifecycle.connectorDiscover("chat");
        var signal = result.connectors().stream()
                           .filter(c -> c.id().equals("signal"))
                           .findFirst();
        assertThat(signal).isPresent();
        assertThat(signal.get().setupPlaybook()).isNotNull();
        assertThat(signal.get().setupPlaybook()).contains("signal");
    }

    @Test
    void connector_health_runs_without_error() {
        var result = lifecycle.connectorHealth();
        assertThat(result).isNotNull();
    }
}
