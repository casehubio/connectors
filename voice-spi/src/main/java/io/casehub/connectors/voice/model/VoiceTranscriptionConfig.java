package io.casehub.connectors.voice.model;

public record VoiceTranscriptionConfig(
        String language,
        String modelSize,
        String vocabularyHint,
        boolean timestamps,
        DiarizationConfig diarization) {

    public record DiarizationConfig(int numSpeakersHint, float clusterThreshold) {
        public static DiarizationConfig withSpeakers(int numSpeakers) {
            return new DiarizationConfig(numSpeakers, 0.5f);
        }
    }

    public static VoiceTranscriptionConfig defaults() {
        return new VoiceTranscriptionConfig(null, null, null, false, null);
    }

    public VoiceTranscriptionConfig withLanguage(String language) {
        return new VoiceTranscriptionConfig(language, modelSize, vocabularyHint, timestamps, diarization);
    }

    public VoiceTranscriptionConfig withModelSize(String modelSize) {
        return new VoiceTranscriptionConfig(language, modelSize, vocabularyHint, timestamps, diarization);
    }

    public VoiceTranscriptionConfig withVocabularyHint(String hint) {
        return new VoiceTranscriptionConfig(language, modelSize, hint, timestamps, diarization);
    }

    public VoiceTranscriptionConfig withTimestamps() {
        return new VoiceTranscriptionConfig(language, modelSize, vocabularyHint, true, diarization);
    }

    public VoiceTranscriptionConfig withDiarization(DiarizationConfig config) {
        return new VoiceTranscriptionConfig(language, modelSize, vocabularyHint, true, config);
    }

    public VoiceTranscriptionConfig withDiarization(int numSpeakers) {
        return withDiarization(DiarizationConfig.withSpeakers(numSpeakers));
    }

    public TranscriptionOptions toTranscriptionOptions() {
        return new TranscriptionOptions(null, language, modelSize, vocabularyHint,
                timestamps || diarization != null);
    }

    public DiarizationOptions toDiarizationOptions() {
        if (diarization == null) {
            return new DiarizationOptions(0, 0.5f);
        }
        return new DiarizationOptions(diarization.numSpeakersHint(), diarization.clusterThreshold());
    }
}
