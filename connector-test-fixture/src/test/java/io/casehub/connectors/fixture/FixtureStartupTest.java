package io.casehub.connectors.fixture;

import io.casehub.connectors.lifecycle.ConnectorRegistry;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@QuarkusTest
class FixtureStartupTest {

    @Inject
    ConnectorRegistry registry;

    @Test
    void appStartsAndConnectorsDiscovered() {
        assertThat(registry.all()).isNotEmpty();
        assertThat(registry.all().stream()
                .map(r -> r.manifest().connector().id())
                .toList()).contains("numbrrs");
    }
}
