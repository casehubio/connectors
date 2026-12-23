package io.casehub.connectors.fixture;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.casehub.platform.api.authn.OAuthTokenRecord;
import io.casehub.platform.api.authn.OAuthTokenStore;
import jakarta.enterprise.context.ApplicationScoped;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;

@ApplicationScoped
public class FileBackedOAuthTokenStore implements OAuthTokenStore {

    private static final Logger LOG = Logger.getLogger(FileBackedOAuthTokenStore.class.getName());
    private static final ObjectMapper MAPPER = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .setSerializationInclusion(JsonInclude.Include.NON_NULL);

    private final Path baseDir;

    public FileBackedOAuthTokenStore() {
        this(Path.of(System.getProperty("user.home"), ".casehub", "fixture", "credentials", "oauth"));
    }

    FileBackedOAuthTokenStore(Path baseDir) {
        this.baseDir = baseDir;
    }

    private Path providerFile(String actorId, String provider) {
        return baseDir.resolve(actorId).resolve(provider + ".json");
    }

    private synchronized List<OAuthTokenRecord> readRecords(String actorId, String provider) {
        Path file = providerFile(actorId, provider);
        if (!Files.exists(file)) return new ArrayList<>();
        try {
            return new ArrayList<>(MAPPER.readValue(file.toFile(),
                    new TypeReference<List<OAuthTokenRecord>>() {}));
        } catch (IOException e) {
            LOG.warning("Failed to read " + file + ": " + e.getMessage());
            return new ArrayList<>();
        }
    }

    private synchronized void writeRecords(String actorId, String provider,
                                            List<OAuthTokenRecord> records) {
        Path file = providerFile(actorId, provider);
        try {
            Files.createDirectories(file.getParent());
            if (records.isEmpty()) {
                Files.deleteIfExists(file);
            } else {
                MAPPER.writerWithDefaultPrettyPrinter().writeValue(file.toFile(), records);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public synchronized void store(OAuthTokenRecord record) {
        var records = readRecords(record.actorId(), record.provider());
        records.removeIf(r -> r.name().equals(record.name())
                && r.tenancyId().equals(record.tenancyId()));
        records.add(record);
        writeRecords(record.actorId(), record.provider(), records);
    }

    @Override
    public Optional<OAuthTokenRecord> findByActorId(String actorId, String provider, String tenancyId) {
        return readRecords(actorId, provider).stream()
                .filter(r -> r.tenancyId().equals(tenancyId))
                .filter(OAuthTokenRecord::isDefault)
                .findFirst();
    }

    @Override
    public List<OAuthTokenRecord> findAllByActorId(String actorId, String tenancyId) {
        List<OAuthTokenRecord> result = new ArrayList<>();
        Path actorDir = baseDir.resolve(actorId);
        if (!Files.exists(actorDir)) return result;
        try (var files = Files.list(actorDir)) {
            files.filter(f -> f.toString().endsWith(".json")).forEach(f -> {
                String provider = f.getFileName().toString().replace(".json", "");
                readRecords(actorId, provider).stream()
                        .filter(r -> r.tenancyId().equals(tenancyId))
                        .forEach(result::add);
            });
        } catch (IOException e) {
            LOG.warning("Failed to list tokens for " + actorId + ": " + e.getMessage());
        }
        return result;
    }

    @Override
    public void delete(String actorId, String provider, String tenancyId) {
        var records = readRecords(actorId, provider);
        records.removeIf(r -> r.tenancyId().equals(tenancyId));
        writeRecords(actorId, provider, records);
    }

    @Override
    public void updateTokens(String actorId, String provider, String tenancyId,
                             String accessToken, String refreshToken, Instant expiresAt) {
        var records = readRecords(actorId, provider);
        List<OAuthTokenRecord> updated = new ArrayList<>();
        for (var r : records) {
            if (r.tenancyId().equals(tenancyId) && r.isDefault()) {
                updated.add(new OAuthTokenRecord(r.actorId(), r.tenancyId(), r.provider(),
                        accessToken, refreshToken, r.grantedScopes(), expiresAt,
                        r.createdAt(), r.name(), r.isDefault(), r.email()));
            } else {
                updated.add(r);
            }
        }
        writeRecords(actorId, provider, updated);
    }

    @Override
    public Optional<OAuthTokenRecord> findByName(String actorId, String provider,
                                                  String tenancyId, String name) {
        return readRecords(actorId, provider).stream()
                .filter(r -> r.tenancyId().equals(tenancyId))
                .filter(r -> r.name().equals(name))
                .findFirst();
    }

    @Override
    public List<OAuthTokenRecord> findAllForProvider(String actorId, String provider,
                                                      String tenancyId) {
        return readRecords(actorId, provider).stream()
                .filter(r -> r.tenancyId().equals(tenancyId))
                .toList();
    }

    @Override
    public void deleteByName(String actorId, String provider, String tenancyId, String name) {
        var records = readRecords(actorId, provider);
        records.removeIf(r -> r.tenancyId().equals(tenancyId) && r.name().equals(name));
        writeRecords(actorId, provider, records);
    }

    @Override
    public void setDefault(String actorId, String provider, String tenancyId, String name) {
        var records = readRecords(actorId, provider);
        List<OAuthTokenRecord> updated = new ArrayList<>();
        for (var r : records) {
            if (!r.tenancyId().equals(tenancyId)) {
                updated.add(r);
            } else {
                updated.add(new OAuthTokenRecord(r.actorId(), r.tenancyId(), r.provider(),
                        r.accessToken(), r.refreshToken(), r.grantedScopes(), r.expiresAt(),
                        r.createdAt(), r.name(), r.name().equals(name), r.email()));
            }
        }
        writeRecords(actorId, provider, updated);
    }
}
