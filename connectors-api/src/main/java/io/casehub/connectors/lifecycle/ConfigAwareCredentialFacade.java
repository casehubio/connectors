package io.casehub.connectors.lifecycle;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

public class ConfigAwareCredentialFacade implements ProviderCredentialFacade {

    private final ProviderCredentialFacade delegate;
    private final Function<String, Optional<String>> configLookup;
    private final java.util.Set<String> suppressed = java.util.concurrent.ConcurrentHashMap.newKeySet();

    public ConfigAwareCredentialFacade(ProviderCredentialFacade delegate) {
        this(delegate, key -> Optional.empty());
    }

    public ConfigAwareCredentialFacade(ProviderCredentialFacade delegate,
                                       Function<String, Optional<String>> configLookup) {
        this.delegate = delegate;
        this.configLookup = configLookup;
    }

    @Override
    public Optional<String> resolve(String providerId, String field) {
        var stored = delegate.resolve(providerId, field);
        if (stored.isPresent()) return stored;

        if (suppressed.contains(suppressionKey(providerId, field))) return Optional.empty();

        String envValue = System.getenv(toEnvKey(providerId, field));
        if (envValue != null && !envValue.isBlank()) return Optional.of(envValue);

        var configValue = configLookup.apply(toConfigKey(providerId, field));
        if (configValue.isPresent()) return configValue;

        return Optional.empty();
    }

    @Override
    public Map<String, String> resolveAll(String providerId) {
        return delegate.resolveAll(providerId);
    }

    @Override
    public boolean isConfigured(String providerId, List<String> requiredFields) {
        return requiredFields.stream()
                .allMatch(f -> resolve(providerId, f).isPresent());
    }

    @Override
    public CredentialSource source(String providerId, String field) {
        if (delegate.resolve(providerId, field).isPresent()) return CredentialSource.CREDENTIAL_STORE;

        if (suppressed.contains(suppressionKey(providerId, field))) return CredentialSource.NONE;

        String envValue = System.getenv(toEnvKey(providerId, field));
        if (envValue != null && !envValue.isBlank()) return CredentialSource.ENVIRONMENT;

        if (configLookup.apply(toConfigKey(providerId, field)).isPresent())
            return CredentialSource.CONFIG;

        return CredentialSource.NONE;
    }

    @Override
    public void store(String providerId, String field, String value) {
        suppressed.remove(suppressionKey(providerId, field));
        delegate.store(providerId, field, value);
    }

    @Override
    public void remove(String providerId, String field) {
        delegate.remove(providerId, field);
        suppressed.add(suppressionKey(providerId, field));
    }

    @Override
    public Optional<String> resolve(String providerId, String field, String name) {
        if ("default".equals(name)) {
            return resolve(providerId, field);
        }
        return delegate.resolve(providerId, field, name);
    }

    @Override
    public CredentialSource source(String providerId, String field, String name) {
        if ("default".equals(name)) {
            return source(providerId, field);
        }
        return delegate.resolve(providerId, field, name).isPresent()
               ? CredentialSource.CREDENTIAL_STORE : CredentialSource.NONE;
    }

    @Override
    public List<String> instanceNames(String providerId) {
        return delegate.instanceNames(providerId);
    }


    public Function<String, Optional<String>> configLookup() {
        return configLookup;
    }


    static String toConfigKey(String providerId, String field) {
        return "casehub." + providerId + "." + field;
    }

    static String toEnvKey(String providerId, String field) {
        return ("CASEHUB_" + providerId + "_" + field)
                .toUpperCase().replace('-', '_');
    }

    private static String suppressionKey(String providerId, String field) {
        return providerId + "." + field;
    }
}
