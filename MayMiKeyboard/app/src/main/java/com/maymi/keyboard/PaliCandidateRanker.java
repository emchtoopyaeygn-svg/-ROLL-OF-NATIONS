package com.maymi.keyboard;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Scores handwriting candidates against curated Pali terms and an optional offline lexicon. */
final class PaliCandidateRanker {
    private static final Set<String> STARTER_TERMS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "ဗုဒ္ဓံ", "သရဏံ", "ဂစ္ဆာမိ", "ဓမ္မံ", "သံဃံ",
                    "နမော", "တဿ", "ဘဂဝတော", "အရဟတော", "သမ္မာသမ္ဗုဒ္ဓဿ")));

    private PaliCandidateRanker() {}

    /**
     * The optional lexicon must be sorted and normalized with
     * normalizeMyanmarLookupKey(). Starter terms remain available when no
     * external lexicon asset is installed; they are ranking hints, not a
     * complete Pali dictionary or spelling authority.
     */
    static int score(String candidate, List<String> sortedLexicon, boolean loaded) {
        if (candidate == null || candidate.trim().isEmpty()) return 0;

        String[] words = candidate.trim().split("[\\s၊။,;:!?]+");
        int score = 0;
        for (String rawWord : words) {
            String word = OfflineDictionaryDb.normalizeMyanmarLookupKey(rawWord);
            if (word.isEmpty()) continue;
            boolean known = STARTER_TERMS.contains(word);
            if (!known && loaded && sortedLexicon != null && !sortedLexicon.isEmpty()) {
                synchronized (sortedLexicon) {
                    known = Collections.binarySearch(sortedLexicon, word) >= 0;
                }
            }
            if (known) score++;
        }
        return score;
    }
}
