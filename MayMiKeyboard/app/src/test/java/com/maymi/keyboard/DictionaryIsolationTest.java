package com.maymi.keyboard;

import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.*;

public class DictionaryIsolationTest {
    private final DictionarySuggestionRouter.Sources sources = new DictionarySuggestionRouter.Sources() {
        public List<String> myanmarWords(String q) {
            return q.startsWith("နမော") ? Arrays.asList("နမောနေ့စဉ်") : Collections.emptyList();
        }
        public List<String> myanmarSpellcheck(String q) { return Collections.emptyList(); }
        public List<String> englishWords(String q) {
            return q.startsWith("hel") ? Arrays.asList("hello") : Collections.emptyList();
        }
        public List<String> paliWordsAndPhrases(String q) {
            return q.startsWith("နမော") ? Arrays.asList("နမော တဿ ဘဂဝတော", "နမော") : Collections.emptyList();
        }
    };

    @Test public void englishSuggestionsDoNotLeakMyanmarOrPali() {
        List<String> result = DictionarySuggestionRouter.query(LanguageMode.ENGLISH, "hel", sources, 3);
        assertEquals(Arrays.asList("hello"), result);
        assertFalse(result.contains("မင်္ဂလာပါ"));
    }

    @Test public void paliSuggestionsDoNotLeakGeneralMyanmarWords() {
        List<String> result = DictionarySuggestionRouter.query(LanguageMode.PALI, "နမော", sources, 3);
        assertEquals("နမော တဿ ဘဂဝတော", result.get(0));
        assertFalse(result.contains("နမောနေ့စဉ်"));
    }

    @Test public void myanmarSuggestionsDoNotLeakPaliPhrases() {
        List<String> result = DictionarySuggestionRouter.query(LanguageMode.MYANMAR, "နမော", sources, 3);
        assertTrue(result.contains("နမောနေ့စဉ်"));
        assertFalse(result.contains("နမော တဿ ဘဂဝတော"));
    }
}
