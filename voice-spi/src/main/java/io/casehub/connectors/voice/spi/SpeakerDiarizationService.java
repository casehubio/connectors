package io.casehub.connectors.voice.spi;

import io.casehub.connectors.voice.model.AudioData;
import io.casehub.connectors.voice.model.AudioDecoder;
import io.casehub.connectors.voice.model.DiarizationOptions;
import io.casehub.connectors.voice.model.DiarizedSegment;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public interface SpeakerDiarizationService {
    List<DiarizedSegment> diarize(Path audioFile, DiarizationOptions options);

    default List<DiarizedSegment> diarize(AudioData audio, DiarizationOptions options) {
        Path temp = AudioDecoder.writeWav(audio);
        try {
            return diarize(temp, options);
        } finally {
            try { Files.deleteIfExists(temp); } catch (IOException ignored) {}
        }
    }
}
