package io.casehub.connectors.lifecycle;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProviderManifestTest {

    private static final ObjectMapper MAPPER = JsonMapper.builder(new YAMLFactory())
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
            .configure(MapperFeature.ACCEPT_CASE_INSENSITIVE_ENUMS, true)
            .build();

    @Test
    void parses_google_family_manifest() throws Exception {
        var yaml = """
                provider:
                  id: google
                  description: "Google Workspace"
                  consent: incremental
                  oauth:
                    auth-url: "https://accounts.google.com/o/oauth2/v2/auth"
                    token-url: "https://oauth2.googleapis.com/token"
                    redirect-uri: "{callback-base-url}/oauth/callback/google"
                    scopes:
                      - "https://www.googleapis.com/auth/calendar.readonly"
                      - "https://www.googleapis.com/auth/drive.readonly"
                    access-type: offline
                    prompt: consent
                  fields:
                    - name: client-id
                      sensitive: false
                      description: "Google OAuth2 client ID"
                    - name: client-secret
                      description: "Google OAuth2 client secret"
                """;
        var family = MAPPER.readValue(yaml, ProviderManifest.class);
        assertThat(family.provider().id()).isEqualTo("google");
        assertThat(family.provider().consent()).isEqualTo(ProviderManifest.ConsentStrategy.INCREMENTAL);
        assertThat(family.provider().oauth().authUrl()).isEqualTo("https://accounts.google.com/o/oauth2/v2/auth");
        assertThat(family.provider().oauth().tokenUrl()).isEqualTo("https://oauth2.googleapis.com/token");
        assertThat(family.provider().oauth().scopes()).containsExactly(
                "https://www.googleapis.com/auth/calendar.readonly",
                "https://www.googleapis.com/auth/drive.readonly");
        assertThat(family.provider().oauth().accessType()).isEqualTo("offline");
        assertThat(family.provider().oauth().prompt()).isEqualTo("consent");
        assertThat(family.provider().fields()).hasSize(2);
        assertThat(family.provider().fields().get(0).name()).isEqualTo("client-id");
        assertThat(family.provider().fields().get(0).isSensitive()).isFalse();
        assertThat(family.provider().fields().get(1).name()).isEqualTo("client-secret");
        assertThat(family.provider().fields().get(1).isSensitive()).isTrue();
    }

    @Test
    void parses_microsoft_family_manifest_with_aggregated_consent() throws Exception {
        var yaml = """
                provider:
                  id: microsoft
                  description: "Microsoft 365"
                  consent: aggregated
                  oauth:
                    auth-url: "https://login.microsoftonline.com/{tenant-id}/oauth2/v2/authorize"
                    token-url: "https://login.microsoftonline.com/{tenant-id}/oauth2/v2/token"
                    redirect-uri: "{callback-base-url}/oauth/callback/microsoft"
                    scopes:
                      - "Calendars.ReadWrite"
                      - "Mail.Read"
                  fields:
                    - name: tenant-id
                      sensitive: false
                      description: "Azure AD tenant ID"
                    - name: client-id
                      sensitive: false
                      description: "Azure AD app client ID"
                    - name: client-secret
                      description: "Azure AD client secret"
                """;
        var family = MAPPER.readValue(yaml, ProviderManifest.class);
        assertThat(family.provider().consent()).isEqualTo(ProviderManifest.ConsentStrategy.AGGREGATED);
        assertThat(family.provider().fields()).hasSize(3);
        assertThat(family.provider().fields().get(0).name()).isEqualTo("tenant-id");
    }

    @Test
    void parses_family_manifest_with_named_flows() throws Exception {
        var yaml = """
                   provider:
                     id: microsoft
                     description: "Microsoft 365"
                     consent: aggregated
                     oauth:
                       auth-url: "https://login.microsoftonline.com/{tenant-id}/oauth2/v2/authorize"
                       token-url: "https://login.microsoftonline.com/{tenant-id}/oauth2/v2/token"
                       redirect-uri: "{callback-base-url}/oauth/callback/microsoft"
                     flows:
                       delegated:
                         grant: authorization_code
                         scopes:
                           - "Calendars.ReadWrite"
                           - "Mail.Read"
                       application:
                         grant: client_credentials
                         scopes:
                           - "https://graph.microsoft.com/.default"
                       bot:
                         grant: client_credentials
                         scopes:
                           - "https://api.botframework.com/.default"
                         token-url: "https://login.microsoftonline.com/botframework.com/oauth2/v2.0/token"
                     fields:
                       - name: tenant-id
                         sensitive: false
                       - name: client-id
                         sensitive: false
                       - name: client-secret
                   """;
        var family = MAPPER.readValue(yaml, ProviderManifest.class);
        assertThat(family.provider().id()).isEqualTo("microsoft");
        assertThat(family.provider().flows()).hasSize(3);

        var delegated = family.provider().flows().get("delegated");
        assertThat(delegated.grant()).isEqualTo(ProviderManifest.GrantType.AUTHORIZATION_CODE);
        assertThat(delegated.scopes()).containsExactly("Calendars.ReadWrite", "Mail.Read");
        assertThat(delegated.tokenUrl()).isNull();

        var app = family.provider().flows().get("application");
        assertThat(app.grant()).isEqualTo(ProviderManifest.GrantType.CLIENT_CREDENTIALS);
        assertThat(app.scopes()).containsExactly("https://graph.microsoft.com/.default");

        var bot = family.provider().flows().get("bot");
        assertThat(bot.grant()).isEqualTo(ProviderManifest.GrantType.CLIENT_CREDENTIALS);
        assertThat(bot.tokenUrl()).isEqualTo("https://login.microsoftonline.com/botframework.com/oauth2/v2.0/token");
    }

    @Test
    void family_manifest_without_flows_has_null_flows() throws Exception {
        var yaml = """
                   provider:
                     id: google
                     description: "Google Workspace"
                     consent: incremental
                     oauth:
                       auth-url: "https://accounts.google.com/o/oauth2/v2/auth"
                       token-url: "https://oauth2.googleapis.com/token"
                       redirect-uri: "{callback-base-url}/oauth/callback/google"
                       scopes:
                         - "https://www.googleapis.com/auth/calendar.readonly"
                       access-type: offline
                       prompt: consent
                     fields:
                       - name: client-id
                         sensitive: false
                       - name: client-secret
                   """;
        var family = MAPPER.readValue(yaml, ProviderManifest.class);
        assertThat(family.provider().flows()).isNull();
        assertThat(family.provider().oauth().scopes()).containsExactly(
                "https://www.googleapis.com/auth/calendar.readonly");
    }

    @Test
    void parses_flow_with_per_user_flag() throws Exception {
        var yaml = """
                   provider:
                     id: truelayer-test
                     description: "Test"
                     consent: aggregated
                     oauth:
                       auth-url: "https://auth.example.com"
                       token-url: "https://auth.example.com/token"
                       redirect-uri: "http://localhost/callback"
                     flows:
                       delegated:
                         grant: authorization_code
                         scopes:
                           - accounts
                         per-user: true
                       app:
                         grant: client_credentials
                         scopes:
                           - "https://api.example.com/.default"
                     fields:
                       - name: client-id
                         sensitive: false
                   """;
        var family    = MAPPER.readValue(yaml, ProviderManifest.class);
        var delegated = family.provider().flows().get("delegated");
        assertThat(delegated.isPerUser()).isTrue();

        var app = family.provider().flows().get("app");
        assertThat(app.isPerUser()).isFalse();
    }

    @Test
    void flow_without_per_user_defaults_to_false() throws Exception {
        var yaml = """
                   provider:
                     id: google-test
                     description: "Test"
                     consent: incremental
                     oauth:
                       auth-url: "https://accounts.google.com"
                       token-url: "https://oauth2.googleapis.com/token"
                       redirect-uri: "http://localhost/callback"
                     flows:
                       delegated:
                         grant: authorization_code
                         scopes:
                           - calendar.readonly
                     fields:
                       - name: client-id
                         sensitive: false
                   """;
        var family = MAPPER.readValue(yaml, ProviderManifest.class);
        assertThat(family.provider().flows().get("delegated").isPerUser()).isFalse();
    }


    @Test
    void parses_console_metadata_fields() throws Exception {
        var yaml = """
                provider:
                  id: google
                  description: "Google Workspace"
                  consent: incremental
                  console-url: "https://console.cloud.google.com/apis/credentials"
                  console-label: "Google Cloud Console"
                  instructions: "Create an OAuth 2.0 Client ID in the APIs & Services section"
                  oauth:
                    auth-url: "https://accounts.google.com/o/oauth2/v2/auth"
                    token-url: "https://oauth2.googleapis.com/token"
                    redirect-uri: "{callback-base-url}/oauth/callback/google"
                  fields:
                    - name: client-id
                      sensitive: false
                    - name: client-secret
                """;
        var family = MAPPER.readValue(yaml, ProviderManifest.class);
        assertThat(family.provider().consoleUrl()).isEqualTo("https://console.cloud.google.com/apis/credentials");
        assertThat(family.provider().consoleLabel()).isEqualTo("Google Cloud Console");
        assertThat(family.provider().instructions()).isEqualTo("Create an OAuth 2.0 Client ID in the APIs & Services section");
    }

    @Test
    void console_metadata_fields_are_optional() throws Exception {
        var yaml = """
                provider:
                  id: test
                  description: "Test"
                  consent: aggregated
                  oauth:
                    auth-url: "https://auth.example.com"
                    token-url: "https://auth.example.com/token"
                    redirect-uri: "http://localhost/callback"
                  fields:
                    - name: client-id
                      sensitive: false
                """;
        var family = MAPPER.readValue(yaml, ProviderManifest.class);
        assertThat(family.provider().consoleUrl()).isNull();
        assertThat(family.provider().consoleLabel()).isNull();
        assertThat(family.provider().instructions()).isNull();
    }

    @Test
    void constructor_arg_value_variant_works() {
        var arg = new ConnectorManifest.ConstructorArg(null, null, "literal-string");
        assertThat(arg.value()).isEqualTo("literal-string");
        assertThat(arg.field()).isNull();
        assertThat(arg.bean()).isNull();
    }

    @Test
    void constructor_arg_rejects_zero_set() {
        assertThatThrownBy(() -> new ConnectorManifest.ConstructorArg(null, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("exactly one");
    }

    @Test
    void constructor_arg_rejects_two_set() {
        assertThatThrownBy(() -> new ConnectorManifest.ConstructorArg("field", "bean", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("exactly one");
    }

    @Test
    void constructor_arg_rejects_field_and_value() {
        assertThatThrownBy(() -> new ConnectorManifest.ConstructorArg("field", null, "value"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("exactly one");
    }

    @Test
    void bean_declaration_qualifier_parses() throws Exception {
        var yaml = """
                connector:
                  id: test
                  platform: test
                  produces:
                    - class: com.example.Foo
                      type: platform
                      qualifier: my-qualifier
                      constructor-args:
                        - value: hello
                """;
        var manifest = MAPPER.readValue(yaml, ConnectorManifest.class);
        assertThat(manifest.connector().produces().get(0).qualifier()).isEqualTo("my-qualifier");
        assertThat(manifest.connector().produces().get(0).constructorArgs().get(0).value()).isEqualTo("hello");
    }

    @Test
    void credentialKey_returns_family_when_set() {
        var auth = new ConnectorManifest.AuthDeclaration("oauth2", "google", null, null, null, null);
        var decl = new ConnectorManifest.ConnectorDeclaration(
                "calendar-google", "calendar", "desc", null, auth, null, null, null, null, null, null);
        assertThat(decl.credentialKey()).isEqualTo("google");
    }

    @Test
    void credentialKey_returns_id_when_no_family() {
        var auth = new ConnectorManifest.AuthDeclaration("api-key", null, null, null, null, null);
        var decl = new ConnectorManifest.ConnectorDeclaration(
                "numbrrs", "mobile", "desc", null, auth, null, null, null, null, null, null);
        assertThat(decl.credentialKey()).isEqualTo("numbrrs");
    }

    @Test
    void credentialKey_returns_id_when_no_auth() {
        var decl = new ConnectorManifest.ConnectorDeclaration(
                "some-id", "test", "desc", null, null, null, null, null, null, null, null);
        assertThat(decl.credentialKey()).isEqualTo("some-id");
    }

    @Test
    void auth_declaration_parses_inline_oauth() throws Exception {
        var yaml = """
                connector:
                  id: github
                  platform: project
                  auth:
                    type: oauth2
                    oauth:
                      auth-url: "https://github.com/login/oauth/authorize"
                      token-url: "https://github.com/login/oauth/access_token"
                      redirect-uri: "{callback-base-url}/oauth/callback/github"
                      scopes:
                        - "repo"
                        - "project"
                    fields:
                      - name: client-id
                        sensitive: false
                        description: "GitHub OAuth client ID"
                """;
        var manifest = MAPPER.readValue(yaml, ConnectorManifest.class);
        assertThat(manifest.connector().auth().oauth()).isNotNull();
        assertThat(manifest.connector().auth().oauth().authUrl()).isEqualTo("https://github.com/login/oauth/authorize");
        assertThat(manifest.connector().auth().oauth().scopes()).containsExactly("repo", "project");
        assertThat(manifest.connector().auth().family()).isNull();
    }

    @Test
    void auth_declaration_parses_flows_list() throws Exception {
        var yaml = """
                   connector:
                     id: chat-teams
                     platform: chat
                     auth:
                       type: oauth2
                       family: microsoft
                       flows:
                         - delegated
                         - application
                         - bot
                     provides:
                       - capability: chat
                   """;
        var manifest = MAPPER.readValue(yaml, ConnectorManifest.class);
        assertThat(manifest.connector().auth().flows())
                .containsExactly("delegated", "application", "bot");
        assertThat(manifest.connector().auth().family()).isEqualTo("microsoft");
    }

    @Test
    void auth_declaration_without_flows_has_null_flows() throws Exception {
        var yaml = """
                   connector:
                     id: calendar-google
                     platform: calendar
                     auth:
                       type: oauth2
                       family: google
                     provides:
                       - capability: calendar
                   """;
        var manifest = MAPPER.readValue(yaml, ConnectorManifest.class);
        assertThat(manifest.connector().auth().flows()).isNull();
    }

}
