package io.casehub.connectors.fixture;

import io.casehub.platform.api.identity.CurrentPrincipal;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

import java.util.Collections;
import java.util.Set;

@ApplicationScoped
public class FixtureCurrentPrincipal implements CurrentPrincipal {

    private static final String DEFAULT_TENANT = "fixture";

    private final Instance<SecurityIdentity> identityInstance;

    @Inject
    public FixtureCurrentPrincipal(Instance<SecurityIdentity> identityInstance) {
        this.identityInstance = identityInstance;
    }

    private SecurityIdentity identity() {
        try {
            if (identityInstance.isResolvable()) {
                var id = identityInstance.get();
                id.isAnonymous();
                return id;
            }
        } catch (Exception e) {
            return null;
        }
        return null;
    }

    @Override
    public String actorId() {
        var id = identity();
        return (id != null && !id.isAnonymous()) ? id.getPrincipal().getName() : "anonymous";
    }

    @Override
    public Set<String> groups() {
        var id = identity();
        return (id != null && !id.isAnonymous()) ? id.getRoles() : Collections.emptySet();
    }

    @Override
    public String tenancyId() {
        return DEFAULT_TENANT;
    }

    @Override
    public boolean isCrossTenantAdmin() {
        return false;
    }
}
