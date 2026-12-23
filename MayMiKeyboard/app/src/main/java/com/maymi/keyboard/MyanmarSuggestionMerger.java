package com.maymi.keyboard;

import java.util.ArrayList;
import java.util.List;

/** Builds a short, stable candidate row from dictionary and local fallbacks. */
final class MyanmarSuggestionMerger {
    private MyanmarSuggestionMerger() {}

    static List<String> merge(String prefix, List<String> dictionaryWords,
                              List<String> fallbackWords, int limit) {
        return merge(prefix, dictionaryWords, fallbackWords, null, limit);
    }

    static List<String> merge(String prefix, List<String> dictionaryWords,
                              List<String> fallbackWords, List<String> excludedWords, int limit) {
        List<String> merged = new ArrayList<>();
        List<String> lookupKeys = new ArrayList<>();
        if (limit < 1) return merged;

        String normalizedPrefix = OfflineDictionaryDb.normalizeMyanmarLookupKey(prefix);
        List<String> excludedKeys = new ArrayList<>();
        if (excludedWords != null) {
            for (String excluded : excludedWords) {
                String key = OfflineDictionaryDb.normalizeMyanmarLookupKey(excluded);
                if (!key.isEmpty() && !excludedKeys.contains(key)) excludedKeys.add(key);
            }
        }
        addCandidates(dictionaryWords, normalizedPrefix, true, excludedKeys, merged, lookupKeys, limit);
        if (merged.size() < limit) {
            addCandidates(fallbackWords, normalizedPrefix, false, excludedKeys, merged, lookupKeys, limit);
        }
        return merged;
    }

    private static void addCandidates(List<String> words, String normalizedPrefix,
                                      boolean excludeExactPrefix, List<String> excludedKeys,
                                      List<String> merged, List<String> lookupKeys, int limit) {
        if (words == null) return;
        for (String word : words) {
            if (word == null || word.isEmpty()) continue;
            String key = OfflineDictionaryDb.normalizeMyanmarLookupKey(word);
            if (key.isEmpty() || excludedKeys.contains(key)
                    || (excludeExactPrefix && key.equals(normalizedPrefix))
                    || lookupKeys.contains(key)) continue;
            lookupKeys.add(key);
            merged.add(word);
            if (merged.size() >= limit) return;
        }
    }
}
