package com.maymi.keyboard;

import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.*;

public class DictionaryIsolationTest {
    private final DictionarySuggestionRouter.Sources sources = new DictionarySuggestionRouter.Sources() {
        public List<String> myanmarWords(String q) { return q.startsWith("နမော") ? Arrays.asList("နမောနေ့စဉ်") : Collections.emptyList(); }
        public List<String> myanmarSpellcheck(String q) { return Collections.emptyList(); }
        public List<String> englishWords(String q) { return q.equalsIgnoreCase("mingalar") ? Arrays.asList("mingalar") : Collections.emptyList(); }
        public List<String> myanglishDictionary(String q) { return q.equalsIgnoreCase("mingalar") ? Arrays.asList("မင်္ဂလာပါ") : Collections.emptyList(); }
        public List<String> myanglishPhonetic(String q) { return Collections.emptyList(); }
        public List<String> paliWordsAndPhrases(String q) { return q.startsWith("နမော") ? Arrays.asList("နမော တဿ ဘဂဝတော", "နမော") : Collections.emptyList(); }
    };

    @Test public void englishNeverReturnsMyanglishTransliteration() {
        List<String> result = DictionarySuggestionRouter.query(LanguageMode.ENGLISH, "mingalar", sources, 3);
        assertFalse(result.contains("မင်္ဂလာပါ"));
        assertTrue(result.isEmpty() || result.contains("mingalar"));
    }

    @Test public void myanglishReturnsItsOwnTransliteration() {
        List<String> result = DictionarySuggestionRouter.query(LanguageMode.MYANGLISH, "mingalar", sources, 3);
        assertTrue(result.contains("မင်္ဂလာပါ"));
        assertFalse(result.contains("mingalar"));
    }

    @Test public void paliPrioritizesReligiousPhraseWithoutMyanmarLeakage() {
        List<String> pali = DictionarySuggestionRouter.query(LanguageMode.PALI, "နမော", sources, 3);
        assertEquals("နမော တဿ ဘဂဝတော", pali.get(0));
        List<String> myanmar = DictionarySuggestionRouter.query(LanguageMode.MYANMAR, "နမော", sources, 3);
        assertTrue(myanmar.contains("နမောနေ့စဉ်"));
        assertFalse(myanmar.contains("နမော တဿ ဘဂဝတော"));
    }
}
