package io.casehub.connectors.lifecycle;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface ProviderCredentialFacade {

    Optional<String> resolve(String providerId, String field);

    Map<String, String> resolveAll(String providerId);

    boolean isConfigured(String providerId, List<String> requiredFields);

    CredentialSource source(String providerId, String field);

    default void store(String providerId, String field, String value) {}

    default void remove(String providerId, String field)              {}

    default Optional<String> resolve(String providerId, String field, String name) {
        return resolve(compositeKey(providerId, name), field);
    }

    default Map<String, String> resolveAll(String providerId, String name) {
        return resolveAll(compositeKey(providerId, name));
    }

    default boolean isConfigured(String providerId, List<String> requiredFields, String name) {
        return isConfigured(compositeKey(providerId, name), requiredFields);
    }

    default CredentialSource source(String providerId, String field, String name) {
        return source(compositeKey(providerId, name), field);
    }

    default void store(String providerId, String field, String value, String name) {
        store(compositeKey(providerId, name), field, value);
    }

    default void remove(String providerId, String field, String name) {
        remove(compositeKey(providerId, name), field);
    }

    default List<String> instanceNames(String providerId) {
        return List.of("default");
    }

    private static String compositeKey(String providerId, String name) {
        return "default".equals(name) ? providerId : providerId + "/" + name;
    }

    enum CredentialSource {CREDENTIAL_STORE, CONFIG, ENVIRONMENT, SERVICE_CONNECTION, NONE}
}
