package io.casehub.connectors.voice.model;

import java.util.Objects;

public record TranscriptionSegment(long startMs, long endMs, String text, double confidence) {
    public TranscriptionSegment {
        Objects.requireNonNull(text, "text");
    }
}
