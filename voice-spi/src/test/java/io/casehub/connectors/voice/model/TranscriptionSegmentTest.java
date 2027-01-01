package io.casehub.connectors.voice.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

// Test cases for TranscriptionSegment:
// 1. stores startMs/endMs/text/confidence — correctness  [ ]
// 2. rejects null text — validation  [ ]

class TranscriptionSegmentTest {

    @Test
    void storesAllFields() {
        var segment = new TranscriptionSegment(1500L, 3200L, "hello world", 0.92);
        assertThat(segment.startMs()).isEqualTo(1500L);
        assertThat(segment.endMs()).isEqualTo(3200L);
        assertThat(segment.text()).isEqualTo("hello world");
        assertThat(segment.confidence()).isEqualTo(0.92);
    }

    @Test
    void rejectsNullText() {
        assertThatNullPointerException()
                .isThrownBy(() -> new TranscriptionSegment(0L, 1000L, null, 0.5));
    }
}
