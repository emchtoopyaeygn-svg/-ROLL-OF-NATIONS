package com.maymi.keyboard;

/** Ensures a character key inserts at most once for each DOWN/UP gesture. */
final class CharacterKeyUpGate {
    private String pressedValue = "";
    private boolean awaitingUp = false;

    void onDown(String value) {
        pressedValue = value == null ? "" : value;
        awaitingUp = true;
    }

    boolean accept(String value) {
        if (!awaitingUp || value == null || !value.equals(pressedValue)) return false;
        awaitingUp = false;
        pressedValue = "";
        return true;
    }

    void reset() {
        pressedValue = "";
        awaitingUp = false;
    }
}
