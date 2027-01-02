package io.casehub.connectors.web.spi;

import io.casehub.connectors.intervention.InterventionRequest;
import io.casehub.connectors.web.model.BinaryFetchResult;
import io.casehub.connectors.web.model.BrowserCookie;
import io.casehub.connectors.web.model.FetchOptions;
import io.casehub.connectors.web.model.FetchResult;
import io.casehub.connectors.web.model.ImageProcessingResult;
import io.casehub.connectors.web.model.MediaReference;
import io.casehub.connectors.web.model.ParseResult;
import io.casehub.connectors.web.model.TranscriptData;
import io.casehub.platform.api.content.ContentResource;
import io.quarkus.arc.DefaultBean;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;

@DefaultBean
@ApplicationScoped
public class NoOpWebPlatform implements WebPlatform {

    static final String NOT_CONFIGURED = "No web provider configured";

    @Override
    public String id() {
        return "none";
    }

    @Override
    public boolean supports(Class<?> capability) {
        return false;
    }

    @Override
    public Fetch fetch() {
        return NoOpFetch.INSTANCE;
    }

    @Override
    public Parse parse() {
        return NoOpParse.INSTANCE;
    }

    @Override
    public ImageCapture imageCapture() {
        return NoOpImageCapture.INSTANCE;
    }

    @Override
    public MediaCapture mediaCapture() {
        return NoOpMediaCapture.INSTANCE;
    }

    @Override
    public DocumentParsing documentParsing() {
        return NoOpDocumentParsing.INSTANCE;
    }

    @Override
    public InterventionManagement interventionManagement() {
        return NoOpInterventionManagement.INSTANCE;
    }

    @Override
    public SessionTransfer sessionTransfer() {
        return NoOpSessionTransfer.INSTANCE;
    }

    enum NoOpFetch implements Fetch {
        INSTANCE;

        @Override
        public FetchResult fetch(String url) {
            throw new UnsupportedOperationException(NOT_CONFIGURED);
        }

        @Override
        public FetchResult fetch(String url, FetchOptions options) {
            throw new UnsupportedOperationException(NOT_CONFIGURED);
        }

        @Override
        public BinaryFetchResult fetchBinary(String url, FetchOptions options) {
            throw new UnsupportedOperationException(NOT_CONFIGURED);
        }
    }

    enum NoOpParse implements Parse {
        INSTANCE;

        @Override
        public ParseResult parseHtml(String html, String sourceUrl) {
            throw new UnsupportedOperationException(NOT_CONFIGURED);
        }
    }

    enum NoOpImageCapture implements ImageCapture {
        INSTANCE;

        @Override
        public ImageProcessingResult extractImages(String html, String sourceUrl) {
            throw new UnsupportedOperationException(NOT_CONFIGURED);
        }

        @Override
        public String enrichMarkdown(String markdown, ImageProcessingResult result) {
            throw new UnsupportedOperationException(NOT_CONFIGURED);
        }
    }

    enum NoOpMediaCapture implements MediaCapture {
        INSTANCE;

        @Override
        public java.util.List<MediaReference> discoverMedia(String html, String sourceUrl) {
            throw new UnsupportedOperationException(NOT_CONFIGURED);
        }

        @Override
        public ContentResource downloadMedia(MediaReference ref, FetchOptions options) {
            throw new UnsupportedOperationException(NOT_CONFIGURED);
        }

        @Override
        public ContentResource extractAudio(ContentResource video) {
            throw new UnsupportedOperationException(NOT_CONFIGURED);
        }

        @Override
        public String enrichWithTranscript(String markdown, TranscriptData transcript) {
            throw new UnsupportedOperationException(NOT_CONFIGURED);
        }
    }

    enum NoOpDocumentParsing implements DocumentParsing {
        INSTANCE;

        @Override
        public String parse(byte[] content, String mimeType) {
            throw new UnsupportedOperationException(NOT_CONFIGURED);
        }

        @Override
        public boolean supportsFormat(String mimeType) {
            return false;
        }
    }

    enum NoOpInterventionManagement implements InterventionManagement {
        INSTANCE;

        @Override
        public String request(String url, String reason) {
            throw new UnsupportedOperationException(NOT_CONFIGURED);
        }

        @Override
        public List<InterventionRequest> pending() {
            return List.of();
        }

        @Override
        public void resolve(String requestId, String html) {
            throw new UnsupportedOperationException(NOT_CONFIGURED);
        }
    }

    enum NoOpSessionTransfer implements SessionTransfer {
        INSTANCE;

        @Override
        public void transferSession(List<BrowserCookie> cookies) {
            throw new UnsupportedOperationException(NOT_CONFIGURED);
        }

        @Override
        public void clearSession() {
            throw new UnsupportedOperationException(NOT_CONFIGURED);
        }

        @Override
        public boolean hasActiveSession() {
            return false;
        }
    }
}
