package io.casehub.connectors.voice.model;

public record TranscriptionOptions(
        String audioFormat,
        String languageHint,
        String modelSize,
        String vocabularyHint,
        boolean timestamps) {

    public TranscriptionOptions(String audioFormat, String languageHint, String modelSize,
                                String vocabularyHint) {
        this(audioFormat, languageHint, modelSize, vocabularyHint, false);
    }

    public TranscriptionOptions(String audioFormat, String languageHint, String modelSize) {
        this(audioFormat, languageHint, modelSize, null, false);
    }

    public static TranscriptionOptions defaults() {
        return new TranscriptionOptions(null, null, null, null, false);
    }

    public TranscriptionOptions withLanguageHint(String hint) {
        return new TranscriptionOptions(audioFormat, hint, modelSize, vocabularyHint, timestamps);
    }

    public TranscriptionOptions withModelSize(String size) {
        return new TranscriptionOptions(audioFormat, languageHint, size, vocabularyHint, timestamps);
    }

    public TranscriptionOptions withVocabularyHint(String hint) {
        return new TranscriptionOptions(audioFormat, languageHint, modelSize, hint, timestamps);
    }

    public TranscriptionOptions withTimestamps(boolean enabled) {
        return new TranscriptionOptions(audioFormat, languageHint, modelSize, vocabularyHint, enabled);
    }
}
