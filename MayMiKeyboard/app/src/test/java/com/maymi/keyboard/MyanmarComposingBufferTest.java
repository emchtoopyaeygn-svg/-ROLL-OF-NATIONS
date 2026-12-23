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

    @Test public void doesNotReorderEWhenAConsonantIsAlreadyInTheCurrentSyllable() {
        StringBuilder composing = new StringBuilder();
        boolean pending = MyanmarComposingBuffer.append(composing, "မ", false);
        pending = MyanmarComposingBuffer.append(composing, "\u1031", pending);
        assertFalse(pending);
        MyanmarComposingBuffer.append(composing, "တ", pending);
        assertEquals("မေတ", composing.toString());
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

    @Test public void recognizesIndependentVowelsAndAllBaseRangeCharacters() {
        assertTrue(MyanmarComposingBuffer.isMyanmarBaseChar('\u1023'));
        assertTrue(MyanmarComposingBuffer.isMyanmarBaseChar('\u102A'));
        assertTrue(MyanmarComposingBuffer.isMyanmarBaseChar('\u103F'));
        assertFalse(MyanmarComposingBuffer.isMyanmarBaseChar('\u1031'));
    }
}
