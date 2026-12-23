package com.maymi.keyboard;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class EnglishSuggestionCaseTest {
    @Test public void lowerCaseInputKeepsLowerCaseSuggestion() {
        assertEquals("hello", MayMiImeService.applyEnglishSuggestionCase("hel", "hello"));
    }

    @Test public void titleCaseInputCapitalizesSuggestion() {
        assertEquals("Hello", MayMiImeService.applyEnglishSuggestionCase("Hel", "hello"));
    }

    @Test public void upperCaseInputUppercasesSuggestion() {
        assertEquals("HELLO", MayMiImeService.applyEnglishSuggestionCase("HEL", "hello"));
    }
}
