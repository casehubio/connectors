package io.casehub.connectors.web.spi;

import io.casehub.connectors.PlatformExtensible;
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
import io.casehub.platform.simulation.SimulationEligible;

import java.util.List;

@SimulationEligible(name = "web-platform",
    capabilities = {"fetch", "parse", "imageCapture", "mediaCapture",
        "documentParsing", "interventionManagement", "sessionTransfer"})
public interface WebPlatform extends PlatformExtensible {

    String id();

    boolean supports(Class<?> capability);

    Fetch fetch();

    Parse parse();

    ImageCapture imageCapture();

    MediaCapture mediaCapture();

    DocumentParsing documentParsing();

    InterventionManagement interventionManagement();

    SessionTransfer sessionTransfer();

    interface Fetch {

        FetchResult fetch(String url);

        FetchResult fetch(String url, FetchOptions options);

        default BinaryFetchResult fetchBinary(String url) {
            return fetchBinary(url, null);
        }

        BinaryFetchResult fetchBinary(String url, FetchOptions options);
    }

    interface Parse {

        ParseResult parseHtml(String html, String sourceUrl);
    }

    interface ImageCapture {

        ImageProcessingResult extractImages(String html, String sourceUrl);

        String enrichMarkdown(String markdown, ImageProcessingResult result);
    }

    interface MediaCapture {

        List<MediaReference> discoverMedia(String html, String sourceUrl);

        default ContentResource downloadMedia(MediaReference ref) {
            return downloadMedia(ref, null);
        }

        ContentResource downloadMedia(MediaReference ref, FetchOptions options);

        ContentResource extractAudio(ContentResource video);

        String enrichWithTranscript(String markdown, TranscriptData transcript);
    }

    interface DocumentParsing {

        String parse(byte[] content, String mimeType);

        boolean supportsFormat(String mimeType);
    }

    interface InterventionManagement {

        String request(String url, String reason);

        List<InterventionRequest> pending();

        void resolve(String requestId, String html);
    }

    interface SessionTransfer {

        void transferSession(List<BrowserCookie> cookies);

        void clearSession();

        boolean hasActiveSession();
    }
}
