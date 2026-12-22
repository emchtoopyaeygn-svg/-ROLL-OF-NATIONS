package com.maymi.keyboard;

/** Helpers for composing Myanmar text in Unicode logical order. */
final class MyanmarTextComposer {
    private MyanmarTextComposer() {}

    /**
     * Moves a newly typed pre-base E vowel before the Myanmar syllable's
     * leading consonant, including any stacked consonants and trailing marks.
     * It never moves the vowel across whitespace or punctuation.
     */
    static String insertPrebaseE(String text) {
        if (text == null || text.isEmpty()) return text == null ? "" : text;
        int index = text.length();

        // Skip marks attached to the final consonant.
        while (index > 0) {
            int cp = Character.codePointBefore(text, index);
            if (!isTrailingMyanmarMark(cp)) break;
            index -= Character.charCount(cp);
        }
        if (index == 0) return text;

        int cp = Character.codePointBefore(text, index);
        if (!isMyanmarBase(cp)) return text;

        // Walk back over stacked consonants: base + VIRAMA + consonant.
        int clusterStart = index - Character.charCount(cp);
        while (clusterStart > 0) {
            int before = Character.codePointBefore(text, clusterStart);
            if (before != 0x1039) break;
            int viramaStart = clusterStart - Character.charCount(before);
            if (viramaStart == 0) break;
            int preceding = Character.codePointBefore(text, viramaStart);
            if (!isMyanmarBase(preceding)) break;
            clusterStart = viramaStart - Character.charCount(preceding);
        }

        if (clusterStart > 0
                && Character.codePointBefore(text, clusterStart) == 0x1031) {
            return text;
        }
        return text.substring(0, clusterStart) + "\u1031" + text.substring(clusterStart);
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
