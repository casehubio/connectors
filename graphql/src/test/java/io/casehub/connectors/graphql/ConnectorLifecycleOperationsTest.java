package io.casehub.connectors.graphql;

import io.casehub.connectors.graphql.dto.ConnectorDiscoverResult;
import io.casehub.connectors.graphql.dto.ConnectorHealthResult;
import io.casehub.connectors.graphql.dto.SetupStatusResult;
import io.casehub.connectors.intervention.InterventionQueue;
import io.casehub.connectors.lifecycle.ConnectorManifest;
import io.casehub.connectors.lifecycle.ConnectorManifest.AuthDeclaration;
import io.casehub.connectors.lifecycle.ConnectorManifest.BeanDeclaration;
import io.casehub.connectors.lifecycle.ConnectorManifest.ConnectorDeclaration;
import io.casehub.connectors.lifecycle.ConnectorManifest.FieldDeclaration;
import io.casehub.connectors.lifecycle.ConnectorManifest.HealthDeclaration;
import io.casehub.connectors.lifecycle.ConnectorRegistry;
import io.casehub.connectors.lifecycle.ConnectorStatus;
import io.casehub.connectors.lifecycle.InMemoryCredentialFacade;
import io.casehub.connectors.lifecycle.ProviderCredentialFacade;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;


class ConnectorLifecycleOperationsTest {

    private ConnectorRegistry registry;
    private ProviderCredentialFacade credentialFacade;
    private ConnectorLifecycleOperations operations;

