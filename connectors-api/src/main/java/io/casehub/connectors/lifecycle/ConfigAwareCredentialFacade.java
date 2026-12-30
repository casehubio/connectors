package io.casehub.connectors.lifecycle;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

public class ConfigAwareCredentialFacade implements ProviderCredentialFacade {

    static final String DELETED_SENTINEL = "__DELETED__";

    private final ProviderCredentialFacade delegate;
    private final Function<String, Optional<String>> configLookup;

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
        if (stored.isPresent()) {
            if (DELETED_SENTINEL.equals(stored.get())) return Optional.empty();
            return stored;
        }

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
        var stored = delegate.resolve(providerId, field);
        if (stored.isPresent()) {
            if (DELETED_SENTINEL.equals(stored.get())) return CredentialSource.NONE;
            return CredentialSource.CREDENTIAL_STORE;
        }

        String envValue = System.getenv(toEnvKey(providerId, field));
        if (envValue != null && !envValue.isBlank()) return CredentialSource.ENVIRONMENT;

        if (configLookup.apply(toConfigKey(providerId, field)).isPresent())
            return CredentialSource.CONFIG;

        return CredentialSource.NONE;
    }

    @Override
    public void store(String providerId, String field, String value) {
        delegate.store(providerId, field, value);
    }

    @Override
    public void remove(String providerId, String field) {
        if (configLookup.apply(toConfigKey(providerId, field)).isPresent()
                || System.getenv(toEnvKey(providerId, field)) != null) {
            delegate.store(providerId, field, DELETED_SENTINEL);
        } else {
            delegate.remove(providerId, field);
        }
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

}
