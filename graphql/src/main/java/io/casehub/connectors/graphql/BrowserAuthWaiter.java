package io.casehub.connectors.graphql;

import io.casehub.connectors.lifecycle.ProviderCredentialFacade;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.ObservesAsync;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@ApplicationScoped
public class BrowserAuthWaiter {

    private final ConcurrentHashMap<String, CompletableFuture<String>> pending = new ConcurrentHashMap<>();
    private final ProviderCredentialFacade credentialFacade;

    @Inject
    public BrowserAuthWaiter(Instance<ProviderCredentialFacade> credentialFacadeInstance) {
        this(credentialFacadeInstance.isResolvable() ? credentialFacadeInstance.get() : null);
    }

    BrowserAuthWaiter(ProviderCredentialFacade credentialFacade) {
        this.credentialFacade = credentialFacade;
    }

    public CompletableFuture<String> awaitCallback(String credentialKey, Duration timeout) {
        if (credentialFacade != null
                && credentialFacade.resolve(credentialKey, "access-token").isPresent()) {
            return CompletableFuture.completedFuture(credentialKey);
        }
        var future = new CompletableFuture<String>();
        pending.put(credentialKey, future);
        future.orTimeout(timeout.toMillis(), TimeUnit.MILLISECONDS)
              .whenComplete((r, ex) -> pending.remove(credentialKey));
        return future;
    }

    public void onCredentialStored(@ObservesAsync CredentialStored event) {
        var future = pending.get(event.credentialKey());
        if (future != null) {
            future.complete(event.credentialKey());
        }
    }
}
