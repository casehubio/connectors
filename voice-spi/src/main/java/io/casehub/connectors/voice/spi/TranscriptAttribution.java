package io.casehub.connectors.voice.spi;

import io.casehub.connectors.voice.model.AttributedTranscript;
import io.casehub.connectors.voice.model.DiarizedSegment;
import io.casehub.connectors.voice.model.TranscriptionResult;

import java.util.List;

public interface TranscriptAttribution {
    AttributedTranscript merge(TranscriptionResult transcript, List<DiarizedSegment> segments);
}
