package io.casehub.connectors.graphql.dto;

public record BrowserAuthResult(String status, String credentialKey,
                                 String interventionId, String url) {
    public static BrowserAuthResult completed(String credentialKey) {
        return new BrowserAuthResult("completed", credentialKey, null, null);
    }

    public static BrowserAuthResult interventionRequested(String interventionId, String url) {
        return new BrowserAuthResult("intervention_requested", null, interventionId, url);
    }
}
