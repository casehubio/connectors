package io.casehub.connectors.lifecycle;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryCredentialFacade implements ProviderCredentialFacade {

    private final Map<String, Map<String, String>> credentials;

    public InMemoryCredentialFacade(Map<String, Map<String, String>> credentials) {
        this.credentials = new java.util.concurrent.ConcurrentHashMap<>();
        credentials.forEach((k, v) -> this.credentials.put(k, new java.util.concurrent.ConcurrentHashMap<>(v)));
    }

    @Override
    public Optional<String> resolve(String providerId, String field) {
        return Optional.ofNullable(credentials.getOrDefault(providerId, Map.of()).get(field));
    }

    @Override
    public Map<String, String> resolveAll(String providerId) {
        return credentials.getOrDefault(providerId, Map.of());
    }

    @Override
    public boolean isConfigured(String providerId, List<String> requiredFields) {
        var providerCreds = credentials.getOrDefault(providerId, Map.of());
        return requiredFields.stream().allMatch(providerCreds::containsKey);
    }

    @Override
    public CredentialSource source(String providerId, String field) {
        return resolve(providerId, field).isPresent() ? CredentialSource.CREDENTIAL_STORE : CredentialSource.NONE;
    }

    @Override
    public void store(String providerId, String field, String value) {
        credentials.computeIfAbsent(providerId, k -> new java.util.concurrent.ConcurrentHashMap<>()).put(field, value);
    }

    @Override
    public void remove(String providerId, String field) {
        var fields = credentials.get(providerId);
        if (fields != null) {
            fields.remove(field);
            if (fields.isEmpty()) {
                credentials.remove(providerId);
            }
        }
    }


    @Override
    public List<String> instanceNames(String providerId) {
        String prefix = providerId + "/";
        var    names  = new java.util.ArrayList<String>();
        for (var key : credentials.keySet()) {
            if (key.equals(providerId)) {
                names.add("default");
            } else if (key.startsWith(prefix)) {
                names.add(key.substring(prefix.length()));
            }
        }
        if (names.isEmpty()) {names.add("default");}
        return names;
    }
}
