package com.maymi.keyboard;

import org.junit.Test;
import static org.junit.Assert.*;

public class ImeComposingSelectionGuardTest {
    @Test public void delayedSelectionCallbacksPreserveTheMyanmarSequence() {
        String expected = "ခုနကဆို";
        StringBuilder composing = new StringBuilder();
        boolean pending = false;
        for (int i = 0; i < expected.length(); i++) {
            pending = MyanmarComposingBuffer.append(composing,
                    String.valueOf(expected.charAt(i)), pending);
            int end = composing.length();
            assertFalse(ImeComposingSelectionGuard.isOutsideActiveSpan(end, 0, end));
            assertEquals(expected.substring(0, i + 1), composing.toString());
        }
        assertEquals(expected, composing.toString());
    }
    @Test public void cursorOutsideOrMissingSpanIsDetected() {
        assertTrue(ImeComposingSelectionGuard.isOutsideActiveSpan(9, 2, 6));
        assertTrue(ImeComposingSelectionGuard.isOutsideActiveSpan(9, -1, -1));
        assertFalse(ImeComposingSelectionGuard.isOutsideActiveSpan(4, 2, 6));
    }
}
