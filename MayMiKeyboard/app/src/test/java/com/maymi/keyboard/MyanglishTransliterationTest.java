package com.maymi.keyboard;

import org.junit.Test;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;

public class MyanglishTransliterationTest {

    @Test
    public void dictionaryLookupIgnoresCaseAndSpaces() {
        Map<String, String> dictionary = new HashMap<>();
        dictionary.put("mingalarpar", "မင်္ဂလာပါ");

        assertEquals("မင်္ဂလာပါ",
                MyanglishDictionary.exactFromEntries(dictionary, "MingalarPar"));
        assertEquals("မင်္ဂလာပါ",
                MyanglishDictionary.exactFromEntries(dictionary, "mingalar par"));
    }

    @Test
    public void fallbackConvertsRepeatedKoSyllables() {
        assertEquals("ကိုကို", MyanglishDictionary.transliterate("ko ko"));
    }

    @Test
    public void fallbackConvertsPyinOoLwinSyllables() {
        assertEquals("ပြင်ဦးလွင်",
                MyanglishDictionary.transliterate("pyin oo lwin"));
    }
}
