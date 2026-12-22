package com.maymi.keyboard;

/** Small bounded text buffer helper that never splits a UTF-16 surrogate pair. */
final class MyanmarTextBuffer {
    private MyanmarTextBuffer() {}

    static String keepLastCodePoints(String value, int limit) {
        if (value == null || value.isEmpty() || limit <= 0) return "";
        int count = value.codePointCount(0, value.length());
        if (count <= limit) return value;
        int start = value.offsetByCodePoints(0, count - limit);
        return value.substring(start);
    }
}
