package com.maymi.keyboard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DictionaryPersonalEntryValidationTest {
    @Test public void normalizesEnglishCaseAndSpacing() {
        assertEquals("maymi keyboard",
                DictionaryDatabaseHelper.normalizePersonalEntry("  MayMi   Keyboard  ", true));
    }

    @Test public void acceptsMyanmarWordsAndTwoWordPhrases() {
        assertTrue(DictionaryDatabaseHelper.isValidPersonalEntry("ပြင်ဦးလွင်", false));
        assertTrue(DictionaryDatabaseHelper.isValidPersonalEntry("မေမီ ကီးဘုတ်", false));
    }

    @Test public void acceptsEnglishWordsAndSentencesOfUnlimitedLength() {
        assertTrue(DictionaryDatabaseHelper.isValidPersonalEntry("MayMi", true));
        assertTrue(DictionaryDatabaseHelper.isValidPersonalEntry("MayMi Keyboard", true));
        assertTrue(DictionaryDatabaseHelper.isValidPersonalEntry(
                "this is a much longer personal dictionary sentence with many words", true));
    }

    @Test public void rejectsNumbersOtpCodesAndInvalidLanguageContent() {
        assertFalse(DictionaryDatabaseHelper.isValidPersonalEntry("482913", true));
        assertFalse(DictionaryDatabaseHelper.isValidPersonalEntry("482913", false));
        assertFalse(DictionaryDatabaseHelper.isValidPersonalEntry("a", true));
        assertFalse(DictionaryDatabaseHelper.isValidPersonalEntry("MayMi", false));
        assertFalse(DictionaryDatabaseHelper.isValidPersonalEntry("one two three", false));
    }

    @Test public void acceptsLongMyanmarAndEnglishEntriesWithoutLengthCap() {
        String english="abcdefghijklmnopqrstuvwxyz abcdefghijklmnopqrstuvwxyz";
        String myanmar="မင်္ဂလာပါ ".repeat(8);
        assertTrue(DictionaryDatabaseHelper.isValidPersonalEntry(english,true));
        assertTrue(DictionaryDatabaseHelper.isValidPersonalEntry(myanmar,false));
    }
}
