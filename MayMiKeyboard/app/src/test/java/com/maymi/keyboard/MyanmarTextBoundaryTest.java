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
        assertEquals(5, MyanmarTextBoundary.codePointsInLastCluster("က္က္က"));
    }

    @Test public void includesPrebaseEAndKinzi() {
        assertEquals(2, MyanmarTextBoundary.codePointsInLastCluster("ေက"));
        assertEquals(4, MyanmarTextBoundary.codePointsInLastCluster("င်္က"));
        assertEquals(6, MyanmarTextBoundary.codePointsInLastCluster("င်္က္က"));
    }

    @Test public void includesCommonMedialsVowelsAndNasals() {
        assertEquals(2, MyanmarTextBoundary.codePointsInLastCluster("ကျ"));
        assertEquals(2, MyanmarTextBoundary.codePointsInLastCluster("ကြ"));
        assertEquals(2, MyanmarTextBoundary.codePointsInLastCluster("ကွ"));
        assertEquals(2, MyanmarTextBoundary.codePointsInLastCluster("ကိ"));
        assertEquals(2, MyanmarTextBoundary.codePointsInLastCluster("ကံ"));
        assertEquals(3, MyanmarTextBoundary.codePointsInLastCluster("ေကြ"));
    }

    @Test public void includesKinziWithFollowingMedial() {
        assertEquals(5, MyanmarTextBoundary.codePointsInLastCluster("င်္ကျ"));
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

    @Test public void handlesTrailingMarksAndMarkOnlyInput() {
        assertEquals(2, MyanmarTextBoundary.codePointsInLastCluster("က္"));
        assertEquals(2, MyanmarTextBoundary.codePointsInLastCluster("်္"));
    }


    @Test public void keepsStackedConsonantAndKinziWithTrailingVowelsTogether() {
        assertEquals(4, MyanmarTextBoundary.codePointsInLastCluster("ဗုဒ္ဓိ"));
        assertEquals(5, MyanmarTextBoundary.codePointsInLastCluster("င်္ကိ"));
        assertEquals(7, MyanmarTextBoundary.codePointsInLastCluster("င်္က္ကိ"));
    }

    @Test public void handlesNullAndEmptyInput() {
        assertEquals(0, MyanmarTextBoundary.codePointsInLastCluster(null));
        assertEquals(0, MyanmarTextBoundary.codePointsInLastCluster(""));
    }
}
