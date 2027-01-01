package io.casehub.connectors.voice.spi;

import io.casehub.connectors.voice.model.AttributedTranscript;
import io.casehub.connectors.voice.model.AudioData;
import io.casehub.connectors.voice.model.AudioDecoder;
import io.casehub.connectors.voice.model.DiarizedSegment;
import io.casehub.connectors.voice.model.TranscriptionResult;
import io.casehub.connectors.voice.model.VoiceTranscriptionConfig;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

public final class VoiceTranscriptionService {

    private final SpeechToText stt;
    private final SpeakerDiarizationService diarization;
    private final TranscriptAttribution attribution;

    public VoiceTranscriptionService(SpeechToText stt,
                                     SpeakerDiarizationService diarization,
                                     TranscriptAttribution attribution) {
        this.stt = Objects.requireNonNull(stt, "stt");
        this.attribution = Objects.requireNonNull(attribution, "attribution");
        this.diarization = diarization;
    }

    public AttributedTranscript transcribe(Path audioFile, VoiceTranscriptionConfig config) {
        Objects.requireNonNull(audioFile, "audioFile");
        Objects.requireNonNull(config, "config");

        AudioData decoded = AudioDecoder.decode(audioFile);

        TranscriptionResult transcript = stt.transcribe(
                decoded.samples(), decoded.sampleRate(), config.toTranscriptionOptions());

        List<DiarizedSegment> speakers = List.of();
        if (config.diarization() != null && diarization != null) {
            speakers = diarization.diarize(decoded, config.toDiarizationOptions());
        }

        return attribution.merge(transcript, speakers);
    }
}
