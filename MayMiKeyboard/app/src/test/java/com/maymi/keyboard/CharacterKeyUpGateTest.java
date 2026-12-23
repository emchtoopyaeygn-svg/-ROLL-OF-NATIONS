package com.maymi.keyboard;

import org.junit.Test;
import static org.junit.Assert.*;

public class CharacterKeyUpGateTest {
    @Test public void actionDownDoesNotInsertAndActionUpIsDebounced() {
        CharacterKeyUpGate gate = new CharacterKeyUpGate();
        StringBuilder output = new StringBuilder();
        String[] keys = {"မ", "စ", "မ", "\u103A", "\u1038"};
        long[] times = {100L, 150L, 200L, 250L, 300L};
        for (int i = 0; i < keys.length; i++) {
            // ACTION_DOWN intentionally has no text insertion.
            if (gate.accept(keys[i], times[i])) output.append(keys[i]);
            assertFalse(gate.accept(keys[i], times[i] + 20L));
        }
        assertEquals("မစမ်း", output.toString());
    }
}
