package io.casehub.connectors.voice.model;

import java.util.Objects;

public record AudioData(float[] samples, int sampleRate, int channels) {
    public AudioData {
        Objects.requireNonNull(samples, "samples");
        if (sampleRate <= 0) throw new IllegalArgumentException("sampleRate must be positive: " + sampleRate);
        if (channels <= 0) throw new IllegalArgumentException("channels must be positive: " + channels);
    }
}
