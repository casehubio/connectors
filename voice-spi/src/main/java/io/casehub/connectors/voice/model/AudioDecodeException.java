package io.casehub.connectors.voice.model;

public class AudioDecodeException extends RuntimeException {

    public AudioDecodeException(String message) {
        super(message);
    }

    public AudioDecodeException(String message, Throwable cause) {
        super(message, cause);
    }
}
