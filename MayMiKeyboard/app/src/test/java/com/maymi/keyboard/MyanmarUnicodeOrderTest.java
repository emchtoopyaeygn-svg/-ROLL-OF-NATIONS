package com.maymi.keyboard;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

public class MyanmarUnicodeOrderTest {
    @Test public void movesLowerDotBeforeVisargaWhenTypedOutOfOrder() {
        assertEquals("က့း", MyanmarUnicodeOrder.canonicalize("ကး့"));
    }

    @Test public void movesPrebaseEAfterBaseAndMedials() {
        assertEquals("ကျေ", MyanmarUnicodeOrder.canonicalize("ေကျ"));
        assertEquals("ကျေ", MyanmarSpellChecker.normalizeAndValidate("ေကျ"));
    }

    @Test public void sortsMedialsInSpecifiedOrder() {
        assertEquals("ကျြွှ", MyanmarUnicodeOrder.canonicalize("ကှွြျ"));
    }

    @Test public void sortsVowelsAndTrailingSignsInSpecifiedOrder() {
        String input = "ကဲါူိေံ့်း";
        String expected = "ကေိူါဲံ့်း";
        assertEquals(expected, MyanmarUnicodeOrder.canonicalize(input));
    }

    @Test public void preservesKinziAndStackedConsonantsAfterTheirBase() {
        String value = "သင်္က္ခ";
        assertEquals(value, MyanmarUnicodeOrder.canonicalize(value));
        assertEquals("ကင်္က္ခှ", MyanmarUnicodeOrder.canonicalize("ကှင်္က္ခ"));
        assertEquals("ကင်္က္ခှ", MyanmarSpellChecker.normalizeAndValidate("ကှင်္က္ခ"));
    }

    @Test public void committedNormalizationAcceptsCanonicalAsatAfterVowels() {
        assertEquals("ကိ်", MyanmarSpellChecker.normalizeAndValidate("ကိ်"));
        assertFalse(MyanmarSpellChecker.normalizeAndValidate("ကိ").isEmpty());
    }
}
