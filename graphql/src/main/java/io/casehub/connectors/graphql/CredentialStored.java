package io.casehub.connectors.graphql;

public record CredentialStored(String credentialKey, String instanceName) {
    public CredentialStored(String credentialKey) {
        this(credentialKey, null);
    }
}
