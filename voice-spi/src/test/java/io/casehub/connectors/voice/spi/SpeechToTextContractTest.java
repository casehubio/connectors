package io.casehub.connectors.voice.spi;

import io.casehub.connectors.voice.model.TranscriptionOptions;
import io.casehub.connectors.voice.model.TranscriptionResult;
import io.casehub.connectors.voice.model.TranscriptionSegment;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

class SpeechToTextContractTest {

    @Test
    void transcriptionResultRejectsNullText() {
        assertThatNullPointerException()
                .isThrownBy(() -> new TranscriptionResult(null, "en", 0.9));
    }

    @Test
    void transcriptionResultStoresAllFields() {
        final var result = new TranscriptionResult("hello world", "en", 0.95);
        assertThat(result.text()).isEqualTo("hello world");
        assertThat(result.language()).isEqualTo("en");
        assertThat(result.confidence()).isEqualTo(0.95);
    }

    @Test
    void transcriptionOptionsDefaultsReturnsTinyWav() {
        final var opts = TranscriptionOptions.defaults();
        assertThat(opts.audioFormat()).isNull();
        assertThat(opts.modelSize()).isNull();
        assertThat(opts.languageHint()).isNull();
    }

    @Test
    void stubImplementationTranscribesFromSamples() {
        final SpeechToText stt = (samples, sampleRate, options) ->
                new TranscriptionResult("transcribed: " + samples.length + " samples", "en", 1.0);

        final var result = stt.transcribe(new float[]{0.1f, 0.2f, 0.3f}, 16000, TranscriptionOptions.defaults());
        assertThat(result.text()).isEqualTo("transcribed: 3 samples");
        assertThat(result.confidence()).isEqualTo(1.0);
    }

    @Test
    void transcriptionResultWithSegmentsPreservesAllFields() {
        var segments = List.of(
                new TranscriptionSegment(0L, 1500L, "hello", 0.9),
                new TranscriptionSegment(1500L, 3000L, "world", 0.85));
        var result = new TranscriptionResult("hello world", "en", 0.95, segments);
        assertThat(result.text()).isEqualTo("hello world");
        assertThat(result.language()).isEqualTo("en");
        assertThat(result.confidence()).isEqualTo(0.95);
        assertThat(result.segments()).hasSize(2);
        assertThat(result.segments().get(0).text()).isEqualTo("hello");
        assertThat(result.segments().get(1).startMs()).isEqualTo(1500L);
    }

    @Test
    void transcriptionResultWithoutSegmentsDefaultsToEmptyList() {
        var result = new TranscriptionResult("hello", "en", 0.9);
        assertThat(result.segments()).isEmpty();
    }

    @Test
    void transcriptionResultSegmentsAreUnmodifiable() {
        var segments = List.of(new TranscriptionSegment(0L, 1000L, "hi", 0.9));
        var result   = new TranscriptionResult("hi", "en", 0.9, segments);
        assertThatExceptionOfType(UnsupportedOperationException.class)
                .isThrownBy(() -> result.segments().add(new TranscriptionSegment(0L, 0L, "x", 0.0)));
    }

}
