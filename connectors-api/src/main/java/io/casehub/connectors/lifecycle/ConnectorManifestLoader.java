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
            var cl        = Thread.currentThread().getContextClassLoader();
            var resources = cl.getResources(RESOURCE_PATH);
            while (resources.hasMoreElements()) {
                var url = resources.nextElement();
                try (var is = url.openStream()) {
                    var manifest = MAPPER.readValue(is, ConnectorManifest.class);
                    if (manifest != null && manifest.connector() != null) {result.add(manifest);}
                }
            }
            discoverFromDirectory(result, cl);
            for (var pm : ProviderManifestLoader.discover().values()) {
                result.add(toConnectorManifest(pm));
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to discover connector manifests from classpath", e);
        }
        return List.copyOf(resolveFamilies(result));
    }

    public static Map<String, ConnectorManifest> discoverProviders() {
        var all    = discoverFromClasspath();
        var result = new LinkedHashMap<String, ConnectorManifest>();
        for (var m : all) {
            var auth = m.connector().auth();
            if (auth != null && auth.family() == null
                && (auth.consent() != null || auth.flowDeclarations() != null || auth.consoleUrl() != null)) {
                result.put(m.connector().id(), m);
            }
        }
        return Map.copyOf(result);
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

    private static final String CONNECTORS_DIR = "META-INF/connectors/";

    private static void discoverFromDirectory(List<ConnectorManifest> result, ClassLoader cl) {
        try {
            var dirs = cl.getResources(CONNECTORS_DIR);
            while (dirs.hasMoreElements()) {
                var dirUrl = dirs.nextElement();
                if ("jar".equals(dirUrl.getProtocol())) {
                    var jarConn = (java.net.JarURLConnection) dirUrl.openConnection();
                    var jar     = jarConn.getJarFile();
                    var entries = jar.entries();
                    while (entries.hasMoreElements()) {
                        var entry = entries.nextElement();
                        if (entry.getName().startsWith(CONNECTORS_DIR)
                            && !entry.getName().equals(CONNECTORS_DIR)
                            && (entry.getName().endsWith(".yaml") || entry.getName().endsWith(".yml"))) {
                            try (var is = cl.getResourceAsStream(entry.getName())) {
                                if (is != null) {
                                    var manifest = MAPPER.readValue(is, ConnectorManifest.class);
                                    if (manifest != null && manifest.connector() != null) {
                                        result.add(manifest);
                                    }
                                }
                            }
                        }
                    }
                } else if ("file".equals(dirUrl.getProtocol())) {
                    var dirPath = Path.of(dirUrl.toURI());
                    if (Files.isDirectory(dirPath)) {
                        try (var stream = Files.list(dirPath)) {
                            stream.filter(p -> p.toString().endsWith(".yaml") || p.toString().endsWith(".yml"))
                                  .forEach(p -> {
                                      try (var is = Files.newInputStream(p)) {
                                          var manifest = MAPPER.readValue(is, ConnectorManifest.class);
                                          if (manifest != null && manifest.connector() != null) {
                                              result.add(manifest);
                                          }
                                      } catch (IOException e) {
                                          LOG.warning("Failed to load connector manifest from " + p + ": " + e.getMessage());
                                      }
                                  });
                        }
                    }
                }
            }
        } catch (Exception e) {
            LOG.warning("Failed to discover connector manifests from directory: " + e.getMessage());
        }
    }

    static ConnectorManifest toConnectorManifest(ProviderManifest pm) {
        var p = pm.provider();
        var oauth = p.oauth() != null
                    ? new ConnectorManifest.OAuthDeclaration(
                p.oauth().authUrl(), p.oauth().tokenUrl(), p.oauth().redirectUri(),
                p.oauth().scopes(), p.oauth().accessType(), p.oauth().prompt())
                    : null;
        var flowDeclarations = p.flows() != null
                               ? p.flows().entrySet().stream().collect(java.util.stream.Collectors.toMap(
                java.util.Map.Entry::getKey,
                e -> new ConnectorManifest.FlowDeclaration(
                        e.getValue().grant() != null
                        ? ConnectorManifest.GrantType.valueOf(e.getValue().grant().name())
                        : null,
                        e.getValue().scopes(), e.getValue().tokenUrl(), e.getValue().perUser())))
                               : null;
        var consent = p.consent() != null
                      ? ConnectorManifest.ConsentStrategy.valueOf(p.consent().name())
                      : null;
        var fields = p.fields();
        var auth = new ConnectorManifest.AuthDeclaration(
                "oauth2", null, null, oauth, fields, null,
                consent, p.consoleUrl(), p.consoleLabel(), p.instructions(), flowDeclarations);
        var decl = new ConnectorManifest.ConnectorDeclaration(
                p.id(), null, p.description(), p.iconUrl(),
                auth, null, null, null, null, null, null);
        return new ConnectorManifest(decl);
    }


    static List<ConnectorManifest> merge(List<ConnectorManifest> manifests) {
        var byId = new LinkedHashMap<String, ConnectorManifest>();
        for (var m : manifests) {
            byId.put(m.connector().id(), m);
        }
        return List.copyOf(byId.values());
    }

    static List<ConnectorManifest> resolveFamilies(List<ConnectorManifest> manifests) {
        var familyHeads = new java.util.HashMap<String, ConnectorManifest>();
        for (var m : manifests) {
            var auth = m.connector().auth();
            if (auth != null && auth.family() == null
                && (auth.consent() != null || auth.flowDeclarations() != null || auth.consoleUrl() != null)) {
                familyHeads.put(m.connector().id(), m);
            }
        }
        return manifests.stream().map(m -> {
            var auth = m.connector().auth();
            if (auth == null || auth.family() == null) {return m;}
            var head = familyHeads.get(auth.family());
            if (head == null) {
                LOG.warning("Family '" + auth.family() + "' not found for connector " + m.connector().id());
                return m;
            }
            return enrichWithFamily(m, head);
        }).toList();
    }

    private static ConnectorManifest enrichWithFamily(ConnectorManifest manifest, ConnectorManifest familyHead) {
        var oldDecl    = manifest.connector();
        var oldAuth    = oldDecl.auth();
        var familyAuth = familyHead.connector().auth();
        var enrichedAuth = new ConnectorManifest.AuthDeclaration(
                oldAuth.type(),
                oldAuth.family(),
                oldAuth.flows(),
                familyAuth.oauth() != null ? familyAuth.oauth() : oldAuth.oauth(),
                oldAuth.fields() != null ? oldAuth.fields() : familyAuth.fields(),
                oldAuth.nameField(),
                oldAuth.consent() != null ? oldAuth.consent() : familyAuth.consent(),
                oldAuth.consoleUrl() != null ? oldAuth.consoleUrl() : familyAuth.consoleUrl(),
                oldAuth.consoleLabel() != null ? oldAuth.consoleLabel() : familyAuth.consoleLabel(),
                oldAuth.instructions() != null ? oldAuth.instructions() : familyAuth.instructions(),
                oldAuth.flowDeclarations() != null ? oldAuth.flowDeclarations() : familyAuth.flowDeclarations());
        var enrichedDecl = new ConnectorManifest.ConnectorDeclaration(
                oldDecl.id(), oldDecl.platform(), oldDecl.description(), oldDecl.iconUrl(),
                enrichedAuth, oldDecl.produces(), oldDecl.requires(), oldDecl.provides(),
                oldDecl.resources(), oldDecl.setupPlaybook(), oldDecl.health());
        return new ConnectorManifest(enrichedDecl);
    }




}
