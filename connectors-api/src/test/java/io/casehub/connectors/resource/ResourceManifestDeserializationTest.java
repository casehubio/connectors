package io.casehub.connectors.resource;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import io.casehub.connectors.lifecycle.ConnectorManifest;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ResourceManifestDeserializationTest {

    private static final ObjectMapper YAML = new ObjectMapper(new YAMLFactory())
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    @Test
    void manifestWithResourcesDeserializes() throws Exception {
        var yaml = """
                connector:
                  id: numbrrs
                  platform: mobile
                  resources:
                    - resource: phone-number
                      operations: [list]
                  provides:
                    - capability: sms
                      sub: [receive]
                """;
        var manifest = YAML.readValue(yaml, ConnectorManifest.class);
        assertNotNull(manifest.connector().resources());
        assertEquals(1, manifest.connector().resources().size());
        assertEquals("phone-number", manifest.connector().resources().get(0).resource());
        assertEquals(List.of("list"), manifest.connector().resources().get(0).operations());
    }

    @Test
    void manifestWithResourceRequirementDeserializes() throws Exception {
        var yaml = """
                connector:
                  id: signal
                  platform: chat
                  requires:
                    - resource: phone-number
                      reason: "Need a phone number"
                """;
        var manifest = YAML.readValue(yaml, ConnectorManifest.class);
        var req = manifest.connector().requires().get(0);
        assertEquals("phone-number", req.resource());
        assertNull(req.capability());
    }

    @Test
    void manifestWithoutResourcesDeserializesCleanly() throws Exception {
        var yaml = """
                connector:
                  id: slack
                  platform: chat
                  provides:
                    - capability: chat
                """;
        var manifest = YAML.readValue(yaml, ConnectorManifest.class);
        assertNull(manifest.connector().resources());
    }

    @Test
    void resourceDeclarationValidatesBlank() {
        assertThrows(IllegalArgumentException.class,
                () -> new ConnectorManifest.ResourceDeclaration("", List.of()));
    }

    @Test
    void requirementWithBothCapabilityAndResourceThrows() {
        assertThrows(IllegalArgumentException.class,
                () -> new ConnectorManifest.RequirementDeclaration("sms", "phone-number", List.of(), "reason"));
    }

    @Test
    void requirementWithNeitherThrows() {
        assertThrows(IllegalArgumentException.class,
                () -> new ConnectorManifest.RequirementDeclaration(null, null, List.of(), "reason"));
    }
}
