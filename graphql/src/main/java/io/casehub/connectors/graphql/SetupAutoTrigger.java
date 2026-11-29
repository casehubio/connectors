package io.casehub.connectors.graphql;

import io.casehub.connectors.graphql.dto.ConnectorSetupResult;
import io.casehub.connectors.lifecycle.ConnectorRegistry;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.ObservesAsync;
import jakarta.inject.Inject;

@ApplicationScoped
public class SetupAutoTrigger {

    private final ConnectorRegistry registry;
    private final ConnectorSetupExecutor executor;
    private final SetupExecutorFn executorFn;

    @FunctionalInterface
    interface SetupExecutorFn {
        ConnectorSetupResult execute(String id, boolean force, boolean dryRun);
    }

    @Inject
    public SetupAutoTrigger(ConnectorRegistry registry,
                            ConnectorSetupExecutor executor) {
        this.registry = registry;
        this.executor = executor;
        this.executorFn = null;
    }

    SetupAutoTrigger(ConnectorRegistry registry,
                     SetupExecutorFn executorFn) {
        this.registry = registry;
        this.executor = null;
        this.executorFn = executorFn;
    }

    public void onCredentialStored(@ObservesAsync CredentialStored event) {
        registry.connectorsByCredentialKey(event.credentialKey())
                .forEach(id -> {
                    if (executor != null) {
                        executor.execute(id, false, false);
                    } else if (executorFn != null) {
                        executorFn.execute(id, false, false);
                    }
                });
    }
}
