package com.maymi.keyboard;

import org.junit.Test;
import static org.junit.Assert.*;

public class MyanmarComposingBufferTest {
    @Test public void reordersThawethoForEveryMyanmarBaseRangeCharacter() {
        for (int cp = 0x1000; cp <= 0x102A; cp++) assertBaseSequence((char) cp);
        assertBaseSequence('\u103F');
    }

    private void assertBaseSequence(char base) {
        StringBuilder composing = new StringBuilder();
        boolean pending = MyanmarComposingBuffer.append(composing, "\u1031", false);
        assertTrue(pending);
        pending = MyanmarComposingBuffer.append(composing, String.valueOf(base), pending);
        assertFalse(pending);
        MyanmarComposingBuffer.append(composing, "\u102C\u1004\u103A", pending);
        assertEquals(new StringBuilder().append(base).append("\u1031\u102C\u1004\u103A").toString(),
                composing.toString());
    }

    @Test public void eAfterAnAlreadyTypedConsonantMovesAfterTheNextConsonant() {
        StringBuilder composing = new StringBuilder();
        boolean pending = MyanmarComposingBuffer.append(composing, "မ", false);
        pending = MyanmarComposingBuffer.append(composing, "\u1031", pending);
        assertTrue(pending);
        pending = MyanmarComposingBuffer.append(composing, "တ", pending);
        assertFalse(pending);
        assertEquals("မတေ", composing.toString());
    }

    @Test public void eMovesAfterTheThirdConsonantInTwoConsonantSequences() {
        assertEquals("မနမေ", compose("မန\u1031မ"));
        assertEquals("သမရေ", compose("သမ\u1031ရ"));
    }

    private String compose(String input) {
        StringBuilder composing = new StringBuilder();
        MyanmarComposingBuffer.append(composing, input, false);
        return composing.toString();
    }

    @Test public void consecutiveThawethoSyllablesStayInLogicalOrder() {
        StringBuilder composing = new StringBuilder();
        boolean pending = false;
        pending = MyanmarComposingBuffer.append(composing, "\u1031", pending);
        pending = MyanmarComposingBuffer.append(composing, "ရ", pending);
        assertEquals("ရေ", composing.toString());
        pending = MyanmarComposingBuffer.append(composing, "\u1031", pending);
        assertTrue(pending);
        pending = MyanmarComposingBuffer.append(composing, "ရ", pending);
        assertFalse(pending);
        pending = MyanmarComposingBuffer.append(composing, "\u102C", pending);
        pending = MyanmarComposingBuffer.append(composing, "လ", pending);
        pending = MyanmarComposingBuffer.append(composing, "\u102C\u1038", pending);
        assertEquals("ရေရောလား", composing.toString());
    }

    @Test public void eAfterOpenVowelSyllableMovesAfterTheNextBase() {
        StringBuilder composing = new StringBuilder();
        boolean pending = MyanmarComposingBuffer.append(composing, "လာ", false);
        pending = MyanmarComposingBuffer.append(composing, "\u1031", pending);
        assertTrue(pending);
        pending = MyanmarComposingBuffer.append(composing, "မ", pending);
        assertFalse(pending);
        assertEquals("လာမေ", composing.toString());
    }

    @Test public void reordersEAfterMedialsAndStackedConsonants() {
        StringBuilder composing = new StringBuilder();
        boolean pending = MyanmarComposingBuffer.append(composing, "\u1031", false);
        pending = MyanmarComposingBuffer.append(composing, "ပ", pending);
        pending = MyanmarComposingBuffer.append(composing, "\u103C", pending);
        pending = MyanmarComposingBuffer.append(composing, "ာင်း", pending);
        assertEquals("ပြောင်း", composing.toString());

        composing.setLength(0);
        pending = MyanmarComposingBuffer.append(composing, "\u1031", false);
        pending = MyanmarComposingBuffer.append(composing, "က", pending);
        pending = MyanmarComposingBuffer.append(composing, "\u103B", pending);
        pending = MyanmarComposingBuffer.append(composing, "ာင်း", pending);
        assertEquals("ကျောင်း", composing.toString());
    }

