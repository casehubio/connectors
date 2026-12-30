package io.casehub.connectors.lifecycle.deployment;

public class TestChatPlatform implements ChatPlatformInterface {

    private final String apiKey;

    public TestChatPlatform(String apiKey) {
        this.apiKey = apiKey;
    }

    public TestChatPlatform() {
        this("");
    }

    @Override
    public String name() {
        return "test-chat";
    }

    public String apiKey() {
        return apiKey;
    }
}