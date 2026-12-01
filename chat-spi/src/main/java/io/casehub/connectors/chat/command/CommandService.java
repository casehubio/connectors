package io.casehub.connectors.chat.command;

import io.casehub.connectors.chat.spi.ChatPlatform;
import io.casehub.connectors.chat.spi.Commands;
import io.casehub.platform.api.handler.NamedHandlerRegistry;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

public class CommandService {

    private static final Logger LOG =
            Logger.getLogger(CommandService.class.getName());

    private final NamedHandlerRegistry<CommandInvocation, CommandResponse> registry =
            new NamedHandlerRegistry<>();
    private final List<CommandDefinition> definitions;
    private final List<ChatPlatform> platforms;

    public CommandService(
            List<CommandHandler> handlers,
            List<ChatPlatform> platforms) {

        this.platforms = platforms;

        Set<String> seen = new HashSet<>();
        for (CommandHandler handler : handlers) {
            String name = handler.definition().name();
            if (!seen.add(name)) {
                throw new IllegalStateException(
                        "Duplicate command name: '" + name + "'");
            }
            registry.register(name, handler);
        }

        this.definitions = handlers.stream()
                .map(CommandHandler::definition)
                .toList();

        if (!definitions.isEmpty()) {
            for (ChatPlatform platform : platforms) {
                if (platform.supports(Commands.class)) {
                    try {
                        platform.commands().registerAll(definitions);
                    } catch (Exception e) {
                        LOG.log(Level.WARNING,
                                "Command registration failed on "
                                + platform.id(), e);
                    }
                }
            }
        }
    }

    public void registerForPlatform(String connectorId) {
        if (definitions.isEmpty()) return;
        for (ChatPlatform platform : platforms) {
            if (connectorId.equals(platform.id()) && platform.supports(Commands.class)) {
                try {
                    platform.commands().registerAll(definitions);
                } catch (Exception e) {
                    LOG.log(Level.WARNING,
                            "Command registration failed on " + platform.id(), e);
                }
            }
        }
    }

    public CommandResponse dispatch(
            String commandName,
            CommandInvocation invocation) {
        if (!registry.contains(commandName)) {
            LOG.warning("No handler for command: " + commandName);
            return new CommandResponse.Immediate(
                    "Unknown command: " + commandName, true);
        }
        return registry.dispatch(commandName, invocation);
    }

    public List<CommandDefinition> definitions() {
        return definitions;
    }
}
