package com.maymi.keyboard;

import java.util.ArrayList;
import java.util.List;

/** Builds a short, stable candidate row from dictionary and local fallbacks. */
final class MyanmarSuggestionMerger {
    private MyanmarSuggestionMerger() {}

    static List<String> merge(String prefix, List<String> dictionaryWords,
                              List<String> fallbackWords, int limit) {
        List<String> merged = new ArrayList<>();
        if (limit < 1) return merged;

        if (dictionaryWords != null) {
            for (String word : dictionaryWords) {
                if (word == null || word.isEmpty() || word.equals(prefix)
                        || merged.contains(word)) continue;
                merged.add(word);
                if (merged.size() >= limit) return merged;
            }
        }

        if (fallbackWords != null) {
            for (String word : fallbackWords) {
                if (word == null || word.isEmpty() || merged.contains(word)) continue;
                merged.add(word);
                if (merged.size() >= limit) break;
            }
        }
        return merged;
    }
}
