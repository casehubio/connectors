package io.casehub.connectors.web.model;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

public record TranscriptData(List<Line> lines) {

    public TranscriptData {
        lines = lines != null ? Collections.unmodifiableList(lines) : List.of();
    }

    public record Line(String speaker, long startMs, long endMs, String text) {
        public Line {
            Objects.requireNonNull(text, "text");
            if (startMs < 0) {
                throw new IllegalArgumentException("startMs must be >= 0: " + startMs);
            }
            if (endMs < startMs) {
                throw new IllegalArgumentException(
                    "endMs (" + endMs + ") must be >= startMs (" + startMs + ")");
            }
        }
    }
}
