package io.casehub.connectors.lifecycle;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ConnectorManifestLoaderTest {

    private static final JsonMapper MAPPER = JsonMapper.builder(new YAMLFactory())
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
            .configure(MapperFeature.ACCEPT_CASE_INSENSITIVE_ENUMS, true)
            .build();

    @Test
    void discovers_manifest_from_classpath() {
        var manifests = ConnectorManifestLoader.discoverFromClasspath();
        assertThat(manifests).isNotEmpty();
        assertThat(manifests).anyMatch(m -> m.connector().id().equals("test-fixture"));
    }

    @Test
    void classpath_manifest_has_correct_fields() {
        var manifests = ConnectorManifestLoader.discoverFromClasspath();
        var fixture = manifests.stream()
                .filter(m -> m.connector().id().equals("test-fixture"))
                .findFirst().orElseThrow();
        assertThat(fixture.connector().platform()).isEqualTo("test");
        assertThat(fixture.connector().auth().type()).isEqualTo("api-key");
        assertThat(fixture.connector().auth().fields()).hasSize(1);
        assertThat(fixture.connector().produces()).hasSize(1);
    }

    @Test
    void later_manifest_overrides_earlier_by_id() {
        var first = parse("connector:\n  id: x\n  platform: chat\n  auth:\n    type: api-key\n    fields: []\n  produces: []\n");
        var second = parse("connector:\n  id: x\n  platform: mobile\n  auth:\n    type: bot-token\n    fields: []\n  produces: []\n");
        var merged = ConnectorManifestLoader.merge(List.of(first, second));
        assertThat(merged).hasSize(1);
        assertThat(merged.getFirst().connector().platform()).isEqualTo("mobile");
    }

    @Test
    void merge_preserves_order_of_first_appearance() {
        var a = parse("connector:\n  id: alpha\n  platform: chat\n  auth:\n    type: api-key\n    fields: []\n  produces: []\n");
        var b = parse("connector:\n  id: beta\n  platform: mobile\n  auth:\n    type: api-key\n    fields: []\n  produces: []\n");
        var merged = ConnectorManifestLoader.merge(List.of(a, b));
        assertThat(merged).hasSize(2);
        assertThat(merged.get(0).connector().id()).isEqualTo("alpha");
        assertThat(merged.get(1).connector().id()).isEqualTo("beta");
    }

    @Test
    void discover_includes_classpath_manifests() {
        var manifests = ConnectorManifestLoader.discover();
        assertThat(manifests).anyMatch(m -> m.connector().id().equals("test-fixture"));
    }

    @Test
    void discoverFromClasspath_includes_provider_manifests_as_connectors() {
        var manifests = ConnectorManifestLoader.discoverFromClasspath();
        var google = manifests.stream()
                              .filter(m -> "google".equals(m.connector().id()))
                              .findFirst();

        assertThat(google).isPresent();
        var auth = google.get().connector().auth();
        assertThat(auth.consent()).isEqualTo(ConnectorManifest.ConsentStrategy.INCREMENTAL);
        assertThat(auth.oauth()).isNotNull();
        assertThat(auth.oauth().authUrl()).contains("accounts.google.com");
        assertThat(auth.fields()).isNotEmpty();
    }

    @Test
    void self_resolving_enrichment_copies_all_provider_auth_fields() {
        var provider = parse("""
                             connector:
                               id: google
                               description: "Google Workspace"
                               auth:
                                 type: oauth2
                                 consent: incremental
                                 console-url: "https://console.cloud.google.com/"
                                 console-label: "Google Cloud Console"
                                 instructions: "Create a client ID"
                                 flow-declarations:
                                   delegated:
                                     grant: authorization_code
                                     scopes: [calendar]
                                     per-user: true
                                 oauth:
                                   auth-url: "https://accounts.google.com/o/oauth2/v2/auth"
                                   token-url: "https://oauth2.googleapis.com/token"
                                 fields:
                                   - name: client-id
                                     sensitive: false
                                     description: "Client ID"
                             """);
        var member = parse("""
                           connector:
                             id: calendar-google
                             platform: calendar
                             auth:
                               type: oauth2
                               family: google
                           """);
        var resolved = ConnectorManifestLoader.resolveFamilies(java.util.List.of(provider, member));
        var calendarAuth = resolved.stream()
                                   .filter(m -> "calendar-google".equals(m.connector().id()))
                                   .findFirst().get().connector().auth();

        assertThat(calendarAuth.consent()).isEqualTo(ConnectorManifest.ConsentStrategy.INCREMENTAL);
        assertThat(calendarAuth.consoleUrl()).isEqualTo("https://console.cloud.google.com/");
        assertThat(calendarAuth.consoleLabel()).isEqualTo("Google Cloud Console");
        assertThat(calendarAuth.instructions()).isEqualTo("Create a client ID");
        assertThat(calendarAuth.flowDeclarations()).containsKey("delegated");
        assertThat(calendarAuth.oauth()).isNotNull();
        assertThat(calendarAuth.oauth().authUrl()).contains("accounts.google.com");
        assertThat(calendarAuth.fields()).hasSize(1);
    }

    @Test
    void self_resolving_enrichment_preserves_connector_specific_fields() {
        var provider = parse("""
                             connector:
                               id: test-provider
                               auth:
                                 type: oauth2
                                 consent: aggregated
                                 fields:
                                   - name: provider-field
                                     description: "From provider"
                             """);
        var member = parse("""
                           connector:
                             id: test-member
                             auth:
                               type: oauth2
                               family: test-provider
                               fields:
                                 - name: connector-field
                                   description: "From connector"
                           """);
        var resolved = ConnectorManifestLoader.resolveFamilies(java.util.List.of(provider, member));
        var memberAuth = resolved.stream()
                                 .filter(m -> "test-member".equals(m.connector().id()))
                                 .findFirst().get().connector().auth();

        assertThat(memberAuth.fields()).hasSize(1);
        assertThat(memberAuth.fields().get(0).name()).isEqualTo("connector-field");
        assertThat(memberAuth.consent()).isEqualTo(ConnectorManifest.ConsentStrategy.AGGREGATED);
    }

    @Test
    void self_resolving_enrichment_skips_connectors_without_family() {
        var standalone = parse("""
                               connector:
                                 id: signal
                                 platform: chat
                                 auth:
                                   type: phone-verify
                               """);
        var resolved = ConnectorManifestLoader.resolveFamilies(java.util.List.of(standalone));
        assertThat(resolved).hasSize(1);
        assertThat(resolved.get(0).connector().id()).isEqualTo("signal");
        assertThat(resolved.get(0).connector().auth().consent()).isNull();
    }


    private ConnectorManifest parse(String yaml) {
        try {
            return MAPPER.readValue(yaml, ConnectorManifest.class);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
