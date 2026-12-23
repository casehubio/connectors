package io.casehub.connectors.email.jmap;

import io.casehub.connectors.lifecycle.ProviderCredentialFacade;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.enterprise.inject.Produces;

@ApplicationScoped
public class EmailJmapBeans {

    @Produces
    @ApplicationScoped
    JmapClient jmapClient(Instance<ProviderCredentialFacade> facadeInstance) {
        String url = "https://mail.reeva.me";
        if (facadeInstance.isResolvable()) {
            url = facadeInstance.get().resolve("jmap", "url").orElse(url);
        }
        return new JmapClient(url);
    }

    @Produces
    @ApplicationScoped
    JmapEmailPlatform jmapEmailPlatform(JmapClient client,
            Instance<ProviderCredentialFacade> facadeInstance) {
        if (!facadeInstance.isResolvable()) {
            return new JmapEmailPlatform(client);
        }
        var facade = facadeInstance.get();
        return new JmapEmailPlatform(client,
                facade.resolve("jmap", "url").orElse("https://mail.reeva.me"),
                facade.resolve("jmap", "username").orElse(""),
                facade.resolve("jmap", "password").orElse(""));
    }
}
