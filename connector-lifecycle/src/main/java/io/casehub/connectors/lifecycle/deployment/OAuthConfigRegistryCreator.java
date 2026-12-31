package io.casehub.connectors.lifecycle.deployment;

import io.casehub.connectors.lifecycle.ConnectorManifest;
import io.casehub.connectors.lifecycle.ConnectorManifestLoader;
import io.casehub.connectors.lifecycle.OAuthConfigRegistry;
import io.quarkus.arc.BeanCreator;
import io.quarkus.arc.SyntheticCreationalContext;

import java.util.HashMap;

public class OAuthConfigRegistryCreator implements BeanCreator<OAuthConfigRegistry> {

    @Override
    public OAuthConfigRegistry create(SyntheticCreationalContext<OAuthConfigRegistry> context) {
        var manifests = ConnectorManifestLoader.discoverFromClasspath();
        var configs   = new HashMap<String, OAuthConfigRegistry.OAuthConfig>();
        for (var m : manifests) {
            var auth = m.connector().auth();
            if (auth != null && auth.oauth() != null) {
                var consent = auth.consent() != null
                              ? auth.consent()
                              : ConnectorManifest.ConsentStrategy.AGGREGATED;
                var flows = auth.flowDeclarations();
                configs.putIfAbsent(m.connector().credentialKey(),
                                    new OAuthConfigRegistry.OAuthConfig(auth.oauth(), consent, flows));
            }
        }
        return new OAuthConfigRegistry(configs);
    }
}
