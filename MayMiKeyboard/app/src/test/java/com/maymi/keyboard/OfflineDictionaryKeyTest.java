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
    public void nullInputProducesEmptyKey() {
        assertEquals("", OfflineDictionaryDb.normalizeKey(null));
        assertEquals("", OfflineDictionaryDb.compactKey(null));
    }
}
