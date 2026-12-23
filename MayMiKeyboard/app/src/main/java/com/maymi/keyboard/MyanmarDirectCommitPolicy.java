package com.maymi.keyboard;

/** Boundary policy for Myanmar typing without editor composing spans. */
final class MyanmarDirectCommitPolicy {
    private MyanmarDirectCommitPolicy() {}

    static boolean startsNewSyllable(CharSequence active, String next, boolean pendingE) {
        if (active == null || active.length() == 0 || next == null || next.isEmpty()) return false;
        int cp = next.codePointAt(0);
        if (cp == 0x1031) return hasVowelMark(active)
                || endsWith(active, 0x103A) || endsWith(active, 0x1037) || endsWith(active, 0x1038);
        if (!isMyanmarBase(cp) || pendingE || endsWith(active, 0x1039)) return false;
        if (endsWith(active, 0x103A) || endsWith(active, 0x1037) || endsWith(active, 0x1038)) return true;
        if (countBases(active) > 1 && endsWith(active, 0x1031)) return true;
        return countBases(active) > 1 && hasVowelMark(active);
    }

    private static boolean isMyanmarBase(int cp) {
        return (cp >= 0x1000 && cp <= 0x102A) || cp == 0x103F;
    }
    private static boolean endsWith(CharSequence value, int cp) {
        return value.length() > 0 && Character.codePointBefore(value, value.length()) == cp;
    }
    static boolean shouldPromoteTrailingBase(CharSequence active, int nextCodePoint) {
        if (active == null || active.length() == 0
                || !((nextCodePoint >= 0x102B && nextCodePoint <= 0x1032) || nextCodePoint == 0x1036)
                || countBases(active) < 2) return false;
        int lastBase = lastBaseStart(active);
        if (lastBase <= 0 || lastBase != active.length() - 1) return false;
        return !endsWith(active.subSequence(0, lastBase), 0x1039);
    }

    static int lastBaseStart(CharSequence value) {
        int last = -1;
        for (int i = 0; i < value.length();) {
            int cp = Character.codePointAt(value, i);
            if (isMyanmarBase(cp)) last = i;
            i += Character.charCount(cp);
        }
        return last;
    }

    private static int countBases(CharSequence value) {
        int count = 0;
        for (int i = 0; i < value.length();) {
            int cp = Character.codePointAt(value, i);
            if (isMyanmarBase(cp)) count++;
            i += Character.charCount(cp);
        }
        return count;
    }
    private static boolean hasVowelMark(CharSequence value) {
        for (int i = 0; i < value.length();) {
            int cp = Character.codePointAt(value, i);
            if ((cp >= 0x102B && cp <= 0x1032) || cp == 0x1036) return true;
            i += Character.charCount(cp);
        }
        return false;
    }
}
