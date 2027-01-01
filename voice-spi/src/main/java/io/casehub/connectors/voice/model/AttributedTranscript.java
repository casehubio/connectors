package io.casehub.connectors.voice.model;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

public record AttributedTranscript(List<AttributedLine> lines) {

    public AttributedTranscript {
        lines = lines != null ? Collections.unmodifiableList(lines) : List.of();
    }

    public record AttributedLine(String speaker, long startMs, long endMs, String text) {
        public AttributedLine {
            Objects.requireNonNull(speaker, "speaker");
            Objects.requireNonNull(text, "text");
        }
    }
}
