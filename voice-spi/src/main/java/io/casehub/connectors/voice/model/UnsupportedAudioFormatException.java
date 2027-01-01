package io.casehub.connectors.voice.model;

import java.util.HexFormat;

public class UnsupportedAudioFormatException extends IllegalArgumentException {

    private final byte[] headerBytes;

    public UnsupportedAudioFormatException(byte[] headerBytes) {
        super("Unsupported audio format. Header bytes: "
                + HexFormat.of().withUpperCase().formatHex(headerBytes, 0, Math.min(headerBytes.length, 12)));
        this.headerBytes = headerBytes.clone();
    }

    public byte[] headerBytes() {
        return headerBytes.clone();
    }
}
