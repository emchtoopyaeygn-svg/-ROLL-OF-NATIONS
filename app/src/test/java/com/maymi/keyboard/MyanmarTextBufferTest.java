package com.maymi.keyboard;

import org.junit.Test;
import static org.junit.Assert.*;

public class MyanmarTextBufferTest {
    @Test public void keepsLastCodePointsWithoutSplittingEmoji() {
        assertEquals("B😀", MyanmarTextBuffer.keepLastCodePoints("AB😀", 2));
    }

    @Test public void keepsWholeTextWithinLimit() {
        assertEquals("မင်္ဂလာပါ", MyanmarTextBuffer.keepLastCodePoints("မင်္ဂလာပါ", 40));
    }

    @Test public void handlesNullEmptyAndInvalidLimits() {
        assertEquals("", MyanmarTextBuffer.keepLastCodePoints(null, 4));
        assertEquals("", MyanmarTextBuffer.keepLastCodePoints("", 4));
        assertEquals("", MyanmarTextBuffer.keepLastCodePoints("စာ", 0));
        assertEquals("", MyanmarTextBuffer.keepLastCodePoints("စာ", -1));
    }

    @Test public void truncatesByCodePointCountRatherThanUtf16Length() {
        assertEquals("😀😁", MyanmarTextBuffer.keepLastCodePoints("A😀😁", 2));
    }
}
