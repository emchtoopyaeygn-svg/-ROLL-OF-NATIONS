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
                buffer.append(unit);
                // Visual-order E is always typed before its consonant;
                // keep it pending until the next Myanmar base arrives.
                pendingThawetho = true;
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
            if (isCanonicalDependentMark(cp)) {
                reorderTrailingDependentMarks(buffer);
            }
            offset += Character.charCount(cp);
        }
        return pendingThawetho;
    }

    
    /**
     * Reorders the dependent signs attached to the most recently typed Myanmar base.
     * The order is the Myanmar Unicode canonical storage order used by this composer.
     */
    private static void reorderTrailingDependentMarks(StringBuilder buffer) {
        int syllableStart = -1;
        for (int offset = 0; offset < buffer.length();) {
            int cp = Character.codePointAt(buffer, offset);
            if (cp <= Character.MAX_VALUE && isMyanmarBaseChar((char) cp)) {
                syllableStart = offset + Character.charCount(cp);
            }
            offset += Character.charCount(cp);
        }
        if (syllableStart < 0 || syllableStart >= buffer.length()) return;

        int count = buffer.length() - syllableStart;
        char[] marks = new char[count];
        for (int i = 0; i < count; i++) {
            char mark = buffer.charAt(syllableStart + i);
            if (!isCanonicalDependentMark(mark)) return;
            marks[i] = mark;
        }

        // Stable insertion sort keeps repeated signs in their original relative order.
        for (int i = 1; i < marks.length; i++) {
            char current = marks[i];
            int rank = canonicalMarkRank(current);
            int j = i - 1;
            while (j >= 0 && canonicalMarkRank(marks[j]) > rank) {
                marks[j + 1] = marks[j];
                j--;
            }
            marks[j + 1] = current;
        }
        for (int i = 0; i < marks.length; i++) {
            buffer.setCharAt(syllableStart + i, marks[i]);
        }
    }

    private static boolean isCanonicalDependentMark(int cp) {
        return canonicalMarkRank(cp) >= 0;
    }

    private static int canonicalMarkRank(int cp) {
        switch (cp) {
            case 0x103B: return 1; // medial ya
            case 0x103C: return 2; // medial ra
            case 0x103D: return 3; // medial wa
            case 0x103E: return 4; // medial ha
            case 0x1031: return 5; // preposed E
            case 0x102D: return 6; // i
            case 0x102E: return 7; // ii
            case 0x102F: return 8; // u
            case 0x1030: return 9; // uu
            case 0x102B: return 10; // tall aa
            case 0x102C: return 11; // aa
            case 0x1032: return 12; // ai
            case 0x1036: return 13; // anusvara
            case 0x103A: return 14; // asat
            case 0x1037: return 15; // dot below
            case 0x1038: return 16; // visarga
            default: return -1;
        }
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
