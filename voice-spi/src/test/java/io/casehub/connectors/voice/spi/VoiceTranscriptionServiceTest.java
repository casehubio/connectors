package io.casehub.connectors.voice.spi;

import io.casehub.connectors.voice.model.DiarizationOptions;
import io.casehub.connectors.voice.model.DiarizedSegment;
import io.casehub.connectors.voice.model.TranscriptionOptions;
import io.casehub.connectors.voice.model.TranscriptionResult;
import io.casehub.connectors.voice.model.TranscriptionSegment;
import io.casehub.connectors.voice.model.VoiceTranscriptionConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class VoiceTranscriptionServiceTest {

    @TempDir Path tempDir;

    @Test
    void singleSpeakerWithoutDiarization() throws IOException {
        Path audio = tempAudio();
        var stt = stubStt(new TranscriptionResult("hello world", "en", 1.0,
                List.of(new TranscriptionSegment(0, 2000, "hello world", 1.0))));

        var service = new VoiceTranscriptionService(stt, null, new TimestampOverlapAttribution());

        var result = service.transcribe(audio, VoiceTranscriptionConfig.defaults().withTimestamps());

        assertThat(result.lines()).hasSize(1);
        assertThat(result.lines().getFirst().speaker()).isEqualTo("unknown");
        assertThat(result.lines().getFirst().text()).isEqualTo("hello world");
    }

    @Test
    void multiSpeakerWithDiarization() throws IOException {
        Path audio = tempAudio();
        var stt = stubStt(new TranscriptionResult("hello goodbye", "en", 1.0,
                List.of(
                        new TranscriptionSegment(0, 2000, "hello", 1.0),
                        new TranscriptionSegment(3000, 5000, "goodbye", 1.0))));
        var diarization = stubDiarization(List.of(
                new DiarizedSegment(0, 2500, "alice", new float[0], 16000),
                new DiarizedSegment(2500, 6000, "bob", new float[0], 16000)));

        var service = new VoiceTranscriptionService(stt, diarization, new TimestampOverlapAttribution());

        var result = service.transcribe(audio,
                VoiceTranscriptionConfig.defaults().withDiarization(2));

        assertThat(result.lines()).hasSize(2);
        assertThat(result.lines().get(0).speaker()).isEqualTo("alice");
        assertThat(result.lines().get(0).text()).isEqualTo("hello");
        assertThat(result.lines().get(1).speaker()).isEqualTo("bob");
        assertThat(result.lines().get(1).text()).isEqualTo("goodbye");
    }

    @Test
    void withDiarizationForcesTimestamps() {
        var config = VoiceTranscriptionConfig.defaults().withDiarization(3);

        assertThat(config.timestamps()).isTrue();
        assertThat(config.toTranscriptionOptions().timestamps()).isTrue();
    }

    @Test
    void noTimestampsReturnsPlainResult() throws IOException {
        Path audio = tempAudio();
        var stt = stubStt(new TranscriptionResult("hello", "en", 1.0));

        var service = new VoiceTranscriptionService(stt, null, new TimestampOverlapAttribution());

        var result = service.transcribe(audio, VoiceTranscriptionConfig.defaults());

        assertThat(result.lines()).isEmpty();
    }

    @Test
    void configToTranscriptionOptions() {
        var config = VoiceTranscriptionConfig.defaults()
                .withLanguage("fr")
                .withModelSize("base")
                .withVocabularyHint("bonjour")
                .withTimestamps();

        TranscriptionOptions opts = config.toTranscriptionOptions();

        assertThat(opts.languageHint()).isEqualTo("fr");
        assertThat(opts.modelSize()).isEqualTo("base");
        assertThat(opts.vocabularyHint()).isEqualTo("bonjour");
        assertThat(opts.timestamps()).isTrue();
    }

    @Test
    void configToDiarizationOptions() {
        var config = VoiceTranscriptionConfig.defaults()
                .withDiarization(new VoiceTranscriptionConfig.DiarizationConfig(4, 0.7f));

        DiarizationOptions opts = config.toDiarizationOptions();

        assertThat(opts.numSpeakersHint()).isEqualTo(4);
        assertThat(opts.clusterThreshold()).isEqualTo(0.7f);
    }

    @Test
    void diarizationConfiguredButServiceNullFallsBackToUnattributed() throws IOException {
        Path audio = tempAudio();
        var stt = stubStt(new TranscriptionResult("hello", "en", 1.0,
                                                  List.of(new TranscriptionSegment(0, 2000, "hello", 1.0))));

        var service = new VoiceTranscriptionService(stt, null, new TimestampOverlapAttribution());

        var result = service.transcribe(audio,
                                        VoiceTranscriptionConfig.defaults().withDiarization(2));

        assertThat(result.lines()).hasSize(1);
        assertThat(result.lines().getFirst().speaker()).isEqualTo("unknown");
        assertThat(result.lines().getFirst().text()).isEqualTo("hello");
    }


    private Path tempAudio() throws IOException {
        Path audio = tempDir.resolve("test.wav");
        Files.write(audio, io.casehub.connectors.voice.model.AudioDecoderTest.buildWavBytes(1, 16000, new short[]{100}));
        return audio;
    }

    private SpeechToText stubStt(TranscriptionResult result) {
        return (samples, sampleRate, options) -> result;
    }

    private SpeakerDiarizationService stubDiarization(List<DiarizedSegment> segments) {
        return (audioFile, options) -> segments;
    }
}