    private static ConnectorManifest numbrrsManifest() {
        return new ConnectorManifest(new ConnectorDeclaration(
                "numbrrs", "mobile",
                "Numbrrs — UK mobile SIM numbers", null,
                new AuthDeclaration("api-key", null, null, null, List.of(
                        new FieldDeclaration("api-key", true, "API key", true, null, null, null),
                        new FieldDeclaration("signing-secret", false, "Signing secret", true, null, null, null),
                        new FieldDeclaration("numbers", false, "Phone numbers", false, null, null, null)), null),
                List.of(new BeanDeclaration("io.casehub.connectors.mobile.numbrrs.NumbrrsMobilePlatform",
                        null, "platform", null, null)),
                List.of(), List.of(), null, null, null));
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

    private static ConnectorManifest signalManifestWithNameField() {
        return new ConnectorManifest(new ConnectorDeclaration(
                "signal", "chat",
                "Signal via signal-cli-rest-api", null,
                new AuthDeclaration("phone-verify", null, null, null, List.of(
                        new FieldDeclaration("api-url", true, "signal-cli API URL", false, null, null, null),
                        new FieldDeclaration("number", true, "Phone number", false, null, null, null)), "number"),
                List.of(new BeanDeclaration("io.casehub.connectors.chat.signal.SignalChatPlatform",
                                            null, "platform", null, null)),
                List.of(), List.of(), null,
                "playbooks/signal-registration.yaml", null));
    }


    private static ConnectorManifest googleCalendarManifest() {
        var oauth = new ConnectorManifest.OAuthDeclaration(
                "https://accounts.google.com/o/oauth2/v2/auth",
                "https://oauth2.googleapis.com/token",
                "{callback-base-url}/oauth/callback/google",
                List.of("https://www.googleapis.com/auth/calendar.readonly"),
                "offline", "consent");
        return new ConnectorManifest(new ConnectorDeclaration(
                "calendar-google", "calendar",
                "Google Calendar", null,
                new AuthDeclaration("oauth2", "google", null, oauth,
                                    List.of(new FieldDeclaration("access-token", "OAuth access token")), null),
                List.of(), List.of(), List.of(), null, null, null));
    }


    @BeforeEach
    void setUp() {
        registry = new ConnectorRegistry();
        credentialFacade = new InMemoryCredentialFacade(Map.of(
                "numbrrs", Map.of("api-key", "test-key-123"),
                "telegram", Map.of("bot-token", "123:ABC", "webhook-secret", "secret")));

        registry.register(numbrrsManifest(), ConnectorStatus.READY);
        registry.register(telegramManifest(), ConnectorStatus.READY);
        registry.register(signalManifest(), ConnectorStatus.UNCONFIGURED);

        operations = new ConnectorLifecycleOperations(registry, credentialFacade);
    }

    // --- connector_discover ---

    @Test
    void discover_returns_all_connectors() {
        var result = operations.connectorDiscover(null);

        assertThat(result.connectors()).hasSize(3);
        assertThat(result.connectors()).extracting(ConnectorDiscoverResult.DiscoveredConnector::id)
                .containsExactlyInAnyOrder("numbrrs", "telegram", "signal");
    }

    @Test
    void discover_filters_by_platform() {
        var result = operations.connectorDiscover("chat");

        assertThat(result.connectors()).hasSize(2);
        assertThat(result.connectors()).extracting(ConnectorDiscoverResult.DiscoveredConnector::id)
                .containsExactlyInAnyOrder("telegram", "signal");
    }

    @Test
    void discover_includes_field_classification() {
        var result = operations.connectorDiscover(null);
        var numbrrs = result.connectors().stream()
                .filter(c -> c.id().equals("numbrrs")).findFirst().orElseThrow();

        assertThat(numbrrs.requiredFields()).containsExactly("api-key");
        assertThat(numbrrs.optionalFields()).containsExactlyInAnyOrder("signing-secret", "numbers");
    }

    @Test
    void discover_reports_missing_fields_for_unconfigured() {
        var result = operations.connectorDiscover(null);
        var signal = result.connectors().stream()
                .filter(c -> c.id().equals("signal")).findFirst().orElseThrow();

        assertThat(signal.status()).isEqualTo(ConnectorStatus.UNCONFIGURED);
        assertThat(signal.missingFields()).containsExactlyInAnyOrder("api-url", "number");
    }

    @Test
    void discover_reports_status_and_auth_type() {
        var result = operations.connectorDiscover(null);
        var telegram = result.connectors().stream()
                .filter(c -> c.id().equals("telegram")).findFirst().orElseThrow();

        assertThat(telegram.status()).isEqualTo(ConnectorStatus.READY);
        assertThat(telegram.authType()).isEqualTo("bot-token");
        assertThat(telegram.setupPlaybook()).isEqualTo("playbooks/telegram-webhook-setup.yaml");
    }

    @Test
    void discover_returns_empty_for_unknown_platform() {
        var result = operations.connectorDiscover("bank");

        assertThat(result.connectors()).isEmpty();
    }

    // --- connector_status ---

    @Test
    void status_returns_detailed_credential_info() {
        var results = operations.connectorStatus("telegram");

        assertThat(results).hasSize(1);
        var status = results.getFirst();
        assertThat(status.id()).isEqualTo("telegram");
        assertThat(status.status()).isEqualTo(ConnectorStatus.READY);

        assertThat(status.credentials()).containsKeys("bot-token", "api-url", "webhook-secret");

        var botToken = status.credentials().get("bot-token");
        assertThat(botToken.configured()).isTrue();
        assertThat(botToken.source()).isEqualTo("CREDENTIAL_STORE");

        var apiUrl = status.credentials().get("api-url");
        assertThat(apiUrl.configured()).isFalse();
        assertThat(apiUrl.defaultValue()).isEqualTo("https://api.telegram.org");
    }

    @Test
    void status_returns_all_when_no_id() {
        var results = operations.connectorStatus(null);

        assertThat(results).hasSize(3);
    }

    @Test
    void status_throws_for_unknown_connector() {
        assertThatThrownBy(() -> operations.connectorStatus("unknown"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unknown");
    }

    @Test
    void status_includes_setup_playbook_and_health() {
        var results = operations.connectorStatus("telegram");
        var status = results.getFirst();

        assertThat(status.setupPlaybook()).isEqualTo("playbooks/telegram-webhook-setup.yaml");
        assertThat(status.healthEndpoint()).isEqualTo("{api-url}/bot{bot-token}/getMe");
    }

    // --- connector_setup ---

    @Test
    void setup_validates_configured_connector() {
        var result = operations.connectorSetup("numbrrs", false, false);

        assertThat(result.connectorId()).isEqualTo("numbrrs");
        assertThat(result.success()).isTrue();
        assertThat(result.message()).contains("configured");
    }

    @Test
    void setup_reports_missing_credentials() {
        var result = operations.connectorSetup("signal", false, false);

        assertThat(result.success()).isFalse();
        assertThat(result.missingFields()).containsExactlyInAnyOrder("api-url", "number");
    }

    @Test
    void setup_dry_run_does_not_modify_state() {
        var result = operations.connectorSetup("signal", false, true);

        assertThat(result.success()).isFalse();
        assertThat(result.dryRun()).isTrue();
        assertThat(result.missingFields()).isNotEmpty();
    }

    @Test
    void setup_throws_for_unknown_connector() {
        assertThatThrownBy(() -> operations.connectorSetup("unknown", false, false))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void setup_delegates_to_executor() {
        credentialFacade = new InMemoryCredentialFacade(Map.of(
                "numbrrs", Map.of("api-key", "test-key-123")));
        registry         = new ConnectorRegistry(credentialFacade);
        registry.register(numbrrsManifest(), ConnectorStatus.UNCONFIGURED);
        var executor = new ConnectorSetupExecutor(registry, credentialFacade, null);
        operations = new ConnectorLifecycleOperations(registry, credentialFacade, null, null, executor);

        var result = operations.connectorSetup("numbrrs", false, false);

        assertThat(result.success()).isTrue();
        assertThat(result.message()).contains("no setup playbook");
        assertThat(registry.status("numbrrs")).isEqualTo(ConnectorStatus.READY);
    }


    // --- connector_health ---

    @Test
    void health_returns_configured_connectors() {
        var result = operations.connectorHealth();

        assertThat(result.connectors()).extracting(ConnectorHealthResult.ConnectorHealthEntry::id)
                .containsExactlyInAnyOrder("numbrrs", "telegram");
        assertThat(result.connectors()).allSatisfy(e ->
                assertThat(e.status()).isEqualTo(ConnectorStatus.READY));
    }

    @Test
    void health_excludes_unconfigured_connectors() {
        var result = operations.connectorHealth();

        assertThat(result.connectors()).extracting(ConnectorHealthResult.ConnectorHealthEntry::id)
                .doesNotContain("signal");
    }

    @Test
    void health_includes_health_endpoint_when_declared() {
        var result = operations.connectorHealth();
        var telegram = result.connectors().stream()
                .filter(e -> e.id().equals("telegram")).findFirst().orElseThrow();

        assertThat(telegram.healthEndpoint()).isEqualTo("{api-url}/bot{bot-token}/getMe");
    }

    @Test
    void health_reports_null_endpoint_when_not_declared() {
        var result = operations.connectorHealth();
        var numbrrs = result.connectors().stream()
                .filter(e -> e.id().equals("numbrrs")).findFirst().orElseThrow();

        assertThat(numbrrs.healthEndpoint()).isNull();
    }

// --- credential_input ---

    @Test
    void credentialInput_returns_form_url_with_token() {
        var store       = new CredentialFormServiceTest.RecordingCredentialStore();
        var formService = new CredentialFormService(store);
        var ops         = new ConnectorLifecycleOperations(registry, credentialFacade, formService);

        var result = ops.credentialInput("numbrrs");

        assertThat(result.connectorId()).isEqualTo("numbrrs");
        assertThat(result.formUrl()).startsWith("/api/connectors/lifecycle/credential-form?token=");
        assertThat(result.message()).contains("never appear");
    }

    @Test
    void credentialInput_throws_for_unknown_connector() {
        var store       = new CredentialFormServiceTest.RecordingCredentialStore();
        var formService = new CredentialFormService(store);
        var ops         = new ConnectorLifecycleOperations(registry, credentialFacade, formService);

        assertThatThrownBy(() -> ops.credentialInput("unknown"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unknown");
    }

    @Test
    void credentialInput_returns_error_when_form_service_unavailable() {
        var ops = new ConnectorLifecycleOperations(registry, credentialFacade);

        var result = ops.credentialInput("numbrrs");

        assertThat(result.connectorId()).isEqualTo("numbrrs");
        assertThat(result.formUrl()).isNull();
        assertThat(result.message()).contains("not available");
    }

// --- credential_input OAuth branching ---

    @Test
    void credentialInput_returns_oauth_url_for_oauth2_connector() {
        registry.register(googleCalendarManifest(), ConnectorStatus.UNCONFIGURED);

        var oauthFacade = new InMemoryCredentialFacade(Map.of(
                "google", Map.of("client-id", "test-client-id", "client-secret", "test-secret")));
        var oauthConfigs = new io.casehub.connectors.lifecycle.OAuthConfigRegistry(Map.of(
                "google", new io.casehub.connectors.lifecycle.OAuthConfigRegistry.OAuthConfig(
                        googleCalendarManifest().connector().auth().oauth(),
                        ConnectorManifest.ConsentStrategy.INCREMENTAL)));
        var consentService = new OAuthConsentServiceTest.TestableOAuthConsentService(
                oauthConfigs, oauthFacade, new CredentialFormServiceTest.RecordingCredentialStore(),
                registry, "http://localhost:8080");
        var store = new CredentialFormServiceTest.RecordingCredentialStore();
        var formService = new CredentialFormService(store);
        var ops = new ConnectorLifecycleOperations(registry, oauthFacade, formService, consentService);

        var result = ops.credentialInput("calendar-google");

        assertThat(result.connectorId()).isEqualTo("calendar-google");
        assertThat(result.formUrl()).contains("accounts.google.com");
        assertThat(result.formUrl()).contains("client_id=test-client-id");
        assertThat(result.message()).contains("OAuth");
    }

    @Test
    void credentialInput_returns_form_url_for_non_oauth_connector() {
        var store = new CredentialFormServiceTest.RecordingCredentialStore();
        var formService = new CredentialFormService(store);
        var ops = new ConnectorLifecycleOperations(registry, credentialFacade, formService, null);

        var result = ops.credentialInput("numbrrs");

        assertThat(result.connectorId()).isEqualTo("numbrrs");
        assertThat(result.formUrl()).startsWith("/api/connectors/lifecycle/credential-form?token=");
    }

    @Test
    void setupRequestIntervention_submits_and_returns_request() {
        var ops = new ConnectorLifecycleOperations(registry, credentialFacade,
                                                   null, null, null, new InterventionQueue(Duration.ofMinutes(10)));
        var result = ops.setupRequestIntervention(
                "https://accounts.google.com/captcha", "CAPTCHA challenge", "/tmp/captcha.png");
        assertThat(result.id()).startsWith("intv-");
        assertThat(result.url()).isEqualTo("https://accounts.google.com/captcha");
        assertThat(result.reason()).isEqualTo("CAPTCHA challenge");
        assertThat(result.screenshotRef()).isEqualTo("/tmp/captcha.png");
        assertThat(result.submittedAt()).isNotNull();
    }

    @Test
    void setupPendingInterventions_returns_empty_when_none() {
        var ops = new ConnectorLifecycleOperations(registry, credentialFacade,
                                                   null, null, null, new InterventionQueue(Duration.ofMinutes(10)));
        var result = ops.setupPendingInterventions();
        assertThat(result.interventions()).isEmpty();
    }

    @Test
    void setupPendingInterventions_returns_submitted_requests() {
        var queue = new InterventionQueue(Duration.ofMinutes(10));
        var ops = new ConnectorLifecycleOperations(registry, credentialFacade,
                                                   null, null, null, queue);
        queue.submit("https://a.com", "CAPTCHA", null);
        queue.submit("https://b.com", "Login", "/tmp/login.png");
        var result = ops.setupPendingInterventions();
        assertThat(result.interventions()).hasSize(2);
    }

    @Test
    void setupResolveIntervention_resolves_and_returns_true() {
        var queue = new InterventionQueue(Duration.ofMinutes(10));
        var ops = new ConnectorLifecycleOperations(registry, credentialFacade,
                                                   null, null, null, queue);
        var submitted = queue.submit("https://example.com", "CAPTCHA", null);
        var result    = ops.setupResolveIntervention(submitted.id());
        assertThat(result.resolved()).isTrue();
        assertThat(result.interventionId()).isEqualTo(submitted.id());
    }

    @Test
    void setupResolveIntervention_returns_false_for_unknown_id() {
        var ops = new ConnectorLifecycleOperations(registry, credentialFacade,
                                                   null, null, null, new InterventionQueue(Duration.ofMinutes(10)));
        var result = ops.setupResolveIntervention("intv-nonexistent");
        assertThat(result.resolved()).isFalse();
        assertThat(result.interventionId()).isEqualTo("intv-nonexistent");
    }

    @Test
    void setupAwaitCallback_returns_completed_on_fast_callback() {
        var facade = new InMemoryCredentialFacade(Map.of(
                "numbrrs", Map.of("api-key", "test-key", "access-token", "tok-123")));
        var reg = new ConnectorRegistry();
        reg.register(numbrrsManifest(), ConnectorStatus.READY);
        var authWaiter = new BrowserAuthWaiter(facade);
        var queue      = new InterventionQueue(Duration.ofMinutes(10));
        var ops = new ConnectorLifecycleOperations(reg, facade,
                                                   null, null, null, queue, authWaiter);

        var result = ops.setupAwaitCallback("numbrrs", 5, "https://oauth.example.com/auth");
        assertThat(result.status()).isEqualTo("completed");
        assertThat(result.credentialKey()).isEqualTo("numbrrs");
        assertThat(result.interventionId()).isNull();
    }

    @Test
    void setupAwaitCallback_returns_intervention_on_timeout() {
        var authWaiter = new BrowserAuthWaiter(credentialFacade);
        var queue      = new InterventionQueue(Duration.ofMinutes(10));
        var ops = new ConnectorLifecycleOperations(registry, credentialFacade,
                                                   null, null, null, queue, authWaiter);

        var result = ops.setupAwaitCallback("numbrrs", 1, "https://oauth.example.com/auth");
        assertThat(result.status()).isEqualTo("intervention_requested");
        assertThat(result.interventionId()).startsWith("intv-");
        assertThat(result.url()).isEqualTo("https://oauth.example.com/auth");
    }

    @Test
    void setupAwaitCallback_throws_for_unknown_connector() {
        var authWaiter = new BrowserAuthWaiter(credentialFacade);
        var queue      = new InterventionQueue(Duration.ofMinutes(10));
        var ops = new ConnectorLifecycleOperations(registry, credentialFacade,
                                                   null, null, null, queue, authWaiter);

        assertThatThrownBy(() -> ops.setupAwaitCallback("unknown", 5, "https://example.com"))
                .isInstanceOf(IllegalArgumentException.class);
    }



    @Test
    void connectorSetupStatus_returns_goal_chain() {
        var result = operations.connectorSetupStatus("numbrrs");
        assertThat(result.connectorId()).isEqualTo("numbrrs");
        assertThat(result.status()).isEqualTo("READY");
        assertThat(result.goals()).isNotEmpty();
        assertThat(result.goals()).anyMatch(g -> g.id().startsWith("credentials:"));
        assertThat(result.goals()).anyMatch(g -> g.id().startsWith("ready:"));
    }

    @Test
    void connectorSetupStatus_shows_unconfigured_connector() {
        var result = operations.connectorSetupStatus("signal");
        assertThat(result.status()).isEqualTo("SETUP_REQUIRED");
        assertThat(result.goals()).anyMatch(g -> "active".equals(g.status()) || "pending".equals(g.status()));
        assertThat(result.activeGoal()).isNotNull();
        assertThat(result.activeGoal().type()).isEqualTo("credentials");
        assertThat(result.activeGoal().fields()).isNotEmpty();
        assertThat(result.activeGoal().fields().stream().map(f -> f.name()).toList())
                .contains("api-url", "number");
    }

    @Test
    void connectorSetupStatus_shows_satisfied_credentials() {
        var result = operations.connectorSetupStatus("numbrrs");
        var credGoal = result.goals().stream()
                .filter(g -> g.id().startsWith("credentials:"))
                .findFirst().orElseThrow();
        assertThat(credGoal.status()).isEqualTo("satisfied");
    }

    @Test
    void connectorSetupStatus_activeGoal_null_when_all_satisfied() {
        var result = operations.connectorSetupStatus("numbrrs");
        assertThat(result.status()).isEqualTo("READY");
        assertThat(result.activeGoal()).isNull();
    }

    @Test
    void connectorSetupStatus_uses_goal_registry_for_resolution_candidates() {
        var goalRegistry = new io.casehub.desiredstate.goal.InMemoryGoalRegistry();
        goalRegistry.register(io.casehub.desiredstate.goal.GoalDefinition.builder("signal-registered")
                                                                         .requires(List.of(io.casehub.desiredstate.goal.GoalRequirement.capability("signal-number", null)))
                                                                         .build());
        goalRegistry.register(io.casehub.desiredstate.goal.GoalDefinition.builder("signal-phone-manual")
                                                                         .description("Enter a phone number manually")
                                                                         .provides(java.util.Set.of("signal-number"))
                                                                         .priority(10)
                                                                         .build());
        goalRegistry.register(io.casehub.desiredstate.goal.GoalDefinition.builder("signal-phone-from-provider")
                                                                         .description("Select from a configured SMS provider")
                                                                         .provides(java.util.Set.of("signal-number"))
                                                                         .requires(List.of(io.casehub.desiredstate.goal.GoalRequirement.capability("sms", "receive")))
                                                                         .priority(5)
                                                                         .build());

        io.casehub.desiredstate.goal.GoalStateEvaluator evaluator = goal -> false;

        var ops = new ConnectorLifecycleOperations(registry, credentialFacade,
                                                   null, null, null, new InterventionQueue(Duration.ofMinutes(10)),
                                                   null, goalRegistry, evaluator);

        var result = ops.connectorSetupStatus("signal");

        assertThat(result.goals()).anyMatch(g -> g.id().equals("capability:signal-number"));

        var capGoal = result.goals().stream()
                            .filter(g -> g.id().equals("capability:signal-number"))
                            .findFirst().orElseThrow();
        assertThat(capGoal.status()).isEqualTo("blocked");

        assertThat(result.activeGoal()).isNotNull();
        assertThat(result.activeGoal().type()).isEqualTo("capability");
        assertThat(result.activeGoal().candidates()).hasSize(2);
        assertThat(result.activeGoal().candidates().stream().map(c -> c.goalName()).toList())
                .containsExactlyInAnyOrder("signal-phone-manual", "signal-phone-from-provider");

        var manual = result.activeGoal().candidates().stream()
                           .filter(c -> c.goalName().equals("signal-phone-manual"))
                           .findFirst().orElseThrow();
        assertThat(manual.available()).isTrue();
        assertThat(manual.description()).isEqualTo("Enter a phone number manually");

        var fromProvider = result.activeGoal().candidates().stream()
                                 .filter(c -> c.goalName().equals("signal-phone-from-provider"))
                                 .findFirst().orElseThrow();
        assertThat(fromProvider.available()).isFalse();
        assertThat(fromProvider.unmetRequires()).containsExactly("sms/receive");
    }

    @Test
    void setupStatus_selectNumber_includesAvailableNumbersAsOptions() {
        var signalCreds = new InMemoryCredentialFacade(Map.of(
                "numbrrs", Map.of("api-key", "test-key-123"),
                "telegram", Map.of("bot-token", "123:ABC", "webhook-secret", "secret"),
                "signal", Map.of("api-url", "http://localhost:8080", "number", "+447700900099")));

        var goalDef = io.casehub.desiredstate.goal.GoalDefinition.builder("signal-phone-from-provider")
                                                                 .description("Select from a configured SMS provider")
                                                                 .achieve(List.of(new io.casehub.yaml.step.catalog.ResolvedStep.PluginStep(
                                                                         null, "select-number",
                                                                         Map.of("capability", "number-info", "label", "Choose a number"),
                                                                         Map.of())))
                                                                 .build();

        var goalRegistry = new io.casehub.desiredstate.goal.InMemoryGoalRegistry();
        goalRegistry.register(goalDef);

        io.casehub.desiredstate.goal.GoalStateEvaluator evaluator = goal -> false;

        io.casehub.desiredstate.goal.GoalPlanner planner = (target, reg, state) ->
                                                                   new io.casehub.desiredstate.goal.ResolvedGoalGraph(
                                                                           List.of(new io.casehub.desiredstate.goal.ResolvedGoal(goalDef, false)),
                                                                           List.of());

        var mobilePlatformService = new io.casehub.connectors.mobile.spi.MobilePlatformService(List.of(
                new StubMobilePlatform("numbrrs", List.of(
                        new io.casehub.connectors.mobile.model.PhoneNumber("n1", "+447700900001",
                                                                           java.util.Set.of(io.casehub.connectors.mobile.model.NumberCapability.SMS),
                                                                           io.casehub.connectors.mobile.model.NumberStatus.READY),
                        new io.casehub.connectors.mobile.model.PhoneNumber("n2", "+447700900002",
                                                                           java.util.Set.of(io.casehub.connectors.mobile.model.NumberCapability.SMS),
                                                                           io.casehub.connectors.mobile.model.NumberStatus.READY)))));

        var ops = new ConnectorLifecycleOperations(registry, signalCreds,
                                                   null, null, null, new InterventionQueue(Duration.ofMinutes(10)),
                                                   null, goalRegistry, evaluator, planner, mobilePlatformService);

        var result = ops.connectorSetupStatus("signal");

        assertThat(result.activeGoal()).isNotNull();
        assertThat(result.activeGoal().type()).isEqualTo("setup");
        var steps = result.activeGoal().steps();
        assertThat(steps).isNotEmpty();
        var selectStep = steps.stream()
                              .filter(s -> s.id().equals("select-number"))
                              .findFirst().orElseThrow();
        @SuppressWarnings("unchecked")
        var options = (java.util.List<String>) selectStep.uiParams().get("options");
        assertThat(options).containsExactly("+447700900001", "+447700900002");
    }


    @Test
    void connectorSetupStatus_editableFields_resolves_via_reference() {
        var creds = new InMemoryCredentialFacade(Map.of(
                "signal", Map.of("api-url", "http://localhost:8080", "number", "via:numbrrs"),
                "numbrrs", Map.of("api-key", "test-key", "numbers", "+447700900001")));
        var reg = new ConnectorRegistry();
        reg.register(signalManifest(), ConnectorStatus.READY);
        reg.register(numbrrsManifest(), ConnectorStatus.READY);
        var ops = new ConnectorLifecycleOperations(reg, creds);

        var result = ops.connectorSetupStatus("signal");

        @SuppressWarnings("unchecked")
        var editableFields = (List<io.casehub.connectors.graphql.dto.SetupStatusResult.FormField>) result.variables().get("editableFields");
        var numberField = editableFields.stream().filter(f -> f.name().equals("number")).findFirst().orElseThrow();
        assertThat(numberField.value()).isEqualTo("+447700900001");
        assertThat(numberField.source()).isEqualTo("via:numbrrs");
    }

    @Test
    void connectorSetupStatus_editableFields_via_field_includes_provider_options() {
        var creds = new InMemoryCredentialFacade(Map.of(
                "signal", Map.of("api-url", "http://localhost:8080", "number", "via:numbrrs"),
                "numbrrs", Map.of("api-key", "test-key", "numbers", "+447700900001")));
        var reg = new ConnectorRegistry();
        reg.register(signalManifest(), ConnectorStatus.READY);
        reg.register(numbrrsManifest(), ConnectorStatus.READY);
        var ops = new ConnectorLifecycleOperations(reg, creds);

        var result = ops.connectorSetupStatus("signal");

        @SuppressWarnings("unchecked")
        var editableFields = (List<SetupStatusResult.FormField>) result.variables().get("editableFields");
        var numberField = editableFields.stream().filter(f -> f.name().equals("number")).findFirst().orElseThrow();
        assertThat(numberField.providerOptions()).isNotNull();
        assertThat(numberField.providerOptions()).isNotEmpty();
        assertThat(numberField.providerOptions().stream().map(SetupStatusResult.ProviderOption::connectorId).toList())
                .contains("numbrrs");
    }


    @Test
    void connectorSetupStatus_editableFields_falls_back_to_raw_via_when_unresolvable() {
        var creds = new InMemoryCredentialFacade(Map.of(
                "signal", Map.of("api-url", "http://localhost:8080", "number", "via:unknown-provider")));
        var reg = new ConnectorRegistry();
        reg.register(signalManifest(), ConnectorStatus.READY);
        var ops = new ConnectorLifecycleOperations(reg, creds);

        var result = ops.connectorSetupStatus("signal");

        @SuppressWarnings("unchecked")
        var editableFields = (List<io.casehub.connectors.graphql.dto.SetupStatusResult.FormField>) result.variables().get("editableFields");
        var numberField = editableFields.stream().filter(f -> f.name().equals("number")).findFirst().orElseThrow();
        assertThat(numberField.value()).isEqualTo("via:unknown-provider");
        assertThat(numberField.source()).isEqualTo("via:unknown-provider");
    }

    @Test
    void connectorSetupStatus_editableFields_no_source_when_no_via_prefix() {
        var creds = new InMemoryCredentialFacade(Map.of(
                "signal", Map.of("api-url", "http://localhost:8080", "number", "+447700900099")));
        var reg = new ConnectorRegistry();
        reg.register(signalManifest(), ConnectorStatus.READY);
        var ops = new ConnectorLifecycleOperations(reg, creds);

        var result = ops.connectorSetupStatus("signal");

        @SuppressWarnings("unchecked")
        var editableFields = (List<io.casehub.connectors.graphql.dto.SetupStatusResult.FormField>) result.variables().get("editableFields");
        var numberField = editableFields.stream().filter(f -> f.name().equals("number")).findFirst().orElseThrow();
        assertThat(numberField.value()).isEqualTo("+447700900099");
        assertThat(numberField.source()).isNull();
    }

    @Test
    void connectorSetupStatus_includes_nameField_in_variables() {
        var creds = new InMemoryCredentialFacade(Map.of(
                "signal", Map.of("api-url", "http://localhost:8080", "number", "+447700900001")));
        var reg = new ConnectorRegistry();
        reg.register(signalManifestWithNameField(), ConnectorStatus.READY);
        var ops = new ConnectorLifecycleOperations(reg, creds);

        var result = ops.connectorSetupStatus("signal");

        assertThat(result.variables()).containsKey("nameField");
        assertThat(result.variables().get("nameField")).isEqualTo("number");
        assertThat(result.variables()).containsKey("nameFieldLabel");
        assertThat(result.variables().get("nameFieldLabel")).isEqualTo("Phone number");
    }

    @Test
    void connectorSetupStatus_credential_form_filters_required_or_non_sensitive() {
        var reg = new ConnectorRegistry();
        reg.register(telegramManifest(), ConnectorStatus.UNCONFIGURED);
        var creds = new InMemoryCredentialFacade(Map.of());
        var ops   = new ConnectorLifecycleOperations(reg, creds);

        var result = ops.connectorSetupStatus("telegram");

        assertThat(result.activeGoal()).isNotNull();
        assertThat(result.activeGoal().type()).isEqualTo("credentials");
        var fieldNames = result.activeGoal().fields().stream().map(f -> f.name()).toList();
        assertThat(fieldNames).contains("bot-token");
        assertThat(fieldNames).contains("api-url");
        assertThat(fieldNames).doesNotContain("webhook-secret");
    }


    static class StubMobilePlatform implements io.casehub.connectors.mobile.spi.MobilePlatform {
        private final String                                               platformId;
        private final List<io.casehub.connectors.mobile.model.PhoneNumber> numbers;

        StubMobilePlatform(String id, List<io.casehub.connectors.mobile.model.PhoneNumber> numbers) {
            this.platformId = id;
            this.numbers    = numbers;
        }

        @Override
        public String id()                           {return platformId;}

        @Override
        public boolean supports(Class<?> capability) {return NumberInfo.class.equals(capability);}

        @Override
        public Sms sms()                             {throw new UnsupportedOperationException();}

        @Override
        public VoiceCall voiceCall()                 {throw new UnsupportedOperationException();}

        @Override
        public VoiceCallControl voiceCallControl()   {throw new UnsupportedOperationException();}

        @Override
        public Voicemail voicemail()                 {throw new UnsupportedOperationException();}

        @Override
        public Messaging messaging()                 {throw new UnsupportedOperationException();}

        @Override
        public NumberInfo numberInfo() {
            return new NumberInfo() {
                @Override
                public List<io.casehub.connectors.mobile.model.PhoneNumber> listNumbers()               {return numbers;}

                @Override
                public io.casehub.connectors.mobile.model.NumberCapabilities lookup(String phoneNumber) {throw new UnsupportedOperationException();}
            };
        }

        @Override
        public NumberProvisioning numberProvisioning() {throw new UnsupportedOperationException();}
    }
}
