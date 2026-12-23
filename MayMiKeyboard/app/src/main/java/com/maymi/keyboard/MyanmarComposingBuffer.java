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
            boolean endsWithE = buffer.length() > 0
                    && buffer.charAt(buffer.length() - 1) == '\u1031';

            if (cp == 0x1031) {
                int previous = buffer.length() == 0 ? -1
                        : Character.codePointBefore(buffer, buffer.length());
                buffer.append(unit);
                pendingThawetho = previous < 0 || previous == 0x1031 || isSyllableFinal(previous);
            } else if (pendingThawetho) {
                if (cp <= Character.MAX_VALUE && isMyanmarBaseChar((char) cp)) {
                    if (endsWithE) buffer.setLength(buffer.length() - 1);
                    buffer.append(unit).append('\u1031');
                } else {
                    // A separator or non-base character ends this pending input sequence.
                    buffer.append(unit);
                }
                pendingThawetho = false;
            } else if (endsWithE && isMyanmarMedial(cp)) {
                // Medials are encoded before E in logical Unicode order.
                buffer.setLength(buffer.length() - 1);
                buffer.append(unit).append('\u1031');
            } else if (endsWithE && cp == 0x1039) {
                // Keep the virama and the following stacked base before E.
                buffer.setLength(buffer.length() - 1);
                buffer.append(unit).append('\u1031');
            } else if (endsWithE && buffer.length() >= 2
                    && buffer.charAt(buffer.length() - 2) == '\u1039'
                    && cp <= Character.MAX_VALUE && isMyanmarBaseChar((char) cp)) {
                buffer.setLength(buffer.length() - 1);
                buffer.append(unit).append('\u1031');
            } else {
                buffer.append(unit);
            }
            offset += Character.charCount(cp);
        }
        return pendingThawetho;
    }

    private static boolean isMyanmarMedial(int cp) {
        return cp >= 0x103B && cp <= 0x103E;
    }

    private static boolean isSyllableFinal(int cp) {
        // Myanmar vowel signs and common syllable-final marks can precede a new E.
        return (cp >= 0x102B && cp <= 0x1030)
                || cp == 0x1032 || cp == 0x1036 || cp == 0x1037
                || cp == 0x1038 || cp == 0x103A;
    }

    static String backspace(StringBuilder buffer) {
        if (buffer == null || buffer.length() == 0) return "";
        int cp = Character.codePointBefore(buffer, buffer.length());
        buffer.setLength(buffer.length() - Character.charCount(cp));
        return buffer.toString();
    }
}
