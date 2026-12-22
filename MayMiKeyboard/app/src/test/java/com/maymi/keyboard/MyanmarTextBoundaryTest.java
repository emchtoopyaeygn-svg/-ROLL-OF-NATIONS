package com.maymi.keyboard;

import org.junit.Test;
import static org.junit.Assert.*;

public class MyanmarTextBoundaryTest {
    @Test public void deletesMyanmarLetterAndDependentSignsTogether() {
        assertEquals(3, MyanmarTextBoundary.codePointsInLastCluster("ကိန်း"));
        assertEquals(3, MyanmarTextBoundary.codePointsInLastCluster("ကျောင်း"));
    }

    @Test public void deletesStackedConsonantsAsOneCluster() {
        assertEquals(3, MyanmarTextBoundary.codePointsInLastCluster("ဗုဒ္ဓ"));
        assertEquals(3, MyanmarTextBoundary.codePointsInLastCluster("ကမ္မ"));
    }

    @Test public void includesPrebaseEAndKinzi() {
        assertEquals(2, MyanmarTextBoundary.codePointsInLastCluster("ေက"));
        assertEquals(4, MyanmarTextBoundary.codePointsInLastCluster("င်္က"));
    }

    @Test public void includesExtendedMyanmarMedialsAndMarks() {
        assertEquals(2, MyanmarTextBoundary.codePointsInLastCluster("ကၞ"));
        assertEquals(2, MyanmarTextBoundary.codePointsInLastCluster("ကၟ"));
    }

    @Test public void deletesNonMyanmarByOneCodePoint() {
        assertEquals(1, MyanmarTextBoundary.codePointsInLastCluster("hello"));
        assertEquals(1, MyanmarTextBoundary.codePointsInLastCluster("A😀"));
        assertEquals(1, MyanmarTextBoundary.codePointsInLastCluster("က!"));
    }

    @Test public void handlesNullAndEmptyInput() {
        assertEquals(0, MyanmarTextBoundary.codePointsInLastCluster(null));
        assertEquals(0, MyanmarTextBoundary.codePointsInLastCluster(""));
    }
}
