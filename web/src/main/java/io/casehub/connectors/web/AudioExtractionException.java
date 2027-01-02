package io.casehub.connectors.web;

public class AudioExtractionException extends RuntimeException {

    public AudioExtractionException(String message) {
        super(message);
    }

    public AudioExtractionException(String message, Throwable cause) {
        super(message, cause);
    }
}
