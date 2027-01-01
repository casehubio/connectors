package io.casehub.connectors.voice.sherpa;

import io.casehub.connectors.voice.model.TranscriptionOptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SherpaOnnxSpeechToTextTest {

    @TempDir Path tempDir;

    @Test
    void rejectsNullSamples() {
        var stt = new SherpaOnnxSpeechToText(SherpaConfig.defaults(tempDir), (SherpaLibrary) null);

        assertThatThrownBy(() -> stt.transcribe((float[]) null, 16000, TranscriptionOptions.defaults()))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void rejectsNullOptions() {
        var stt = new SherpaOnnxSpeechToText(SherpaConfig.defaults(tempDir), (SherpaLibrary) null);

        assertThatThrownBy(() -> stt.transcribe(new float[]{0.1f}, 16000, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void closeOnFreshInstanceDoesNotThrow() {
        var stt = new SherpaOnnxSpeechToText(SherpaConfig.defaults(tempDir), (SherpaLibrary) null);
        stt.close();
    }

    @Test
    void closeIsIdempotent() {
        var stt = new SherpaOnnxSpeechToText(SherpaConfig.defaults(tempDir), (SherpaLibrary) null);
        stt.close();
        stt.close();
    }

    @Test
    void classpathExtractionFallsThroughWhenNoNativeJar(@TempDir Path cacheDir) {
        boolean extracted = NativeJarExtractor.extractIfAvailable(cacheDir.resolve("nonexistent-platform"));
        assertThat(extracted).isFalse();
    }


    @Test
    @EnabledIf("hasModels")
    void transcribesWithSherpa() throws IOException {
        Path modelDir = Path.of(System.getProperty("sherpa.model.dir", "/tmp/sherpa-onnx/sherpa-onnx-whisper-tiny"));
        var  config   = SherpaConfig.defaults(modelDir);
        var  options  = new TranscriptionOptions("wav", null, "tiny");

        try (var stt = new SherpaOnnxSpeechToText(config)) {
            short[] silence = new short[16000];
            Path    wavFile = tempDir.resolve("silence.wav");
            Files.write(wavFile, WavReaderTest.buildWavBytes(1, 16000, 16, silence));

            var result1 = stt.transcribe(wavFile, options);
            assertThat(result1).isNotNull();
            assertThat(result1.text()).isNotNull();

            var result2 = stt.transcribe(wavFile, options);
            assertThat(result2).isNotNull();
            assertThat(result2.text()).isNotNull();
        }
    }

    @Test
    @EnabledIf("hasModels")
    void transcribesWithTimestamps() throws IOException {
        Path modelDir = Path.of(System.getProperty("sherpa.model.dir", "/tmp/sherpa-onnx/sherpa-onnx-whisper-tiny"));
        var  config   = SherpaConfig.defaults(modelDir);
        var  options  = new TranscriptionOptions("wav", null, "tiny").withTimestamps(true);

        try (var stt = new SherpaOnnxSpeechToText(config)) {
            short[] silence = new short[16000];
            Path    wavFile = tempDir.resolve("silence.wav");
            Files.write(wavFile, WavReaderTest.buildWavBytes(1, 16000, 16, silence));

            var result = stt.transcribe(wavFile, options);
            assertThat(result).isNotNull();
            assertThat(result.text()).isNotNull();
            assertThat(result.segments()).isNotNull();
        }
    }


    static boolean hasModels() {
        return SherpaLibrary.isAvailable()
                && java.nio.file.Files.exists(Path.of(System.getProperty("sherpa.model.dir",
                        "/tmp/sherpa-onnx/sherpa-onnx-whisper-tiny/tiny-encoder.onnx")));
    }
}
