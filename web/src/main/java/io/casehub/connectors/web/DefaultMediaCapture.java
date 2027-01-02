package io.casehub.connectors.web;

import io.casehub.connectors.web.model.BinaryFetchResult;
import io.casehub.connectors.web.model.FetchOptions;
import io.casehub.connectors.web.model.MediaReference;
import io.casehub.connectors.web.model.MediaType;
import io.casehub.connectors.web.model.SourceElement;
import io.casehub.connectors.web.model.TranscriptData;
import io.casehub.connectors.web.spi.WebPlatform;
import io.casehub.platform.api.content.ContentResource;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
final class DefaultMediaCapture implements WebPlatform.MediaCapture {

    private final WebPlatform.Fetch fetch;

    DefaultMediaCapture(WebPlatform.Fetch fetch) {
        this.fetch = fetch;
    }

    @Override
    public List<MediaReference> discoverMedia(String html, String sourceUrl) {
        Document doc = Jsoup.parse(html, sourceUrl != null ? sourceUrl : "");
        List<MediaReference> refs = new ArrayList<>();

        for (Element video : doc.select("video[src]")) {
            addReference(refs, video.absUrl("src"), mimeFromUrl(video.absUrl("src")),
                    SourceElement.VIDEO, null, titleFromContext(video));
        }

        for (Element audio : doc.select("audio[src]")) {
            addReference(refs, audio.absUrl("src"), mimeFromUrl(audio.absUrl("src")),
                    SourceElement.AUDIO, null, titleFromContext(audio));
        }

        for (Element source : doc.select("video > source[src], audio > source[src]")) {
            String type = source.attr("type");
            SourceElement parent = "video".equals(source.parent().tagName())
                    ? SourceElement.VIDEO : SourceElement.AUDIO;
            addReference(refs, source.absUrl("src"),
                    type.isEmpty() ? mimeFromUrl(source.absUrl("src")) : type,
                    SourceElement.SOURCE, null, titleFromContext(source.parent()));
        }

        for (Element iframe : doc.select("iframe[src]")) {
            String src = iframe.absUrl("src");
            String platform = detectPlatform(src);
            if (platform != null) {
                addReference(refs, src, null, SourceElement.IFRAME, platform,
                        iframe.attr("title").isEmpty() ? null : iframe.attr("title"));
            }
        }

        for (Element meta : doc.select("meta[property=og:video], meta[property=og:video:url]")) {
            String content = meta.attr("content");
            if (!content.isEmpty()) {
                String mimeType = null;
                Element typeMeta = doc.selectFirst("meta[property=og:video:type]");
                if (typeMeta != null) {
                    mimeType = typeMeta.attr("content");
                }
                addReference(refs, resolveUrl(content, sourceUrl), mimeType,
                        SourceElement.META, detectPlatform(content), null);
            }
        }

        return List.copyOf(refs);
    }

    @Override
    public ContentResource downloadMedia(MediaReference ref, FetchOptions options) {
        if (ref.mediaType() != MediaType.DIRECT) {
            throw new UnsupportedOperationException(
                    "Download not supported for media type: " + ref.mediaType()
                    + ". Only DIRECT URLs are supported in this version.");
        }

        BinaryFetchResult result = fetch.fetchBinary(ref.url(), options);
        if (result.statusCode() < 200 || result.statusCode() >= 300) {
            throw new MediaDownloadException("Download failed with status " + result.statusCode()
                                             + " for " + ref.url());
        }

        try {
            String suffix   = suffixFromMimeType(result.contentType());
            Path   tempFile = Files.createTempFile("media-download-", suffix);
            Files.write(tempFile, result.body());
            return ContentResource.of(tempFile, result.contentType(), true);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to write downloaded media to temp file", e);
        }
    }

