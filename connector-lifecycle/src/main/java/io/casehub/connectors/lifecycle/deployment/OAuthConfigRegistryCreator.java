package io.casehub.connectors.lifecycle.deployment;

import io.casehub.connectors.lifecycle.ConnectorManifestLoader;
import io.casehub.connectors.lifecycle.ProviderManifest;
import io.casehub.connectors.lifecycle.ProviderManifestLoader;
import io.casehub.connectors.lifecycle.OAuthConfigRegistry;
import io.quarkus.arc.BeanCreator;
import io.quarkus.arc.SyntheticCreationalContext;

import java.util.HashMap;

public class OAuthConfigRegistryCreator implements BeanCreator<OAuthConfigRegistry> {

    @Override
    public OAuthConfigRegistry create(SyntheticCreationalContext<OAuthConfigRegistry> context) {
        var manifests = ConnectorManifestLoader.discoverFromClasspath();
        var families = ProviderManifestLoader.discover();
        var configs = new HashMap<String, OAuthConfigRegistry.OAuthConfig>();
        for (var m : manifests) {
            var auth = m.connector().auth();
            if (auth != null && auth.oauth() != null) {
                var consent = ProviderManifest.ConsentStrategy.AGGREGATED;
                if (auth.family() != null) {
                    var family = families.get(auth.family());
                    if (family != null && family.provider().consent() != null) {
                        consent = family.provider().consent();
                    }
                }
                var flows = auth.family() != null && families.containsKey(auth.family())
                        ? families.get(auth.family()).provider().flows() : null;
                configs.putIfAbsent(m.connector().credentialKey(),
                        new OAuthConfigRegistry.OAuthConfig(auth.oauth(), consent, flows));
            }
        }
        return new OAuthConfigRegistry(configs);
    }
}
