# Voice Audio Format Conversion for Non-WAV Input

**Issue:** casehubio/connectors#495
**Epic:** casehubio/connectors#488
**Scale:** S/Med

## Problem

`SpeechToText.transcribe()` requires WAV input. The sherpa-onnx implementation
calls `WavReader.read()` which throws on anything without a RIFF header. Callers
sending MP3, OGG, or M4A audio — common from mobile recordings, browser captures,
and WhatsApp voice messages — get an IOException.

Both sherpa-onnx and whisper.cpp need 16kHz mono PCM float[]. The conversion from
compressed formats to PCM should happen once at the SPI boundary, not in each
implementation.

The streaming path (`StreamingSpeechToText`) already accepts raw float[] samples
via `acceptSamples()`. This change is batch-only.

## Design

### New types in voice-spi

**`AudioFormat` enum** — supported input formats with magic-byte detection:

| Format | Magic bytes | Offset |
|--------|-------------|--------|
| WAV | `RIFF` + `WAVE` | 0, 8 |
| MP3 | `ID3` or `0xFF 0xFB/0xF3/0xF2` | 0 |
| OGG | `OggS` | 0 |
| M4A | `ftyp` | 4 |

`AudioFormat.detect(byte[] header)` reads the first 12 bytes and returns the
format. Returns `UNKNOWN` if no signature matches. Falls back to
`TranscriptionOptions.audioFormat` hint when detection returns `UNKNOWN`.

**`AudioData` record** — decoded audio:

```java
public record AudioData(float[] samples, int sampleRate, int channels) {}
```

Same shape as the existing `WavData` in voice-sherpa, but in voice-spi so all
modules can use it. `WavData` becomes a package-private alias or is removed.

### AudioDecoder

Stateless utility in voice-spi. Single entry point:

```java
public final class AudioDecoder {
    public static AudioData decode(byte[] audio) { ... }
    public static AudioData decode(byte[] audio, String formatHint) { ... }
    public static AudioData decode(Path audioFile) { ... }
    public static AudioData decode(Path audioFile, String formatHint) { ... }
}
```

**WAV path:** extracts PCM float[] directly from RIFF structure. Logic extracted
from the existing `WavReader` in voice-sherpa. Pure Java, no external dependency.

**Non-WAV path:** uses JavaCPP FFmpeg presets (`org.bytedeco:ffmpeg-platform`)
to decode to PCM float[]. The FFmpeg decode pipeline:

1. Open input with `avformat_open_input` (format auto-detected by FFmpeg)
2. Find the audio stream via `avformat_find_stream_info`
3. Open codec with `avcodec_open2`
4. Read packets, decode frames
5. Convert to float32 mono via `swr_convert` (SwResample)
6. Return `AudioData` with original sample rate preserved

Sample rate conversion (to 16kHz for inference) is NOT done here — that stays
with `AudioResampler` in voice-sherpa, called by implementations that need a
specific rate. AudioDecoder handles format decoding only.

**Error handling:**
- Unknown format + no hint → `UnsupportedAudioFormatException` (new, extends
  `IllegalArgumentException`) with the detected magic bytes for diagnostics
- FFmpeg decode failure → `AudioDecodeException` (new, extends `RuntimeException`)
  with format, codec, and FFmpeg error code
- FFmpeg native libs fail to load (unsupported platform) → `AudioDecodeException`
  with clear message: "Non-WAV audio format requires FFmpeg native libraries
  (JavaCPP ffmpeg-platform). WAV input works without native libraries."
- Empty/null input → `NullPointerException` / `IllegalArgumentException`

### SpeechToText SPI change

The abstract method that implementations provide changes from raw bytes to
decoded PCM:

```java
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
```

### SherpaOnnxSpeechToText changes

