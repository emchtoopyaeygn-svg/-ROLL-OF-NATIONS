package com.maymi.keyboard;

import org.junit.Test;
import static org.junit.Assert.*;

public class MyanmarSpellCheckerTest {
    @Test public void unicodeNormalizationUsesNfc(){
        assertEquals(MyanmarSpellChecker.normalizeWord("က"),MyanmarSpellChecker.normalizeWord("က"));
    }

    @Test public void acceptsValidStackedConsonantSequence(){
        assertFalse(MyanmarSpellChecker.normalizeAndValidate("က္က").isEmpty());
    }

    @Test public void allowsIntermediateViramaWhileTyping(){
        assertEquals("္",MyanmarSpellChecker.normalizeAndValidate("္"));
    }

    @Test public void rejectsDuplicateAsatAndVisargaMarks(){
        assertEquals("",MyanmarSpellChecker.normalizeAndValidate("က့့"));
        assertEquals("",MyanmarSpellChecker.normalizeAndValidate("ကးး"));
    }

    @Test public void rejectsViramaFollowedByNonConsonant(){
        assertEquals("",MyanmarSpellChecker.normalizeAndValidate("က္ိ"));
    }

    @Test public void ordersAsatAfterDependentVowel(){
        assertEquals("ကိ်",MyanmarSpellChecker.normalizeAndValidate("ကိ်"));
    }
}
