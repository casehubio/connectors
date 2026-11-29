package io.casehub.connectors.graphql;

import io.casehub.connectors.InboundConnectorService;
import io.casehub.connectors.lifecycle.ConnectorStatus;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.ObservesAsync;
import jakarta.inject.Inject;

@ApplicationScoped
public class InboundConnectorActivator {

    private final InboundConnectorService inboundService;

    @Inject
    public InboundConnectorActivator(InboundConnectorService inboundService) {
        this.inboundService = inboundService;
    }

    public void onSetupCompleted(@ObservesAsync ConnectorSetupCompleted event) {
        if (event.status() == ConnectorStatus.READY) {
            inboundService.start(event.connectorId());
        }
    }
}
