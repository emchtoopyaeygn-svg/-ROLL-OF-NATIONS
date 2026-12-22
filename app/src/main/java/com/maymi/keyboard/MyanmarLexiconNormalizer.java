package com.maymi.keyboard;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.TreeSet;

/** Canonicalizes supplemental Myanmar word lists before prefix lookup. */
final class MyanmarLexiconNormalizer {
    private MyanmarLexiconNormalizer() {}

    /**
     * Returns unique, sorted Myanmar lookup keys. This is data cleanup only;
     * it does not infer spellings or claim official dictionary authority.
     */
    static List<String> normalizeAndSort(Collection<String> words) {
        TreeSet<String> normalizedWords = new TreeSet<>();
        if (words != null) {
            for (String word : words) {
                String normalized = OfflineDictionaryDb.normalizeMyanmarLookupKey(word);
                if (!normalized.isEmpty()) {
                    normalizedWords.add(normalized);
                }
            }
        }
        return new ArrayList<>(normalizedWords);
    }
}
