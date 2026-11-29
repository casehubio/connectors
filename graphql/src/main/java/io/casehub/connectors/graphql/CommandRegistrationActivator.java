package io.casehub.connectors.graphql;

import io.casehub.connectors.chat.command.CommandService;
import io.casehub.connectors.lifecycle.ConnectorStatus;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.ObservesAsync;
import jakarta.inject.Inject;

@ApplicationScoped
public class CommandRegistrationActivator {

    private final CommandService commandService;

    @Inject
    public CommandRegistrationActivator(CommandService commandService) {
        this.commandService = commandService;
    }

    public void onSetupCompleted(@ObservesAsync ConnectorSetupCompleted event) {
        if (event.status() == ConnectorStatus.READY) {
            commandService.registerForPlatform(event.connectorId());
        }
    }
}
