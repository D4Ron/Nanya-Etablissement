package com.nanya.platform.nece;

import java.util.Optional;

/** Automatic pronunciation scoring (a speech service). None by default: a tutor scores instead. */
public interface PronunciationScorer {

    record Score(double percent, String feedback) {
    }

    Optional<Score> score(byte[] audio, String contentType, String languageCode, String expectedText);
}
