package io.casehub.connectors.lifecycle;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConnectorManifestTest {

    private static final JsonMapper MAPPER = JsonMapper.builder(new YAMLFactory())
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
            .configure(MapperFeature.ACCEPT_CASE_INSENSITIVE_ENUMS, true)
            .build();

    @Test
    void parses_minimal_manifest() throws Exception {
        var yaml = """
                connector:
                  id: test
                  platform: chat
                  description: "Test connector"
                  auth:
                    type: api-key
                    fields:
                      - name: api-key
                        description: "The API key"
                  produces:
                    - class: com.example.TestPlatform
                      type: platform
                """;
        var manifest = MAPPER.readValue(yaml, ConnectorManifest.class);

        assertThat(manifest.connector().id()).isEqualTo("test");
        assertThat(manifest.connector().platform()).isEqualTo("chat");
        assertThat(manifest.connector().auth().type()).isEqualTo("api-key");
        assertThat(manifest.connector().auth().fields()).hasSize(1);
        assertThat(manifest.connector().auth().fields().getFirst().name()).isEqualTo("api-key");
        assertThat(manifest.connector().auth().fields().getFirst().isRequired()).isTrue();
        assertThat(manifest.connector().auth().fields().getFirst().isSensitive()).isTrue();
        assertThat(manifest.connector().produces()).hasSize(1);
        assertThat(manifest.connector().produces().getFirst().className()).isEqualTo("com.example.TestPlatform");
    }

    @Test
    void parses_full_manifest_with_constructor_args_and_defaults() throws Exception {
        var yaml = """
                connector:
                  id: telegram
                  platform: chat
                  description: "Telegram Bot API"
                  auth:
                    type: bot-token
                    fields:
                      - name: bot-token
                        description: "Bot token"
                      - name: api-url
                        required: false
                        sensitive: false
                        default: "https://api.telegram.org"
                        description: "API base URL"
                  produces:
                    - class: com.example.BotClient
                      type: client
                      constructor-args:
                        - field: api-url
                    - class: com.example.ChatPlatform
                      type: platform
                      constructor-args:
                        - bean: com.example.BotClient
                        - field: bot-token
                  setup-playbook: playbooks/telegram-setup.yaml
                  health:
                    endpoint: "{api-url}/bot{bot-token}/getMe"
                    interval: "30s"
                """;
        var manifest = MAPPER.readValue(yaml, ConnectorManifest.class);

        assertThat(manifest.connector().id()).isEqualTo("telegram");
        assertThat(manifest.connector().setupPlaybook()).isEqualTo("playbooks/telegram-setup.yaml");
        assertThat(manifest.connector().health().endpoint()).contains("{api-url}");
        assertThat(manifest.connector().health().interval()).isEqualTo("30s");

        var apiUrl = manifest.connector().auth().fields().get(1);
        assertThat(apiUrl.isRequired()).isFalse();
        assertThat(apiUrl.isSensitive()).isFalse();
        assertThat(apiUrl.defaultValue()).isEqualTo("https://api.telegram.org");

        var clientBean = manifest.connector().produces().getFirst();
        assertThat(clientBean.constructorArgs()).hasSize(1);
        assertThat(clientBean.constructorArgs().getFirst().field()).isEqualTo("api-url");

        var platformBean = manifest.connector().produces().get(1);
        assertThat(platformBean.constructorArgs()).hasSize(2);
        assertThat(platformBean.constructorArgs().getFirst().bean()).isEqualTo("com.example.BotClient");
        assertThat(platformBean.constructorArgs().get(1).field()).isEqualTo("bot-token");
    }

    @Test
    void field_declaration_defaults_required_and_sensitive_to_true() {
        var field = new ConnectorManifest.FieldDeclaration("test-key", "A test key");
        assertThat(field.isRequired()).isTrue();
        assertThat(field.isSensitive()).isTrue();
        assertThat(field.defaultValue()).isNull();
    }

    @Test
    void field_declaration_rejects_blank_name() {
        assertThatThrownBy(() -> new ConnectorManifest.FieldDeclaration("", "desc"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("field name required");
    }

    @Test
    void constructor_arg_rejects_both_field_and_bean() {
        assertThatThrownBy(() -> new ConnectorManifest.ConstructorArg("api-key", "com.example.Bean", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("exactly one");
    }

    @Test
    void constructor_arg_rejects_neither_field_nor_bean() {
        assertThatThrownBy(() -> new ConnectorManifest.ConstructorArg(null, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("exactly one");
    }

    @Test
    void ignores_unknown_yaml_keys_for_forward_compatibility() throws Exception {
        var yaml = """
                connector:
                  id: future
                  platform: chat
                  description: "Future connector"
                  auth:
                    type: oauth
                    token-url: "https://oauth.example.com/token"
                    auth-url: "https://oauth.example.com/authorize"
                    fields:
                      - name: client-id
                        description: "OAuth client ID"
                  produces:
                    - class: com.example.FuturePlatform
                      type: platform
                """;
        var manifest = MAPPER.readValue(yaml, ConnectorManifest.class);
        assertThat(manifest.connector().id()).isEqualTo("future");
        assertThat(manifest.connector().auth().type()).isEqualTo("oauth");
    }

    @Test
    void parses_manifest_with_requires_and_provides() throws Exception {
        var yaml = """
                   connector:
                     id: test-requires
                     platform: chat
                     description: "Test with requires"
                     auth:
                       type: api-key
                       fields:
                         - name: api-key
                           description: "Key"
                     produces:
                       - class: com.example.TestPlatform
                         type: platform
                     requires:
                       - capability: sms
                         sub: [receive]
                         reason: "Verification code"
                     provides:
                       - capability: chat-messaging
                         sub: [send, receive]
                   """;
        var manifest = MAPPER.readValue(yaml, ConnectorManifest.class);

        assertThat(manifest.connector().requires()).hasSize(1);
        var req = manifest.connector().requires().getFirst();
        assertThat(req.capability()).isEqualTo("sms");
        assertThat(req.sub()).containsExactly("receive");
        assertThat(req.reason()).isEqualTo("Verification code");

        assertThat(manifest.connector().provides()).hasSize(1);
        var prov = manifest.connector().provides().getFirst();
        assertThat(prov.capability()).isEqualTo("chat-messaging");
        assertThat(prov.sub()).containsExactly("send", "receive");
    }

    @Test
    void missing_requires_and_provides_default_gracefully() throws Exception {
        var yaml = """
                   connector:
                     id: no-caps
                     platform: chat
                     description: "No capabilities"
                     auth:
                       type: api-key
                       fields:
                         - name: api-key
                           description: "Key"
                     produces:
                       - class: com.example.TestPlatform
                         type: platform
                   """;
        var manifest = MAPPER.readValue(yaml, ConnectorManifest.class);

        assertThat(manifest.connector().requires()).isNull();
        assertThat(manifest.connector().provides()).isNull();
    }

    @Test
    void parses_provides_without_sub_qualifiers() throws Exception {
        var yaml = """
                   connector:
                     id: simple-provider
                     platform: mobile
                     description: "Simple provider"
                     auth:
                       type: api-key
                       fields:
                         - name: api-key
                           description: "Key"
                     produces:
                       - class: com.example.TestPlatform
                         type: platform
                     provides:
                       - capability: number-info
                   """;
        var manifest = MAPPER.readValue(yaml, ConnectorManifest.class);

        assertThat(manifest.connector().provides()).hasSize(1);
        var prov = manifest.connector().provides().getFirst();
        assertThat(prov.capability()).isEqualTo("number-info");
        assertThat(prov.sub()).isEmpty();
    }

    @Test
    void parses_field_with_help_and_example() throws Exception {
        var yaml = """
                   connector:
                     id: test-help
                     platform: mobile
                     description: "Test with help"
                     auth:
                       type: api-key
                       fields:
                         - name: api-key
                           description: "API key"
                           help: "Find this in your dashboard at Settings → API Keys"
                           example: "sk_1a2b3c4d5e6f"
                         - name: webhook-url
                           required: false
                           sensitive: false
                           description: "Webhook URL"
                     produces:
                       - class: com.example.TestPlatform
                         type: platform
                   """;
        var manifest = MAPPER.readValue(yaml, ConnectorManifest.class);

        var apiKey = manifest.connector().auth().fields().getFirst();
        assertThat(apiKey.help()).isEqualTo("Find this in your dashboard at Settings → API Keys");
        assertThat(apiKey.example()).isEqualTo("sk_1a2b3c4d5e6f");

        var webhook = manifest.connector().auth().fields().get(1);
        assertThat(webhook.help()).isNull();
        assertThat(webhook.example()).isNull();
    }

    @Test
    void parses_auth_with_provider_fields() throws Exception {
        var yaml = """
                   connector:
                     id: google
                     description: "Google Workspace"
                     auth:
                       type: oauth2
                       consent: incremental
                       console-url: "https://console.cloud.google.com/"
                       console-label: "Google Cloud Console"
                       instructions: "Create an OAuth 2.0 Client ID"
                       flow-declarations:
                         delegated:
                           grant: authorization_code
                           scopes: [accounts, balance]
                           per-user: true
                   """;
        var manifest = MAPPER.readValue(yaml, ConnectorManifest.class);
        var auth     = manifest.connector().auth();
        assertThat(auth.consent()).isEqualTo(ConnectorManifest.ConsentStrategy.INCREMENTAL);
        assertThat(auth.consoleUrl()).isEqualTo("https://console.cloud.google.com/");
        assertThat(auth.consoleLabel()).isEqualTo("Google Cloud Console");
        assertThat(auth.instructions()).isEqualTo("Create an OAuth 2.0 Client ID");
        assertThat(auth.flowDeclarations()).containsKey("delegated");
        var delegated = auth.flowDeclarations().get("delegated");
        assertThat(delegated.grant()).isEqualTo(ConnectorManifest.GrantType.AUTHORIZATION_CODE);
        assertThat(delegated.scopes()).containsExactly("accounts", "balance");
        assertThat(delegated.isPerUser()).isTrue();
    }

    @Test
    void auth_without_provider_fields_defaults_to_null() throws Exception {
        var yaml = """
                   connector:
                     id: signal
                     platform: chat
                     auth:
                       type: phone-verify
                   """;
        var manifest = MAPPER.readValue(yaml, ConnectorManifest.class);
        var auth     = manifest.connector().auth();
        assertThat(auth.consent()).isNull();
        assertThat(auth.consoleUrl()).isNull();
        assertThat(auth.consoleLabel()).isNull();
        assertThat(auth.instructions()).isNull();
        assertThat(auth.flowDeclarations()).isNull();
    }

    @Test
    void consent_strategy_deserializes_case_insensitively() throws Exception {
        var yaml = """
                   connector:
                     id: test
                     auth:
                       type: oauth2
                       consent: AGGREGATED
                   """;
        var manifest = MAPPER.readValue(yaml, ConnectorManifest.class);
        assertThat(manifest.connector().auth().consent())
                .isEqualTo(ConnectorManifest.ConsentStrategy.AGGREGATED);
    }

    @Test
    void flow_declaration_per_user_defaults_to_false() throws Exception {
        var yaml = """
                   connector:
                     id: test
                     auth:
                       type: oauth2
                       flow-declarations:
                         app:
                           grant: client_credentials
                           scopes: [read]
                   """;
        var manifest = MAPPER.readValue(yaml, ConnectorManifest.class);
        var app      = manifest.connector().auth().flowDeclarations().get("app");
        assertThat(app.grant()).isEqualTo(ConnectorManifest.GrantType.CLIENT_CREDENTIALS);
        assertThat(app.isPerUser()).isFalse();
    }

    @Test
    void platform_is_optional() throws Exception {
        var yaml = """
                   connector:
                     id: google
                     description: "Google Workspace"
                     auth:
                       type: oauth2
                   """;
        var manifest = MAPPER.readValue(yaml, ConnectorManifest.class);
        assertThat(manifest.connector().platform()).isNull();
        assertThat(manifest.connector().id()).isEqualTo("google");
    }


}
