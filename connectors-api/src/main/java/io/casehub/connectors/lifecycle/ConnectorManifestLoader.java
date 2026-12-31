package io.casehub.connectors.lifecycle;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

public class ConnectorManifestLoader {

    private static final Logger LOG = Logger.getLogger(ConnectorManifestLoader.class.getName());
    private static final String RESOURCE_PATH = "META-INF/connector-manifest.yaml";
    private static final JsonMapper MAPPER = JsonMapper.builder(new YAMLFactory())
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
            .configure(MapperFeature.ACCEPT_CASE_INSENSITIVE_ENUMS, true)
            .build();

    public static List<ConnectorManifest> discoverFromClasspath() {
        var result = new ArrayList<ConnectorManifest>();
        try {
            var resources = Thread.currentThread().getContextClassLoader().getResources(RESOURCE_PATH);
            while (resources.hasMoreElements()) {
                var url = resources.nextElement();
                try (var is = url.openStream()) {
                    var manifest = MAPPER.readValue(is, ConnectorManifest.class);
                    if (manifest != null && manifest.connector() != null) result.add(manifest);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to discover connector manifests from classpath", e);
        }
        var families = ProviderManifestLoader.discover();
        return List.copyOf(resolveFamilies(result, families));
    }

    public static List<ConnectorManifest> discover() {
        return discover(null, null);
    }

    public static List<ConnectorManifest> discover(Path projectDir, String profile) {
        var all = new ArrayList<>(discoverFromClasspath());
        addFileIfExists(all, Path.of("/etc/casehub/connector-manifest.yaml"));
        var home = Path.of(System.getProperty("user.home"));
        addFileIfExists(all, home.resolve(".casehub/connector-manifest.yaml"));
        if (profile != null) addFileIfExists(all, home.resolve(".casehub/connector-manifest-" + profile + ".yaml"));
        if (projectDir != null) {
            addFileIfExists(all, projectDir.resolve("connector-manifest.yaml"));
            if (profile != null) addFileIfExists(all, projectDir.resolve("connector-manifest-" + profile + ".yaml"));
        }
        return merge(all);
    }

    private static void addFileIfExists(List<ConnectorManifest> list, Path path) {
        if (Files.isReadable(path)) {
            try (var is = Files.newInputStream(path)) {
                var manifest = MAPPER.readValue(is, ConnectorManifest.class);
                if (manifest != null) list.add(manifest);
            } catch (IOException e) {
                LOG.warning("Failed to load connector manifest from " + path + ": " + e.getMessage());
            }
        }
    }

    static List<ConnectorManifest> merge(List<ConnectorManifest> manifests) {
        var byId = new LinkedHashMap<String, ConnectorManifest>();
        for (var m : manifests) {
            byId.put(m.connector().id(), m);
        }
        return List.copyOf(byId.values());
    }

    public static List<ConnectorManifest> resolveFamilies(
            List<ConnectorManifest> connectors, Map<String, ProviderManifest> families) {
        return connectors.stream().map(m -> {
            var auth = m.connector().auth();
            if (auth == null || auth.family() == null) {return m;}
            var family = families.get(auth.family());
            if (family == null) {
                LOG.warning("Family '" + auth.family() + "' not found for connector " + m.connector().id());
                return m;
            }
            return enrichWithFamily(m, family);
        }).toList();
    }

    private static ConnectorManifest enrichWithFamily(ConnectorManifest manifest, ProviderManifest family) {
        var oldDecl      = manifest.connector();
        var oldAuth      = oldDecl.auth();
        var familyFields = family.provider().fields();
        var enrichedAuth = new ConnectorManifest.AuthDeclaration(
                oldAuth.type(),
                oldAuth.family(),
                oldAuth.flows(),
                family.provider().oauth(),
                familyFields != null ? familyFields : oldAuth.fields(),
                oldAuth.nameField());
        var enrichedDecl = new ConnectorManifest.ConnectorDeclaration(
                oldDecl.id(), oldDecl.platform(), oldDecl.description(), oldDecl.iconUrl(),
                enrichedAuth, oldDecl.produces(), oldDecl.requires(), oldDecl.provides(),
                oldDecl.resources(), oldDecl.setupPlaybook(), oldDecl.health());
        return new ConnectorManifest(enrichedDecl);
    }

}
