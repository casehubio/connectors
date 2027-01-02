package io.casehub.connectors.web.model;

import java.util.Objects;

public record MediaReference(String url, MediaType mediaType, String mimeType,
                             SourceElement sourceElement, String platform,
                             String title) {

    public MediaReference {
        Objects.requireNonNull(url, "url");
        Objects.requireNonNull(mediaType, "mediaType");
        Objects.requireNonNull(sourceElement, "sourceElement");
    }
}
