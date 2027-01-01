package io.casehub.connectors.voice.spi;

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

    @Test
    void speakerAlternationProducesDistinctLines() {
        var transcript = new TranscriptionResult("a b c", "en", 1.0,
                                                 List.of(
                                                         segment(0, 1000, "a"),
                                                         segment(2000, 3000, "b"),
                                                         segment(4000, 5000, "c")));
        var diarized = List.of(
                diarized(0, 1500, "alice"),
                diarized(1500, 3500, "bob"),
                diarized(3500, 6000, "alice"));

        var result = attribution.merge(transcript, diarized);

        assertThat(result.lines()).hasSize(3);
        assertThat(result.lines().get(0).speaker()).isEqualTo("alice");
        assertThat(result.lines().get(0).text()).isEqualTo("a");
        assertThat(result.lines().get(1).speaker()).isEqualTo("bob");
        assertThat(result.lines().get(1).text()).isEqualTo("b");
        assertThat(result.lines().get(2).speaker()).isEqualTo("alice");
        assertThat(result.lines().get(2).text()).isEqualTo("c");
    }

    @Test
    void segmentSpanningTwoSpeakersAssignedToMajorityOverlap() {
        var transcript = new TranscriptionResult("overlap", "en", 1.0,
                                                 List.of(segment(1000, 4000, "overlap")));
        var diarized = List.of(
                diarized(0, 2000, "alice"),
                diarized(2000, 5000, "bob"));

        var result = attribution.merge(transcript, diarized);

        assertThat(result.lines()).hasSize(1);
        assertThat(result.lines().getFirst().speaker()).isEqualTo("bob");
    }

    @Test
    void multipleTranscriptionSegmentsWithinOneDiarizedRegion() {
        var transcript = new TranscriptionResult("one two three", "en", 1.0,
                                                 List.of(
                                                         segment(500, 1000, "one"),
                                                         segment(1500, 2000, "two"),
                                                         segment(2500, 3000, "three")));
        var diarized = List.of(diarized(0, 5000, "alice"));

        var result = attribution.merge(transcript, diarized);

        assertThat(result.lines()).hasSize(1);
        assertThat(result.lines().getFirst().speaker()).isEqualTo("alice");
        assertThat(result.lines().getFirst().text()).isEqualTo("one two three");
        assertThat(result.lines().getFirst().startMs()).isEqualTo(500);
        assertThat(result.lines().getFirst().endMs()).isEqualTo(3000);
    }

    @Test
    void diarizedGapBetweenSegmentsDoesNotConfuse() {
        var transcript = new TranscriptionResult("before after", "en", 1.0,
                                                 List.of(
                                                         segment(0, 1000, "before"),
                                                         segment(5000, 6000, "after")));
        var diarized = List.of(
                diarized(0, 2000, "alice"),
                diarized(4000, 7000, "bob"));

        var result = attribution.merge(transcript, diarized);

        assertThat(result.lines()).hasSize(2);
        assertThat(result.lines().get(0).speaker()).isEqualTo("alice");
        assertThat(result.lines().get(1).speaker()).isEqualTo("bob");
    }

    @Test
    void equalOverlapPicksFirstDiarizedSegment() {
        var transcript = new TranscriptionResult("tie", "en", 1.0,
                                                 List.of(segment(1000, 3000, "tie")));
        var diarized = List.of(
                diarized(0, 2000, "alice"),
                diarized(2000, 4000, "bob"));

        var result = attribution.merge(transcript, diarized);

        assertThat(result.lines()).hasSize(1);
        assertThat(result.lines().getFirst().speaker()).isEqualTo("alice");
    }


    private static TranscriptionSegment segment(long startMs, long endMs, String text) {
        return new TranscriptionSegment(startMs, endMs, text, 1.0);
    }

    private static DiarizedSegment diarized(long startMs, long endMs, String speaker) {
        return new DiarizedSegment(startMs, endMs, speaker, new float[0], 16000);
    }
}
