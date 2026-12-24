package com.maymi.keyboard;

import java.text.BreakIterator;
import java.util.Locale;

/** Unicode-aware cursor editing helpers shared by the IME and JVM unit tests. */
final class CursorEditUtils {
    private CursorEditUtils() {}

    static int previousDeletionStart(String before) {
        if (before == null || before.length() == 0) return -1;
        final int end = before.length();

        // Kinzi is a three-code-point sequence. Delete it atomically if the
        // cursor is immediately after it, so no orphan asat/virama is left.
        if (endsWith(before, 0x1004, 0x103A, 0x1039)) {
            return end - 3;
        }

        int last = before.codePointBefore(end);
        int lastStart = end - Character.charCount(last);

        // A trailing virama must never survive alone. If the cursor is after
        // a stacked consonant, remove the virama and that consonant together.
        if (lastStart > 0 && before.codePointBefore(lastStart) == 0x1039) {
            return before.offsetByCodePoints(lastStart, -1);
        }
        // If the cursor is immediately after a virama, remove it with the
        // preceding base consonant rather than leaving a dangling virama.
        if (last == 0x1039 && lastStart > 0) {
            return before.offsetByCodePoints(lastStart, -1);
        }

        BreakIterator it = BreakIterator.getCharacterInstance(Locale.ROOT);
        it.setText(before);
        int start = it.preceding(end);
        if (start == BreakIterator.DONE) start = lastStart;

        // Myanmar vowel/medial/sign characters are deleted one code point at a
        // time (e.g. မေတ္တာ -> မေတ္တ), while conjunct virama pairs above stay atomic.
        int lastCp = before.codePointBefore(end);
        if (isMyanmarMark(lastCp)) return lastStart;

        // Android/JDK BreakIterator versions differ in their handling of
        // emoji ZWJ sequences. Extend the boundary over combining tails,
        // ZWJ-linked emoji and regional-indicator flag pairs explicitly.
        while (start > 0) {
            int current = before.codePointAt(start);
            if (isEmojiModifier(current) || isVariationSelector(current) ||
                    isCombiningMark(current)) {
                start -= Character.charCount(before.codePointBefore(start));
                continue;
            }
            int previous = before.codePointBefore(start);
            if (previous == 0x200D) {
                int zwjStart = start - Character.charCount(previous);
                if (zwjStart <= 0) { start = zwjStart; break; }
                int linked = before.codePointBefore(zwjStart);
                start = zwjStart - Character.charCount(linked);
                continue;
            }
            if (isEmojiModifier(previous) || isVariationSelector(previous) ||
                    isCombiningMark(previous)) {
                start -= Character.charCount(previous);
                continue;
            }
            int clusterFirst = before.codePointAt(start);
            if (isRegionalIndicator(clusterFirst) && isRegionalIndicator(previous)) {
                start -= Character.charCount(previous);
            }
            break;
        }
        return Math.max(0, start);
    }

    private static boolean endsWith(String s, int a, int b, int c) {
        if (s.length() < 3) return false;
        int i = s.length();
        int cp = s.codePointBefore(i); i -= Character.charCount(cp);
        if (cp != c) return false;
        cp = s.codePointBefore(i); i -= Character.charCount(cp);
        if (cp != b) return false;
        return s.codePointBefore(i) == a;
    }

    private static boolean isMyanmarMark(int cp) {
        return (cp >= 0x102B && cp <= 0x103E) ||
                (cp >= 0x1056 && cp <= 0x1059) ||
                (cp >= 0x1060 && cp <= 0x109D);
    }
    private static boolean isEmojiModifier(int cp) {
        return cp >= 0x1F3FB && cp <= 0x1F3FF;
    }
    private static boolean isVariationSelector(int cp) {
        return (cp >= 0xFE00 && cp <= 0xFE0F) ||
                (cp >= 0xE0100 && cp <= 0xE01EF);
    }
    private static boolean isRegionalIndicator(int cp) {
        return cp >= 0x1F1E6 && cp <= 0x1F1FF;
    }
    private static boolean isCombiningMark(int cp) {
        int type = Character.getType(cp);
        return type == Character.NON_SPACING_MARK ||
                type == Character.COMBINING_SPACING_MARK ||
                type == Character.ENCLOSING_MARK;
    }

    static String insertAtCursor(String text, int cursor, String value) {
        int safe = Math.max(0, Math.min(cursor, text.length()));
        return text.substring(0, safe) + value + text.substring(safe);
    }

    static String deleteRange(String text, int start, int end) {
        int a = Math.max(0, Math.min(start, text.length()));
        int b = Math.max(a, Math.min(end, text.length()));
        return text.substring(0, a) + text.substring(b);
    }
}
