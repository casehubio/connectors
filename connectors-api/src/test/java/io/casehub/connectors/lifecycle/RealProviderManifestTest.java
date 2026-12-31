package io.casehub.connectors.lifecycle;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RealProviderManifestTest {

    @Test
    void google_provider_loads_from_classpath_as_connector() {
        var manifests = ConnectorManifestLoader.discoverFromClasspath();
        var google = manifests.stream()
                              .filter(m -> "google".equals(m.connector().id()))
                              .findFirst().orElseThrow();
        assertThat(google.connector().auth().consent()).isEqualTo(ConnectorManifest.ConsentStrategy.INCREMENTAL);
        assertThat(google.connector().auth().oauth().authUrl()).contains("accounts.google.com");
        assertThat(google.connector().auth().oauth().scopes()).contains(
                "https://www.googleapis.com/auth/calendar.readonly",
                "https://www.googleapis.com/auth/drive.readonly",
                "https://www.googleapis.com/auth/gmail.readonly",
                "https://www.googleapis.com/auth/contacts.readonly");
        assertThat(google.connector().auth().fields()).hasSize(2);
        assertThat(google.connector().auth().fields().get(0).name()).isEqualTo("client-id");
    }

    @Test
    void microsoft_provider_loads_from_classpath_as_connector() {
        var manifests = ConnectorManifestLoader.discoverFromClasspath();
        var ms = manifests.stream()
                          .filter(m -> "microsoft".equals(m.connector().id()))
                          .findFirst().orElseThrow();
        assertThat(ms.connector().auth().consent()).isEqualTo(ConnectorManifest.ConsentStrategy.AGGREGATED);
        assertThat(ms.connector().auth().oauth().authUrl()).contains("login.microsoftonline.com");
        assertThat(ms.connector().auth().fields()).hasSize(3);
        assertThat(ms.connector().auth().fields().stream().map(ConnectorManifest.FieldDeclaration::name).toList())
                .containsExactly("tenant-id", "client-id", "client-secret");
    }

    @Test
    void microsoft_provider_has_three_named_flow_declarations() {
        var manifests = ConnectorManifestLoader.discoverFromClasspath();
        var microsoft = manifests.stream()
                                 .filter(m -> "microsoft".equals(m.connector().id()))
                                 .findFirst().orElseThrow();
        assertThat(microsoft.connector().auth().flowDeclarations()).hasSize(3);
        assertThat(microsoft.connector().auth().flowDeclarations()).containsKeys("delegated", "app", "bot");

        var delegated = microsoft.connector().auth().flowDeclarations().get("delegated");
        assertThat(delegated.grant()).isEqualTo(ConnectorManifest.GrantType.AUTHORIZATION_CODE);
        assertThat(delegated.scopes()).contains("Calendars.ReadWrite", "Mail.Read", "Mail.Send");

        var app = microsoft.connector().auth().flowDeclarations().get("app");
        assertThat(app.grant()).isEqualTo(ConnectorManifest.GrantType.CLIENT_CREDENTIALS);
        assertThat(app.scopes()).containsExactly("https://graph.microsoft.com/.default");

        var bot = microsoft.connector().auth().flowDeclarations().get("bot");
        assertThat(bot.grant()).isEqualTo(ConnectorManifest.GrantType.CLIENT_CREDENTIALS);
        assertThat(bot.tokenUrl()).contains("botframework.com");
    }

    @Test
    void google_provider_has_no_flow_declarations() {
        var manifests = ConnectorManifestLoader.discoverFromClasspath();
        var google = manifests.stream()
                              .filter(m -> "google".equals(m.connector().id()))
                              .findFirst().orElseThrow();
        assertThat(google.connector().auth().flowDeclarations()).isNull();
    }

    @Test
    void github_provider_loads_from_classpath_as_connector() {
        var manifests = ConnectorManifestLoader.discoverFromClasspath();
        var github = manifests.stream()
                              .filter(m -> "github".equals(m.connector().id()))
                              .findFirst().orElseThrow();
        assertThat(github.connector().auth().consent()).isEqualTo(ConnectorManifest.ConsentStrategy.AGGREGATED);
        assertThat(github.connector().auth().oauth().authUrl()).contains("github.com");
        assertThat(github.connector().auth().fields()).hasSize(2);
    }
}
