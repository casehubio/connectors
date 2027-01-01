package io.casehub.connectors.voice.model;

public enum AudioFormat {

    WAV, MP3, OGG, M4A, UNKNOWN;

    public static AudioFormat detect(byte[] header) {
        if (header == null || header.length < 4) return UNKNOWN;

        if (header[0] == 'R' && header[1] == 'I' && header[2] == 'F' && header[3] == 'F'
                && header.length >= 12
                && header[8] == 'W' && header[9] == 'A' && header[10] == 'V' && header[11] == 'E') {
            return WAV;
        }

        if (header[0] == 'I' && header[1] == 'D' && header[2] == '3') return MP3;

        if (header[0] == (byte) 0xFF
                && (header[1] == (byte) 0xFB || header[1] == (byte) 0xF3 || header[1] == (byte) 0xF2)) {
            return MP3;
        }

        if (header[0] == 'O' && header[1] == 'g' && header[2] == 'g' && header[3] == 'S') return OGG;

        if (header.length >= 8
                && header[4] == 'f' && header[5] == 't' && header[6] == 'y' && header[7] == 'p') {
            return M4A;
        }

        return UNKNOWN;
    }

    public static AudioFormat fromHint(String hint) {
        if (hint == null || hint.isEmpty()) return UNKNOWN;
        return switch (hint.toLowerCase()) {
            case "wav" -> WAV;
            case "mp3" -> MP3;
            case "ogg" -> OGG;
            case "m4a" -> M4A;
            default -> UNKNOWN;
        };
    }
}
