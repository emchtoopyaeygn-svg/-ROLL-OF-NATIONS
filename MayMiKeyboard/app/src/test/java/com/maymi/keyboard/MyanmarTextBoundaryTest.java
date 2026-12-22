package com.maymi.keyboard;

import org.junit.Test;
import static org.junit.Assert.*;

public class MyanmarTextBoundaryTest {
    @Test public void deletesMyanmarLetterAndDependentSignsTogether() {
        assertEquals(3, MyanmarTextBoundary.codePointsInLastCluster("ကိန်း"));
        assertEquals(4, MyanmarTextBoundary.codePointsInLastCluster("ကျောင်း"));
    }

    @Test public void deletesStackedConsonantsAsOneCluster() {
        assertEquals(4, MyanmarTextBoundary.codePointsInLastCluster("ဗုဒ္ဓ"));
        assertEquals(5, MyanmarTextBoundary.codePointsInLastCluster("ကမ္မ"));
    }

    @Test public void includesPrebaseEAndKinzi() {
        assertEquals(2, MyanmarTextBoundary.codePointsInLastCluster("ကေ"));
        assertEquals(5, MyanmarTextBoundary.codePointsInLastCluster("င်္က"));
    }

    @Test public void deletesNonMyanmarByOneCodePoint() {
        assertEquals(1, MyanmarTextBoundary.codePointsInLastCluster("hello"));
        assertEquals(1, MyanmarTextBoundary.codePointsInLastCluster("A😀"));
    }

    @Test public void handlesNullAndEmptyInput() {
        assertEquals(0, MyanmarTextBoundary.codePointsInLastCluster(null));
        assertEquals(0, MyanmarTextBoundary.codePointsInLastCluster(""));
    }
}
