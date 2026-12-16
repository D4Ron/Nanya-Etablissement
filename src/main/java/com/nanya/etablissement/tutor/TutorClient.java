package com.nanya.etablissement.tutor;

import java.util.List;

/** The AI behind the tutor. One implementation per provider; a polite fallback when none is configured. */
public interface TutorClient {

    record Turn(boolean fromLearner, String text) {
    }

    boolean available();

    String reply(String systemPrompt, List<Turn> conversation);
}
