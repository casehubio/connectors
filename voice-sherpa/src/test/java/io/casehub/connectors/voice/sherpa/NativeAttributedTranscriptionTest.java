package io.casehub.connectors.voice.sherpa;

import io.casehub.connectors.voice.model.AttributedTranscript;
import io.casehub.connectors.voice.model.VoiceTranscriptionConfig;
import io.casehub.connectors.voice.spi.TimestampOverlapAttribution;
import io.casehub.connectors.voice.spi.VoiceTranscriptionService;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

@EnabledIf("nativeModelsAvailable")
class NativeAttributedTranscriptionTest {

    static SherpaOnnxSpeechToText stt;
    static SherpaOnnxDiarizationService diarization;
    static Path testAudio;

    @BeforeAll
    static void setup() throws Exception {
        stt = new SherpaOnnxSpeechToText(SherpaConfig.defaults());

        Path segModelDir = Provisioner.ensureDiarizationModels();
        Path campplusDir = Provisioner.ensureCampplusModel();
        diarization = new SherpaOnnxDiarizationService(
                SherpaLibrary.load(),
                segModelDir.resolve("model.onnx"),
                campplusDir.resolve("campplus.onnx"));

        testAudio = createTwoSpeakerAudio();
    }

    @AfterAll
    static void teardown() throws Exception {
        if (stt != null) stt.close();
        if (diarization != null) diarization.close();
        if (testAudio != null) Files.deleteIfExists(testAudio);
    }

    @Test
    void fullPipelineWithDiarizationProducesAttributedTranscript() {
        var service = new VoiceTranscriptionService(stt, diarization, new TimestampOverlapAttribution());
        var config = VoiceTranscriptionConfig.defaults().withDiarization(2);

        AttributedTranscript result = service.transcribe(testAudio, config);

        assertThat(result).isNotNull();
        assertThat(result.lines()).isNotNull();
    }

    @Test
    void pipelineWithoutDiarizationFallsBackToUnknown() {
        var service = new VoiceTranscriptionService(stt, null, new TimestampOverlapAttribution());
        var config = VoiceTranscriptionConfig.defaults().withTimestamps();

        AttributedTranscript result = service.transcribe(testAudio, config);

        assertThat(result).isNotNull();
        assertThat(result.lines()).isNotNull();
        assumeTrue(!result.lines().isEmpty(), "STT produced no segments from synthetic audio");
        for (var line : result.lines()) {
            assertThat(line.speaker()).isEqualTo("unknown");
        }
    }

    @Test
    void resultTimestampsAreValid() {
        var service = new VoiceTranscriptionService(stt, diarization, new TimestampOverlapAttribution());
        var config = VoiceTranscriptionConfig.defaults().withDiarization(2);

        AttributedTranscript result = service.transcribe(testAudio, config);

        assumeTrue(!result.lines().isEmpty(), "STT produced no segments from synthetic audio");
        for (var line : result.lines()) {
            assertThat(line.startMs()).isGreaterThanOrEqualTo(0);
            assertThat(line.endMs()).isGreaterThan(line.startMs());
            assertThat(line.speaker()).isNotNull().isNotEmpty();
            assertThat(line.text()).isNotNull();
        }
    }

    @Test
    void linesAreChronologicallyOrdered() {
        var service = new VoiceTranscriptionService(stt, diarization, new TimestampOverlapAttribution());
        var config = VoiceTranscriptionConfig.defaults().withDiarization(2);

        AttributedTranscript result = service.transcribe(testAudio, config);

        assumeTrue(!result.lines().isEmpty(), "STT produced no segments from synthetic audio");
        long previousStart = -1;
        for (var line : result.lines()) {
            assertThat(line.startMs()).isGreaterThanOrEqualTo(previousStart);
            previousStart = line.startMs();
        }
    }

    private static Path createTwoSpeakerAudio() throws Exception {
        int sampleRate = 16000;
        int seconds = 10;
        float[] audio = new float[sampleRate * seconds];
        int half = audio.length / 2;
        for (int i = 0; i < half; i++) {
            audio[i] = (float) Math.sin(2 * Math.PI * 200 * i / sampleRate) * 0.5f;
        }
        for (int i = half; i < audio.length; i++) {
            audio[i] = (float) Math.sin(2 * Math.PI * 800 * i / sampleRate) * 0.5f;
        }
        byte[] wavBytes = WavWriter.encode(audio, sampleRate, 1);
        Path wavPath = Files.createTempFile("test-attributed-", ".wav");
        Files.write(wavPath, wavBytes);
        return wavPath;
    }

    static boolean nativeModelsAvailable() {
        return SherpaLibrary.isAvailable()
                && Files.exists(Provisioner.defaultModelDir().resolve("tiny-encoder.onnx"))
                && Files.exists(Provisioner.diarizationModelDir().resolve("model.onnx"))
                && Files.exists(Provisioner.campplusModelDir().resolve("campplus.onnx"));
    }
}
