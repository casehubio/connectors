package io.casehub.connectors.web;

import com.sun.net.httpserver.HttpServer;
import io.casehub.connectors.web.model.FetchOptions;
import io.casehub.connectors.web.model.MediaReference;
import io.casehub.connectors.web.model.MediaType;
import io.casehub.connectors.web.model.SourceElement;
import io.casehub.connectors.web.spi.WebPlatform;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DefaultMediaCaptureTest {

    @Nested
    class Discovery {

        @Test
        void discoversVideoWithSrcAttribute() {
            String html = """
                    <html><body>
                    <video src="https://cdn.example.com/talk.mp4"></video>
                    </body></html>""";

            List<MediaReference> refs = capture().discoverMedia(html, "https://example.com");

            assertThat(refs).hasSize(1);
            assertThat(refs.getFirst().url()).isEqualTo("https://cdn.example.com/talk.mp4");
            assertThat(refs.getFirst().mediaType()).isEqualTo(MediaType.DIRECT);
            assertThat(refs.getFirst().mimeType()).isEqualTo("video/mp4");
            assertThat(refs.getFirst().sourceElement()).isEqualTo(SourceElement.VIDEO);
        }

        @Test
        void discoversAudioWithSrcAttribute() {
            String html = """
                    <html><body>
                    <audio src="https://cdn.example.com/podcast.mp3"></audio>
                    </body></html>""";

            List<MediaReference> refs = capture().discoverMedia(html, "https://example.com");

            assertThat(refs).hasSize(1);
            assertThat(refs.getFirst().url()).isEqualTo("https://cdn.example.com/podcast.mp3");
            assertThat(refs.getFirst().mediaType()).isEqualTo(MediaType.DIRECT);
            assertThat(refs.getFirst().mimeType()).isEqualTo("audio/mpeg");
            assertThat(refs.getFirst().sourceElement()).isEqualTo(SourceElement.AUDIO);
        }

        @Test
        void discoversSourceElementsInsideVideo() {
            String html = """
                    <html><body>
                    <video>
                      <source src="https://cdn.example.com/talk.webm" type="video/webm">
                      <source src="https://cdn.example.com/talk.mp4" type="video/mp4">
                    </video>
                    </body></html>""";

            List<MediaReference> refs = capture().discoverMedia(html, "https://example.com");

            assertThat(refs).hasSize(2);
            assertThat(refs.get(0).url()).endsWith("talk.webm");
            assertThat(refs.get(0).mimeType()).isEqualTo("video/webm");
            assertThat(refs.get(0).sourceElement()).isEqualTo(SourceElement.SOURCE);
            assertThat(refs.get(1).url()).endsWith("talk.mp4");
            assertThat(refs.get(1).mimeType()).isEqualTo("video/mp4");
        }

        @Test
        void discoversSourceElementsInsideAudio() {
            String html = """
                    <html><body>
                    <audio>
                      <source src="https://cdn.example.com/episode.ogg" type="audio/ogg">
                    </audio>
                    </body></html>""";

            List<MediaReference> refs = capture().discoverMedia(html, "https://example.com");

            assertThat(refs).hasSize(1);
            assertThat(refs.getFirst().mimeType()).isEqualTo("audio/ogg");
            assertThat(refs.getFirst().sourceElement()).isEqualTo(SourceElement.SOURCE);
        }

        @Test
        void discoversYouTubeIframe() {
            String html = """
                    <html><body>
                    <iframe src="https://www.youtube.com/embed/dQw4w9WgXcQ"
                            title="Conference Talk"></iframe>
                    </body></html>""";

            List<MediaReference> refs = capture().discoverMedia(html, "https://example.com");

            assertThat(refs).hasSize(1);
            assertThat(refs.getFirst().platform()).isEqualTo("youtube");
            assertThat(refs.getFirst().mediaType()).isEqualTo(MediaType.EMBED);
            assertThat(refs.getFirst().sourceElement()).isEqualTo(SourceElement.IFRAME);
            assertThat(refs.getFirst().title()).isEqualTo("Conference Talk");
        }

        @Test
        void discoversVimeoIframe() {
            String html = """
                    <html><body>
                    <iframe src="https://player.vimeo.com/video/123456"></iframe>
                    </body></html>""";

            List<MediaReference> refs = capture().discoverMedia(html, "https://example.com");

            assertThat(refs).hasSize(1);
            assertThat(refs.getFirst().platform()).isEqualTo("vimeo");
            assertThat(refs.getFirst().mediaType()).isEqualTo(MediaType.EMBED);
        }

        @Test
        void ignoresNonMediaIframes() {
            String html = """
                    <html><body>
                    <iframe src="https://docs.google.com/forms/embed"></iframe>
                    </body></html>""";

            List<MediaReference> refs = capture().discoverMedia(html, "https://example.com");

            assertThat(refs).isEmpty();
        }

        @Test
        void discoversOpenGraphVideoMeta() {
            String html = """
                    <html><head>
                    <meta property="og:video" content="https://cdn.example.com/presentation.mp4">
                    <meta property="og:video:type" content="video/mp4">
                    </head><body></body></html>""";

            List<MediaReference> refs = capture().discoverMedia(html, "https://example.com");

            assertThat(refs).hasSize(1);
            assertThat(refs.getFirst().url()).isEqualTo("https://cdn.example.com/presentation.mp4");
            assertThat(refs.getFirst().mimeType()).isEqualTo("video/mp4");
            assertThat(refs.getFirst().sourceElement()).isEqualTo(SourceElement.META);
        }

        @Test
        void discoversOpenGraphVideoUrl() {
            String html = """
                    <html><head>
                    <meta property="og:video:url" content="https://cdn.example.com/clip.mp4">
                    </head><body></body></html>""";

            List<MediaReference> refs = capture().discoverMedia(html, "https://example.com");

            assertThat(refs).hasSize(1);
            assertThat(refs.getFirst().url()).endsWith("clip.mp4");
        }

        @Test
        void detectsHlsStream() {
            String html = """
                    <html><body>
                    <video src="https://cdn.example.com/stream/master.m3u8"></video>
                    </body></html>""";

            List<MediaReference> refs = capture().discoverMedia(html, "https://example.com");

            assertThat(refs).hasSize(1);
            assertThat(refs.getFirst().mediaType()).isEqualTo(MediaType.HLS);
            assertThat(refs.getFirst().mimeType()).isEqualTo("application/vnd.apple.mpegurl");
        }

        @Test
        void detectsDashManifest() {
            String html = """
                    <html><body>
                    <video>
                      <source src="https://cdn.example.com/stream/manifest.mpd"
                              type="application/dash+xml">
                    </video>
                    </body></html>""";

            List<MediaReference> refs = capture().discoverMedia(html, "https://example.com");

            assertThat(refs).hasSize(1);
            assertThat(refs.getFirst().mediaType()).isEqualTo(MediaType.DASH);
        }

        @Test
        void discoversMultipleMediaOnSamePage() {
            String html = """
                    <html><body>
                    <video src="https://cdn.example.com/intro.mp4"></video>
                    <audio src="https://cdn.example.com/soundtrack.mp3"></audio>
                    <iframe src="https://www.youtube.com/embed/abc123"></iframe>
                    </body></html>""";

            List<MediaReference> refs = capture().discoverMedia(html, "https://example.com");

            assertThat(refs).hasSize(3);
        }

        @Test
        void emptyHtmlReturnsNoMedia() {
            List<MediaReference> refs = capture().discoverMedia("<html><body></body></html>", "https://example.com");

            assertThat(refs).isEmpty();
        }

        @Test
        void resolvesRelativeUrls() {
            String html = """
                    <html><body>
                    <video src="/media/talk.mp4"></video>
                    </body></html>""";

            List<MediaReference> refs = capture().discoverMedia(html, "https://example.com/page");

            assertThat(refs).hasSize(1);
            assertThat(refs.getFirst().url()).isEqualTo("https://example.com/media/talk.mp4");
        }

        @Test
        void extractsTitleFromVideoAttribute() {
            String html = """
                    <html><body>
                    <video src="https://cdn.example.com/talk.mp4" title="Keynote Speech"></video>
                    </body></html>""";

            List<MediaReference> refs = capture().discoverMedia(html, "https://example.com");

            assertThat(refs.getFirst().title()).isEqualTo("Keynote Speech");
        }

        @Test
        void discoversVideoWithQueryString() {
            String html = """
                    <html><body>
                    <video src="https://cdn.example.com/talk.mp4?token=abc123"></video>
                    </body></html>""";

            List<MediaReference> refs = capture().discoverMedia(html, "https://example.com");

            assertThat(refs).hasSize(1);
            assertThat(refs.getFirst().mediaType()).isEqualTo(MediaType.DIRECT);
            assertThat(refs.getFirst().mimeType()).isEqualTo("video/mp4");
        }

        @Test
        void discoversAudioWithFragment() {
            String html = """
                    <html><body>
                    <audio src="https://cdn.example.com/podcast.mp3#t=30"></audio>
                    </body></html>""";

            List<MediaReference> refs = capture().discoverMedia(html, "https://example.com");

            assertThat(refs).hasSize(1);
            assertThat(refs.getFirst().mediaType()).isEqualTo(MediaType.DIRECT);
            assertThat(refs.getFirst().mimeType()).isEqualTo("audio/mpeg");
        }

        @Test
        void detectsHlsWithQueryString() {
            String html = """
                    <html><body>
                    <video src="https://cdn.example.com/stream/master.m3u8?session=xyz"></video>
                    </body></html>""";

            List<MediaReference> refs = capture().discoverMedia(html, "https://example.com");

            assertThat(refs).hasSize(1);
            assertThat(refs.getFirst().mediaType()).isEqualTo(MediaType.HLS);
            assertThat(refs.getFirst().mimeType()).isEqualTo("application/vnd.apple.mpegurl");
        }

        @Test
        void detectsDashWithQueryString() {
            String html = """
                    <html><body>
                    <video src="https://cdn.example.com/stream/manifest.mpd?key=abc"></video>
                    </body></html>""";

            List<MediaReference> refs = capture().discoverMedia(html, "https://example.com");

            assertThat(refs).hasSize(1);
            assertThat(refs.getFirst().mediaType()).isEqualTo(MediaType.DASH);
        }

        @Test
        void deduplicatesVideoSrcWithNestedSource() {
            String html = """
                    <html><body>
                    <video src="https://cdn.example.com/talk.mp4">
                      <source src="https://cdn.example.com/talk.mp4" type="video/mp4">
                    </video>
                    </body></html>""";

            List<MediaReference> refs = capture().discoverMedia(html, "https://example.com");

            assertThat(refs).hasSize(1);
            assertThat(refs.getFirst().url()).isEqualTo("https://cdn.example.com/talk.mp4");
        }

        @Test
        void keepsDistinctSourcesAlongsideVideoSrc() {
            String html = """
                    <html><body>
                    <video src="https://cdn.example.com/talk.mp4">
                      <source src="https://cdn.example.com/talk.webm" type="video/webm">
                    </video>
                    </body></html>""";

            List<MediaReference> refs = capture().discoverMedia(html, "https://example.com");

            assertThat(refs).hasSize(2);
        }

        @Test
        void resultListIsImmutable() {
            String html = """
                    <html><body>
                    <video src="https://cdn.example.com/talk.mp4"></video>
                    </body></html>""";

            List<MediaReference> refs = capture().discoverMedia(html, "https://example.com");

            assertThatThrownBy(() -> refs.add(new MediaReference("x", MediaType.DIRECT,
                    null, SourceElement.VIDEO, null, null)))
                    .isInstanceOf(UnsupportedOperationException.class);
        }

        private WebPlatform.MediaCapture capture() {
            WebPlatform.Fetch stubFetch = new WebPlatform.Fetch() {
                @Override
                public io.casehub.connectors.web.model.FetchResult fetch(String url) { return null; }
                @Override
                public io.casehub.connectors.web.model.FetchResult fetch(String url, FetchOptions opts) { return null; }
                @Override
                public io.casehub.connectors.web.model.BinaryFetchResult fetchBinary(String url, FetchOptions opts) { return null; }
            };
            return new DefaultMediaCapture(stubFetch);
        }
    }

    @Nested
    class Download {

        static HttpServer server;
        static int port;

        @BeforeAll
        static void startServer() throws IOException {
            server = HttpServer.create(new InetSocketAddress(0), 0);
            port = server.getAddress().getPort();

            server.createContext("/video.mp4", exchange -> {
                byte[] body = new byte[]{0x00, 0x00, 0x00, 0x20, 0x66, 0x74, 0x79, 0x70};
                exchange.getResponseHeaders().set("Content-Type", "video/mp4");
                exchange.sendResponseHeaders(200, body.length);
                try (OutputStream os = exchange.getResponseBody()) { os.write(body); }
            });

            server.createContext("/forbidden", exchange -> {
                exchange.sendResponseHeaders(403, -1);
            });

            server.start();
        }

        @AfterAll
        static void stopServer() {
            if (server != null) server.stop(0);
        }

        @Test
        void downloadsDirectMediaToTempFile() throws IOException {
            WebPlatform.MediaCapture capture = captureWithRealFetch();
            MediaReference ref = new MediaReference(
                    "http://localhost:" + port + "/video.mp4",
                    MediaType.DIRECT, "video/mp4", SourceElement.VIDEO, null, null);

            try (var resource = capture.downloadMedia(ref, null)) {
                assertThat(resource.mimeType()).isEqualTo("video/mp4");
                Path downloaded = resource.materialize();
                assertThat(downloaded).exists();
                assertThat(Files.readAllBytes(downloaded))
                        .containsExactly(0x00, 0x00, 0x00, 0x20, 0x66, 0x74, 0x79, 0x70);
                assertThat(downloaded.getFileName().toString()).endsWith(".mp4");
            }
        }

        @Test
        void downloadThrowsOnHttpError() {
            WebPlatform.MediaCapture capture = captureWithRealFetch();
            MediaReference ref = new MediaReference(
                    "http://localhost:" + port + "/forbidden",
                    MediaType.DIRECT, null, SourceElement.VIDEO, null, null);

            assertThatThrownBy(() -> capture.downloadMedia(ref, null))
                    .isInstanceOf(MediaDownloadException.class)
                    .hasMessageContaining("403");
        }

        @Test
        void downloadRejectsHlsMediaType() {
            WebPlatform.MediaCapture capture = captureWithRealFetch();
            MediaReference ref = new MediaReference(
                    "https://cdn.example.com/stream.m3u8",
                    MediaType.HLS, null, SourceElement.VIDEO, null, null);

            assertThatThrownBy(() -> capture.downloadMedia(ref, null))
                    .isInstanceOf(UnsupportedOperationException.class)
                    .hasMessageContaining("HLS");
        }

        @Test
        void downloadRejectsDashMediaType() {
            WebPlatform.MediaCapture capture = captureWithRealFetch();
            MediaReference ref = new MediaReference(
                    "https://cdn.example.com/manifest.mpd",
                    MediaType.DASH, null, SourceElement.VIDEO, null, null);

            assertThatThrownBy(() -> capture.downloadMedia(ref, null))
                    .isInstanceOf(UnsupportedOperationException.class)
                    .hasMessageContaining("DASH");
        }

        @Test
        void downloadRejectsEmbedMediaType() {
            WebPlatform.MediaCapture capture = captureWithRealFetch();
            MediaReference ref = new MediaReference(
                    "https://www.youtube.com/embed/abc123",
                    MediaType.EMBED, null, SourceElement.IFRAME, "youtube", null);

            assertThatThrownBy(() -> capture.downloadMedia(ref, null))
                    .isInstanceOf(UnsupportedOperationException.class)
                    .hasMessageContaining("EMBED");
        }

        private WebPlatform.MediaCapture captureWithRealFetch() {
            var platform = new DefaultWebPlatform(null,
                    new io.casehub.connectors.intervention.InterventionQueue(Duration.ofMinutes(5)),
                    List.of());
            return platform.mediaCapture();
        }
    }

    @Nested
    class EndToEnd {

        static HttpServer server;
        static int port;

        @BeforeAll
        static void startServer() throws IOException {
            server = HttpServer.create(new InetSocketAddress(0), 0);
            port = server.getAddress().getPort();

            server.createContext("/page", exchange -> {
                String html = "<html><body><video src=\"http://localhost:" + port
                        + "/media/talk.mp4\" title=\"GDC Talk\"></video></body></html>";
                byte[] body = html.getBytes();
                exchange.getResponseHeaders().set("Content-Type", "text/html");
                exchange.sendResponseHeaders(200, body.length);
                try (OutputStream os = exchange.getResponseBody()) { os.write(body); }
            });

            server.createContext("/media/talk.mp4", exchange -> {
                byte[] body = "fake-mp4-content".getBytes();
                exchange.getResponseHeaders().set("Content-Type", "video/mp4");
                exchange.sendResponseHeaders(200, body.length);
                try (OutputStream os = exchange.getResponseBody()) { os.write(body); }
            });

            server.start();
        }

        @AfterAll
        static void stopServer() {
            if (server != null) server.stop(0);
        }

        @Test
        void fetchDiscoverDownloadPipeline() throws IOException {
            var platform = new DefaultWebPlatform(null,
                                                  new io.casehub.connectors.intervention.InterventionQueue(Duration.ofMinutes(5)),
                                                  List.of());

            var fetchResult = platform.fetch().fetch("http://localhost:" + port + "/page");
            assertThat(fetchResult.statusCode()).isEqualTo(200);

            List<MediaReference> refs = platform.mediaCapture()
                                                .discoverMedia(fetchResult.html(), "http://localhost:" + port + "/page");
            assertThat(refs).hasSize(1);
            assertThat(refs.getFirst().title()).isEqualTo("GDC Talk");
            assertThat(refs.getFirst().mediaType()).isEqualTo(MediaType.DIRECT);

            try (var resource = platform.mediaCapture().downloadMedia(refs.getFirst(), null)) {
                assertThat(resource.mimeType()).isEqualTo("video/mp4");
                assertThat(new String(resource.toBytes())).isEqualTo("fake-mp4-content");
            }
        }
    }

    @Nested
    class Enrichment {

        @Test
        void enrichWithSpeakerProducesTimestampedBlocks() {
            var transcript = new io.casehub.connectors.web.model.TranscriptData(List.of(
                    new io.casehub.connectors.web.model.TranscriptData.Line("Alice", 5000, 8000, "Welcome to the meeting."),
                    new io.casehub.connectors.web.model.TranscriptData.Line("Bob", 12000, 15000, "Thanks, let's get started.")));
            DefaultMediaCapture capture = new DefaultMediaCapture(null);
            String              result  = capture.enrichWithTranscript("# Page\n\nSome content.", transcript);
            assertThat(result).contains("## Transcript");
            assertThat(result).contains("**[00:00:05] Alice:**");
            assertThat(result).contains("Welcome to the meeting.");
            assertThat(result).contains("**[00:00:12] Bob:**");
        }

        @Test
        void enrichWithoutSpeakerProducesTimestampOnly() {
            var transcript = new io.casehub.connectors.web.model.TranscriptData(List.of(
                    new io.casehub.connectors.web.model.TranscriptData.Line(null, 5000, 8000, "Welcome.")));
            DefaultMediaCapture capture = new DefaultMediaCapture(null);
            String              result  = capture.enrichWithTranscript("# Page", transcript);
            assertThat(result).contains("**[00:00:05]**");
            assertThat(result).doesNotContain("null");
        }

        @Test
        void enrichWithNullTranscriptReturnsUnchanged() {
            DefaultMediaCapture capture = new DefaultMediaCapture(null);
            assertThat(capture.enrichWithTranscript("# Page", null)).isEqualTo("# Page");
        }

        @Test
        void enrichWithEmptyLinesReturnsUnchanged() {
            var                 transcript = new io.casehub.connectors.web.model.TranscriptData(List.of());
            DefaultMediaCapture capture    = new DefaultMediaCapture(null);
            assertThat(capture.enrichWithTranscript("# Page", transcript)).isEqualTo("# Page");
        }

        @Test
        void formatTimestampHandlesHours() {
            var transcript = new io.casehub.connectors.web.model.TranscriptData(List.of(
                    new io.casehub.connectors.web.model.TranscriptData.Line("X", 3661000, 3662000, "Over an hour in.")));
            DefaultMediaCapture capture = new DefaultMediaCapture(null);
            String              result  = capture.enrichWithTranscript("", transcript);
            assertThat(result).contains("[01:01:01]");
        }
    }

}
