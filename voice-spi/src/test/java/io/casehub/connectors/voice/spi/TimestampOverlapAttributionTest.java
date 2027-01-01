package io.casehub.connectors.voice.spi;

import io.casehub.connectors.voice.model.AttributedTranscript;
import io.casehub.connectors.voice.model.AttributedTranscript.AttributedLine;
import io.casehub.connectors.voice.model.DiarizedSegment;
import io.casehub.connectors.voice.model.TranscriptionResult;
import io.casehub.connectors.voice.model.TranscriptionSegment;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TimestampOverlapAttributionTest {

    private final TranscriptAttribution attribution = new TimestampOverlapAttribution();

    @Test
    void emptyTranscriptionProducesEmptyResult() {
        var transcript = new TranscriptionResult("", "en", 0.0);
        var diarized = List.of(diarized(0, 5000, "speaker_0"));

        var result = attribution.merge(transcript, diarized);

        assertThat(result.lines()).isEmpty();
    }

    @Test
    void emptyDiarizationFallsBackToUnknownSpeaker() {
        var transcript = new TranscriptionResult("hello world", "en", 1.0,
                List.of(segment(0, 2000, "hello world")));

        var result = attribution.merge(transcript, List.of());

        assertThat(result.lines()).hasSize(1);
        assertThat(result.lines().getFirst().speaker()).isEqualTo("unknown");
        assertThat(result.lines().getFirst().text()).isEqualTo("hello world");
    }

    @Test
    void singleSegmentMatchesBestOverlappingSpeaker() {
        var transcript = new TranscriptionResult("hello", "en", 1.0,
                List.of(segment(1000, 3000, "hello")));
        var diarized = List.of(
                diarized(0, 2500, "alice"),
                diarized(2500, 5000, "bob"));

        var result = attribution.merge(transcript, diarized);

        assertThat(result.lines()).hasSize(1);
        assertThat(result.lines().getFirst().speaker()).isEqualTo("alice");
    }

    @Test
    void multipleSegmentsAssignedToCorrectSpeakers() {
        var transcript = new TranscriptionResult("hello how are you", "en", 1.0,
                List.of(
                        segment(0, 2000, "hello"),
                        segment(3000, 5000, "how are you")));
        var diarized = List.of(
                diarized(0, 2500, "alice"),
                diarized(2500, 6000, "bob"));

        var result = attribution.merge(transcript, diarized);

        assertThat(result.lines()).hasSize(2);
        assertThat(result.lines().get(0).speaker()).isEqualTo("alice");
        assertThat(result.lines().get(0).text()).isEqualTo("hello");
        assertThat(result.lines().get(1).speaker()).isEqualTo("bob");
        assertThat(result.lines().get(1).text()).isEqualTo("how are you");
    }

    @Test
    void adjacentSegmentsFromSameSpeakerAreMerged() {
        var transcript = new TranscriptionResult("hello world yes", "en", 1.0,
                List.of(
                        segment(0, 1000, "hello"),
                        segment(1000, 2000, "world"),
                        segment(3000, 4000, "yes")));
        var diarized = List.of(
                diarized(0, 2500, "alice"),
                diarized(2500, 5000, "bob"));

        var result = attribution.merge(transcript, diarized);

        assertThat(result.lines()).hasSize(2);
        assertThat(result.lines().get(0).speaker()).isEqualTo("alice");
        assertThat(result.lines().get(0).text()).isEqualTo("hello world");
        assertThat(result.lines().get(0).startMs()).isEqualTo(0);
        assertThat(result.lines().get(0).endMs()).isEqualTo(2000);
        assertThat(result.lines().get(1).speaker()).isEqualTo("bob");
        assertThat(result.lines().get(1).text()).isEqualTo("yes");
    }

    @Test
    void segmentWithNoOverlapGetsUnknownSpeaker() {
        var transcript = new TranscriptionResult("gap text", "en", 1.0,
                List.of(segment(10000, 12000, "gap text")));
        var diarized = List.of(diarized(0, 5000, "alice"));

        var result = attribution.merge(transcript, diarized);

        assertThat(result.lines()).hasSize(1);
        assertThat(result.lines().getFirst().speaker()).isEqualTo("unknown");
    }

    @Test
    void rejectsNullTranscript() {
        assertThatThrownBy(() -> attribution.merge(null, List.of()))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void rejectsNullDiarization() {
        var transcript = new TranscriptionResult("hi", "en", 1.0);
        assertThatThrownBy(() -> attribution.merge(transcript, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void preservesTimestampsFromOriginalSegments() {
        var transcript = new TranscriptionResult("hello", "en", 1.0,
                List.of(segment(1500, 3500, "hello")));
        var diarized = List.of(diarized(0, 5000, "alice"));

        var result = attribution.merge(transcript, diarized);

        assertThat(result.lines().getFirst().startMs()).isEqualTo(1500);
        assertThat(result.lines().getFirst().endMs()).isEqualTo(3500);
    }

    private static TranscriptionSegment segment(long startMs, long endMs, String text) {
        return new TranscriptionSegment(startMs, endMs, text, 1.0);
    }

    private static DiarizedSegment diarized(long startMs, long endMs, String speaker) {
        return new DiarizedSegment(startMs, endMs, speaker, new float[0], 16000);
    }
}
