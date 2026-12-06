package io.casehub.connectors.lifecycle.deployment;

import io.casehub.connectors.lifecycle.ConfigAwareCredentialFacade;
import io.casehub.connectors.lifecycle.PersistentCredentialFacade;
import io.casehub.connectors.lifecycle.ProviderCredentialFacade;
import io.quarkus.arc.BeanCreator;
import io.quarkus.arc.SyntheticCreationalContext;
import org.eclipse.microprofile.config.ConfigProvider;

public class DefaultFacadeCreator implements BeanCreator<ProviderCredentialFacade> {

    @Override
    public ProviderCredentialFacade create(SyntheticCreationalContext<ProviderCredentialFacade> context) {
        var home            = java.nio.file.Path.of(System.getProperty("user.home"));
        var credentialsFile = home.resolve(".casehub/credentials.yaml");
        var persistent = new PersistentCredentialFacade(credentialsFile);
        return new ConfigAwareCredentialFacade(persistent,
                key -> ConfigProvider.getConfig().getOptionalValue(key, String.class));
    }
}
