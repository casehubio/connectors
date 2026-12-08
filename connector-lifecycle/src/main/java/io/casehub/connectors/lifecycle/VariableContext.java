package io.casehub.connectors.lifecycle;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

class VariableContext {

    private static final Pattern VAR_PATTERN = Pattern.compile("\\$\\{([^}]+)}");

    private final Map<String, Object> variables;

    VariableContext(Map<String, Object> seed) {
        this.variables = new LinkedHashMap<>(seed);
    }

    void capture(String namespace, Map<String, Object> output) {
        for (var entry : output.entrySet()) {
            variables.put(namespace + "." + entry.getKey(), entry.getValue());
        }
    }

    Map<String, Object> interpolate(Map<String, Object> params) {
        var result = new LinkedHashMap<String, Object>();
        for (var entry : params.entrySet()) {
            result.put(entry.getKey(), interpolateValue(entry.getValue()));
        }
        return result;
    }

    Map<String, Object> snapshot() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(variables));
    }

    private Object interpolateValue(Object value) {
        if (!(value instanceof String s)) {
            return value;
        }
        Matcher m = VAR_PATTERN.matcher(s);
        if (!m.find()) {
            return s;
        }
        m.reset();
        var sb = new StringBuilder();
        while (m.find()) {
            var key = m.group(1);
            var resolved = variables.get(key);
            if (resolved != null) {
                m.appendReplacement(sb, Matcher.quoteReplacement(resolved.toString()));
            } else {
                m.appendReplacement(sb, Matcher.quoteReplacement(m.group()));
            }
        }
        m.appendTail(sb);
        return sb.toString();
    }
}
