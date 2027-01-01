package io.casehub.connectors.voice.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

public class AudioDecoderTest {

    @TempDir Path tempDir;

    @Test
    void decodesValidWavBytes() {
        byte[] wav = buildWavBytes(1, 16000, new short[]{100, 200, -100});
        AudioData data = AudioDecoder.decode(wav);
        assertThat(data.sampleRate()).isEqualTo(16000);
        assertThat(data.channels()).isEqualTo(1);
        assertThat(data.samples()).hasSize(3);
    }

    @Test
    void decodeWavPreservesSampleValues() {
        byte[] wav = buildWavBytes(1, 16000, new short[]{100, -100, 32767});
        AudioData data = AudioDecoder.decode(wav);
        assertThat(data.samples()[0]).isCloseTo(100f / 32768f, within(1e-5f));
        assertThat(data.samples()[1]).isCloseTo(-100f / 32768f, within(1e-5f));
        assertThat(data.samples()[2]).isCloseTo(32767f / 32768f, within(1e-5f));
    }

    @Test
    void decodeStereoWavPreservesChannels() {
        byte[] wav = buildWavBytes(2, 44100, new short[]{1000, -1000, 2000, -2000});
        AudioData data = AudioDecoder.decode(wav);
        assertThat(data.channels()).isEqualTo(2);
        assertThat(data.sampleRate()).isEqualTo(44100);
        assertThat(data.samples()).hasSize(4);
    }

    @Test
    void decodeWavWithDataBeforeFmt() {
        short[] pcm = {100, 200, -100};
        int channels = 1, sampleRate = 16000, bitsPerSample = 16;
        int dataSize = pcm.length * 2;
        int fmtSize = 16;
        int fileSize = 12 + (8 + dataSize) + (8 + fmtSize);
        ByteBuffer buf = ByteBuffer.allocate(fileSize).order(ByteOrder.LITTLE_ENDIAN);

        buf.put((byte) 'R').put((byte) 'I').put((byte) 'F').put((byte) 'F');
        buf.putInt(fileSize - 8);
        buf.put((byte) 'W').put((byte) 'A').put((byte) 'V').put((byte) 'E');

        buf.put((byte) 'd').put((byte) 'a').put((byte) 't').put((byte) 'a');
        buf.putInt(dataSize);
        for (short s : pcm) { buf.putShort(s); }

        buf.put((byte) 'f').put((byte) 'm').put((byte) 't').put((byte) ' ');
        buf.putInt(fmtSize);
        buf.putShort((short) 1);
        buf.putShort((short) channels);
        buf.putInt(sampleRate);
        buf.putInt(sampleRate * channels * bitsPerSample / 8);
        buf.putShort((short) (channels * bitsPerSample / 8));
        buf.putShort((short) bitsPerSample);

        AudioData data = AudioDecoder.decode(buf.array());
        assertThat(data.sampleRate()).isEqualTo(16000);
        assertThat(data.channels()).isEqualTo(1);
        assertThat(data.samples()).hasSize(3);
    }

    @Test
    void decodePathDelegates() throws IOException {
        byte[] wav = buildWavBytes(1, 16000, new short[]{500});
        Path file = tempDir.resolve("test.wav");
        Files.write(file, wav);
        AudioData data = AudioDecoder.decode(file);
        assertThat(data.sampleRate()).isEqualTo(16000);
        assertThat(data.samples()).hasSize(1);
    }

    @Test
    void rejectsNullByteArray() {
        assertThatNullPointerException().isThrownBy(() -> AudioDecoder.decode((byte[]) null));
    }

    @Test
    void rejectsNullPath() {
        assertThatNullPointerException().isThrownBy(() -> AudioDecoder.decode((Path) null));
    }

    @Test
    void rejectsEmptyByteArray() {
        assertThatThrownBy(() -> AudioDecoder.decode(new byte[0]))
                .isInstanceOf(UnsupportedAudioFormatException.class);
    }

    @Test
    void rejectsUnknownFormatWithoutHint() {
        assertThatThrownBy(() -> AudioDecoder.decode(new byte[]{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}))
                .isInstanceOf(UnsupportedAudioFormatException.class);
    }

    @Test
    void writeWavRoundTrips() {
        float[] samples = {0.5f, -0.5f, 0.25f};
        AudioData original = new AudioData(samples, 16000, 1);
        Path wavFile = AudioDecoder.writeWav(original);
        try {
            AudioData decoded = AudioDecoder.decode(wavFile);
            assertThat(decoded.sampleRate()).isEqualTo(16000);
            assertThat(decoded.channels()).isEqualTo(1);
            assertThat(decoded.samples()).hasSize(3);
            assertThat(decoded.samples()[0]).isCloseTo(0.5f, within(1e-4f));
            assertThat(decoded.samples()[1]).isCloseTo(-0.5f, within(1e-4f));
        } finally {
            try { Files.deleteIfExists(wavFile); } catch (IOException ignored) {}
        }
    }

    @Test
    void writeWavRejectsNull() {
        assertThatNullPointerException().isThrownBy(() -> AudioDecoder.writeWav(null));
    }

    @Test
    void decodeWavRejectsNonPcm() {
        byte[] wav = buildWavBytes(1, 16000, new short[]{100});
        wav[20] = 3; // audio format: non-PCM
        assertThatThrownBy(() -> AudioDecoder.decode(wav))
                .isInstanceOf(AudioDecodeException.class)
                .hasMessageContaining("PCM");
    }

    @Test
    void decodeWavRejectsTruncated() {
        byte[] truncated = new byte[]{'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'A', 'V', 'E'};
        assertThatThrownBy(() -> AudioDecoder.decode(truncated))
                .isInstanceOf(AudioDecodeException.class);
    }

    public static byte[] buildWavBytes(int channels, int sampleRate, short[] samples) {
        int bitsPerSample = 16;
        int dataSize = samples.length * 2;
        int fileSize = 44 + dataSize;
        ByteBuffer buf = ByteBuffer.allocate(fileSize).order(ByteOrder.LITTLE_ENDIAN);
        buf.put((byte) 'R').put((byte) 'I').put((byte) 'F').put((byte) 'F');
        buf.putInt(fileSize - 8);
        buf.put((byte) 'W').put((byte) 'A').put((byte) 'V').put((byte) 'E');
        buf.put((byte) 'f').put((byte) 'm').put((byte) 't').put((byte) ' ');
        buf.putInt(16);
        buf.putShort((short) 1);
        buf.putShort((short) channels);
        buf.putInt(sampleRate);
        buf.putInt(sampleRate * channels * bitsPerSample / 8);
        buf.putShort((short) (channels * bitsPerSample / 8));
        buf.putShort((short) bitsPerSample);
        buf.put((byte) 'd').put((byte) 'a').put((byte) 't').put((byte) 'a');
        buf.putInt(dataSize);
        for (short s : samples) { buf.putShort(s); }
        return buf.array();
    }
}
