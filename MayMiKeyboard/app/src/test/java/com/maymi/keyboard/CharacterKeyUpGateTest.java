package com.maymi.keyboard;

import org.junit.Test;
import static org.junit.Assert.*;

public class CharacterKeyUpGateTest {
    @Test public void actionDownDoesNotInsertAndActionUpInsertsOnce() {
        CharacterKeyUpGate gate = new CharacterKeyUpGate();
        StringBuilder output = new StringBuilder();
        gate.onDown("မ");
        assertTrue(gate.accept("မ"));
        output.append("မ");
        assertFalse(gate.accept("မ"));
        assertEquals("မ", output.toString());
    }

    @Test public void repeatedSameKeyTapsAreNotSuppressedByElapsedTime() {
        CharacterKeyUpGate gate = new CharacterKeyUpGate();
        StringBuilder output = new StringBuilder();
        gate.onDown("မ");
        if (gate.accept("မ")) output.append("မ");
        gate.onDown("မ");
        if (gate.accept("မ")) output.append("မ");
        assertEquals("မမ", output.toString());
    }

    @Test public void mismatchedOrCancelledGestureDoesNotInsert() {
        CharacterKeyUpGate gate = new CharacterKeyUpGate();
        gate.onDown("မ");
        assertFalse(gate.accept("စ"));
        gate.reset();
        assertFalse(gate.accept("မ"));
    }
}
