package com.maymi.keyboard;

import java.util.ArrayList;
import java.util.List;

/** Builds a short, stable candidate row from dictionary and local fallbacks. */
final class MyanmarSuggestionMerger {
    private MyanmarSuggestionMerger() {}

    static List<String> merge(String prefix, List<String> dictionaryWords,
                              List<String> fallbackWords, int limit) {
        List<String> merged = new ArrayList<>();
        List<String> lookupKeys = new ArrayList<>();
        if (limit < 1) return merged;

        String normalizedPrefix = OfflineDictionaryDb.normalizeMyanmarLookupKey(prefix);
        addCandidates(dictionaryWords, normalizedPrefix, true, merged, lookupKeys, limit);
        if (merged.size() < limit) {
            addCandidates(fallbackWords, normalizedPrefix, false, merged, lookupKeys, limit);
        }
        return merged;
    }

    private static void addCandidates(List<String> words, String normalizedPrefix,
                                      boolean excludeExactPrefix, List<String> merged,
                                      List<String> lookupKeys, int limit) {
        if (words == null) return;
        for (String word : words) {
            if (word == null || word.isEmpty()) continue;
            String key = OfflineDictionaryDb.normalizeMyanmarLookupKey(word);
            if (key.isEmpty() || (excludeExactPrefix && key.equals(normalizedPrefix))
                    || lookupKeys.contains(key)) continue;
            lookupKeys.add(key);
            merged.add(word);
            if (merged.size() >= limit) return;
        }
    }
}
