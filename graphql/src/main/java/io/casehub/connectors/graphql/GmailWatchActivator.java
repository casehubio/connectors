package io.casehub.connectors.graphql;

import io.casehub.connectors.email.google.inbound.GmailWatchManager;
import io.casehub.connectors.lifecycle.ConnectorStatus;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.ObservesAsync;
import jakarta.inject.Inject;

@ApplicationScoped
public class GmailWatchActivator {

    private final GmailWatchManager watchManager;

    @Inject
    public GmailWatchActivator(GmailWatchManager watchManager) {
        this.watchManager = watchManager;
    }

    public void onSetupCompleted(@ObservesAsync ConnectorSetupCompleted event) {
        if (event.status() == ConnectorStatus.READY
                && "email-google-inbound".equals(event.connectorId())) {
            watchManager.refreshWatches();
        }
    }
}
