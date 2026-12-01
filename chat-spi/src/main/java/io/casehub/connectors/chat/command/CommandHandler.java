package io.casehub.connectors.chat.command;

import io.casehub.platform.api.handler.Handler;

public interface CommandHandler extends Handler<CommandInvocation, CommandResponse> {
    CommandDefinition definition();
    @Override CommandResponse handle(CommandInvocation invocation);
}
