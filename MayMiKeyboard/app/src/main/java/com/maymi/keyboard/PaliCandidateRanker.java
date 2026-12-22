package com.maymi.keyboard;

import java.util.Collections;
import java.util.List;

/** Scores handwriting candidates by the number of recognized Pali lexicon words. */
final class PaliCandidateRanker {
    private PaliCandidateRanker() {}

    /**
     * The lexicon must be sorted and normalized with normalizeMyanmarLookupKey().
     * Synchronization is shared with the service while the background loader replaces it.
     */
    static int score(String candidate, List<String> sortedLexicon, boolean loaded) {
        if (!loaded || candidate == null || candidate.trim().isEmpty()
                || sortedLexicon == null || sortedLexicon.isEmpty()) {
            return 0;
        }

        String[] words = candidate.trim().split("[\\s၊။,;:!?]+");
        int score = 0;
        synchronized (sortedLexicon) {
            for (String rawWord : words) {
                String word = OfflineDictionaryDb.normalizeMyanmarLookupKey(rawWord);
                if (!word.isEmpty() && Collections.binarySearch(sortedLexicon, word) >= 0) {
                    score++;
                }
            }
        }
        return score;
    }
}
