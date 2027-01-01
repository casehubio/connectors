package io.casehub.connectors.voice.model;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

public record TranscriptionResult(String text, String language, double confidence,
                                  List<TranscriptionSegment> segments) {
    public TranscriptionResult {
        Objects.requireNonNull(text, "text");
        segments = segments != null ? Collections.unmodifiableList(segments) : List.of();
    }

    public TranscriptionResult(String text, String language, double confidence) {
        this(text, language, confidence, List.of());
    }
}
