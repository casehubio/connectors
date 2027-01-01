package io.casehub.connectors.voice.spi;

import io.casehub.connectors.voice.model.AudioData;
import io.casehub.connectors.voice.model.AudioDecoder;
import io.casehub.connectors.voice.model.TranscriptionOptions;
import io.casehub.connectors.voice.model.TranscriptionResult;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

public interface SpeechToText {

    TranscriptionResult transcribe(float[] samples, int sampleRate,
                                   TranscriptionOptions options);

    default TranscriptionResult transcribe(byte[] audio, TranscriptionOptions options) {
        Objects.requireNonNull(audio, "audio");
        AudioData decoded = AudioDecoder.decode(audio,
                options != null ? options.audioFormat() : null);
        return transcribe(decoded.samples(), decoded.sampleRate(), options);
    }

    default TranscriptionResult transcribe(Path audioFile, TranscriptionOptions options) {
        Objects.requireNonNull(audioFile, "audioFile");
        try {
            byte[] audio = Files.readAllBytes(audioFile);
            return transcribe(audio, options);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
