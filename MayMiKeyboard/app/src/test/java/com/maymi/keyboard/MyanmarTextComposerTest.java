package com.maymi.keyboard;

import org.junit.Test;
import static org.junit.Assert.*;

public class MyanmarTextComposerTest {
    @Test public void movesEBeforeLastMyanmarBase() {
        assertEquals("\u1031က", MyanmarTextComposer.insertPrebaseE("က"));
        assertEquals("\u1031ကိ", MyanmarTextComposer.insertPrebaseE("ကိ"));
        assertEquals("ကေက", MyanmarTextComposer.insertPrebaseE("ကေက"));
    }

    @Test public void doesNotMoveEAcrossWhitespaceOrPunctuation() {
        assertEquals("က၊", MyanmarTextComposer.insertPrebaseE("က၊"));
        assertEquals("က ", MyanmarTextComposer.insertPrebaseE("က "));
        assertEquals("က!", MyanmarTextComposer.insertPrebaseE("က!"));
    }

    @Test public void preservesExistingPrebaseEAndNonMyanmarSuffixes() {
        assertEquals("\u1031က", MyanmarTextComposer.insertPrebaseE("\u1031က"));
        assertEquals("abc", MyanmarTextComposer.insertPrebaseE("abc"));
        assertEquals("", MyanmarTextComposer.insertPrebaseE(""));
        assertEquals("", MyanmarTextComposer.insertPrebaseE(null));
    }
}
