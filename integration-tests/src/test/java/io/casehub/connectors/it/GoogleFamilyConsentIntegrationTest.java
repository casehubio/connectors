package io.casehub.connectors.it;

import io.casehub.connectors.lifecycle.ConnectorManifest;
import io.casehub.connectors.lifecycle.ConnectorManifest.AuthDeclaration;
import io.casehub.connectors.lifecycle.ConnectorManifest.CapabilityDeclaration;
import io.casehub.connectors.lifecycle.ConnectorManifest.ConnectorDeclaration;

import io.casehub.connectors.lifecycle.ConnectorRegistry;
import io.casehub.connectors.lifecycle.ConnectorStatus;
import io.casehub.connectors.lifecycle.DependencyResolver;
import io.casehub.connectors.lifecycle.PersistentCredentialFacade;
import io.casehub.connectors.lifecycle.ResolutionOption.ProviderOAuthOption;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class GoogleFamilyConsentIntegrationTest {

    @TempDir
    Path tempDir;

    @Test
    void family_consent_activates_all_google_connectors() {
        var facade = new PersistentCredentialFacade(tempDir.resolve("credentials.yaml"));
        var provider = googleProvider();
        var enrichedManifests = buildEnrichedGoogleManifests(provider);

        assertThat(enrichedManifests).hasSize(4);
        for (var m : enrichedManifests) {
            assertThat(m.connector().auth().oauth()).isNotNull();
            assertThat(m.connector().credentialKey()).isEqualTo("google");
        }

        var registry = new ConnectorRegistry(facade);
        registry.register(provider, ConnectorStatus.UNCONFIGURED);
        for (var m : enrichedManifests) {
            registry.register(m, ConnectorStatus.UNCONFIGURED);
        }

        var allForResolver = new java.util.ArrayList<>(enrichedManifests);
        allForResolver.add(0, provider);
        var resolver = new DependencyResolver(allForResolver, facade);
        for (var m : enrichedManifests) {
            assertThat(resolver.unmetRequirements(m.connector().id(), registry))
                    .as("Before consent: " + m.connector().id()).hasSize(1);
        }

        facade.store("google", "client-id", "test-client-id");
        facade.store("google", "client-secret", "test-secret");
        facade.store("google", "access-token", "ya29.test-access");
        facade.store("google", "refresh-token", "1//test-refresh");
        facade.store("google", "expires-at", Instant.now().plusSeconds(3600).toString());
        facade.store("google", "granted-scopes", "calendar.readonly drive.readonly gmail.readonly contacts.readonly");

        registry.updateStatusByCredentialKey("google");

        var googleConnectors = registry.all().stream()
                .filter(r -> "google".equals(r.manifest().connector().credentialKey()))
                .toList();
        assertThat(googleConnectors).hasSize(5);

        for (var r : googleConnectors) {
            assertThat(resolver.unmetRequirements(r.manifest().connector().id(), registry))
                    .as("After consent: " + r.manifest().connector().id()).isEmpty();
        }
    }

    @Test
    void dependency_resolver_shows_unmet_before_consent() {
        var facade = new PersistentCredentialFacade(tempDir.resolve("credentials.yaml"));
        var provider = googleProvider();
        var enrichedManifests = buildEnrichedGoogleManifests(provider);
        var registry = new ConnectorRegistry(facade);
        registry.register(provider, ConnectorStatus.UNCONFIGURED);
        for (var m : enrichedManifests) {
            registry.register(m, ConnectorStatus.UNCONFIGURED);
        }

        var allForResolver = new java.util.ArrayList<>(enrichedManifests);
        allForResolver.add(0, provider);
        var resolver = new DependencyResolver(allForResolver, facade);
        var unmet = resolver.unmetRequirements("calendar-google", registry);

        assertThat(unmet).hasSize(1);
        assertThat(unmet.getFirst().capability()).isEqualTo("oauth2");
        assertThat(unmet.getFirst().sub()).containsExactly("google");
        assertThat(unmet.getFirst().options())
                .hasAtLeastOneElementOfType(ProviderOAuthOption.class);
    }

    private static ConnectorManifest googleProvider() {
        var oauth = new ConnectorManifest.OAuthDeclaration(
                "https://accounts.google.com/o/oauth2/v2/auth",
                "https://oauth2.googleapis.com/token",
                "{callback-base-url}/oauth/callback/google",
                List.of("https://www.googleapis.com/auth/calendar.readonly",
                        "https://www.googleapis.com/auth/calendar.events",
                        "https://www.googleapis.com/auth/drive.readonly",
                        "https://www.googleapis.com/auth/drive.file",
                        "https://www.googleapis.com/auth/gmail.readonly",
                        "https://www.googleapis.com/auth/gmail.modify",
                        "https://www.googleapis.com/auth/contacts.readonly",
                        "https://www.googleapis.com/auth/contacts"),
                "offline", "consent");
        var fields = List.of(
                new ConnectorManifest.FieldDeclaration("client-id", false, "Google OAuth2 client ID", false, null, null, null),
                new ConnectorManifest.FieldDeclaration("client-secret", true, "Google OAuth2 client secret", true, null, null, null));
        var auth = new AuthDeclaration("oauth2", null, null, oauth, fields, null,
                ConnectorManifest.ConsentStrategy.INCREMENTAL, null, null, null, null);
        return new ConnectorManifest(new ConnectorDeclaration(
                "google", null, "Google Workspace — shared OAuth2 consent", null,
                auth, null, null, null, null, null, null));
    }

    private static List<ConnectorManifest> buildEnrichedGoogleManifests(ConnectorManifest provider) {
        var providerAuth = provider.connector().auth();
        return List.of(
                enrichedGoogleManifest("calendar-google", "calendar", "Google Calendar",
                        List.of(new CapabilityDeclaration("calendar")), providerAuth),
                enrichedGoogleManifest("document-google", "document", "Google Drive",
                        List.of(new CapabilityDeclaration("document", List.of("files", "folders", "search", "sharing"))), providerAuth),
                enrichedGoogleManifest("contacts-google", "contacts", "Google Contacts",
                        List.of(new CapabilityDeclaration("contacts", List.of("read", "groups", "write"))), providerAuth),
                enrichedGoogleManifest("email-google", "email", "Gmail",
                        List.of(new CapabilityDeclaration("email", List.of("receive", "search"))), providerAuth));
    }

    private static ConnectorManifest enrichedGoogleManifest(String id, String platform,
            String description, List<CapabilityDeclaration> provides, AuthDeclaration providerAuth) {
        var auth = new AuthDeclaration("oauth2", "google", null, providerAuth.oauth(),
                providerAuth.fields(), null, providerAuth.consent(), providerAuth.consoleUrl(),
                providerAuth.consoleLabel(), providerAuth.instructions(), providerAuth.flowDeclarations());
        return new ConnectorManifest(new ConnectorDeclaration(
                id, platform, description, null,
                auth, null, null, provides, null, null, null));
    }
}
