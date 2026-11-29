package io.casehub.connectors.graphql;

import io.casehub.connectors.InboundConnectorService;
import io.casehub.connectors.chat.command.CommandService;
import io.casehub.connectors.email.google.inbound.GmailWatchManager;
import io.casehub.connectors.lifecycle.ConnectorStatus;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.any;

class RuntimeActivatorTest {

    @Test
    void inbound_activator_starts_connector_on_ready() {
        var service = mock(InboundConnectorService.class);
        var activator = new InboundConnectorActivator(service);

        activator.onSetupCompleted(new ConnectorSetupCompleted("chat-signal", ConnectorStatus.READY));

        verify(service).start("chat-signal");
    }

    @Test
    void inbound_activator_ignores_non_ready() {
        var service = mock(InboundConnectorService.class);
        var activator = new InboundConnectorActivator(service);

        activator.onSetupCompleted(new ConnectorSetupCompleted("chat-signal", ConnectorStatus.ERROR));

        verify(service, never()).start(any());
    }

    @Test
    void gmail_activator_triggers_refresh_for_gmail_inbound() {
        var manager = mock(GmailWatchManager.class);
        var activator = new GmailWatchActivator(manager);

        activator.onSetupCompleted(new ConnectorSetupCompleted("email-google-inbound", ConnectorStatus.READY));

        verify(manager).refreshWatches();
    }

    @Test
    void gmail_activator_ignores_other_connectors() {
        var manager = mock(GmailWatchManager.class);
        var activator = new GmailWatchActivator(manager);

        activator.onSetupCompleted(new ConnectorSetupCompleted("telegram", ConnectorStatus.READY));

        verify(manager, never()).refreshWatches();
    }

    @Test
    void gmail_activator_ignores_non_ready() {
        var manager = mock(GmailWatchManager.class);
        var activator = new GmailWatchActivator(manager);

        activator.onSetupCompleted(new ConnectorSetupCompleted("email-google-inbound", ConnectorStatus.ERROR));

        verify(manager, never()).refreshWatches();
    }

    @Test
    void command_activator_registers_on_ready() {
        var service = mock(CommandService.class);
        var activator = new CommandRegistrationActivator(service);

        activator.onSetupCompleted(new ConnectorSetupCompleted("discord", ConnectorStatus.READY));

        verify(service).registerForPlatform("discord");
    }

    @Test
    void command_activator_ignores_non_ready() {
        var service = mock(CommandService.class);
        var activator = new CommandRegistrationActivator(service);

        activator.onSetupCompleted(new ConnectorSetupCompleted("discord", ConnectorStatus.ERROR));

        verify(service, never()).registerForPlatform(any());
    }
}
