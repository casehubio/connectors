package io.casehub.connectors.chat.teams;

import io.casehub.platform.api.handler.Handler;

public interface InvokeHandler extends Handler<InvokeRequest, InvokeResponse> {
    String name();
    @Override InvokeResponse handle(InvokeRequest request);
}
