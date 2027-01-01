package io.casehub.connectors.voice.spi;

import io.casehub.connectors.voice.model.AttributedTranscript;
import io.casehub.connectors.voice.model.AttributedTranscript.AttributedLine;
import io.casehub.connectors.voice.model.DiarizedSegment;
import io.casehub.connectors.voice.model.TranscriptionResult;
import io.casehub.connectors.voice.model.TranscriptionSegment;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class TimestampOverlapAttribution implements TranscriptAttribution {

    private static final String UNKNOWN_SPEAKER = "unknown";

    @Override
    public AttributedTranscript merge(TranscriptionResult transcript, List<DiarizedSegment> segments) {
        Objects.requireNonNull(transcript, "transcript");
        Objects.requireNonNull(segments, "segments");

        List<TranscriptionSegment> tsSegments = transcript.segments();
        if (tsSegments.isEmpty()) {
            return new AttributedTranscript(List.of());
        }

        List<AttributedLine> lines = new ArrayList<>();
        String prevSpeaker = null;
        long runStart = 0;
        long runEnd = 0;
        StringBuilder runText = new StringBuilder();

        for (TranscriptionSegment ts : tsSegments) {
            String speaker = findBestSpeaker(ts.startMs(), ts.endMs(), segments);

            if (speaker.equals(prevSpeaker)) {
                runEnd = ts.endMs();
                runText.append(' ').append(ts.text());
            } else {
                if (prevSpeaker != null) {
                    lines.add(new AttributedLine(prevSpeaker, runStart, runEnd, runText.toString()));
                }
                prevSpeaker = speaker;
                runStart = ts.startMs();
                runEnd = ts.endMs();
                runText.setLength(0);
                runText.append(ts.text());
            }
        }

        if (prevSpeaker != null) {
            lines.add(new AttributedLine(prevSpeaker, runStart, runEnd, runText.toString()));
        }

        return new AttributedTranscript(lines);
    }

    private String findBestSpeaker(long startMs, long endMs, List<DiarizedSegment> segments) {
        String best = UNKNOWN_SPEAKER;
        long bestOverlap = 0;

        for (DiarizedSegment ds : segments) {
            long overlapStart = Math.max(startMs, ds.startMs());
            long overlapEnd = Math.min(endMs, ds.endMs());
            long overlap = overlapEnd - overlapStart;

            if (overlap > bestOverlap) {
                bestOverlap = overlap;
                best = ds.speakerLabel();
            }
        }

        return best;
    }
}
