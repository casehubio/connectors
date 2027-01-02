package io.casehub.connectors.web.model;

import java.util.List;
import java.util.Map;

public record BinaryFetchResult(byte[] body, int statusCode, String contentType,
                                Map<String, List<String>> headers) {
}
