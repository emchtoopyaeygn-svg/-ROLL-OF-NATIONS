package com.maymi.keyboard;

/** Pure Unicode helper shared by the IME composing pipeline and unit tests. */
final class MyanmarComposingBuffer {
    private MyanmarComposingBuffer() {}

    static boolean isMyanmarBaseChar(char c) {
        return (c >= '\u1000' && c <= '\u102A') || c == '\u103F';
    }

    /** Appends typed Unicode and returns whether a pre-base E is awaiting its base. */
    static boolean append(StringBuilder buffer, String value, boolean pendingThawetho) {
        if (buffer == null || value == null || value.isEmpty()) return pendingThawetho;
        for (int offset = 0; offset < value.length();) {
            int cp = value.codePointAt(offset);
            String unit = new String(Character.toChars(cp));
            if (cp == 0x1031) {
                int previous = buffer.length() == 0 ? -1
                        : Character.codePointBefore(buffer, buffer.length());
                buffer.append(unit);
                // If a base is already in this syllable, E is already in logical
                // position. It is pending only at the start of a syllable.
                pendingThawetho = previous < 0 || previous == 0x1031 || isSyllableFinal(previous);
            } else if (cp <= Character.MAX_VALUE && isMyanmarBaseChar((char) cp)
                    && pendingThawetho) {
                if (buffer.length() > 0 && buffer.charAt(buffer.length() - 1) == '\u1031') {
                    buffer.setLength(buffer.length() - 1);
                }
                buffer.append(unit).append('\u1031');
                pendingThawetho = false;
            } else {
                buffer.append(unit);
            }
            offset += Character.charCount(cp);
        }
        return pendingThawetho;
    }

    private static boolean isSyllableFinal(int cp) {
        return cp == 0x1037 || cp == 0x1038 || cp == 0x103A
                || cp == 0x1036 || cp == 0x1032;
    }

    static String backspace(StringBuilder buffer) {
        if (buffer == null || buffer.length() == 0) return "";
        int cp = Character.codePointBefore(buffer, buffer.length());
        buffer.setLength(buffer.length() - Character.charCount(cp));
        return buffer.toString();
    }
}
