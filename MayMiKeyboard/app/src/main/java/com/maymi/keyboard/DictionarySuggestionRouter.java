package com.maymi.keyboard;

import java.util.ArrayList;
import java.util.List;

/** Strictly isolates suggestion sources by active input language. */
public final class DictionarySuggestionRouter {
    private DictionarySuggestionRouter() {}

    public interface Sources {
        List<String> myanmarWords(String prefix);
        List<String> myanmarSpellcheck(String prefix);
        List<String> englishWords(String prefix);
        List<String> myanglishDictionary(String prefix);
        List<String> myanglishPhonetic(String prefix);
        List<String> paliWordsAndPhrases(String prefix);
    }

    public static List<String> query(LanguageMode mode, String prefix, Sources sources, int limit) {
        List<String> out = new ArrayList<>();
        if (mode == null || sources == null || prefix == null || prefix.isEmpty() || limit < 1) return out;
        switch (mode) {
            case MYANMAR:
                append(out, sources.myanmarWords(prefix), limit);
                append(out, sources.myanmarSpellcheck(prefix), limit);
                break;
            case ENGLISH:
                append(out, sources.englishWords(prefix), limit);
                break;
            case MYANGLISH:
                append(out, sources.myanglishDictionary(prefix), limit);
                append(out, sources.myanglishPhonetic(prefix), limit);
                break;
            case PALI:
                append(out, sources.paliWordsAndPhrases(prefix), limit);
                break;
        }
        return out;
    }

    private static void append(List<String> target, List<String> values, int limit) {
        if (values == null) return;
        for (String value : values) {
            if (value != null && !value.isEmpty() && !target.contains(value)) target.add(value);
            if (target.size() >= limit) return;
        }
    }
}
