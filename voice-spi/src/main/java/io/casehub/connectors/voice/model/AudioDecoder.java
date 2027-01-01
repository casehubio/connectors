package io.casehub.connectors.voice.model;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

public final class AudioDecoder {

    private AudioDecoder() {}

    public static AudioData decode(byte[] audio) {
        return decode(audio, (String) null);
    }

    public static AudioData decode(byte[] audio, String formatHint) {
        Objects.requireNonNull(audio, "audio");
        AudioFormat format = AudioFormat.detect(audio);
        if (format == AudioFormat.UNKNOWN && formatHint != null) {
            format = AudioFormat.fromHint(formatHint);
        }
        if (format == AudioFormat.UNKNOWN) {
            throw new UnsupportedAudioFormatException(audio);
        }
        if (format == AudioFormat.WAV) {
            return decodeWav(audio);
        }
        return FfmpegDecoder.decode(audio, format);
    }

    public static AudioData decode(Path audioFile) {
        return decode(audioFile, (String) null);
    }

    public static AudioData decode(Path audioFile, String formatHint) {
        Objects.requireNonNull(audioFile, "audioFile");
        try {
            return decode(Files.readAllBytes(audioFile), formatHint);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static Path writeWav(AudioData audio) {
        Objects.requireNonNull(audio, "audio");
        try {
            Path temp = Files.createTempFile("audio-", ".wav");
            int bitsPerSample = 16;
            int dataSize = audio.samples().length * 2;
            int fileSize = 44 + dataSize;
            ByteBuffer buf = ByteBuffer.allocate(fileSize).order(ByteOrder.LITTLE_ENDIAN);

            buf.put((byte) 'R').put((byte) 'I').put((byte) 'F').put((byte) 'F');
            buf.putInt(fileSize - 8);
            buf.put((byte) 'W').put((byte) 'A').put((byte) 'V').put((byte) 'E');
            buf.put((byte) 'f').put((byte) 'm').put((byte) 't').put((byte) ' ');
            buf.putInt(16);
            buf.putShort((short) 1);
            buf.putShort((short) audio.channels());
            buf.putInt(audio.sampleRate());
            buf.putInt(audio.sampleRate() * audio.channels() * bitsPerSample / 8);
            buf.putShort((short) (audio.channels() * bitsPerSample / 8));
            buf.putShort((short) bitsPerSample);
            buf.put((byte) 'd').put((byte) 'a').put((byte) 't').put((byte) 'a');
            buf.putInt(dataSize);
            for (float sample : audio.samples()) {
                buf.putShort((short) Math.max(-32768, Math.min(32767,
                        Math.round(sample * 32768f))));
            }
            Files.write(temp, buf.array());
            return temp;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static AudioData decodeWav(byte[] data) {
        if (data.length < 44) {
            throw new AudioDecodeException("File too small to be a valid WAV (" + data.length + " bytes)");
        }

        ByteBuffer buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        buf.position(4);
        buf.getInt();

        if (buf.get() != 'W' || buf.get() != 'A' || buf.get() != 'V' || buf.get() != 'E') {
            throw new AudioDecodeException("Not a WAV file: missing WAVE marker");
        }

        int audioFormat = -1;
        int channels = -1;
        int sampleRate = -1;
        int bitsPerSample = -1;
        int dataChunkPos = -1;
        int dataChunkSize = -1;

        while (buf.remaining() >= 8) {
            int chunkId = buf.getInt();
            int chunkSize = buf.getInt();

            if (chunkId == chunkId("fmt ")) {
                if (chunkSize < 16) {
                    throw new AudioDecodeException("Invalid fmt chunk size: " + chunkSize);
                }
                audioFormat = Short.toUnsignedInt(buf.getShort());
                channels = Short.toUnsignedInt(buf.getShort());
                sampleRate = buf.getInt();
                buf.getInt();
                buf.getShort();
                bitsPerSample = Short.toUnsignedInt(buf.getShort());
                int extra = chunkSize - 16;
                if (extra > 0) { buf.position(buf.position() + extra); }
            } else if (chunkId == chunkId("data")) {
                if (audioFormat != -1) {
                    if (audioFormat != 1) {
                        throw new AudioDecodeException("Unsupported audio format (expected PCM/1, got " + audioFormat + ")");
                    }
                    if (bitsPerSample != 16) {
                        throw new AudioDecodeException("Unsupported bits per sample: " + bitsPerSample + " (expected 16)");
                    }
                    int sampleCount = chunkSize / 2;
                    float[] samples = new float[sampleCount];
                    for (int i = 0; i < sampleCount; i++) {
                        samples[i] = buf.getShort() / 32768f;
                    }
                    return new AudioData(samples, sampleRate, channels);
                }
                dataChunkPos = buf.position();
                dataChunkSize = chunkSize;
                buf.position(buf.position() + chunkSize);
            } else {
                buf.position(buf.position() + chunkSize);
            }
        }

        if (audioFormat == -1) {
            throw new AudioDecodeException("No fmt chunk found in WAV data");
        }
        if (audioFormat != 1) {
            throw new AudioDecodeException("Unsupported audio format (expected PCM/1, got " + audioFormat + ")");
        }
        if (bitsPerSample != 16) {
            throw new AudioDecodeException("Unsupported bits per sample: " + bitsPerSample + " (expected 16)");
        }
        if (dataChunkPos == -1) {
            return new AudioData(new float[0], sampleRate, channels);
        }

        buf.position(dataChunkPos);
        int sampleCount = dataChunkSize / 2;
        float[] samples = new float[sampleCount];
        for (int i = 0; i < sampleCount; i++) {
            samples[i] = buf.getShort() / 32768f;
        }
        return new AudioData(samples, sampleRate, channels);
    }

    private static int chunkId(String id) {
        return ByteBuffer.wrap(id.getBytes()).order(ByteOrder.LITTLE_ENDIAN).getInt();
    }
}
