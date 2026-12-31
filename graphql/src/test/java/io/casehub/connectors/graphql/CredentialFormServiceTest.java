package io.casehub.connectors.graphql;

import io.casehub.connectors.graphql.dto.SetupStatusResult;
import io.casehub.connectors.lifecycle.ConnectorManifest;
import io.casehub.connectors.lifecycle.InMemoryCredentialFacade;
import io.casehub.connectors.lifecycle.ConnectorManifest.AuthDeclaration;
import io.casehub.connectors.lifecycle.ConnectorManifest.ConnectorDeclaration;
import io.casehub.connectors.lifecycle.ConnectorManifest.FieldDeclaration;
import io.casehub.platform.api.authn.CredentialType;
import io.casehub.platform.api.authn.StaticCredentialRecord;
import io.casehub.platform.api.authn.StaticCredentialStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class CredentialFormServiceTest {

    private RecordingCredentialStore credentialStore;
    private CredentialFormService service;

    @BeforeEach
    void setUp() {
        credentialStore = new RecordingCredentialStore();
        service = new CredentialFormService(credentialStore);
    }

    // --- session lifecycle ---

    @Test
    void createSession_returns_unique_tokens() {
        var token1 = service.createSession("numbrrs", numbrrsManifest());
        var token2 = service.createSession("numbrrs", numbrrsManifest());

        assertThat(token1).isNotEqualTo(token2);
    }

    @Test
    void session_returns_empty_for_unknown_token() {
        assertThat(service.session("nonexistent")).isEmpty();
    }

    @Test
    void session_returns_session_for_valid_token() {
        var token = service.createSession("numbrrs", numbrrsManifest());

        var session = service.session(token);
        assertThat(session).isPresent();
        assertThat(session.get().connectorId()).isEqualTo("numbrrs");
        assertThat(session.get().consumed()).isFalse();
    }

    // --- form HTML generation ---

    @Test
    void generateFormHtml_includes_connector_name_and_description() {
        var token = service.createSession("numbrrs", numbrrsManifest());

        var html = service.generateFormHtml(token, numbrrsSetupStatus());

        assertThat(html).contains("numbrrs");
        assertThat(html).contains("Numbrrs — UK mobile SIM numbers");
    }

    @Test
    void generateFormHtml_renders_pages_status_step_list_component() {
        var token = service.createSession("numbrrs", numbrrsManifest());

        var html = service.generateFormHtml(token, numbrrsSetupStatus());

        assertThat(html).contains("pages-status-step-list");
        assertThat(html).contains("direction=\"vertical\"");
        assertThat(html).contains("id=\"goal-list\"");
        assertThat(html).contains("/pages-status-step-list.js");
    }

    @Test
    void generateFormHtml_embeds_goal_data_as_json_with_status_mapping() {
        var token = service.createSession("numbrrs", numbrrsManifest());

        var html = service.generateFormHtml(token, numbrrsSetupStatus());

        assertThat(html).contains("\"id\":\"credentials:numbrrs\"");
        assertThat(html).contains("\"status\":\"active\"");
        assertThat(html).contains("\"id\":\"ready:numbrrs\"");
        assertThat(html).contains("\"status\":\"pending\"");
        assertThat(html).contains("satisfied:'success'");
        assertThat(html).contains("active:'accent'");
        assertThat(html).contains("blocked:'danger'");
    }

    @Test
    void generateFormHtml_renders_capability_providers_when_active_goal_is_capability() {
        var token = service.createSession("signal", signalManifest());

        var capStatus = new SetupStatusResult("signal", "SETUP_REQUIRED",
                                              List.of(new SetupStatusResult.GoalNode("capability:sms", "sms provider", "blocked", "No SMS provider"),
                                                      new SetupStatusResult.GoalNode("credentials:signal", "Enter credentials", "pending", null),
                                                      new SetupStatusResult.GoalNode("ready:signal", "signal ready", "pending", null)),
                                              SetupStatusResult.ActiveGoalContent.capability("capability:sms", List.of(
                                                      new SetupStatusResult.ProviderOption("numbrrs", "Numbrrs UK SIM", "UNCONFIGURED",
                                                                                           "/api/connectors/lifecycle/credential-form?connector=numbrrs"))),
                                              List.of());
        var html = service.generateFormHtml(token, capStatus);

        assertThat(html).contains("provider-card");
        assertThat(html).contains("numbrrs");
        assertThat(html).contains("Numbrrs UK SIM");
        assertThat(html).contains("UNCONFIGURED");
        assertThat(html).contains("connector=numbrrs");
        assertThat(html).doesNotContain("<form method=\"POST\">");
    }

    @Test
    void generateFormHtml_renders_resolution_candidates_when_active_goal_has_candidates() {
        var token = service.createSession("signal", signalManifest());

        var capStatus = new SetupStatusResult("signal", "SETUP_REQUIRED",
                                              List.of(new SetupStatusResult.GoalNode("capability:signal-number", "signal-number", "blocked", "Choose a resolution path"),
                                                      new SetupStatusResult.GoalNode("credentials:signal", "Enter credentials", "pending", null),
                                                      new SetupStatusResult.GoalNode("ready:signal", "signal ready", "pending", null)),
                                              SetupStatusResult.ActiveGoalContent.capabilityWithCandidates("capability:signal-number", List.of(
                                                      new SetupStatusResult.GoalCandidate("signal-phone-manual", "Enter a phone number manually", true, List.of(), "manual", List.of()),
                                                      new SetupStatusResult.GoalCandidate("signal-phone-from-provider", "Select from a configured SMS provider", false, List.of("sms/receive"), "manual",
                                                              List.of(new SetupStatusResult.ProviderOption("numbrrs", "Numbrrs UK SIM", "UNCONFIGURED", "/api/connectors/lifecycle/credential-form?connector=numbrrs"))))),
                                              List.of());
        var html = service.generateFormHtml(token, capStatus);

        assertThat(html).contains("candidate-card");
        assertThat(html).contains("Enter a phone number manually");
        assertThat(html).contains("candidate-badge--available");
        assertThat(html).contains("candidate-badge--unavailable");
        assertThat(html).contains("Use this number");
        assertThat(html).contains("name=\"number\"");
        assertThat(html).contains("numbrrs");
        assertThat(html).contains("connector=numbrrs");
        assertThat(html).contains("sms/receive");
    }


    @Test
    void generateFormHtml_renders_fields_with_labels() {
        var token = service.createSession("numbrrs", numbrrsManifest());

        var html = service.generateFormHtml(token, numbrrsSetupStatus());

        assertThat(html).contains("Numbrrs API key");
        assertThat(html).contains("Signing secret");
        assertThat(html).contains("Phone numbers");
    }

    @Test
    void generateFormHtml_uses_password_for_sensitive_and_text_for_nonsensitive() {
        var token = service.createSession("numbrrs", numbrrsManifest());

        var html = service.generateFormHtml(token, numbrrsSetupStatus());

        assertThat(html).contains("type=\"password\" name=\"api-key\"");
        assertThat(html).contains("type=\"password\" name=\"signing-secret\"");
        assertThat(html).contains("type=\"text\" name=\"numbers\"");
    }

    @Test
    void generateFormHtml_includes_help_text() {
        var token = service.createSession("numbrrs", numbrrsManifest());

        var html = service.generateFormHtml(token, numbrrsSetupStatus());

        assertThat(html).contains("Log in to your Numbrrs dashboard");
    }

    @Test
    void generateFormHtml_includes_example_as_placeholder() {
        var token = service.createSession("numbrrs", numbrrsManifest());

        var html = service.generateFormHtml(token, numbrrsSetupStatus());

        assertThat(html).contains("placeholder=\"nmbr_sk_1a2b3c4d5e6f\"");
    }

    @Test
    void generateFormHtml_marks_optional_fields() {
        var token = service.createSession("numbrrs", numbrrsManifest());

        var html = service.generateFormHtml(token, numbrrsSetupStatus());

        assertThat(html).contains("(optional)");
    }

    @Test
    void generateFormHtml_sets_required_on_required_fields() {
        var token = service.createSession("numbrrs", numbrrsManifest());

        var html = service.generateFormHtml(token, numbrrsSetupStatus());

        assertThat(html).contains("name=\"api-key\"");
        assertThat(html).matches("(?s).*name=\"api-key\"[^>]*required.*");
    }

    @Test
    void generateFormHtml_includes_default_value() {
        var manifest = new ConnectorManifest(new ConnectorDeclaration(
                "test", "chat", "Test connector", null,
                new AuthDeclaration("api-key", null, null, null, List.of(
                        new FieldDeclaration("url", true, "API URL", false,
                                             "https://api.example.com", null, null)), null),
                List.of(), List.of(), List.of(), null, null, null));
        var token = service.createSession("test", manifest);

        var setupStatus = new SetupStatusResult("test", "SETUP_REQUIRED",
                                                List.of(new SetupStatusResult.GoalNode("credentials:test", "Enter credentials", "active", null),
                                                        new SetupStatusResult.GoalNode("ready:test", "test ready", "pending", null)),
                                                SetupStatusResult.ActiveGoalContent.credentials("credentials:test", List.of(
                                                        new SetupStatusResult.FormField("url", "API URL", "text", true,
                                                                                        null, null, "https://api.example.com", null, false))),
                                                List.of());
        var html = service.generateFormHtml(token, setupStatus);

        assertThat(html).contains("value=\"https://api.example.com\"");
    }

    @Test
    void generateFormHtml_returns_error_for_unknown_token() {
        var html = service.generateFormHtml("bad-token", numbrrsSetupStatus());

        assertThat(html).contains("Invalid or expired");
    }

    @Test
    void generateFormHtml_returns_error_for_consumed_session() {
        var token = service.createSession("numbrrs", numbrrsManifest());
        service.submitCredentials(token, Map.of("api-key", "real-key"));

        var html = service.generateFormHtml(token, numbrrsSetupStatus());

        assertThat(html).contains("already been submitted");
    }

    @Test
    void generateFormHtml_escapes_xss_in_field_values() {
        var manifest = new ConnectorManifest(new ConnectorDeclaration(
                "xss", "chat", "<script>alert(1)</script>", null,
                new AuthDeclaration("api-key", null, null, null, List.of(
                        new FieldDeclaration("key", true, "Key <b>bold</b>", true,
                                             null, "Help <script>", "ex<ample")), null),
                List.of(), List.of(), List.of(), null, null, null));
        var token = service.createSession("xss", manifest);

        var xssStatus = new SetupStatusResult("xss", "SETUP_REQUIRED",
                                              List.of(new SetupStatusResult.GoalNode("credentials:xss", "Enter credentials", "active", null),
                                                      new SetupStatusResult.GoalNode("ready:xss", "xss ready", "pending", null)),
                                              SetupStatusResult.ActiveGoalContent.credentials("credentials:xss", List.of(
                                                      new SetupStatusResult.FormField("key", "Key <b>bold</b>", "password", true,
                                                                                      "Help <script>", "ex<ample", null, null, false))),
                                              List.of());
        var html = service.generateFormHtml(token, xssStatus);

        assertThat(html).doesNotContain("<script>alert");
        assertThat(html).contains("&" + "lt;script&" + "gt;alert(1)&" + "lt;/script&" + "gt;");
    }

    // --- credential submission ---

    @Test
    void submitCredentials_stores_values_in_credential_store() {
        var token = service.createSession("numbrrs", numbrrsManifest());

        var stored = service.submitCredentials(token, Map.of(
                "api-key", "real-key-123",
                "signing-secret", "real-secret"));

        assertThat(stored).isTrue();
        assertThat(credentialStore.stored).hasSize(2);
        assertThat(credentialStore.stored).anySatisfy(r -> {
            assertThat(r.provider()).isEqualTo("numbrrs.api-key");
            assertThat(r.credential()).isEqualTo("real-key-123");
            assertThat(r.type()).isEqualTo(CredentialType.API_KEY);
        });
        assertThat(credentialStore.stored).anySatisfy(r -> {
            assertThat(r.provider()).isEqualTo("numbrrs.signing-secret");
            assertThat(r.credential()).isEqualTo("real-secret");
        });
    }

    @Test
    void submitCredentials_skips_blank_values() {
        var token = service.createSession("numbrrs", numbrrsManifest());

        service.submitCredentials(token, Map.of("api-key", "real-key", "numbers", ""));

        assertThat(credentialStore.stored).hasSize(1);
    }

    @Test
    void submitCredentials_marks_session_consumed() {
        var token = service.createSession("numbrrs", numbrrsManifest());

        service.submitCredentials(token, Map.of("api-key", "real-key"));

        assertThat(service.session(token).get().consumed()).isTrue();
    }

    @Test
    void submitCredentials_rejects_replay() {
        var token = service.createSession("numbrrs", numbrrsManifest());
        service.submitCredentials(token, Map.of("api-key", "real-key"));

        var replay = service.submitCredentials(token, Map.of("api-key", "different-key"));

        assertThat(replay).isFalse();
        assertThat(credentialStore.stored).hasSize(1);
    }

    @Test
    void submitCredentials_rejects_unknown_token() {
        var result = service.submitCredentials("bad-token", Map.of("key", "value"));

        assertThat(result).isFalse();
        assertThat(credentialStore.stored).isEmpty();
    }

    @Test
    void submitCredentials_uses_bot_token_type_for_bot_token_auth() {
        var manifest = new ConnectorManifest(new ConnectorDeclaration(
                "telegram", "chat", "Telegram", null,
                new AuthDeclaration("bot-token", null, null, null, List.of(
                        new FieldDeclaration("bot-token", true, "Bot token", true, null, null, null)), null),
                List.of(), List.of(), List.of(), null, null, null));
        var token = service.createSession("telegram", manifest);

        service.submitCredentials(token, Map.of("bot-token", "123:ABC"));

        assertThat(credentialStore.stored.getFirst().type()).isEqualTo(CredentialType.BOT_TOKEN);
    }

    // --- credential stored event ---

    @Test
    void submitCredentials_fires_credentialStored_event() {
        var firedEvents = new ArrayList<CredentialStored>();
        var svc = new CredentialFormService(credentialStore, null, null, firedEvents::add);

        var token = svc.createSession("numbrrs", numbrrsManifest());
        svc.submitCredentials(token, Map.of("api-key", "real-key"));

        assertThat(firedEvents).hasSize(1);
        assertThat(firedEvents.getFirst().credentialKey()).isEqualTo("numbrrs");
    }

    @Test
    void submitCredentials_does_not_update_registry_status_directly() {
        var facade = new OAuthConsentServiceTest.StoreBackedFacade(credentialStore, Map.of());
        var registry = new io.casehub.connectors.lifecycle.ConnectorRegistry(facade);
        var firedEvents = new ArrayList<CredentialStored>();
        var svc = new CredentialFormService(credentialStore, facade, registry, firedEvents::add);

        registry.register(numbrrsManifest(), io.casehub.connectors.lifecycle.ConnectorStatus.UNCONFIGURED);

        var token = svc.createSession("numbrrs", numbrrsManifest());
        svc.submitCredentials(token, Map.of("api-key", "real-key"));

        assertThat(registry.status("numbrrs"))
                .isEqualTo(io.casehub.connectors.lifecycle.ConnectorStatus.UNCONFIGURED);
        assertThat(firedEvents).hasSize(1);
    }

    // --- helpers ---

    private static ConnectorManifest numbrrsManifest() {
        return new ConnectorManifest(new ConnectorDeclaration(
                "numbrrs", "mobile",
                "Numbrrs — UK mobile SIM numbers", null,
                new AuthDeclaration("api-key", null, null, null, List.of(
                        new FieldDeclaration("api-key", true, "Numbrrs API key", true, null,
                                "Log in to your Numbrrs dashboard at Settings → API Keys",
                                "nmbr_sk_1a2b3c4d5e6f"),
                        new FieldDeclaration("signing-secret", false, "Signing secret", true, null,
                                "Found alongside the API key", "whsec_abcdef123456"),
                        new FieldDeclaration("numbers", false, "Phone numbers", false, null,
                                "Your allocated UK mobile numbers", "+447700900001,+447700900002")), null),
                List.of(), List.of(), List.of(), null, null, null));
    }

    private static SetupStatusResult numbrrsSetupStatus() {
        return new SetupStatusResult("numbrrs", "SETUP_REQUIRED",
                                     List.of(
                                             new SetupStatusResult.GoalNode("credentials:numbrrs", "Enter credentials", "active",
                                                                            "Provide credentials"),
                                             new SetupStatusResult.GoalNode("ready:numbrrs", "numbrrs ready", "pending", null)),
                                     SetupStatusResult.ActiveGoalContent.credentials("credentials:numbrrs", List.of(
                                             new SetupStatusResult.FormField("api-key", "Numbrrs API key", "password", true,
                                                                             "Log in to your Numbrrs dashboard at Settings → API Keys",
                                                                             "nmbr_sk_1a2b3c4d5e6f", null, null, false),
                                             new SetupStatusResult.FormField("signing-secret", "Signing secret", "password", false,
                                                                             "Found alongside the API key", "whsec_abcdef123456", null, null, false),
                                             new SetupStatusResult.FormField("numbers", "Phone numbers", "text", false,
                                                                             "Your allocated UK mobile numbers", "+447700900001,+447700900002", null, null, false))),
                                     List.of());
    }

    private static ConnectorManifest signalManifest() {
        return new ConnectorManifest(new ConnectorDeclaration(
                "signal", "chat",
                "Signal — secure messaging via signal-cli", null,
                new AuthDeclaration("phone-verify", null, null, null, List.of(
                        new FieldDeclaration("api-url", true, "signal-cli API URL", false, null, "http://localhost:7583", null),
                        new FieldDeclaration("number", true, "Signal phone number", false, "Your phone number in E.164 format", "+447700900001", null)), null),
                List.of(), List.of(), List.of(), null, null, null));
    }


    private static ConnectorManifest signalManifestWithNameField() {
        return new ConnectorManifest(new ConnectorDeclaration(
                "signal", "chat",
                "Signal — secure messaging via signal-cli", null,
                new AuthDeclaration("phone-verify", null, null, null, List.of(
                        new FieldDeclaration("number", true, "Signal phone number", false, null, null, null)), "number"),
                List.of(), List.of(), List.of(), null, null, null));
    }

    @Test
    void submitCredentials_extracts_instance_name_from_name_field() {
        var facade = new InMemoryCredentialFacade(Map.of());
        var store  = new RecordingCredentialStore();
        var svc    = new CredentialFormService(store, facade, null);
        var token  = svc.createSession("signal", signalManifestWithNameField());
        svc.submitCredentials(token, Map.of("number", "+447700900001"));
        assertThat(facade.resolve("signal", "number", "+447700900001"))
                .hasValue("+447700900001");
    }

    @Test
    void submitCredentials_without_name_field_uses_default() {
        var facade = new InMemoryCredentialFacade(Map.of());
        var store  = new RecordingCredentialStore();
        var svc    = new CredentialFormService(store, facade, null);
        var token  = svc.createSession("signal", signalManifest());
        svc.submitCredentials(token, Map.of("number", "+447700900001"));
        assertThat(facade.resolve("signal", "number")).hasValue("+447700900001");
        assertThat(facade.resolve("signal", "number", "+447700900001")).isEmpty();
    }

    static class RecordingCredentialStore implements StaticCredentialStore {
        final List<StaticCredentialRecord> stored = new ArrayList<>();

        @Override
        public void store(StaticCredentialRecord record) {
            stored.add(record);
        }

        @Override
        public Optional<StaticCredentialRecord> find(String actorId, String provider, String tenancyId) {
            return stored.stream()
                    .filter(r -> r.actorId().equals(actorId) && r.provider().equals(provider)
                                 && r.tenancyId().equals(tenancyId))
                    .findFirst();
        }

        @Override
        public List<StaticCredentialRecord> findAll(String actorId, String tenancyId) {
            return stored.stream()
                    .filter(r -> r.actorId().equals(actorId) && r.tenancyId().equals(tenancyId))
                    .toList();
        }

        @Override
        public void delete(String actorId, String provider, String tenancyId) {
            stored.removeIf(r -> r.actorId().equals(actorId) && r.provider().equals(provider)
                                 && r.tenancyId().equals(tenancyId));
        }
    }
}
