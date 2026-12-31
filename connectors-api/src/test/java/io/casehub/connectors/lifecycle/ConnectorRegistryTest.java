package io.casehub.connectors.lifecycle;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ConnectorRegistryTest {

    private static final ObjectMapper MAPPER = new ObjectMapper(new YAMLFactory())
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private static final String NUMBRRS_YAML = """
            connector:
              id: numbrrs
              platform: mobile
              description: "Numbrrs provider"
              auth:
                type: api-key
                fields:
                  - name: api-key
                    description: "API key"
              produces:
                - class: io.casehub.connectors.mobile.numbrrs.NumbrrsMobilePlatform
                  type: platform
            """;

    private static final String SIGNAL_YAML = """
            connector:
              id: signal
              platform: chat
              description: "Signal provider"
              auth:
                type: api-key
                fields:
                  - name: api-url
                    description: "Signal CLI API URL"
              produces:
                - class: io.casehub.connectors.chat.signal.SignalChatPlatform
                  type: platform
            """;

    @Test
    void registry_tracks_connector_status() {
        var registry = new ConnectorRegistry();
        var manifest = parse(NUMBRRS_YAML);
        registry.register(manifest, ConnectorStatus.READY);

        assertThat(registry.status("numbrrs")).isEqualTo(ConnectorStatus.READY);
        assertThat(registry.all()).hasSize(1);
        assertThat(registry.configured()).hasSize(1);
        assertThat(registry.unconfigured()).isEmpty();
    }

    @Test
    void unconfigured_connectors_reported() {
        var registry = new ConnectorRegistry();
        registry.register(parse(NUMBRRS_YAML), ConnectorStatus.READY);
        registry.register(parse(SIGNAL_YAML), ConnectorStatus.UNCONFIGURED);

        assertThat(registry.configured()).hasSize(1);
        assertThat(registry.configured().getFirst().manifest().connector().id()).isEqualTo("numbrrs");
        assertThat(registry.unconfigured()).hasSize(1);
        assertThat(registry.unconfigured().getFirst().manifest().connector().id()).isEqualTo("signal");
    }

    @Test
    void status_returns_null_for_unknown_connector() {
        var registry = new ConnectorRegistry();
        assertThat(registry.status("nonexistent")).isNull();
    }

    @Test
    void all_returns_every_registered_connector() {
        var registry = new ConnectorRegistry();
        registry.register(parse(NUMBRRS_YAML), ConnectorStatus.READY);
        registry.register(parse(SIGNAL_YAML), ConnectorStatus.ERROR);

        assertThat(registry.all()).hasSize(2);
    }

    @Test
    void manifest_returns_registered_manifest() {
        var registry = new ConnectorRegistry();
        var manifest = parse(NUMBRRS_YAML);
        registry.register(manifest, ConnectorStatus.READY);

        assertThat(registry.manifest("numbrrs")).isPresent();
        assertThat(registry.manifest("numbrrs").get().connector().platform()).isEqualTo("mobile");
        assertThat(registry.manifest("missing")).isEmpty();
    }

    @Test
    void degraded_connectors_filtered() {
        var registry = new ConnectorRegistry();
        registry.register(parse(NUMBRRS_YAML), ConnectorStatus.DEGRADED);
        registry.register(parse(SIGNAL_YAML), ConnectorStatus.READY);

        assertThat(registry.configured()).hasSize(1);
        assertThat(registry.configured().getFirst().manifest().connector().id()).isEqualTo("signal");
    }

    @Test
    void updateStatus_transitions_unconfigured_to_ready() {
        var facade = new InMemoryCredentialFacade(java.util.Map.of(
                "numbrrs", java.util.Map.of("api-key", "key-123")));
        var registry = new ConnectorRegistry(facade);

        var manifest = manifWithFields("numbrrs", null, java.util.List.of(
                new ConnectorManifest.FieldDeclaration("api-key", "API key")));
        registry.register(manifest, ConnectorStatus.UNCONFIGURED);

        registry.updateStatus("numbrrs");
        assertThat(registry.status("numbrrs")).isEqualTo(ConnectorStatus.READY);
    }

    @Test
    void updateStatus_transitions_ready_to_unconfigured() {
        var facade   = new InMemoryCredentialFacade(java.util.Map.of());
        var registry = new ConnectorRegistry(facade);

        var manifest = manifWithFields("test-conn", null, java.util.List.of(
                new ConnectorManifest.FieldDeclaration("api-key", "API key")));
        registry.register(manifest, ConnectorStatus.READY);

        registry.updateStatus("test-conn");
        assertThat(registry.status("test-conn")).isEqualTo(ConnectorStatus.UNCONFIGURED);
    }

    @Test
    void updateStatus_uses_credentialKey_for_family_members() {
        var facade = new InMemoryCredentialFacade(java.util.Map.of(
                "google", java.util.Map.of("client-id", "id", "client-secret", "secret")));
        var registry = new ConnectorRegistry(facade);

        var manifest = manifWithFields("calendar-google", "google", java.util.List.of(
                new ConnectorManifest.FieldDeclaration("client-id", true, "ID", false, null, null, null),
                new ConnectorManifest.FieldDeclaration("client-secret", "Secret")));
        registry.register(manifest, ConnectorStatus.UNCONFIGURED);

        registry.updateStatus("calendar-google");
        assertThat(registry.status("calendar-google")).isEqualTo(ConnectorStatus.READY);
    }

    @Test
    void updateStatusByCredentialKey_updates_all_family_members() {
        var facade = new InMemoryCredentialFacade(java.util.Map.of(
                "google", java.util.Map.of("client-id", "id", "client-secret", "secret")));
        var registry = new ConnectorRegistry(facade);

        var calManifest = manifWithFields("calendar-google", "google", java.util.List.of(
                new ConnectorManifest.FieldDeclaration("client-id", true, "ID", false, null, null, null),
                new ConnectorManifest.FieldDeclaration("client-secret", "Secret")));
        var driveManifest = manifWithFields("document-google", "google", java.util.List.of(
                new ConnectorManifest.FieldDeclaration("client-id", true, "ID", false, null, null, null),
                new ConnectorManifest.FieldDeclaration("client-secret", "Secret")));

        registry.register(calManifest, ConnectorStatus.UNCONFIGURED);
        registry.register(driveManifest, ConnectorStatus.UNCONFIGURED);

        registry.updateStatusByCredentialKey("google");
        assertThat(registry.status("calendar-google")).isEqualTo(ConnectorStatus.READY);
        assertThat(registry.status("document-google")).isEqualTo(ConnectorStatus.READY);
    }


    @Test
    void setStatus_transitions_to_error_with_detail() {
        var registry = new ConnectorRegistry();
        registry.register(parse(NUMBRRS_YAML), ConnectorStatus.UNCONFIGURED);

        registry.setStatus("numbrrs", ConnectorStatus.ERROR, "Setup playbook failed: SMS timeout");

        assertThat(registry.status("numbrrs")).isEqualTo(ConnectorStatus.ERROR);
        assertThat(registry.errorDetail("numbrrs")).isEqualTo("Setup playbook failed: SMS timeout");
    }

    @Test
    void setStatus_to_ready_clears_error_detail() {
        var registry = new ConnectorRegistry();
        registry.register(parse(NUMBRRS_YAML), ConnectorStatus.UNCONFIGURED);

        registry.setStatus("numbrrs", ConnectorStatus.ERROR, "failed");
        registry.setStatus("numbrrs", ConnectorStatus.READY, null);

        assertThat(registry.status("numbrrs")).isEqualTo(ConnectorStatus.READY);
        assertThat(registry.errorDetail("numbrrs")).isNull();
    }

    @Test
    void errorDetail_returns_null_for_unknown_connector() {
        var registry = new ConnectorRegistry();
        assertThat(registry.errorDetail("nonexistent")).isNull();
    }

    @Test
    void register_defaults_errorDetail_to_null() {
        var registry = new ConnectorRegistry();
        registry.register(parse(NUMBRRS_YAML), ConnectorStatus.READY);
        assertThat(registry.errorDetail("numbrrs")).isNull();
    }

    @Test
    void settingUpStatusExists() {
        assertThat(ConnectorStatus.valueOf("SETTING_UP")).isEqualTo(ConnectorStatus.SETTING_UP);
    }

    @Test
    void updateStatus_skips_setting_up_connectors() {
        var facade = new InMemoryCredentialFacade(java.util.Map.of(
                "numbrrs", java.util.Map.of("api-key", "key-123")));
        var registry = new ConnectorRegistry(facade);

        var manifest = manifWithFields("numbrrs", null, java.util.List.of(
                new ConnectorManifest.FieldDeclaration("api-key", "API key")));
        registry.register(manifest, ConnectorStatus.UNCONFIGURED);
        registry.setStatus("numbrrs", ConnectorStatus.SETTING_UP, null);

        registry.updateStatus("numbrrs");
        assertThat(registry.status("numbrrs")).isEqualTo(ConnectorStatus.SETTING_UP);
    }

    @Test
    void updateStatusByCredentialKey_skips_setting_up_connectors() {
        var facade = new InMemoryCredentialFacade(java.util.Map.of(
                "numbrrs", java.util.Map.of("api-key", "key-123")));
        var registry = new ConnectorRegistry(facade);

        var manifest = manifWithFields("numbrrs", null, java.util.List.of(
                new ConnectorManifest.FieldDeclaration("api-key", "API key")));
        registry.register(manifest, ConnectorStatus.UNCONFIGURED);
        registry.setStatus("numbrrs", ConnectorStatus.SETTING_UP, null);

        registry.updateStatusByCredentialKey("numbrrs");
        assertThat(registry.status("numbrrs")).isEqualTo(ConnectorStatus.SETTING_UP);
    }

    @Test
    void connectorsByCredentialKey_matches_family() {
        var registry       = new ConnectorRegistry();
        var googleManifest = manifWithFields("email-google", "google", java.util.List.of());
        var telegramManifest = parse("""
                                     connector:
                                       id: telegram
                                       platform: chat
                                       description: "Telegram"
                                       auth:
                                         type: bot-token
                                         fields:
                                           - name: bot-token
                                             description: "Bot token"
                                     """);
        registry.register(googleManifest, ConnectorStatus.UNCONFIGURED);
        registry.register(telegramManifest, ConnectorStatus.UNCONFIGURED);

        assertThat(registry.connectorsByCredentialKey("google")).containsExactly("email-google");
    }

    @Test
    void connectorsByCredentialKey_matches_id_when_no_family() {
        var registry = new ConnectorRegistry();
        var telegramManifest = parse("""
                                     connector:
                                       id: telegram
                                       platform: chat
                                       description: "Telegram"
                                       auth:
                                         type: bot-token
                                         fields:
                                           - name: bot-token
                                             description: "Bot token"
                                     """);
        registry.register(telegramManifest, ConnectorStatus.UNCONFIGURED);

        assertThat(registry.connectorsByCredentialKey("telegram")).containsExactly("telegram");
    }

    @Test
    void connectorsByCredentialKey_returns_all_family_members() {
        var registry = new ConnectorRegistry();
        registry.register(manifWithFields("email-google", "google", java.util.List.of()), ConnectorStatus.UNCONFIGURED);
        registry.register(manifWithFields("calendar-google", "google", java.util.List.of()), ConnectorStatus.UNCONFIGURED);
        registry.register(manifWithFields("contacts-google", "google", java.util.List.of()), ConnectorStatus.UNCONFIGURED);

        assertThat(registry.connectorsByCredentialKey("google")).hasSize(3);
    }


    private ConnectorManifest manifWithFields(String id, String family,
                                              java.util.List<ConnectorManifest.FieldDeclaration> fields) {
        var auth = new ConnectorManifest.AuthDeclaration("oauth2", family, null, null, fields, null);
        var decl = new ConnectorManifest.ConnectorDeclaration(
                id, "test", "desc", null, auth, null, null, null, null, null, null);
        return new ConnectorManifest(decl);
    }


    private ConnectorManifest parse(String yaml) {
        try {
            return MAPPER.readValue(yaml, ConnectorManifest.class);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    void manifest_parses_name_field() throws Exception {
        var yaml = """
                   connector:
                     id: signal-test
                     platform: chat
                     description: "Signal test"
                     auth:
                       type: phone-verify
                       name-field: number
                       fields:
                         - name: number
                           description: "Phone"
                   """;
        var manifest = MAPPER.readValue(yaml, ConnectorManifest.class);
        assertThat(manifest.connector().auth().nameField()).isEqualTo("number");
    }

    @Test
    void manifest_without_name_field_defaults_to_null() throws Exception {
        var manifest = MAPPER.readValue(NUMBRRS_YAML, ConnectorManifest.class);
        assertThat(manifest.connector().auth().nameField()).isNull();
    }
// --- instance tracking ---

    @Test
    void registerInstance_adds_named_instance() {
        var registry = new ConnectorRegistry();
        registry.registerInstance("signal", "+447700900001", ConnectorStatus.READY);
        assertThat(registry.instances("signal")).hasSize(1);
        assertThat(registry.instances("signal").get(0).name()).isEqualTo("+447700900001");
        assertThat(registry.instances("signal").get(0).status()).isEqualTo(ConnectorStatus.READY);
    }

    @Test
    void instances_returns_empty_when_none_registered() {
        var registry = new ConnectorRegistry();
        assertThat(registry.instances("signal")).isEmpty();
    }

    @Test
    void removeInstance_removes_named_instance() {
        var registry = new ConnectorRegistry();
        registry.registerInstance("signal", "+447700900001", ConnectorStatus.READY);
        registry.registerInstance("signal", "+447700900002", ConnectorStatus.READY);
        registry.removeInstance("signal", "+447700900001");
        assertThat(registry.instances("signal")).hasSize(1);
        assertThat(registry.instances("signal").get(0).name()).isEqualTo("+447700900002");
    }

    @Test
    void updateInstanceStatus_checks_named_credentials() throws Exception {
        var creds = new java.util.HashMap<String, java.util.Map<String, String>>();
        creds.put("signal/+447700900001", new java.util.HashMap<>(java.util.Map.of("number", "+447700900001")));
        var facade   = new InMemoryCredentialFacade(creds);
        var registry = new ConnectorRegistry(facade);
        var manifest = MAPPER.readValue("""
                                        connector:
                                          id: signal
                                          platform: chat
                                          description: "Signal"
                                          auth:
                                            type: phone-verify
                                            name-field: number
                                            fields:
                                              - name: number
                                                description: "Phone"
                                        """, ConnectorManifest.class);
        registry.register(manifest, ConnectorStatus.UNCONFIGURED);
        registry.registerInstance("signal", "+447700900001", ConnectorStatus.UNCONFIGURED);
        registry.updateInstanceStatus("signal", "+447700900001");
        assertThat(registry.instances("signal").get(0).status()).isEqualTo(ConnectorStatus.READY);
    }

}
