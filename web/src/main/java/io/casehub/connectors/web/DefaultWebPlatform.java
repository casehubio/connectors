package io.casehub.connectors.web;

import io.casehub.connectors.intervention.InterventionQueue;
import io.casehub.connectors.web.model.BrowserCookie;
import io.casehub.connectors.web.model.BinaryFetchResult;
import io.casehub.connectors.web.model.FetchOptions;
import io.casehub.connectors.web.model.FetchResult;
import io.casehub.connectors.web.model.ImageProcessingResult;
import io.casehub.connectors.intervention.InterventionRequest;
import io.casehub.connectors.web.model.ParseResult;
import io.casehub.connectors.web.spi.DocumentParserConfig;
import io.casehub.connectors.web.spi.WebPlatform;

import java.io.ByteArrayInputStream;
import java.net.CookieManager;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DefaultWebPlatform implements WebPlatform {

    private static final Logger LOG = Logger.getLogger(DefaultWebPlatform.class.getName());
    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(30);

    private final HtmlDocumentParser htmlParser;
    private final PositionalMarkdownBuilder markdownBuilder;
    private final WebImageProcessor imageProcessor;
    private final InterventionQueue interventionQueue;
    private final List<io.casehub.connectors.web.spi.DocumentParser> documentParsers;
    private final CookieManager sessionCookieManager = new CookieManager();
    private final DefaultFetch fetchInstance;

    public DefaultWebPlatform(WebImageProcessor imageProcessor,
                               InterventionQueue interventionQueue,
                               List<io.casehub.connectors.web.spi.DocumentParser> documentParsers) {
        this.htmlParser = new HtmlDocumentParser();
        this.markdownBuilder = new PositionalMarkdownBuilder();
        this.imageProcessor = imageProcessor;
        this.interventionQueue = interventionQueue;
        this.documentParsers = documentParsers != null ? documentParsers : List.of();
        this.fetchInstance = new DefaultFetch(sessionCookieManager);
    }

    @Override
    public String id() {
        return "default";
    }

    private static final Set<Class<?>> SUPPORTED = Set.of(
        Fetch.class, Parse.class, ImageCapture.class, MediaCapture.class,
        DocumentParsing.class, InterventionManagement.class,
        SessionTransfer.class
    );

    @Override
    public boolean supports(Class<?> capability) {
        return SUPPORTED.contains(capability);
    }

    @Override
    public Fetch fetch() {
        return fetchInstance;
    }

    @Override
    public Parse parse() {
        return (html, sourceUrl) -> htmlParser.parse(
            new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)),
            sourceUrl, DocumentParserConfig.defaults());
    }

    @Override
    public ImageCapture imageCapture() {
        return new DefaultImageCapture();
    }

    @Override
    public MediaCapture mediaCapture() {
        return new DefaultMediaCapture(fetchInstance);
    }

    @Override
    public DocumentParsing documentParsing() {
        return new DefaultDocumentParsing();
    }

    @Override
    public InterventionManagement interventionManagement() {
        return new DefaultInterventionManagement();
    }

    @Override
    public SessionTransfer sessionTransfer() {
        return new DefaultSessionTransfer(sessionCookieManager);
    }

    static class DefaultFetch implements Fetch {

        private final HttpClient client;
        private final CookieManager sessionCookieManager;

        DefaultFetch(CookieManager sessionCookieManager) {
            this.sessionCookieManager = sessionCookieManager;
            this.client = HttpClient.newBuilder()
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .connectTimeout(Duration.ofSeconds(10))
                    .build();
        }

        @Override
        public FetchResult fetch(String url) {
            return fetch(url, null);
        }

        @Override
        public FetchResult fetch(String url, FetchOptions options) {
            try {
                HttpRequest request = buildRequest(url, options);
                HttpResponse<String> response = client.send(
                        request, HttpResponse.BodyHandlers.ofString());

                String contentType = response.headers()
                        .firstValue("content-type").orElse("text/html");

                return new FetchResult(response.body(), response.statusCode(),
                        contentType, response.headers().map());
            } catch (Exception e) {
                LOG.log(Level.WARNING, "Failed to fetch " + url, e);
                return new FetchResult("", 0, "text/html", Map.of());
            }
        }

        @Override
        public BinaryFetchResult fetchBinary(String url, FetchOptions options) {
            try {
                HttpRequest request = buildRequest(url, options);
                HttpResponse<byte[]> response = client.send(
                        request, HttpResponse.BodyHandlers.ofByteArray());

                String contentType = response.headers()
                        .firstValue("content-type").orElse("application/octet-stream");

                return new BinaryFetchResult(response.body(), response.statusCode(),
                        contentType, response.headers().map());
            } catch (Exception e) {
                LOG.log(Level.WARNING, "Failed to fetch binary " + url, e);
                return new BinaryFetchResult(new byte[0], 0, "application/octet-stream", Map.of());
            }
        }

        private HttpRequest buildRequest(String url, FetchOptions options) {
            URI uri = URI.create(url);

            Duration timeout = (options != null && options.timeout() != null)
                    ? options.timeout() : DEFAULT_TIMEOUT;

            var requestBuilder = HttpRequest.newBuilder()
                    .uri(uri)
                    .timeout(timeout)
                    .GET();

            String cookieHeader = buildCookieHeader(uri, options);
            if (!cookieHeader.isEmpty()) {
                requestBuilder.header("Cookie", cookieHeader);
            }

            if (options != null && options.headers() != null) {
                options.headers().forEach(requestBuilder::header);
            }

            return requestBuilder.build();
        }

        private String buildCookieHeader(URI uri, FetchOptions options) {
            var sb = new StringBuilder();

            for (HttpCookie sc : sessionCookieManager.getCookieStore().getCookies()) {
                if (!sb.isEmpty()) sb.append("; ");
                sb.append(sc.getName()).append('=').append(sc.getValue());
            }

            if (options != null && options.cookies() != null) {
                for (var entry : options.cookies().entrySet()) {
                    if (!sb.isEmpty()) sb.append("; ");
                    sb.append(entry.getKey()).append('=').append(entry.getValue());
                }
            }

            return sb.toString();
        }
    }

    class DefaultImageCapture implements ImageCapture {
        @Override
        public ImageProcessingResult extractImages(String html, String sourceUrl) {
            if (imageProcessor == null) return ImageProcessingResult.EMPTY;
            return imageProcessor.process(html, sourceUrl);
        }

        @Override
        public String enrichMarkdown(String markdown, ImageProcessingResult result) {
            if (imageProcessor == null) return markdown;
            return imageProcessor.enrichMarkdown(markdown, result);
        }
    }

    class DefaultDocumentParsing implements DocumentParsing {
        @Override
        public String parse(byte[] content, String mimeType) {
            for (var parser : documentParsers) {
                if (parser.supportedMediaTypes().contains(mimeType)) {
                    ParseResult result = parser.parse(
                        new ByteArrayInputStream(content), null, DocumentParserConfig.defaults());
                    return result.positionalMarkdown();
                }
            }
            return new String(content, StandardCharsets.UTF_8);
        }

        @Override
        public boolean supportsFormat(String mimeType) {
            return documentParsers.stream()
                .anyMatch(p -> p.supportedMediaTypes().contains(mimeType));
        }
    }

    class DefaultInterventionManagement implements InterventionManagement {
        @Override
        public String request(String url, String reason) {
            return interventionQueue.submit(url, reason, null).id();
        }

        @Override
        public List<InterventionRequest> pending() {
            return interventionQueue.pending();
        }

        @Override
        public void resolve(String requestId, String html) {
            interventionQueue.resolve(requestId);
        }
    }

    static class DefaultSessionTransfer implements SessionTransfer {

        private final CookieManager cookieManager;

        DefaultSessionTransfer(CookieManager cookieManager) {
            this.cookieManager = cookieManager;
        }

        @Override
        public void transferSession(List<BrowserCookie> cookies) {
            cookieManager.getCookieStore().removeAll();
            for (BrowserCookie bc : cookies) {
                HttpCookie httpCookie = new HttpCookie(bc.name(), bc.value());
                httpCookie.setDomain(bc.domain());
                httpCookie.setPath(bc.path());
                httpCookie.setSecure(bc.secure());
                httpCookie.setHttpOnly(bc.httpOnly());
                if (bc.expires() != null) {
                    long maxAge = Duration.between(Instant.now(), bc.expires()).getSeconds();
                    httpCookie.setMaxAge(Math.max(0, maxAge));
                }
                URI uri = URI.create("http" + (bc.secure() ? "s" : "") + "://" + bc.domain() + bc.path());
                cookieManager.getCookieStore().add(uri, httpCookie);
            }
        }

        @Override
        public void clearSession() {
            cookieManager.getCookieStore().removeAll();
        }

        @Override
        public boolean hasActiveSession() {
            return !cookieManager.getCookieStore().getCookies().isEmpty();
        }
    }
}
