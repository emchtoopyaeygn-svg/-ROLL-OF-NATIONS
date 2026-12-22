package com.maymi.keyboard;

/**
 * Conservative Myanmar Unicode cluster boundary helper for backspace.
 *
 * It groups a base letter with dependent vowel/medial/tone signs, pre-base
 * E-vowel, stacked consonants (virama + consonant), and the common kinzi
 * sequence. It deliberately avoids Android BreakIterator because Myanmar
 * grapheme behavior differs across Android/API versions.
 */
final class MyanmarTextBoundary {
    private MyanmarTextBoundary() {}

    static int codePointsInLastCluster(CharSequence text) {
        if (text == null || text.length() == 0) return 0;
        int end = text.length();
        int index = end;

        // Trailing dependent signs belong to the preceding base.
        while (index > 0) {
            int cp = Character.codePointBefore(text, index);
            if (!isTrailingMark(cp)) break;
            index -= Character.charCount(cp);
        }

        if (index == 0) return Character.codePointCount(text, 0, end);

        int cp = Character.codePointBefore(text, index);
        if (isMyanmarBase(cp)) {
            index -= Character.charCount(cp);

            // Include every stacked consonant in the same orthographic unit.
            while (index > 0) {
                int before = Character.codePointBefore(text, index);
                if (before != 0x1039) break;
                int viramaStart = index - Character.charCount(before);
                if (viramaStart == 0) {
                    index = viramaStart;
                    break;
                }
                int preceding = Character.codePointBefore(text, viramaStart);
                // Do not mistake the virama at the end of a kinzi sequence
                // (NGA + ASAT + VIRAMA) for a stacked-consonant joiner.
                if (preceding == 0x103A && viramaStart >= 2
                        && Character.codePointBefore(text, viramaStart - 1) == 0x1004) {
                    break;
                }
                if (!isMyanmarBase(preceding)) {
                    index = viramaStart;
                    break;
                }
                index = viramaStart - Character.charCount(preceding);
            }

            // Kinzi: NGA + ASAT + VIRAMA immediately before the base/stack.
            if (endsWithKinzi(text, index)) {
                index -= 3; // all three are BMP Myanmar code points
            }

            // E-vowel is encoded before its consonant in Unicode.
            if (index > 0 && Character.codePointBefore(text, index) == 0x1031) {
                index -= 1;
            }
        } else if (index < end) {
            // A sequence consisting only of dependent marks is still deletable.
        } else {
            // Non-Myanmar text: delete one Unicode code point.
            int last = Character.codePointBefore(text, end);
            index = end - Character.charCount(last);
        }

        return Character.codePointCount(text, index, end);
    }

    private static boolean endsWithKinzi(CharSequence text, int end) {
        if (end < 3) return false;
        return Character.codePointAt(text, end - 3) == 0x1004
                && Character.codePointAt(text, end - 2) == 0x103A
                && Character.codePointAt(text, end - 1) == 0x1039;
    }

    private static boolean isMyanmarBase(int cp) {
        return (cp >= 0x1000 && cp <= 0x102A)
                || cp == 0x103F
                || (cp >= 0x1050 && cp <= 0x1055)
                || (cp >= 0x105A && cp <= 0x105D)
                || cp == 0x1061
                || (cp >= 0x1065 && cp <= 0x1066)
                || (cp >= 0x106E && cp <= 0x1070)
                || (cp >= 0x1075 && cp <= 0x1081)
                || cp == 0x108E;
    }

    private static boolean isTrailingMark(int cp) {
        return (cp >= 0x102B && cp <= 0x103E)
                || (cp >= 0x1056 && cp <= 0x1059)
                || (cp >= 0x105E && cp <= 0x1060)
                || (cp >= 0x1062 && cp <= 0x1064)
                || (cp >= 0x1067 && cp <= 0x106D)
                || (cp >= 0x1071 && cp <= 0x1074)
                || (cp >= 0x1082 && cp <= 0x108D)
                || cp == 0x108F
                || (cp >= 0x109A && cp <= 0x109D)
                || cp == 0x200C || cp == 0x200D
                || (cp >= 0xFE00 && cp <= 0xFE0F);
    }
}
