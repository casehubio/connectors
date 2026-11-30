package io.casehub.connectors.graphql;

import io.casehub.connectors.lifecycle.InMemoryCredentialFacade;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BrowserAuthWaiterTest {

    private BrowserAuthWaiter waiter;

    @BeforeEach
    void setUp() {
        waiter = new BrowserAuthWaiter(new InMemoryCredentialFacade(Map.of()));
    }

    @Test
    void awaitCallback_completes_on_event() throws Exception {
        var future = waiter.awaitCallback("google", Duration.ofSeconds(5));
        assertThat(future.isDone()).isFalse();

        waiter.onCredentialStored(new CredentialStored("google"));

        assertThat(future.get(1, TimeUnit.SECONDS)).isEqualTo("google");
    }

    @Test
    void awaitCallback_times_out() {
        var future = waiter.awaitCallback("google", Duration.ofMillis(50));

        assertThatThrownBy(() -> future.get(1, TimeUnit.SECONDS))
                .isInstanceOf(ExecutionException.class)
                .hasCauseInstanceOf(TimeoutException.class);
    }

    @Test
    void awaitCallback_completes_immediately_if_credential_exists() throws Exception {
        var facade = new InMemoryCredentialFacade(Map.of(
                "google", Map.of("access-token", "tok-123")));
        var w = new BrowserAuthWaiter(facade);

        var future = w.awaitCallback("google", Duration.ofSeconds(5));
        assertThat(future.isDone()).isTrue();
        assertThat(future.get()).isEqualTo("google");
    }

    @Test
    void awaitCallback_ignores_unrelated_events() throws Exception {
        var future = waiter.awaitCallback("google", Duration.ofSeconds(5));

        waiter.onCredentialStored(new CredentialStored("microsoft"));

        assertThat(future.isDone()).isFalse();

        waiter.onCredentialStored(new CredentialStored("google"));
        assertThat(future.get(1, TimeUnit.SECONDS)).isEqualTo("google");
    }

    @Test
    void awaitCallback_cleans_up_on_completion() throws Exception {
        var future = waiter.awaitCallback("google", Duration.ofSeconds(5));
        waiter.onCredentialStored(new CredentialStored("google"));
        future.get(1, TimeUnit.SECONDS);

        var future2 = waiter.awaitCallback("google", Duration.ofSeconds(5));
        assertThat(future2.isDone()).isFalse();
    }

    @Test
    void awaitCallback_cleans_up_on_timeout() throws Exception {
        var future = waiter.awaitCallback("google", Duration.ofMillis(50));

        try { future.get(1, TimeUnit.SECONDS); } catch (Exception ignored) {}

        var future2 = waiter.awaitCallback("google", Duration.ofSeconds(5));
        assertThat(future2).isNotSameAs(future);
    }
}
