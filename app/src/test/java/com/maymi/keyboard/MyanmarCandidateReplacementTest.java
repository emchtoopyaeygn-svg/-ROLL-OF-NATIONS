package com.maymi.keyboard;

import org.junit.Test;
import static org.junit.Assert.*;

public class MyanmarCandidateReplacementTest {
    @Test
    public void acceptsExactTypedSuffix() {
        assertTrue(MyanmarCandidateReplacement.matchesTypedSuffix("မင်္ဂလာပါ", "လာပါ"));
    }

    @Test
    public void rejectsMovedCursorOrChangedEditorText() {
        assertFalse(MyanmarCandidateReplacement.matchesTypedSuffix("မင်္ဂလာပါ", "ကောင်း"));
        assertFalse(MyanmarCandidateReplacement.matchesTypedSuffix(null, "က"));
        assertFalse(MyanmarCandidateReplacement.matchesTypedSuffix("က", "ကား"));
    }

    @Test
    public void acceptsEmptyTypedBuffer() {
        assertTrue(MyanmarCandidateReplacement.matchesTypedSuffix(null, ""));
        assertTrue(MyanmarCandidateReplacement.matchesTypedSuffix("စာ", null));
    }

    @Test
    public void comparesUnicodeTextWithoutSplittingSurrogatePairs() {
        assertTrue(MyanmarCandidateReplacement.matchesTypedSuffix("A😀", "😀"));
        assertFalse(MyanmarCandidateReplacement.matchesTypedSuffix("A😀", "A"));
    }
}
