# WebPlatform Audio Extraction and Transcription Enrichment

**Issue:** casehubio/connectors#499
**Epic:** #489 (Web Media Extraction)
**Dependencies:** #496 (native attributed transcription — closed), #498 (media discovery/download — closed)
**Date:** 2027-01-02

## Overview

Add audio extraction from video containers and transcript enrichment to the WebPlatform media pipeline. A caller can download a video, extract its audio track, transcribe it via VoicePlatform, and enrich the page markdown with a formatted transcript — all through connectors' delivery infrastructure, with no business logic in connectors itself.

## Modules Affected

| Module | Role | Changes |
|--------|------|---------|
| web-spi | Interface definitions, model types | New `TranscriptData` record; `MediaCapture` gains two methods; `downloadMedia` return type changes to `ContentResource` |
| web | Default implementation | New `AudioExtractor` class; `DefaultMediaCapture` updated; JavaCPP FFmpeg dependency added |
| web-ref | Reference implementation | `RefMediaCapture` updated for new signatures |

## Content Exchange: ContentResource

All binary content in the media pipeline uses `ContentResource` from `platform-api` (casehubio/platform#1238, landed as `d4640fe61`). This replaces raw `Path` returns and provides:

- Lazy cross-materialization (byte[] ↔ Path on demand)
- Lifecycle management via `Closeable` (temp files cleaned on `close()`)
- MIME type awareness

The `downloadMedia` method changes from returning `Path` to returning `ContentResource`. This is a breaking API change, acceptable under pre-release discipline.

## New Type: TranscriptData

A web-local record in `io.casehub.connectors.web.model` that carries transcript data without depending on voice-spi's `AttributedTranscript`.

```java
package io.casehub.connectors.web.model;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

public record TranscriptData(List<Line> lines) {

    public TranscriptData {
        lines = lines != null ? Collections.unmodifiableList(lines) : List.of();
    }

    public record Line(String speaker, long startMs, long endMs, String text) {
        public Line {
            Objects.requireNonNull(text, "text");
            if (endMs < startMs) {
                throw new IllegalArgumentException(
                    "endMs (" + endMs + ") must be >= startMs (" + startMs + ")");
            }
        }
    }
}
```

`speaker` is intentionally nullable. Speaker attribution may come from:

- Audio diarization (via `SpeakerDiarizationService`)
- Web metadata (og:author, channel name, video description)
- LLM inference from the transcript content
- Not at all

Connectors formats whatever the caller provides.

## MediaCapture Interface Changes

```java
interface MediaCapture {

    // existing — unchanged
    List<MediaReference> discoverMedia(String html, String sourceUrl);

    // existing — return type changes from Path to ContentResource
    default ContentResource downloadMedia(MediaReference ref) {
        return downloadMedia(ref, null);
    }

    ContentResource downloadMedia(MediaReference ref, FetchOptions options);

    // new
    ContentResource extractAudio(ContentResource video);

    String enrichWithTranscript(String markdown, TranscriptData transcript);
}
```

This follows the `ImageCapture` pattern where extraction (`extractImages`) and enrichment (`enrichMarkdown`) are co-located on the same sub-interface. MediaCapture already owns media discovery and download; audio extraction and enrichment complete the pipeline.

## AudioExtractor (web module)

A focused utility in `io.casehub.connectors.web` that demuxes the audio track from a video container using JavaCPP FFmpeg. This is intentionally separate from voice-spi's `FfmpegDecoder`, which decodes audio to PCM float[] samples for model inference. The web-side extractor writes a WAV file for downstream consumption.

### Behaviour

- **Input:** `ContentResource` wrapping a video file (mp4, webm, mkv)
- **Output:** `ContentResource.of(wavPath, "audio/wav", true)` — a WAV file that is deleted on close
- **Failure:** Throws `AudioExtractionException` (new, extends `RuntimeException`) if:
  - The input has no audio stream
  - The container format is unrecognised
  - FFmpeg native libraries are unavailable
- **Availability check:** Static `AudioExtractor.isAvailable()` mirrors `FfmpegDecoder.isAvailable()`

### FFmpeg dependency

The `web` module POM adds:

```xml
<dependency>
    <groupId>org.bytedeco</groupId>
    <artifactId>ffmpeg-platform</artifactId>
    <optional>true</optional>
</dependency>
```

Marked `<optional>true</optional>` — callers who don't need audio extraction avoid pulling native binaries. `extractAudio` checks availability at runtime and throws a descriptive error if FFmpeg is absent.

## DefaultMediaCapture Updates

### downloadMedia

Returns `ContentResource` instead of `Path`:

```java
@Override
public ContentResource downloadMedia(MediaReference ref, FetchOptions options) {
    if (ref.mediaType() != MediaType.DIRECT) {
        throw new UnsupportedOperationException(
            "Download not supported for media type: " + ref.mediaType());
    }
    BinaryFetchResult result = fetch.fetchBinary(ref.url(), options);
    if (result.statusCode() < 200 || result.statusCode() >= 300) {
        throw new MediaDownloadException(
            "Download failed with status " + result.statusCode() + " for " + ref.url());
    }
    String suffix = suffixFromMimeType(result.contentType());
    Path tempFile = Files.createTempFile("media-download-", suffix);
    Files.write(tempFile, result.body());
    return ContentResource.of(tempFile, result.contentType(), true);
}
```

### extractAudio

Delegates to `AudioExtractor`:

```java
@Override
public ContentResource extractAudio(ContentResource video) {
    return AudioExtractor.extract(video);
}
```

### enrichWithTranscript

Appends a `## Transcript` section at the end of the markdown with timestamped speaker blocks:

```java
@Override
public String enrichWithTranscript(String markdown, TranscriptData transcript) {
    if (transcript == null || transcript.lines().isEmpty()) {
        return markdown;
    }
    StringBuilder sb = new StringBuilder(markdown);
    sb.append("\n\n## Transcript\n");
    for (TranscriptData.Line line : transcript.lines()) {
        sb.append("\n**[").append(formatTimestamp(line.startMs())).append("]");
        if (line.speaker() != null) {
            sb.append(" ").append(line.speaker()).append(":");
        }
        sb.append("** ").append(line.text()).append("\n");
    }
    return sb.toString();
}

private static String formatTimestamp(long ms) {
    long totalSeconds = ms / 1000;
    long hours = totalSeconds / 3600;
    long minutes = (totalSeconds % 3600) / 60;
    long seconds = totalSeconds % 60;
    return String.format("%02d:%02d:%02d", hours, minutes, seconds);
}
```

### Output examples

With speaker:
```markdown
## Transcript

**[00:00:05] Alice:** Welcome to the meeting.

**[00:00:12] Bob:** Thanks, let's get started.
```

Without speaker:
```markdown
## Transcript

**[00:00:05]** Welcome to the meeting.

**[00:00:12]** Thanks, let's get started.
```

## NoOp Implementation

`NoOpMediaCapture` throws `UnsupportedOperationException` for all new methods, consistent with the existing pattern for unconfigured capabilities.

## Reference Implementation

`RefMediaCapture` updated:

- `downloadMedia` — returns `ContentResource.of(tempFile, mimeType, true)` wrapping the fetched bytes (same logic, new return type)
- `extractAudio` — returns `ContentResource.of(emptyBytes, "audio/wav")` (empty WAV, no-op)
- `enrichWithTranscript` — returns `markdown` unchanged

## Caller Orchestration Flow

Connectors provides the delivery primitives. The caller (engine, worker, etc.) orchestrates:

```
page       = web.parse().parseHtml(html, url);
refs       = web.mediaCapture().discoverMedia(html, url);
video      = web.mediaCapture().downloadMedia(videoRef);
audio      = web.mediaCapture().extractAudio(video);
transcript = voice.speechToText().transcribe(audio.materialize(), options);
data       = mapToTranscriptData(transcript);
enriched   = web.mediaCapture().enrichWithTranscript(
                 page.positionalMarkdown(), data);
```

The mapping from `AttributedTranscript` (voice-spi) to `TranscriptData` (web-spi) is the caller's responsibility, keeping the two SPIs decoupled.

## SimulationEligible Update

The `@SimulationEligible` annotation on `WebPlatform` already lists `mediaCapture` as a capability. No annotation changes are needed — the new methods are part of the existing `MediaCapture` capability.

## Not In Scope

- **HLS/DASH streaming download** — issue #500
- **Auth-gated media fallback** — issue #501
- **Speaker name resolution from transcript content** — casehubio/platform#1239 (LLM-based, in platform)
- **Migrating SpeechToText.transcribe() to accept ContentResource** — follow-on in voice-spi
- **Migrating BinaryFetchResult to use ContentResource** — follow-on

## References

- `WebPlatform.ImageCapture.enrichMarkdown` — the enrichment pattern this design follows
- `FfmpegDecoder` (voice-spi) — reference for JavaCPP FFmpeg API usage
- `VoiceTranscriptionService` — shows diarization + STT + merge pipeline for speaker attribution
- `ContentResource` (platform-api, casehubio/platform#1238) — binary content abstraction
- `DefaultMediaCapture` — existing download implementation being updated
- `AttributedTranscript` (voice-spi) — the voice-side transcript type that callers map from
