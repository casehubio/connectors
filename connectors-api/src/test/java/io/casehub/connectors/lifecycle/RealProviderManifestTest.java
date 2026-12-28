package io.casehub.connectors.lifecycle;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RealProviderManifestTest {

    @Test
    void google_family_loads_from_classpath() {
        var families = ProviderManifestLoader.discover();
        assertThat(families).containsKey("google");
        var google = families.get("google");
        assertThat(google.provider().consent()).isEqualTo(ProviderManifest.ConsentStrategy.INCREMENTAL);
        assertThat(google.provider().oauth().authUrl()).contains("accounts.google.com");
        assertThat(google.provider().oauth().scopes()).contains(
                "https://www.googleapis.com/auth/calendar.readonly",
                "https://www.googleapis.com/auth/drive.readonly",
                "https://www.googleapis.com/auth/gmail.readonly",
                "https://www.googleapis.com/auth/contacts.readonly");
        assertThat(google.provider().fields()).hasSize(2);
        assertThat(google.provider().fields().get(0).name()).isEqualTo("client-id");
    }

    @Test
    void microsoft_family_loads_from_classpath() {
        var families = ProviderManifestLoader.discover();
        assertThat(families).containsKey("microsoft");
        var ms = families.get("microsoft");
        assertThat(ms.provider().consent()).isEqualTo(ProviderManifest.ConsentStrategy.AGGREGATED);
        assertThat(ms.provider().oauth().authUrl()).contains("login.microsoftonline.com");
        assertThat(ms.provider().oauth().scopes()).isNull();
        assertThat(ms.provider().fields()).hasSize(3);
        assertThat(ms.provider().fields().stream().map(ConnectorManifest.FieldDeclaration::name).toList())
                .containsExactly("tenant-id", "client-id", "client-secret");
    }

    @Test
    void microsoft_family_has_three_named_flows() {
        var families  = ProviderManifestLoader.discover();
        var microsoft = families.get("microsoft");
        assertThat(microsoft).isNotNull();
        assertThat(microsoft.provider().flows()).hasSize(3);
        assertThat(microsoft.provider().flows()).containsKeys("delegated", "app", "bot");

        var delegated = microsoft.provider().flows().get("delegated");
        assertThat(delegated.grant()).isEqualTo(ProviderManifest.GrantType.AUTHORIZATION_CODE);
        assertThat(delegated.scopes()).contains("Calendars.ReadWrite", "Mail.Read", "Mail.Send");

        var app = microsoft.provider().flows().get("app");
        assertThat(app.grant()).isEqualTo(ProviderManifest.GrantType.CLIENT_CREDENTIALS);
        assertThat(app.scopes()).containsExactly("https://graph.microsoft.com/.default");

        var bot = microsoft.provider().flows().get("bot");
        assertThat(bot.grant()).isEqualTo(ProviderManifest.GrantType.CLIENT_CREDENTIALS);
        assertThat(bot.tokenUrl()).contains("botframework.com");
    }

    @Test
    void google_family_has_no_flows() {
        var families = ProviderManifestLoader.discover();
        var google   = families.get("google");
        assertThat(google.provider().flows()).isNull();
    }

    @Test
    void twilio_family_loads_from_classpath() {
        var families = ProviderManifestLoader.discover();
        assertThat(families).containsKey("twilio");
        var twilio = families.get("twilio");
        assertThat(twilio.provider().oauth()).isNull();
        assertThat(twilio.provider().flows()).isNull();
        assertThat(twilio.provider().fields()).hasSize(2);
    }


}
