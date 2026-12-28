package io.casehub.connectors.lifecycle;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;

import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.logging.Logger;

public class ProviderManifestLoader {

    private static final Logger LOG = Logger.getLogger(ProviderManifestLoader.class.getName());
    private static final String PROVIDERS_DIR = "META-INF/providers/";
    private static final JsonMapper MAPPER = JsonMapper.builder(new YAMLFactory())
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
            .configure(MapperFeature.ACCEPT_CASE_INSENSITIVE_ENUMS, true)
            .build();

    public static Map<String, ProviderManifest> discover() {
        var result = new LinkedHashMap<String, ProviderManifest>();
        try {
            var              cl   = Thread.currentThread().getContextClassLoader();
            Enumeration<URL> dirs = cl.getResources(PROVIDERS_DIR);
            while (dirs.hasMoreElements()) {
                var dirUrl = dirs.nextElement();
                if ("jar".equals(dirUrl.getProtocol())) {
                    var jarConn = (java.net.JarURLConnection) dirUrl.openConnection();
                    var jar     = jarConn.getJarFile();
                    var entries = jar.entries();
                    while (entries.hasMoreElements()) {
                        var entry = entries.nextElement();
                        if (entry.getName().startsWith(PROVIDERS_DIR)
                            && !entry.getName().equals(PROVIDERS_DIR)
                            && (entry.getName().endsWith(".yaml") || entry.getName().endsWith(".yml"))) {
                            try (var is = cl.getResourceAsStream(entry.getName())) {
                                if (is != null) {
                                    var manifest = MAPPER.readValue(is, ProviderManifest.class);
                                    if (manifest != null && manifest.provider() != null && manifest.provider().id() != null) {
                                        result.put(manifest.provider().id(), manifest);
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
                                  .forEach(p -> loadFamilyFile(result, p));
                        }
                    }
                }
            }
        } catch (Exception e) {
            LOG.warning("Failed to discover family manifests: " + e.getMessage());
        }
        return Map.copyOf(result);
    }

    private static void loadFamilyFile(Map<String, ProviderManifest> result, Path path) {
        try (var is = Files.newInputStream(path)) {
            var manifest = MAPPER.readValue(is, ProviderManifest.class);
            if (manifest != null && manifest.provider() != null && manifest.provider().id() != null) {
                result.put(manifest.provider().id(), manifest);
            }
        } catch (IOException e) {
            LOG.warning("Failed to load family manifest from " + path + ": " + e.getMessage());
        }
    }
}
