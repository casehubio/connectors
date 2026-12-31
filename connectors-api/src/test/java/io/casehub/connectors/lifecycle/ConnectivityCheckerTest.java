package io.casehub.connectors.lifecycle;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ConnectivityCheckerTest {

    @Test
    void interpolateFields_replaces_field_placeholders() {
        var result = ConnectivityChecker.interpolateFields(
                "{api-url}/bot{bot-token}/getMe",
                Map.of("api-url", "https://api.telegram.org", "bot-token", "123:ABC"));

        assertThat(result).isEqualTo("https://api.telegram.org/bot123:ABC/getMe");
    }

    @Test
    void interpolateFields_leaves_unresolved_placeholders() {
        var result = ConnectivityChecker.interpolateFields(
                "{api-url}/api/v1/rpc",
                Map.of());

        assertThat(result).isEqualTo("{api-url}/api/v1/rpc");
    }

    @Test
    void interpolateFields_handles_no_placeholders() {
        var result = ConnectivityChecker.interpolateFields(
                "http://localhost:7583/api/v1/rpc",
                Map.of());

        assertThat(result).isEqualTo("http://localhost:7583/api/v1/rpc");
    }

    @Test
    void resolveConfigExpressions_resolves_with_default() {
        var result = ConnectivityChecker.resolveConfigExpressions(
                "${casehub.nonexistent.url:http://fallback:1234}/api",
                key -> java.util.Optional.empty());

        assertThat(result).isEqualTo("http://fallback:1234/api");
    }

    @Test
    void resolveConfigExpressions_uses_config_value_when_present() {
        var result = ConnectivityChecker.resolveConfigExpressions(
                "${casehub.signal.api-url:http://localhost:7583}/api/v1/rpc",
                key -> "casehub.signal.api-url".equals(key)
                        ? java.util.Optional.of("http://signal.prod:8080") : java.util.Optional.empty());

        assertThat(result).isEqualTo("http://signal.prod:8080/api/v1/rpc");
    }

    @Test
    void check_returns_unreachable_for_connection_refused() {
        var result = ConnectivityChecker.check(
                "http://localhost:19999/health",
                Map.of(),
                key -> java.util.Optional.empty());

        assertThat(result.status()).isEqualTo("unreachable");
        assertThat(result.retryable()).isTrue();
        assertThat(result.endpoint()).isEqualTo("http://localhost:19999/health");
    }

    @Test
    void check_returns_error_for_unresolved_placeholders() {
        var result = ConnectivityChecker.check(
                "{api-url}/health",
                Map.of(),
                key -> java.util.Optional.empty());

        assertThat(result.status()).isEqualTo("error");
        assertThat(result.retryable()).isFalse();
        assertThat(result.message()).contains("unresolved");
    }

    @Test
    void resolveConfigExpressions_resolves_nested_expressions_inside_out() {
        var result = ConnectivityChecker.resolveConfigExpressions(
                "${casehub.signal.socket-path:${user.home}/.casehub/signal/signal-cli.sock}",
                key -> java.util.Optional.empty());

        assertThat(result).isEqualTo(System.getProperty("user.home") + "/.casehub/signal/signal-cli.sock");
    }

    @Test
    void resolveConfigExpressions_resolves_config_key_before_nested_default() {
        var result = ConnectivityChecker.resolveConfigExpressions(
                "${casehub.signal.socket-path:${user.home}/.casehub/signal/signal-cli.sock}",
                key -> "casehub.signal.socket-path".equals(key)
                       ? java.util.Optional.of("/custom/path/signal.sock") : java.util.Optional.empty());

        assertThat(result).isEqualTo("/custom/path/signal.sock");
    }


    @Test
    void resolveConfigExpressions_resolves_nested_expressions() {
        var result = ConnectivityChecker.resolveConfigExpressions(
                "${casehub.signal.socket-path:${user.home}/.casehub/signal/signal-cli.sock}",
                key -> java.util.Optional.empty());

        assertThat(result).isEqualTo(System.getProperty("user.home") + "/.casehub/signal/signal-cli.sock");
    }
}
