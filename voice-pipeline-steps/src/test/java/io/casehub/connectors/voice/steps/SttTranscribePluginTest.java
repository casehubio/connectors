package io.casehub.connectors.voice.steps;

import io.casehub.connectors.voice.model.TranscriptionResult;
import io.casehub.connectors.voice.spi.RoutingVoicePlatformService;
import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import static org.assertj.core.api.Assertions.assertThat;

class SttTranscribePluginTest {

    private static final byte[] SAMPLE_WAV = buildWavBytes();

    private static byte[] buildWavBytes() {
        short[] samples = {100, 200, -100};
        int dataSize = samples.length * 2;
        int fileSize = 44 + dataSize;
        ByteBuffer buf = ByteBuffer.allocate(fileSize).order(ByteOrder.LITTLE_ENDIAN);
        buf.put((byte) 'R').put((byte) 'I').put((byte) 'F').put((byte) 'F');
        buf.putInt(fileSize - 8);
        buf.put((byte) 'W').put((byte) 'A').put((byte) 'V').put((byte) 'E');
        buf.put((byte) 'f').put((byte) 'm').put((byte) 't').put((byte) ' ');
        buf.putInt(16);
        buf.putShort((short) 1);
        buf.putShort((short) 1);
        buf.putInt(16000);
        buf.putInt(32000);
        buf.putShort((short) 2);
        buf.putShort((short) 16);
        buf.put((byte) 'd').put((byte) 'a').put((byte) 't').put((byte) 'a');
        buf.putInt(dataSize);
        for (short s : samples) { buf.putShort(s); }
        return buf.array();
    }
    private final RoutingVoicePlatformService routing = TtsSynthesisePluginTest.buildRouting();

    @Test
    void transcribesAudioViaVoicePlatform() {
        var                 plugin = new SttTranscribePlugin(null, null, null);
        TranscriptionResult result = plugin.apply(SAMPLE_WAV, routing);
        assertThat(result.text()).isNotBlank();
        assertThat(result.language()).isEqualTo("en");
        assertThat(result.confidence()).isGreaterThan(0.0);
    }

    @Test
    void passesLanguageHint() {
        var                 plugin = new SttTranscribePlugin("fr", null, null);
        TranscriptionResult result = plugin.apply(SAMPLE_WAV, routing);
        assertThat(result).isNotNull();
    }

    @Test
    void passesVocabularyHint() {
        var                 plugin = new SttTranscribePlugin("en", null, "cardiology aortic stenosis");
        TranscriptionResult result = plugin.apply(SAMPLE_WAV, routing);
        assertThat(result).isNotNull();
        assertThat(result.text()).isNotBlank();
    }
}
