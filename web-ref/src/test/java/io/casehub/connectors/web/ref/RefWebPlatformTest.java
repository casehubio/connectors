package io.casehub.connectors.web.ref;

import io.casehub.connectors.web.model.BinaryFetchResult;
import io.casehub.connectors.web.model.BrowserCookie;
import io.casehub.connectors.web.model.FetchResult;
import io.casehub.connectors.web.model.ParseResult;
import io.casehub.connectors.web.spi.WebPlatform;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RefWebPlatformTest {

    private RefWebPlatform platform;
    private InMemoryWebBackend backend;

    @BeforeEach
    void setUp() {
        backend = new InMemoryWebBackend();
        platform = new RefWebPlatform(backend);
    }

    @Test
    void idReturnsRef() {
        assertThat(platform.id()).isEqualTo("ref");
    }

    @Test
    void supportsAllCapabilities() {
        assertThat(platform.supports(WebPlatform.Fetch.class)).isTrue();
        assertThat(platform.supports(WebPlatform.Parse.class)).isTrue();
        assertThat(platform.supports(WebPlatform.ImageCapture.class)).isTrue();
        assertThat(platform.supports(WebPlatform.DocumentParsing.class)).isTrue();
        assertThat(platform.supports(WebPlatform.InterventionManagement.class)).isTrue();
        assertThat(platform.supports(WebPlatform.SessionTransfer.class)).isTrue();
    }

    @Test
    void fetchReturns404ForUnknownUrl() {
        FetchResult result = platform.fetch().fetch("https://example.com/missing");
        assertThat(result.statusCode()).isEqualTo(404);
    }

    @Test
    void fetchBinaryReturns404ForUnknownUrl() {
        BinaryFetchResult result = platform.fetch().fetchBinary("https://example.com/missing");
        assertThat(result.statusCode()).isEqualTo(404);
        assertThat(result.body()).isEmpty();
    }

    @Test
    void fetchBinaryReturnsRegisteredContentAsBytes() {
        backend.registerUrl("https://example.com", "<html>Hello</html>");
        BinaryFetchResult result = platform.fetch().fetchBinary("https://example.com");
        assertThat(result.statusCode()).isEqualTo(200);
        assertThat(new String(result.body())).contains("Hello");
    }

    @Test
    void fetchReturnsRegisteredHtml() {
        backend.registerUrl("https://example.com", "<html><body>Hello</body></html>");
        FetchResult result = platform.fetch().fetch("https://example.com");
        assertThat(result.statusCode()).isEqualTo(200);
        assertThat(result.html()).contains("Hello");
    }

    @Test
    void parseReturnsMarkdown() {
        ParseResult result = platform.parse().parseHtml("<p>Hello</p>", "https://example.com");
        assertThat(result.positionalMarkdown()).contains("Hello");
    }

    @Test
    void imageCaptureReturnsEmpty() {
        assertThat(platform.imageCapture().extractImages("<html></html>", "https://example.com").images()).isEmpty();
    }

    @Test
    void enrichMarkdownPassesThrough() {
        var result = platform.imageCapture().extractImages("<html></html>", "https://example.com");
        assertThat(platform.imageCapture().enrichMarkdown("# Title", result)).isEqualTo("# Title");
    }

    @Test
    void documentParsingSupportsAllFormats() {
        assertThat(platform.documentParsing().supportsFormat("application/pdf")).isTrue();
        assertThat(platform.documentParsing().supportsFormat("image/png")).isTrue();
    }

    @Test
    void documentParsingReturnsContent() {
        String result = platform.documentParsing().parse("Hello".getBytes(), "text/plain");
        assertThat(result).isEqualTo("Hello");
    }

    @Test
    void interventionRequestAndResolve() {
        String id = platform.interventionManagement().request("https://paywall.com", "paywall");
        assertThat(platform.interventionManagement().pending()).hasSize(1);

        platform.interventionManagement().resolve(id, "<html>Resolved</html>");
        assertThat(platform.interventionManagement().pending()).isEmpty();

        FetchResult result = platform.fetch().fetch("https://paywall.com");
        assertThat(result.statusCode()).isEqualTo(200);
        assertThat(result.html()).contains("Resolved");
    }

    @Test
    void sessionTransferStoresCookies() {
        platform.sessionTransfer().transferSession(
            List.of(BrowserCookie.of("sid", "abc", "example.com")));
        assertThat(platform.sessionTransfer().hasActiveSession()).isTrue();
    }

    @Test
    void supportsMediaCapture() {
        assertThat(platform.supports(WebPlatform.MediaCapture.class)).isTrue();
    }

    @Test
    void mediaCaptureDiscoverReturnsEmpty() {
        assertThat(platform.mediaCapture().discoverMedia("<html></html>", "https://example.com")).isEmpty();
    }

    @Test
    void mediaCaptureDownloadsRegisteredContent() throws java.io.IOException {
        backend.registerUrl("https://cdn.example.com/video.mp4", "fake-video-bytes");
        var ref = new io.casehub.connectors.web.model.MediaReference(
                "https://cdn.example.com/video.mp4",
                io.casehub.connectors.web.model.MediaType.DIRECT,
                "video/mp4",
                io.casehub.connectors.web.model.SourceElement.VIDEO,
                null, null);

        try (var resource = platform.mediaCapture().downloadMedia(ref, null)) {
            assertThat(resource.mimeType()).isEqualTo("video/mp4");
            assertThat(new String(resource.toBytes())).isEqualTo("fake-video-bytes");
        }
    }

    @Test
    void mediaCaptureThrowsOnMissingUrl() {
        var ref = new io.casehub.connectors.web.model.MediaReference(
                "https://cdn.example.com/missing.mp4",
                io.casehub.connectors.web.model.MediaType.DIRECT,
                "video/mp4",
                io.casehub.connectors.web.model.SourceElement.VIDEO,
                null, null);

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> platform.mediaCapture().downloadMedia(ref, null))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void mediaCaptureExtractAudioReturnsEmptyWav() throws Exception {
        try (var video = io.casehub.platform.api.content.ContentResource.of(new byte[0], "video/mp4");
             var audio = platform.mediaCapture().extractAudio(video)) {
            assertThat(audio.mimeType()).isEqualTo("audio/wav");
        }
    }

    @Test
    void mediaCaptureEnrichWithTranscriptReturnsUnchanged() {
        var transcript = new io.casehub.connectors.web.model.TranscriptData(List.of(
                new io.casehub.connectors.web.model.TranscriptData.Line("A", 0, 1000, "hi")));
        assertThat(platform.mediaCapture().enrichWithTranscript("# Page", transcript))
                .isEqualTo("# Page");
    }


    @Test
    void sessionTransferClearsSession() {
        platform.sessionTransfer().transferSession(
            List.of(BrowserCookie.of("sid", "abc", "example.com")));
        platform.sessionTransfer().clearSession();
        assertThat(platform.sessionTransfer().hasActiveSession()).isFalse();
    }
}
