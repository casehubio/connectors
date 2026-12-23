package io.casehub.connectors.fixture;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.casehub.platform.api.authn.StaticCredentialRecord;
import io.casehub.platform.api.authn.StaticCredentialStore;
import jakarta.enterprise.context.ApplicationScoped;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;

@ApplicationScoped
public class FileBackedStaticCredentialStore implements StaticCredentialStore {

    private static final Logger LOG = Logger.getLogger(FileBackedStaticCredentialStore.class.getName());
    private static final ObjectMapper MAPPER = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .setSerializationInclusion(JsonInclude.Include.NON_NULL);

    private final Path baseDir;

    public FileBackedStaticCredentialStore() {
        this(Path.of(System.getProperty("user.home"), ".casehub", "fixture", "credentials", "static"));
    }

    FileBackedStaticCredentialStore(Path baseDir) {
        this.baseDir = baseDir;
    }

    private Path providerFile(String actorId, String provider) {
        return baseDir.resolve(actorId).resolve(provider + ".json");
    }

    private synchronized List<StaticCredentialRecord> readRecords(String actorId, String provider) {
        Path file = providerFile(actorId, provider);
        if (!Files.exists(file)) return new ArrayList<>();
        try {
            return new ArrayList<>(MAPPER.readValue(file.toFile(),
                    new TypeReference<List<StaticCredentialRecord>>() {}));
        } catch (IOException e) {
            LOG.warning("Failed to read " + file + ": " + e.getMessage());
            return new ArrayList<>();
        }
    }

    private synchronized void writeRecords(String actorId, String provider,
                                            List<StaticCredentialRecord> records) {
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
    public synchronized void store(StaticCredentialRecord record) {
        var records = readRecords(record.actorId(), record.provider());
        records.removeIf(r -> r.name().equals(record.name())
                && r.tenancyId().equals(record.tenancyId()));
        records.add(record);
        writeRecords(record.actorId(), record.provider(), records);
    }

    @Override
    public Optional<StaticCredentialRecord> find(String actorId, String provider, String tenancyId) {
        return readRecords(actorId, provider).stream()
                .filter(r -> r.tenancyId().equals(tenancyId))
                .filter(StaticCredentialRecord::isDefault)
                .findFirst();
    }

    @Override
    public List<StaticCredentialRecord> findAll(String actorId, String tenancyId) {
        List<StaticCredentialRecord> result = new ArrayList<>();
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
            LOG.warning("Failed to list credentials for " + actorId + ": " + e.getMessage());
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
    public Optional<StaticCredentialRecord> findByName(String actorId, String provider,
                                                        String tenancyId, String name) {
        return readRecords(actorId, provider).stream()
                .filter(r -> r.tenancyId().equals(tenancyId))
                .filter(r -> r.name().equals(name))
                .findFirst();
    }

    @Override
    public List<StaticCredentialRecord> findAllForProvider(String actorId, String provider,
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
        List<StaticCredentialRecord> updated = new ArrayList<>();
        for (var r : records) {
            if (!r.tenancyId().equals(tenancyId)) {
                updated.add(r);
            } else {
                updated.add(new StaticCredentialRecord(r.actorId(), r.tenancyId(), r.provider(),
                        r.credential(), r.type(), r.createdAt(), r.updatedAt(), r.state(),
                        r.expiresAt(), r.name(), r.name().equals(name)));
            }
        }
        writeRecords(actorId, provider, updated);
    }
}