- Remove `transcribe(byte[], ...)` override (was: write temp file, call Path method)
- Remove `transcribe(Path, ...)` override (was: WavReader.read, denoise, inference)
- Implement `transcribe(float[], sampleRate, ...)`:
  1. Resample to 16kHz if needed (using existing `AudioResampler`)
  2. Denoise if enabled
  3. Get/create recognizer (existing caching logic)
  4. Feed float[] to native sherpa-onnx API (existing `doTranscribe` logic)

The `WavReader` import and usage are removed from this class. `WavData` references
become `AudioData` or plain float[]/int pairs.

### VoiceTranscriptionService changes

Currently passes `Path audioFile` to both STT and diarization. After the change:

```java
public AttributedTranscript transcribe(Path audioFile, VoiceTranscriptionConfig config) {
    AudioData decoded = AudioDecoder.decode(audioFile);

    TranscriptionResult transcript = stt.transcribe(
            decoded.samples(), decoded.sampleRate(), config.toTranscriptionOptions());

    List<DiarizedSegment> speakers = List.of();
    if (config.diarization() != null && diarization != null) {
        speakers = diarization.diarize(decoded, config.toDiarizationOptions());
    }

    return attribution.merge(transcript, speakers);
}
```

### SpeakerDiarizationService SPI change

Add an `AudioData`-accepting overload:

```java
public interface SpeakerDiarizationService {
    List<DiarizedSegment> diarize(Path audioFile, DiarizationOptions options);

    default List<DiarizedSegment> diarize(AudioData audio, DiarizationOptions options) {
        // Default: write to temp WAV, call Path method for backward compat
        Path temp = AudioDecoder.writeWav(audio);
        try {
            return diarize(temp, options);
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
```

This preserves backward compatibility for existing diarization implementations
while allowing them to migrate to direct float[] input later.

### Module dependency changes

**voice-spi pom.xml** — add:
```xml
<dependency>
    <groupId>org.bytedeco</groupId>
    <artifactId>ffmpeg-platform</artifactId>
    <version>${javacpp-ffmpeg.version}</version>
</dependency>
```

**voice-sherpa** — no new dependencies. WavReader stays for internal use or is
removed if fully superseded by AudioDecoder's WAV path.

### Callers — no changes needed

- `ConnectorVoiceApi.transcribe()` calls `SpeechToText.transcribe(byte[], opts)`
  → default method handles format conversion transparently
- `SttTranscribePlugin.apply()` calls `SpeechToText.transcribe(byte[], opts)`
  → same
- `VoiceTranscriptionService` is updated to use AudioDecoder directly (see above)

### What stays the same

- `StreamingSpeechToText` / `WhisperSpeechToText` — streaming path already
  accepts raw float[] samples via `acceptSamples()`, no change needed
- `AudioResampler` — unchanged, still used by implementations for sample rate
  conversion to 16kHz
- `TranscriptionOptions`, `TranscriptionResult`, `TranscriptionSegment` — unchanged
- `VoiceTranscriptionConfig` — unchanged

## Scope boundary

This issue covers batch `SpeechToText` only. Not in scope:
- Streaming format conversion (StreamingSpeechToText already accepts raw samples)
- TTS output format conversion (separate concern)
- Video file audio extraction (could use the same AudioDecoder later)

## References

- `voice-spi/src/main/java/io/casehub/connectors/voice/spi/SpeechToText.java` — current SPI
- `voice-sherpa/src/main/java/io/casehub/connectors/voice/sherpa/WavReader.java` — WAV parsing logic to extract
- `voice-sherpa/src/main/java/io/casehub/connectors/voice/sherpa/AudioResampler.java` — sample rate conversion
- `voice-sherpa/src/main/java/io/casehub/connectors/voice/sherpa/SherpaOnnxSpeechToText.java` — primary impl to change
- `voice-spi/src/main/java/io/casehub/connectors/voice/spi/VoiceTranscriptionService.java` — orchestrator to update
- `graphql/src/main/java/io/casehub/connectors/graphql/ConnectorVoiceApi.java` — caller, no changes needed
- casehubio/connectors#488 — parent epic
- casehubio/connectors#490 — original issue this was split from
