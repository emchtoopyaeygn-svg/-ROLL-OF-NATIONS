package com.maymi.keyboard;

import org.junit.Test;
import static org.junit.Assert.*;

public class OfflineDictionaryKeyTest {
    @Test
    public void normalizesCaseSpacesAndPunctuation() {
        assertEquals("nay kaung lar",
                OfflineDictionaryDb.normalizeKey("  NAY   KAUNG LAR! "));
    }

    @Test
    public void createsCompactLookupKey() {
        assertEquals("naykaunglar",
                OfflineDictionaryDb.compactKey("Nay Kaung Lar"));
    }

    @Test
    public void keepsMyanmarTextInCanonicalUnicodeNormalization() {
        String input = "နေကောင်းလား";
        assertEquals(input, OfflineDictionaryDb.normalizeKey(input));
    }

    @Test
    public void stripsTrailingMyanmarSentencePunctuationForLookup() {
        assertEquals("မင်္ဂလာပါ",
                OfflineDictionaryDb.normalizeMyanmarLookupKey("  မင်္ဂလာပါ။ "));
        assertEquals("နေကောင်းလား",
                OfflineDictionaryDb.normalizeMyanmarLookupKey("နေကောင်းလား၊?!"));
    }

    @Test
    public void preservesInternalMyanmarSpacingAndPunctuation() {
        assertEquals("ဗုဒ္ဓံ သရဏံ ဂစ္ဆာမိ",
                OfflineDictionaryDb.normalizeMyanmarLookupKey("ဗုဒ္ဓံ သရဏံ ဂစ္ဆာမိ"));
    }

    @Test
    public void nullMyanmarLookupProducesEmptyKey() {
        assertEquals("", OfflineDictionaryDb.normalizeMyanmarLookupKey(null));
    }

    @Test
    public void normalizesSupportedLanguageFilters() {
        assertEquals("my", OfflineDictionaryDb.normalizeLanguageCode(" MY "));
        assertEquals("pi", OfflineDictionaryDb.normalizeLanguageCode("Pi"));
        assertEquals("", OfflineDictionaryDb.normalizeLanguageCode(null));
        assertEquals("", OfflineDictionaryDb.normalizeLanguageCode("  "));
    }

    @Test
    public void mapsCandidateModesToSeparateDictionaryPartitions() {
        assertEquals("my", OfflineDictionaryDb.suggestionLanguageForMode("my"));
        assertEquals("pi", OfflineDictionaryDb.suggestionLanguageForMode("pali"));
        assertEquals("my", OfflineDictionaryDb.suggestionLanguageForMode("en-US"));
    }

    @Test
    public void rejectsUnsupportedLanguageFilters() {
        assertEquals("", OfflineDictionaryDb.normalizeLanguageCode("en"));
        assertEquals("", OfflineDictionaryDb.normalizeLanguageCode("my-MM"));
    }

    @Test
    public void escapesSqlLikeMetacharactersForLiteralPrefixSearch() {
        assertEquals("က\\%\\_\\\\", OfflineDictionaryDb.escapeLikePrefix("က%_\\"));
        assertEquals("", OfflineDictionaryDb.escapeLikePrefix(null));
    }

    @Test
    public void preservesPaliRomanDiacriticsForExactDictionaryLookup() {
        assertEquals("buddhaṃ saraṇaṃ gacchāmi",
                OfflineDictionaryDb.normalizeKey("Buddhaṃ Saraṇaṃ Gacchāmi"));
        assertEquals("saṅghaṃ saraṇaṃ gacchāmi",
                OfflineDictionaryDb.normalizeKey("Saṅghaṃ Saraṇaṃ Gacchāmi"));
        assertEquals("namo tassa bhagavato arahato sammāsambuddhassa",
                OfflineDictionaryDb.normalizeKey("Namo Tassa Bhagavato Arahato Sammāsambuddhassa"));
    }

    @Test
    public void nullInputProducesEmptyKey() {
        assertEquals("", OfflineDictionaryDb.normalizeKey(null));
        assertEquals("", OfflineDictionaryDb.compactKey(null));
    }
}
