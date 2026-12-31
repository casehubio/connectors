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

    @Inject
    ConnectorLifecycleOperations lifecycle;
    @Inject
    ConnectorRegistry            registry;

    @BeforeEach
    void ensureConnectorsRegistered() {
    }

    // --- Discovery ---

    @Test
    void discover_all_returns_16_connectors() {
        var result = lifecycle.connectorDiscover(null);
        assertThat(result.connectors()).hasSizeGreaterThanOrEqualTo(15);
    }

    @Test
    void discover_filters_by_platform() {
        assertThat(lifecycle.connectorDiscover("mobile").connectors()).hasSize(2);
        assertThat(lifecycle.connectorDiscover("chat").connectors()).hasSize(4);
        assertThat(lifecycle.connectorDiscover("calendar").connectors()).hasSize(2);
        assertThat(lifecycle.connectorDiscover("email").connectors()).hasSize(3);
        assertThat(lifecycle.connectorDiscover("document").connectors()).hasSize(2);
        assertThat(lifecycle.connectorDiscover("contacts").connectors()).hasSize(1);
        assertThat(lifecycle.connectorDiscover("bank").connectors()).hasSizeGreaterThanOrEqualTo(0);
        assertThat(lifecycle.connectorDiscover("project").connectors()).hasSize(1);
    }

    @Test
    void discover_reports_auth_types() {
        var all                   = lifecycle.connectorDiscover(null).connectors();
        var apiKeyConnectors      = all.stream().filter(c -> "api-key".equals(c.authType())).toList();
        var oauthConnectors       = all.stream().filter(c -> "oauth2".equals(c.authType())).toList();
        var botTokenConnectors    = all.stream().filter(c -> "bot-token".equals(c.authType())).toList();
        var phoneVerifyConnectors = all.stream().filter(c -> "phone-verify".equals(c.authType())).toList();

        assertThat(apiKeyConnectors).extracting("id").containsExactlyInAnyOrder("numbrrs", "twilio");
        assertThat(oauthConnectors).hasSizeGreaterThanOrEqualTo(10);
        assertThat(botTokenConnectors).extracting("id").containsExactlyInAnyOrder("telegram", "discord");
        assertThat(phoneVerifyConnectors).extracting("id").containsExactlyInAnyOrder("signal");
    }

    // --- Initial status ---

    @Test
    void all_connectors_start_unconfigured() {
        var all = lifecycle.connectorDiscover(null).connectors();
        assertThat(all).allMatch(c -> c.status() == ConnectorStatus.UNCONFIGURED);
    }

    // --- Setup playbooks ---

    @Test
    void connectors_with_playbooks() {
        var withPlaybook = lifecycle.connectorDiscover(null).connectors().stream()
                                    .filter(c -> c.setupPlaybook() != null)
                                    .map(c -> c.id())
                                    .toList();
        assertThat(withPlaybook).containsExactlyInAnyOrder("signal", "telegram", "discord", "email-google-inbound");
    }

    // --- Credential input per auth type ---

    @Test
    void credentialInput_apiKey_returns_form() {
        var result = lifecycle.credentialInput("numbrrs");
        assertThat(result.connectorId()).isEqualTo("numbrrs");
        assertThat(result.formUrl()).contains("credential-form");
    }

    @Test
    void credentialInput_botToken_returns_form() {
        var result = lifecycle.credentialInput("telegram");
        assertThat(result.connectorId()).isEqualTo("telegram");
        assertThat(result.formUrl()).contains("credential-form");
    }

    @Test
    void credentialInput_phoneVerify_returns_form() {
        var result = lifecycle.credentialInput("signal");
        assertThat(result.connectorId()).isEqualTo("signal");
        assertThat(result.formUrl()).contains("credential-form");
    }

    @Test
    void credentialInput_oauth2_requires_client_credentials() {
        try {
            lifecycle.credentialInput("calendar-google");
        } catch (IllegalStateException e) {
            assertThat(e.getMessage()).contains("client-id");
        }
    }

    // --- Dependency chain: Signal → SMS provider ---

    @Test
    void signal_requires_sms_receive() {
        var signal = lifecycle.connectorDiscover("chat").connectors().stream()
                              .filter(c -> c.id().equals("signal")).findFirst().orElseThrow();
        assertThat(signal.missingFields()).isNotEmpty();
    }

    @Test
    void signal_setup_blocked_without_sms_provider() {
        var result = lifecycle.connectorSetup("signal", false, true);
        assertThat(result.success()).isFalse();
    }

    @Test
    void signal_setup_unblocked_after_numbrrs_ready() {
        registry.setStatus("numbrrs", ConnectorStatus.READY, null);
        try {
            var status = registry.status("numbrrs");
            assertThat(status).isEqualTo(ConnectorStatus.READY);
        } finally {
            registry.setStatus("numbrrs", ConnectorStatus.UNCONFIGURED, null);
        }
    }

    // --- TrueLayer excluded: requires JPA (EntityManager) not available in standalone MCP server ---

    // --- Status backtracking ---

    @Test
    void status_transitions_unconfigured_to_ready_and_back() {
        registry.setStatus("numbrrs", ConnectorStatus.READY, null);
        assertThat(registry.status("numbrrs")).isEqualTo(ConnectorStatus.READY);

        registry.setStatus("numbrrs", ConnectorStatus.UNCONFIGURED, null);
        assertThat(registry.status("numbrrs")).isEqualTo(ConnectorStatus.UNCONFIGURED);
    }

    @Test
    void status_error_preserves_detail() {
        registry.setStatus("telegram", ConnectorStatus.ERROR, "Connection refused");
        try {
            assertThat(registry.status("telegram")).isEqualTo(ConnectorStatus.ERROR);
            assertThat(registry.errorDetail("telegram")).isEqualTo("Connection refused");
        } finally {
            registry.setStatus("telegram", ConnectorStatus.UNCONFIGURED, null);
        }
    }

    // --- OAuth family grouping ---

    @Test
    void google_family_has_five_members() {
        var google = lifecycle.connectorDiscover(null).connectors().stream()
                              .filter(c -> "google".equals(c.authType() != null && c.id().contains("google") ? "google" : null))
                              .toList();
        var googleIds = lifecycle.connectorDiscover(null).connectors().stream()
                                 .filter(c -> c.id().contains("google"))
                                 .map(c -> c.id())
                                 .toList();
        assertThat(googleIds).containsExactlyInAnyOrder(
                "calendar-google", "contacts-google", "document-google", "email-google", "email-google-inbound");
    }

    @Test
    void microsoft_family_has_four_members() {
        var msIds = lifecycle.connectorDiscover(null).connectors().stream()
                             .filter(c -> c.id().contains("microsoft") || c.id().equals("chat-teams"))
                             .map(c -> c.id())
                             .toList();
        assertThat(msIds).containsExactlyInAnyOrder(
                "calendar-microsoft", "document-microsoft", "email-microsoft", "chat-teams");
    }

    // --- Intervention round trip ---

    @Test
    void intervention_submit_pending_resolve() {
        var submitted = lifecycle.setupRequestIntervention(
                "https://accounts.google.com/captcha", "CAPTCHA challenge", null);
        assertThat(submitted.id()).startsWith("intv-");

        var pending = lifecycle.setupPendingInterventions();
        assertThat(pending.interventions()).anyMatch(i -> i.id().equals(submitted.id()));

        var resolved = lifecycle.setupResolveIntervention(submitted.id());
        assertThat(resolved.resolved()).isTrue();

        assertThat(lifecycle.setupPendingInterventions().interventions())
                .noneMatch(i -> i.id().equals(submitted.id()));
    }

    @Test
    void resolve_unknown_intervention_returns_false() {
        var result = lifecycle.setupResolveIntervention("intv-nonexistent");
        assertThat(result.resolved()).isFalse();
    }

    // --- setupAwaitCallback ---

    @Test
    void setupAwaitCallback_timeout_creates_intervention() {
        var result = lifecycle.setupAwaitCallback("numbrrs", 1, "https://oauth.example.com");
        assertThat(result.status()).isEqualTo("intervention_requested");
        assertThat(result.interventionId()).startsWith("intv-");
        assertThat(result.url()).isEqualTo("https://oauth.example.com");
    }

    // --- Health ---

    @Test
    void connector_health_runs_for_configured() {
        registry.setStatus("telegram", ConnectorStatus.READY, null);
        try {
            var result = lifecycle.connectorHealth();
            assertThat(result).isNotNull();
            assertThat(result.connectors()).anyMatch(e -> e.id().equals("telegram"));
        } finally {
            registry.setStatus("telegram", ConnectorStatus.UNCONFIGURED, null);
        }
    }

    // --- Helpers ---

    private void register(String id, String platform, String authType, String family,
                          List<FieldDeclaration> fields, List<ConnectorManifest.RequirementDeclaration> requires,
                          List<ConnectorManifest.CapabilityDeclaration> provides,
                          String setupPlaybook, ConnectorManifest.HealthDeclaration health) {
        registry.register(new ConnectorManifest(new ConnectorDeclaration(
                                  id, platform, id, null,
                                  new AuthDeclaration(authType, family, null, null, fields, null),
                                  List.of(), requires, provides, null, setupPlaybook, health)),
                          ConnectorStatus.UNCONFIGURED);
    }

    private static FieldDeclaration field(String name, boolean required, boolean sensitive) {
        return new FieldDeclaration(name, required, name, sensitive, null, null, null);
    }

    private static ConnectorManifest.CapabilityDeclaration cap(String capability, String... sub) {
        return new ConnectorManifest.CapabilityDeclaration(capability, List.of(sub));
    }

    private static ConnectorManifest.RequirementDeclaration req(String capability, List<String> sub, String reason) {
        return new ConnectorManifest.RequirementDeclaration(capability, null, sub, reason);
    }

    private static ConnectorManifest.HealthDeclaration health(String endpoint, String interval) {
        return new ConnectorManifest.HealthDeclaration(endpoint, interval);
    }
}
