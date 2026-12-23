package io.casehub.connectors.fixture;

import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.runtime.QuarkusSecurityIdentity;
import jakarta.enterprise.inject.Instance;
import org.junit.jupiter.api.Test;

import java.util.Iterator;

import static org.assertj.core.api.Assertions.assertThat;

class FixtureCurrentPrincipalTest {

    @Test
    void authenticatedUser_returnsSubjectAsActorId() {
        var identity = QuarkusSecurityIdentity.builder()
                .setPrincipal(() -> "alice")
                .addRole("user")
                .build();
        var cp = new FixtureCurrentPrincipal(new SingleInstance<>(identity));

        assertThat(cp.actorId()).isEqualTo("alice");
        assertThat(cp.groups()).containsExactly("user");
        assertThat(cp.tenancyId()).isEqualTo("fixture");
        assertThat(cp.isCrossTenantAdmin()).isFalse();
    }

    @Test
    void anonymousIdentity_returnsAnonymous() {
        var identity = QuarkusSecurityIdentity.builder()
                .setAnonymous(true)
                .setPrincipal(() -> "anon")
                .build();
        var cp = new FixtureCurrentPrincipal(new SingleInstance<>(identity));

        assertThat(cp.actorId()).isEqualTo("anonymous");
        assertThat(cp.groups()).isEmpty();
    }

    @Test
    void noIdentity_returnsAnonymous() {
        var cp = new FixtureCurrentPrincipal(new EmptyInstance<>());

        assertThat(cp.actorId()).isEqualTo("anonymous");
        assertThat(cp.groups()).isEmpty();
    }

    private record SingleInstance<T>(T value) implements Instance<T> {
        @Override public T get() { return value; }
        @Override public boolean isResolvable() { return true; }
        @Override public boolean isAmbiguous() { return false; }
        @Override public boolean isUnsatisfied() { return false; }
        @Override public Instance<T> select(java.lang.annotation.Annotation... qualifiers) { return this; }
        @Override public <U extends T> Instance<U> select(Class<U> subtype, java.lang.annotation.Annotation... qualifiers) { throw new UnsupportedOperationException(); }
        @Override public <U extends T> Instance<U> select(jakarta.enterprise.util.TypeLiteral<U> subtype, java.lang.annotation.Annotation... qualifiers) { throw new UnsupportedOperationException(); }
        @Override public void destroy(T instance) {}
        @Override public Handle<T> getHandle() { throw new UnsupportedOperationException(); }
        @Override public Iterable<Handle<T>> handles() { throw new UnsupportedOperationException(); }
        @Override public Iterator<T> iterator() { return java.util.List.of(value).iterator(); }
    }

    private static class EmptyInstance<T> implements Instance<T> {
        @Override public T get() { throw new IllegalStateException("Not resolvable"); }
        @Override public boolean isResolvable() { return false; }
        @Override public boolean isAmbiguous() { return false; }
        @Override public boolean isUnsatisfied() { return true; }
        @Override public Instance<T> select(java.lang.annotation.Annotation... qualifiers) { return this; }
        @Override public <U extends T> Instance<U> select(Class<U> subtype, java.lang.annotation.Annotation... qualifiers) { throw new UnsupportedOperationException(); }
        @Override public <U extends T> Instance<U> select(jakarta.enterprise.util.TypeLiteral<U> subtype, java.lang.annotation.Annotation... qualifiers) { throw new UnsupportedOperationException(); }
        @Override public void destroy(T instance) {}
        @Override public Handle<T> getHandle() { throw new UnsupportedOperationException(); }
        @Override public Iterable<Handle<T>> handles() { throw new UnsupportedOperationException(); }
        @Override public Iterator<T> iterator() { return java.util.Collections.emptyIterator(); }
    }
}
