package com.maymi.keyboard;

/** Pure Unicode helper shared by the IME composing pipeline and unit tests. */
final class MyanmarComposingBuffer {
    private MyanmarComposingBuffer() {}

    static boolean isMyanmarBaseChar(char c) {
        return (c >= '\u1000' && c <= '\u102A') || c == '\u103F';
    }

    /**
     * Appends typed Unicode while accepting visual/Zawgyi-style keystroke order.
     * The boolean is the pending preposed-E state retained by the IME caller;
     * pending medial-ra is represented by a trailing U+103C in the composing buffer.
     */
    static boolean append(StringBuilder buffer, String value, boolean pendingThawetho) {
        if (buffer == null || value == null || value.isEmpty()) return pendingThawetho;
        for (int offset = 0; offset < value.length();) {
            int cp = value.codePointAt(offset);
            String unit = new String(Character.toChars(cp));

            if (cp == 0x1031) {
                // E typed at any point is held for the next base, never moved
                // backwards onto a consonant that has already been completed.
                buffer.append(unit);
                pendingThawetho = true;
            } else if (pendingThawetho && isMyanmarBaseCodePoint(cp)) {
                // The pending E may have been re-sorted among the previous
                // syllable's dependent marks (for example after an open vowel).
                // Remove that exact pending sign wherever it sits in the suffix.
                int eIndex = buffer.lastIndexOf("\u1031");
                boolean hadE = eIndex >= 0;
                if (hadE) buffer.deleteCharAt(eIndex);
                boolean hadPendingRa = buffer.length() > 0
                        && buffer.charAt(buffer.length() - 1) == '\u103C'
                        && isPreposedRaPosition(buffer, buffer.length() - 1);
                if (hadPendingRa) buffer.setLength(buffer.length() - 1);
                buffer.append(unit);
                if (hadPendingRa) buffer.append('\u103C');
                if (hadE) buffer.append('\u1031');
                pendingThawetho = false;
            } else if (cp == 0x103C && isPreposedRaPosition(buffer, buffer.length())) {
                // Ra before a base is pending, rather than a medial on the
                // preceding syllable. It is consumed when the next base arrives.
                buffer.append(unit);
            } else {
                // A pending E followed by a separator/non-base is retained as
                // literal input but cannot leak across that boundary.
                buffer.append(unit);
                if (pendingThawetho) pendingThawetho = false;
            }

            // Do not sort a newly typed preposed E into the previous open
            // syllable; keep it pending until its following base arrives.
            if ((isCanonicalDependentMark(cp) && cp != 0x1031)
                    || isMyanmarBaseCodePoint(cp)) {
                reorderTrailingDependentMarks(buffer);
            }
            offset += Character.charCount(cp);
        }
        return pendingThawetho;
    }

    private static boolean isMyanmarBaseCodePoint(int cp) {
        return cp <= Character.MAX_VALUE && isMyanmarBaseChar((char) cp);
    }

    private static boolean isPreposedRaPosition(StringBuilder buffer, int index) {
        if (index == 0) return true;
        int previous = Character.codePointBefore(buffer, index);
        return Character.isWhitespace(previous)
                || isBoundaryPunctuation(previous)
                || previous == 0x1039
                || isSyllableFinal(previous);
    }

    private static boolean isBoundaryPunctuation(int cp) {
        return cp == '.' || cp == ',' || cp == '!' || cp == '?'
                || cp == ';' || cp == ':' || cp == '\u104A' || cp == '\u104B';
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
        // Equal-rank signs retain their original order through the stable sort.
        switch (cp) {
            case 0x103B: return 1; // medial ya
            case 0x103C: return 2; // medial ra
            case 0x103D: return 3; // medial wa
            case 0x103E: return 4; // medial ha
            case 0x1031: return 5; // thawetho
            case 0x102D:
            case 0x102E: return 6; // upper vowels
            case 0x102F:
            case 0x1030: return 7; // lower vowels
            case 0x102B:
            case 0x102C:
            case 0x1032: return 8; // right/upper vowels
            case 0x1036: return 9; // anusvara
            case 0x103A: return 10; // asat
            case 0x1037: return 11; // lower dot
            case 0x1038: return 12; // visarga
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
