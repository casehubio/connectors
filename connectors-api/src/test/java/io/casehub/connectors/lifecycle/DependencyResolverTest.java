package io.casehub.connectors.lifecycle;

import io.casehub.connectors.lifecycle.ConnectorManifest.CapabilityDeclaration;
import io.casehub.connectors.lifecycle.ConnectorManifest.ConnectorDeclaration;
import io.casehub.connectors.lifecycle.ConnectorManifest.RequirementDeclaration;
import io.casehub.connectors.lifecycle.ConnectorManifest.ResourceDeclaration;
import io.casehub.connectors.lifecycle.ProviderManifest.ProviderDeclaration;
import io.casehub.connectors.lifecycle.ResolutionOption.ProviderClientCredentialsOption;
import io.casehub.connectors.lifecycle.ResolutionOption.ProviderOAuthOption;
import io.casehub.connectors.lifecycle.ResolutionOption.ResourceProviderOption;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DependencyResolverTest {

    @Test
    void qualified_requirement_matched_by_qualified_provider() {
        var signal = manifest("signal", "chat",
                List.of(new RequirementDeclaration("sms", null, List.of("receive"), "Verification")),
                List.of());
        var numbrrs = manifest("numbrrs", "mobile",
                List.of(),
                List.of(new CapabilityDeclaration("sms", List.of("receive"))));

        var resolver = new DependencyResolver(List.of(signal, numbrrs));
        var registry = registryWith(Map.of("numbrrs", ConnectorStatus.READY));

        var unmet = resolver.unmetRequirements("signal", registry);
        assertThat(unmet).isEmpty();
    }

    @Test
    void unqualified_provider_satisfies_qualified_requirement() {
        var signal = manifest("signal", "chat",
                List.of(new RequirementDeclaration("sms", null, List.of("receive"), "Verification")),
                List.of());
        var twilio = manifest("twilio", "mobile",
                List.of(),
                List.of(new CapabilityDeclaration("sms")));

        var resolver = new DependencyResolver(List.of(signal, twilio));
        var registry = registryWith(Map.of("twilio", ConnectorStatus.READY));

        var unmet = resolver.unmetRequirements("signal", registry);
        assertThat(unmet).isEmpty();
    }

    @Test
    void no_ready_provider_returns_unmet_with_options() {
        var signal = manifest("signal", "chat",
                List.of(new RequirementDeclaration("sms", null, List.of("receive"), "Verification")),
                List.of());
        var numbrrs = manifest("numbrrs", "mobile",
                List.of(),
                List.of(new CapabilityDeclaration("sms", List.of("receive"))));

        var resolver = new DependencyResolver(List.of(signal, numbrrs));
        var registry = registryWith(Map.of("numbrrs", ConnectorStatus.UNCONFIGURED));

        var unmet = resolver.unmetRequirements("signal", registry);
        assertThat(unmet).hasSize(1);
        assertThat(unmet.getFirst().capability()).isEqualTo("sms");

        var options = unmet.getFirst().options();
        assertThat(options).hasAtLeastOneElementOfType(ResolutionOption.ProviderOption.class);
        assertThat(options).hasAtLeastOneElementOfType(ResolutionOption.ManualOption.class);

        var provider = options.stream()
                .filter(o -> o instanceof ResolutionOption.ProviderOption)
                .map(o -> (ResolutionOption.ProviderOption) o)
                .findFirst().orElseThrow();
        assertThat(provider.connectorId()).isEqualTo("numbrrs");
        assertThat(provider.status()).isEqualTo(ConnectorStatus.UNCONFIGURED);
    }

    @Test
    void manual_option_always_present_in_resolution() {
        var signal = manifest("signal", "chat",
                List.of(new RequirementDeclaration("sms", null, List.of("receive"), "Verification")),
                List.of());

        var resolver = new DependencyResolver(List.of(signal));
        var options = resolver.resolutionOptions("sms", List.of("receive"), registryWith(Map.of()));

        assertThat(options).hasSize(1);
        assertThat(options.getFirst()).isInstanceOf(ResolutionOption.ManualOption.class);
        assertThat(((ResolutionOption.ManualOption) options.getFirst()).capability()).isEqualTo("sms");
    }

    @Test
    void connector_with_no_requirements_has_no_unmet() {
        var telegram = manifest("telegram", "chat", List.of(), List.of());
        var resolver = new DependencyResolver(List.of(telegram));

        var unmet = resolver.unmetRequirements("telegram", registryWith(Map.of()));
        assertThat(unmet).isEmpty();
    }

    @Test
    void provider_missing_required_sub_capability_does_not_match() {
        var consumer = manifest("consumer", "chat",
                List.of(new RequirementDeclaration("sms", null, List.of("receive", "send"), null)),
                List.of());
        var numbrrs = manifest("numbrrs", "mobile",
                List.of(),
                List.of(new CapabilityDeclaration("sms", List.of("receive"))));

        var resolver = new DependencyResolver(List.of(consumer, numbrrs));
        var registry = registryWith(Map.of("numbrrs", ConnectorStatus.READY));

        var unmet = resolver.unmetRequirements("consumer", registry);
        assertThat(unmet).hasSize(1);
    }

    @Test
    void email_as_bootstrap_primitive_resolves_like_sms() {
        var service = manifest("some-service", "chat",
                               List.of(new RequirementDeclaration("email", null, List.of("receive"), "Email verification")),
                               List.of());
        var gmail = manifest("email-google", "email",
                             List.of(),
                             List.of(new CapabilityDeclaration("email", List.of("receive", "send"))));
        var outlook = manifest("email-microsoft", "email",
                               List.of(),
                               List.of(new CapabilityDeclaration("email", List.of("receive", "send"))));

        var resolver = new DependencyResolver(List.of(service, gmail, outlook));

        // Both providers READY — requirement satisfied
        var registry = registryWith(Map.of("email-google", ConnectorStatus.READY, "email-microsoft", ConnectorStatus.READY));
        assertThat(resolver.unmetRequirements("some-service", registry)).isEmpty();

        // Neither READY — unmet, both offered as options + manual
        var emptyRegistry = registryWith(Map.of());
        var unmet         = resolver.unmetRequirements("some-service", emptyRegistry);
        assertThat(unmet).hasSize(1);
        assertThat(unmet.getFirst().capability()).isEqualTo("email");
        assertThat(unmet.getFirst().options()).hasSize(3); // gmail + outlook + manual
    }

    @Test
    void dual_bootstrap_chain_sms_and_email() {
        var service = manifest("full-service", "platform",
                               List.of(
                                       new RequirementDeclaration("sms", null, List.of("receive"), "SMS verification"),
                                       new RequirementDeclaration("email", null, List.of("receive"), "Email verification")),
                               List.of());
        var numbrrs = manifest("numbrrs", "mobile",
                               List.of(),
                               List.of(new CapabilityDeclaration("sms", List.of("receive"))));
        var gmail = manifest("email-google", "email",
                             List.of(),
                             List.of(new CapabilityDeclaration("email", List.of("receive", "send"))));

        var resolver = new DependencyResolver(List.of(service, numbrrs, gmail));

        // Both primitives available
        var registry = registryWith(Map.of("numbrrs", ConnectorStatus.READY, "email-google", ConnectorStatus.READY));
        assertThat(resolver.unmetRequirements("full-service", registry)).isEmpty();

        // Only SMS available — email unmet
        var smsOnly = registryWith(Map.of("numbrrs", ConnectorStatus.READY));
        var unmet   = resolver.unmetRequirements("full-service", smsOnly);
        assertThat(unmet).hasSize(1);
        assertThat(unmet.getFirst().capability()).isEqualTo("email");
    }


    @Test
    void family_oauth_connector_has_unmet_requirement_when_no_token() {
        var googleManifest = new ConnectorManifest(new ConnectorDeclaration(
                "calendar-google", "calendar", "Google Calendar", null,
                new ConnectorManifest.AuthDeclaration("oauth2", "google", null, null, List.of(), null),
                null, null, List.of(new CapabilityDeclaration("calendar")), null, null, null));

        var facade = new InMemoryCredentialFacade(Map.of());
        var resolver = new DependencyResolver(List.of(googleManifest), facade);
        var registry = registryWith(Map.of("calendar-google", ConnectorStatus.UNCONFIGURED));

        var unmet = resolver.unmetRequirements("calendar-google", registry);
        assertThat(unmet).hasSize(1);
        assertThat(unmet.getFirst().capability()).isEqualTo("oauth2");
        assertThat(unmet.getFirst().sub()).containsExactly("google");
        assertThat(unmet.getFirst().options()).hasAtLeastOneElementOfType(ProviderOAuthOption.class);

        var familyOption = unmet.getFirst().options().stream()
                .filter(o -> o instanceof ProviderOAuthOption)
                .map(o -> (ProviderOAuthOption) o)
                .findFirst().orElseThrow();
        assertThat(familyOption.providerId()).isEqualTo("google");
        assertThat(familyOption.memberConnectorIds()).contains("calendar-google");
    }

    @Test
    void family_oauth_connector_has_no_unmet_when_token_present() {
        var googleManifest = new ConnectorManifest(new ConnectorDeclaration(
                "calendar-google", "calendar", "Google Calendar", null,
                new ConnectorManifest.AuthDeclaration("oauth2", "google", null, null, List.of(), null),
                null, null, List.of(new CapabilityDeclaration("calendar")), null, null, null));

        var facade = new InMemoryCredentialFacade(Map.of(
                "google", Map.of("access-token", "valid-token")));
        var resolver = new DependencyResolver(List.of(googleManifest), facade);
        var registry = registryWith(Map.of("calendar-google", ConnectorStatus.READY));

        var unmet = resolver.unmetRequirements("calendar-google", registry);
        assertThat(unmet).isEmpty();
    }

    @Test
    void family_oauth_lists_all_family_members_in_resolution() {
        var calendar = new ConnectorManifest(new ConnectorDeclaration(
                "calendar-google", "calendar", "Google Calendar", null,
                new ConnectorManifest.AuthDeclaration("oauth2", "google", null, null, List.of(), null),
                null, null, null, null, null, null));
        var email = new ConnectorManifest(new ConnectorDeclaration(
                "email-google", "email", "Gmail", null,
                new ConnectorManifest.AuthDeclaration("oauth2", "google", null, null, List.of(), null),
                null, null, null, null, null, null));

        var facade = new InMemoryCredentialFacade(Map.of());
        var resolver = new DependencyResolver(List.of(calendar, email), facade);
        var registry = registryWith(Map.of());

        var unmet = resolver.unmetRequirements("calendar-google", registry);
        var familyOption = unmet.getFirst().options().stream()
                .filter(o -> o instanceof ProviderOAuthOption)
                .map(o -> (ProviderOAuthOption) o)
                .findFirst().orElseThrow();
        assertThat(familyOption.memberConnectorIds()).containsExactlyInAnyOrder("calendar-google", "email-google");
    }

    @Test
    void no_facade_skips_family_oauth_check() {
        var googleManifest = new ConnectorManifest(new ConnectorDeclaration(
                "calendar-google", "calendar", "Google Calendar", null,
                new ConnectorManifest.AuthDeclaration("oauth2", "google", null, null, List.of(), null),
                null, null, null, null, null, null));

        var resolver = new DependencyResolver(List.of(googleManifest));
        var registry = registryWith(Map.of());

        var unmet = resolver.unmetRequirements("calendar-google", registry);
        assertThat(unmet).isEmpty();
    }

    @Test
    void multi_flow_generates_separate_unmet_per_flow() {
        var flows = Map.of(
                "delegated", new ProviderManifest.FlowDeclaration(
                        ProviderManifest.GrantType.AUTHORIZATION_CODE,
                        List.of("User.Read"), null, null),
                "app", new ProviderManifest.FlowDeclaration(
                        ProviderManifest.GrantType.CLIENT_CREDENTIALS,
                        List.of("https://graph.microsoft.com/.default"), null, null));
        var family = new ProviderManifest(new ProviderDeclaration(
                "microsoft", "Microsoft 365", null, ProviderManifest.ConsentStrategy.AGGREGATED,
                null, null, null,
                new ProviderManifest.OAuthDeclaration(null, null, null, null, null, null),
                flows, List.of()));
        var manifest = new ConnectorManifest(new ConnectorDeclaration(
                "chat-teams", "chat", null, null,
                new ConnectorManifest.AuthDeclaration("oauth2", "microsoft", List.of("delegated", "app"), null, null, null),
                null, null, null, null, null, null));
        var facade = new InMemoryCredentialFacade(Map.of());
        var resolver = new DependencyResolver(List.of(manifest), facade,
                                              Map.of("microsoft", family));

        var unmet = resolver.unmetRequirements("chat-teams", new ConnectorRegistry());
        assertThat(unmet).hasSize(2);

        var delegatedReq = unmet.stream()
                                .filter(u -> u.sub().contains("delegated")).findFirst().orElseThrow();
        assertThat(delegatedReq.options().getFirst()).isInstanceOf(ProviderOAuthOption.class);

        var appReq = unmet.stream()
                          .filter(u -> u.sub().contains("app")).findFirst().orElseThrow();
        assertThat(appReq.options().getFirst()).isInstanceOf(ProviderClientCredentialsOption.class);
        var ccOption = (ProviderClientCredentialsOption) appReq.options().getFirst();
        assertThat(ccOption.providerId()).isEqualTo("microsoft");
        assertThat(ccOption.flowName()).isEqualTo("app");
    }

    @Test
    void multi_flow_satisfied_when_delegated_token_and_credentials_present() {
        var flows = Map.of(
                "delegated", new ProviderManifest.FlowDeclaration(
                        ProviderManifest.GrantType.AUTHORIZATION_CODE,
                        List.of("User.Read"), null, null),
                "app", new ProviderManifest.FlowDeclaration(
                        ProviderManifest.GrantType.CLIENT_CREDENTIALS,
                        List.of("https://graph.microsoft.com/.default"), null, null));
        var family = new ProviderManifest(new ProviderDeclaration(
                "microsoft", "Microsoft 365", null, ProviderManifest.ConsentStrategy.AGGREGATED,
                null, null, null,
                new ProviderManifest.OAuthDeclaration(null, null, null, null, null, null),
                flows, List.of()));
        var manifest = new ConnectorManifest(new ConnectorDeclaration(
                "chat-teams", "chat", null, null,
                new ConnectorManifest.AuthDeclaration("oauth2", "microsoft", List.of("delegated", "app"), null, null, null),
                null, null, null, null, null, null));
        var facade = new InMemoryCredentialFacade(Map.of(
                "microsoft", Map.of("access-token", "user-token",
                                    "client-id", "cid", "client-secret", "cs")));
        var resolver = new DependencyResolver(List.of(manifest), facade,
                                              Map.of("microsoft", family));

        var unmet = resolver.unmetRequirements("chat-teams", new ConnectorRegistry());
        assertThat(unmet).isEmpty();
    }

    @Test
    void legacy_single_flow_still_works_without_families_map() {
        var googleManifest = new ConnectorManifest(new ConnectorDeclaration(
                "calendar-google", "calendar", "Google Calendar", null,
                new ConnectorManifest.AuthDeclaration("oauth2", "google", null, null, List.of(), null),
                null, null, List.of(new CapabilityDeclaration("calendar")), null, null, null));
        var facade   = new InMemoryCredentialFacade(Map.of());
        var resolver = new DependencyResolver(List.of(googleManifest), facade);

        var unmet = resolver.unmetRequirements("calendar-google", new ConnectorRegistry());
        assertThat(unmet).hasSize(1);
        assertThat(unmet.getFirst().options().getFirst()).isInstanceOf(ProviderOAuthOption.class);
    }

    @Test
    void per_user_flow_checks_resolver_availability_not_stored_token() {
        var flows = Map.of(
                "delegated", new ProviderManifest.FlowDeclaration(
                        ProviderManifest.GrantType.AUTHORIZATION_CODE,
                        List.of("accounts"), null, true));
        var family = new ProviderManifest(new ProviderDeclaration(
                "truelayer", "TrueLayer", null, ProviderManifest.ConsentStrategy.AGGREGATED,
                null, null, null,
                new ProviderManifest.OAuthDeclaration(null, null, null, null, null, null),
                flows, List.of()));
        var manifest = new ConnectorManifest(new ConnectorDeclaration(
                "truelayer", "bank", null, null,
                new ConnectorManifest.AuthDeclaration("oauth2", "truelayer", List.of("delegated"), null, null, null),
                null, null, null, null, null, null));

        var facade = new InMemoryCredentialFacade(Map.of(
                "truelayer", Map.of("client-id", "cid", "client-secret", "cs")));
        var resolver = new DependencyResolver(List.of(manifest), facade,
                                              Map.of("truelayer", family), java.util.Set.of("truelayer"));

        var unmet = resolver.unmetRequirements("truelayer", new ConnectorRegistry());
        assertThat(unmet).isEmpty();
    }

    @Test
    void per_user_flow_unmet_when_no_resolver_available() {
        var flows = Map.of(
                "delegated", new ProviderManifest.FlowDeclaration(
                        ProviderManifest.GrantType.AUTHORIZATION_CODE,
                        List.of("accounts"), null, true));
        var family = new ProviderManifest(new ProviderDeclaration(
                "truelayer", "TrueLayer", null, ProviderManifest.ConsentStrategy.AGGREGATED,
                null, null, null,
                new ProviderManifest.OAuthDeclaration(null, null, null, null, null, null),
                flows, List.of()));
        var manifest = new ConnectorManifest(new ConnectorDeclaration(
                "truelayer", "bank", null, null,
                new ConnectorManifest.AuthDeclaration("oauth2", "truelayer", List.of("delegated"), null, null, null),
                null, null, null, null, null, null));

        var facade = new InMemoryCredentialFacade(Map.of());
        var resolver = new DependencyResolver(List.of(manifest), facade,
                                              Map.of("truelayer", family), java.util.Set.of());

        var unmet = resolver.unmetRequirements("truelayer", new ConnectorRegistry());
        assertThat(unmet).hasSize(1);
        assertThat(unmet.getFirst().options().getFirst())
                .isInstanceOf(ProviderOAuthOption.class);
    }

    @Test
    void resourceOptions_returns_matching_providers_with_status_and_operations() {
        var provider = new ConnectorManifest(new ConnectorDeclaration(
                "sqlite-store", "document", "SQLite document store", null, null, null, null, null,
                List.of(new ResourceDeclaration("document-store", List.of("read", "write", "query"))),
                null, null));
        var unrelated = manifest("telegram", "chat", List.of(), List.of());

        var resolver = new DependencyResolver(List.of(provider, unrelated));
        var registry = registryWith(Map.of("sqlite-store", ConnectorStatus.READY));

        var options = resolver.resourceOptions("document-store", registry);
        assertThat(options).hasSize(1);
        assertThat(options.getFirst()).isInstanceOf(ResourceProviderOption.class);

        var rpo = (ResourceProviderOption) options.getFirst();
        assertThat(rpo.connectorId()).isEqualTo("sqlite-store");
        assertThat(rpo.status()).isEqualTo(ConnectorStatus.READY);
        assertThat(rpo.operations()).containsExactly("read", "write", "query");
    }

    @Test
    void resource_requirement_satisfied_when_provider_ready() {
        var consumer = new ConnectorManifest(new ConnectorDeclaration(
                "mindmap-service", "project", "MindMap service", null, null, null,
                List.of(new RequirementDeclaration(null, "document-store", List.of(), "Needs storage")),
                null, null, null, null));
        var provider = new ConnectorManifest(new ConnectorDeclaration(
                "sqlite-store", "document", "SQLite document store", null, null, null, null, null,
                List.of(new ResourceDeclaration("document-store", List.of("read", "write"))),
                null, null));

        var resolver = new DependencyResolver(List.of(consumer, provider));
        var registry = registryWith(Map.of("sqlite-store", ConnectorStatus.READY));

        var unmet = resolver.unmetRequirements("mindmap-service", registry);
        assertThat(unmet).isEmpty();
    }

    @Test
    void resource_requirement_unmet_when_provider_unconfigured() {
        var consumer = new ConnectorManifest(new ConnectorDeclaration(
                "mindmap-service", "project", "MindMap service", null, null, null,
                List.of(new RequirementDeclaration(null, "document-store", List.of(), "Needs storage")),
                null, null, null, null));
        var provider = new ConnectorManifest(new ConnectorDeclaration(
                "sqlite-store", "document", "SQLite document store", null, null, null, null, null,
                List.of(new ResourceDeclaration("document-store", List.of("read", "write"))),
                null, null));

        var resolver = new DependencyResolver(List.of(consumer, provider));
        var registry = registryWith(Map.of("sqlite-store", ConnectorStatus.UNCONFIGURED));

        var unmet = resolver.unmetRequirements("mindmap-service", registry);
        assertThat(unmet).hasSize(1);
        assertThat(unmet.getFirst().resource()).isEqualTo("document-store");
        assertThat(unmet.getFirst().capability()).isNull();

        var options = unmet.getFirst().options();
        assertThat(options).hasSize(1);
        assertThat(options.getFirst()).isInstanceOf(ResourceProviderOption.class);

        var rpo = (ResourceProviderOption) options.getFirst();
        assertThat(rpo.connectorId()).isEqualTo("sqlite-store");
        assertThat(rpo.status()).isEqualTo(ConnectorStatus.UNCONFIGURED);
    }

    @Test
    void resource_requirement_unmet_with_no_provider_on_classpath() {
        var consumer = new ConnectorManifest(new ConnectorDeclaration(
                "mindmap-service", "project", "MindMap service", null, null, null,
                List.of(new RequirementDeclaration(null, "document-store", List.of(), "Needs storage")),
                null, null, null, null));

        var resolver = new DependencyResolver(List.of(consumer));
        var registry = registryWith(Map.of());

        var unmet = resolver.unmetRequirements("mindmap-service", registry);
        assertThat(unmet).hasSize(1);
        assertThat(unmet.getFirst().resource()).isEqualTo("document-store");
        assertThat(unmet.getFirst().options()).isEmpty();
    }


    private static ConnectorManifest manifest(String id, String platform,
            List<RequirementDeclaration> requires,
            List<CapabilityDeclaration> provides) {
        return new ConnectorManifest(new ConnectorDeclaration(
                id, platform, id + " connector", null, null, null,
                requires.isEmpty() ? null : requires,
                provides.isEmpty() ? null : provides,
                null, null, null));
    }

    private static ConnectorRegistry registryWith(Map<String, ConnectorStatus> entries) {
        var registry = new ConnectorRegistry();
        entries.forEach((id, status) ->
                registry.register(new ConnectorManifest(new ConnectorDeclaration(
                        id, "test", "", null, null, null, null, null, null, null, null)), status));
        return registry;
    }
}
