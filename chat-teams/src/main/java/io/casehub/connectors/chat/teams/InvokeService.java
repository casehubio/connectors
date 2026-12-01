package io.casehub.connectors.chat.teams;

import io.casehub.platform.api.handler.NamedHandlerRegistry;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

public class InvokeService {

    private static final Logger LOG = Logger.getLogger(InvokeService.class.getName());

    private final NamedHandlerRegistry<InvokeRequest, InvokeResponse> registry =
            new NamedHandlerRegistry<>();

    public InvokeService(List<InvokeHandler> handlers) {
        Set<String> seen = new HashSet<>();
        for (InvokeHandler handler : handlers) {
            if (!seen.add(handler.name())) {
                throw new IllegalStateException(
                        "Duplicate invoke handler name: '" + handler.name() + "'");
            }
            registry.register(handler.name(), handler);
        }
    }

    public InvokeResponse dispatch(InvokeRequest request) {
        if (!registry.contains(request.name())) {
            LOG.fine("teams-invoke: no handler for: " + request.name());
            return new InvokeResponse.Accepted();
        }
        try {
            return registry.dispatch(request.name(), request);
        } catch (Exception e) {
            LOG.log(Level.WARNING, "teams-invoke: handler failed for: " + request.name(), e);
            return new InvokeResponse.Accepted();
        }
    }
}