    @Override
    public ContentResource extractAudio(ContentResource video) {
        return AudioExtractor.extract(video);
    }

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
        long hours        = totalSeconds / 3600;
        long minutes      = (totalSeconds % 3600) / 60;
        long seconds      = totalSeconds % 60;
        return String.format("%02d:%02d:%02d", hours, minutes, seconds);
    }


    private void addReference(List<MediaReference> refs, String url, String mimeType,
                              SourceElement source, String platform, String title) {
        if (url == null || url.isEmpty()) return;
        for (MediaReference existing : refs) {
            if (existing.url().equals(url)) return;
        }
        MediaType type = detectMediaType(url, mimeType);
        refs.add(new MediaReference(url, type, mimeType, source, platform, title));
    }

    static MediaType detectMediaType(String url, String mimeType) {
        String path = urlPath(url);
        if (path.endsWith(".m3u8") || "application/vnd.apple.mpegurl".equals(mimeType)
                || "application/x-mpegurl".equals(mimeType)) {
            return MediaType.HLS;
        }
        if (path.endsWith(".mpd") || "application/dash+xml".equals(mimeType)) {
            return MediaType.DASH;
        }
        if (detectPlatform(url) != null && !isDirectMediaUrl(path)) {
            return MediaType.EMBED;
        }
        return MediaType.DIRECT;
    }

    static String detectPlatform(String url) {
        if (url == null) return null;
        String lower = url.toLowerCase();
        if (lower.contains("youtube.com") || lower.contains("youtu.be")) return "youtube";
        if (lower.contains("vimeo.com")) return "vimeo";
        if (lower.contains("facebook.com") || lower.contains("fb.watch")) return "facebook";
        if (lower.contains("instagram.com")) return "instagram";
        if (lower.contains("dailymotion.com")) return "dailymotion";
        if (lower.contains("twitch.tv")) return "twitch";
        return null;
    }

    private static boolean isDirectMediaUrl(String path) {
        return path.endsWith(".mp4") || path.endsWith(".webm") || path.endsWith(".mkv")
                || path.endsWith(".mp3") || path.endsWith(".ogg") || path.endsWith(".m4a")
                || path.endsWith(".wav") || path.endsWith(".flac");
    }

    static String mimeFromUrl(String url) {
        if (url == null) return null;
        String path = urlPath(url);
        if (path.endsWith(".mp4")) return "video/mp4";
        if (path.endsWith(".webm")) return "video/webm";
        if (path.endsWith(".mkv")) return "video/x-matroska";
        if (path.endsWith(".mp3")) return "audio/mpeg";
        if (path.endsWith(".ogg")) return "audio/ogg";
        if (path.endsWith(".m4a")) return "audio/mp4";
        if (path.endsWith(".wav")) return "audio/wav";
        if (path.endsWith(".flac")) return "audio/flac";
        if (path.endsWith(".m3u8")) return "application/vnd.apple.mpegurl";
        if (path.endsWith(".mpd")) return "application/dash+xml";
        return null;
    }

    private static String urlPath(String url) {
        String lower = url.toLowerCase();
        int query = lower.indexOf('?');
        int fragment = lower.indexOf('#');
        int end = lower.length();
        if (query >= 0) end = query;
        if (fragment >= 0 && fragment < end) end = fragment;
        return lower.substring(0, end);
    }

    private static String suffixFromMimeType(String mimeType) {
        if (mimeType == null) return ".bin";
        return switch (mimeType) {
            case "video/mp4" -> ".mp4";
            case "video/webm" -> ".webm";
            case "video/x-matroska" -> ".mkv";
            case "audio/mpeg" -> ".mp3";
            case "audio/ogg" -> ".ogg";
            case "audio/mp4" -> ".m4a";
            case "audio/wav" -> ".wav";
            case "audio/flac" -> ".flac";
            default -> ".bin";
        };
    }

    private static String resolveUrl(String url, String baseUrl) {
        if (url.startsWith("http://") || url.startsWith("https://")) return url;
        if (baseUrl != null && !baseUrl.isEmpty()) {
            try {
                return java.net.URI.create(baseUrl).resolve(url).toString();
            } catch (Exception ignored) {}
        }
        return url;
    }

    private static String titleFromContext(Element element) {
        if (element == null) return null;
        String title = element.attr("title");
        if (!title.isEmpty()) return title;
        String ariaLabel = element.attr("aria-label");
        if (!ariaLabel.isEmpty()) return ariaLabel;
        return null;
    }
}