    @Test public void nonBaseCharacterCancelsPendingEReordering() {
        StringBuilder composing = new StringBuilder();
        boolean pending = MyanmarComposingBuffer.append(composing, "\u1031", false);
        pending = MyanmarComposingBuffer.append(composing, " ", pending);
        assertFalse(pending);
        pending = MyanmarComposingBuffer.append(composing, "မ", pending);
        assertEquals("ေ မ", composing.toString());
    }

    @Test public void backspaceAfterEAllowsNextBaseToBeReordered() {
        StringBuilder composing = new StringBuilder();
        boolean pending = MyanmarComposingBuffer.append(composing, "\u1031", false);
        MyanmarComposingBuffer.backspace(composing);
        pending = composing.toString().endsWith("\u1031");
        pending = MyanmarComposingBuffer.append(composing, "\u1031", pending);
        pending = MyanmarComposingBuffer.append(composing, "မ", pending);
        assertEquals("မေ", composing.toString());
    }

    @Test public void composingBufferDoesNotDuplicateCharacters() {
        StringBuilder composing = new StringBuilder();
        boolean pending = false;
        pending = MyanmarComposingBuffer.append(composing, "မ", pending);
        pending = MyanmarComposingBuffer.append(composing, "စ", pending);
        pending = MyanmarComposingBuffer.append(composing, "မ", pending);
        pending = MyanmarComposingBuffer.append(composing, "\u103A", pending);
        MyanmarComposingBuffer.append(composing, "\u1038", pending);
        assertEquals("မစမ်း", composing.toString());
    }

    @Test public void canonicalOrderingMovesUBeforeAnusvaraAndVisarga() {
        assertEquals("\u101E\u102F\u1036\u1038", compose("\u101E\u1036\u102F\u1038"));
    }

    @Test public void canonicalOrderingMovesIBeforeU() {
        assertEquals("\u1000\u102D\u102F", compose("\u1000\u102F\u102D"));
    }

    @Test public void zawgyiVisualOrderRaEBaseVowelThenCodaBecomesCanonicalUnicode() {
        assertEquals("ပြောင်း", compose("\u103C\u1031ပာင်း"));
    }

    @Test public void zawgyiVisualOrderEBaseRaThenVowelAndCodaBecomesCanonicalUnicode() {
        assertEquals("ပြောင်း", compose("\u1031ပြာင်း"));
    }

    @Test public void anusvaraTypedBeforeUAndVisargaIsReordered() {
        assertEquals("\\u101E\\u102F\\u1036\\u1038", compose("\\u101E\\u1036\\u102F\\u1038"));
    }

    @Test public void upperVowelIIsPlacedBeforeLowerVowelU() {
        assertEquals("\\u1000\\u102D\\u102F", compose("\\u1000\\u102F\\u102D"));
    }

    @Test public void kinziSequenceAndFollowingEBaseAreKeptInSyllableOrder() {
        assertEquals("\\u101E\\u1004\\u103A\\u1039\\u1000\\u1031\\u1010", compose("\\u101E\\u1004\\u103A\\u1039\\u1031\\u1000\\u1010"));
    }

    @Test public void preposedEAfterPreviousSyllableAttachesToNextBase() {
        assertEquals("မနမေ", compose("မနေမ"));
    }

    @Test public void eHaWaTypedInVisualOrderBecomesWaHaE() {
        assertEquals("ရွှေ", compose("\u1031ရှွ"));
    }

    @Test public void recognizesIndependentVowelsAndAllBaseRangeCharacters() {
        assertTrue(MyanmarComposingBuffer.isMyanmarBaseChar('\u1023'));
        assertTrue(MyanmarComposingBuffer.isMyanmarBaseChar('\u102A'));
        assertTrue(MyanmarComposingBuffer.isMyanmarBaseChar('\u103F'));
        assertFalse(MyanmarComposingBuffer.isMyanmarBaseChar('\u1031'));
    }
}
