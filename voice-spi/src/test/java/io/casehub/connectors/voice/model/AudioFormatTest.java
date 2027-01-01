package io.casehub.connectors.voice.model;

import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import static org.assertj.core.api.Assertions.assertThat;

class AudioFormatTest {

    @Test
    void detectsWavFromRiffHeader() {
        byte[] header = wavHeader();
        assertThat(AudioFormat.detect(header)).isEqualTo(AudioFormat.WAV);
    }

    @Test
    void detectsMp3FromId3Header() {
        byte[] header = new byte[12];
        header[0] = 'I'; header[1] = 'D'; header[2] = '3';
        assertThat(AudioFormat.detect(header)).isEqualTo(AudioFormat.MP3);
    }

    @Test
    void detectsMp3FromSyncByte() {
        byte[] header = new byte[12];
        header[0] = (byte) 0xFF; header[1] = (byte) 0xFB;
        assertThat(AudioFormat.detect(header)).isEqualTo(AudioFormat.MP3);
    }

    @Test
    void detectsMp3FromSyncByteVariantF3() {
        byte[] header = new byte[12];
        header[0] = (byte) 0xFF; header[1] = (byte) 0xF3;
        assertThat(AudioFormat.detect(header)).isEqualTo(AudioFormat.MP3);
    }

    @Test
    void detectsMp3FromSyncByteVariantF2() {
        byte[] header = new byte[12];
        header[0] = (byte) 0xFF; header[1] = (byte) 0xF2;
        assertThat(AudioFormat.detect(header)).isEqualTo(AudioFormat.MP3);
    }

    @Test
    void detectsOggFromOggSHeader() {
        byte[] header = new byte[12];
        header[0] = 'O'; header[1] = 'g'; header[2] = 'g'; header[3] = 'S';
        assertThat(AudioFormat.detect(header)).isEqualTo(AudioFormat.OGG);
    }

    @Test
    void detectsM4aFromFtypAtOffset4() {
        byte[] header = new byte[12];
        header[4] = 'f'; header[5] = 't'; header[6] = 'y'; header[7] = 'p';
        assertThat(AudioFormat.detect(header)).isEqualTo(AudioFormat.M4A);
    }

    @Test
    void returnsUnknownForUnrecognisedBytes() {
        assertThat(AudioFormat.detect(new byte[]{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}))
                .isEqualTo(AudioFormat.UNKNOWN);
    }

    @Test
    void returnsUnknownForShortArray() {
        assertThat(AudioFormat.detect(new byte[]{1, 2})).isEqualTo(AudioFormat.UNKNOWN);
    }

    @Test
    void returnsUnknownForNull() {
        assertThat(AudioFormat.detect(null)).isEqualTo(AudioFormat.UNKNOWN);
    }

    @Test
    void fromHintMapsKnownFormats() {
        assertThat(AudioFormat.fromHint("wav")).isEqualTo(AudioFormat.WAV);
        assertThat(AudioFormat.fromHint("mp3")).isEqualTo(AudioFormat.MP3);
        assertThat(AudioFormat.fromHint("ogg")).isEqualTo(AudioFormat.OGG);
        assertThat(AudioFormat.fromHint("m4a")).isEqualTo(AudioFormat.M4A);
    }

    @Test
    void fromHintIsCaseInsensitive() {
        assertThat(AudioFormat.fromHint("WAV")).isEqualTo(AudioFormat.WAV);
        assertThat(AudioFormat.fromHint("Mp3")).isEqualTo(AudioFormat.MP3);
    }

    @Test
    void fromHintReturnsUnknownForNullOrUnrecognised() {
        assertThat(AudioFormat.fromHint(null)).isEqualTo(AudioFormat.UNKNOWN);
        assertThat(AudioFormat.fromHint("flac")).isEqualTo(AudioFormat.UNKNOWN);
        assertThat(AudioFormat.fromHint("")).isEqualTo(AudioFormat.UNKNOWN);
    }

    private static byte[] wavHeader() {
        ByteBuffer buf = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN);
        buf.put((byte) 'R').put((byte) 'I').put((byte) 'F').put((byte) 'F');
        buf.putInt(0);
        buf.put((byte) 'W').put((byte) 'A').put((byte) 'V').put((byte) 'E');
        return buf.array();
    }
}
