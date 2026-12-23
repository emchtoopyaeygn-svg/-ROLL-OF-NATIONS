package com.maymi.keyboard;

/** Suppresses duplicate ACTION_UP delivery for the same key within 45 milliseconds. */
final class CharacterKeyUpGate {
    private long lastAt = Long.MIN_VALUE;
    private String lastValue = "";

    boolean accept(String value, long nowMillis) {
        if (value != null && value.equals(lastValue)
                && nowMillis >= lastAt && nowMillis - lastAt < 45L) return false;
        lastValue = value == null ? "" : value;
        lastAt = nowMillis;
        return true;
    }

    void reset() {
        lastAt = Long.MIN_VALUE;
        lastValue = "";
    }
}
