package com.maymi.keyboard;

/** Helpers for composing Myanmar text in Unicode logical order. */
final class MyanmarTextComposer {
    private MyanmarTextComposer() {}

    /**
     * Moves a newly typed pre-base E vowel before the final Myanmar base in the
     * current uninterrupted Myanmar syllable. It never moves the vowel across
     * whitespace or punctuation into an earlier word.
     */
    static String insertPrebaseE(String text) {
        if (text == null || text.isEmpty()) return text == null ? "" : text;
        int index = text.length();
        while (index > 0) {
            int cp = Character.codePointBefore(text, index);
            int start = index - Character.charCount(cp);
            if (isTrailingMyanmarMark(cp)) {
                index = start;
                continue;
            }
            if (!isMyanmarBase(cp)) return text;
            if (start > 0 && Character.codePointBefore(text, start) == 0x1031) {
                return text;
            }
            return text.substring(0, start) + "\u1031" + text.substring(start);
        }
        return text;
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

    private static boolean isTrailingMyanmarMark(int cp) {
        return (cp >= 0x102B && cp <= 0x1030)
                || (cp >= 0x1032 && cp <= 0x103E)
                || (cp >= 0x1056 && cp <= 0x1059)
                || (cp >= 0x105E && cp <= 0x1060)
                || (cp >= 0x1062 && cp <= 0x1064)
                || (cp >= 0x1067 && cp <= 0x106D)
                || (cp >= 0x1071 && cp <= 0x1074)
                || (cp >= 0x1082 && cp <= 0x108D)
                || cp == 0x108F
                || (cp >= 0x109A && cp <= 0x109D);
    }
}
