package io.casehub.connectors.lifecycle;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class VariableContextTest {

    @Test
    void seedVariablesAvailableForInterpolation() {
        var ctx = new VariableContext(Map.of("number", "+447123456789"));
        var result = ctx.interpolate(Map.of("account", "${number}"));
        assertThat(result).containsEntry("account", "+447123456789");
    }

    @Test
    void captureWritesDotQualifiedKeys() {
        var ctx = new VariableContext(Map.of());
        ctx.capture("verification", Map.of("code", "123-456", "from", "+441234567890"));
        var result = ctx.interpolate(Map.of("verificationCode", "${verification.code}"));
        assertThat(result).containsEntry("verificationCode", "123-456");
    }

    @Test
    void unresolvedExpressionsPassThrough() {
        var ctx = new VariableContext(Map.of());
        var result = ctx.interpolate(Map.of("field", "${unknown.var}"));
        assertThat(result).containsEntry("field", "${unknown.var}");
    }

    @Test
    void nonStringValuesPassedThrough() {
        var ctx = new VariableContext(Map.of());
        var result = ctx.interpolate(Map.of("count", 42, "flag", true));
        assertThat(result).containsEntry("count", 42);
        assertThat(result).containsEntry("flag", true);
    }

    @Test
    void multipleExpressionsInOneValue() {
        var ctx = new VariableContext(Map.of("host", "localhost", "port", "8080"));
        var result = ctx.interpolate(Map.of("url", "${host}:${port}"));
        assertThat(result).containsEntry("url", "localhost:8080");
    }

    @Test
    void snapshotReturnsImmutableCopy() {
        var ctx = new VariableContext(Map.of("a", "1"));
        ctx.capture("ns", Map.of("b", "2"));
        var snap = ctx.snapshot();
        assertThat(snap).containsEntry("a", "1");
        assertThat(snap).containsEntry("ns.b", "2");
        assertThat(snap).isUnmodifiable();
    }
}
