package com.maymi.keyboard;

/**
 * Reorders Myanmar visual-keyboard input into the application's canonical
 * logical order. Preposed signs are buffered until their owning consonant;
 * a new Thawetho after a completed syllable is reserved for the next one.
 */
public final class MyanmarUnicodeOrder {
    private MyanmarUnicodeOrder() {}

    public static String canonicalize(String input) {
        if (input == null || input.isEmpty()) return input == null ? "" : input;
        StringBuilder output = new StringBuilder(input.length());
        int offset = 0;
        while (offset < input.length()) {
            int cp = input.codePointAt(offset);
            if (!isMyanmarRunCodePoint(cp)) {
                output.appendCodePoint(cp);
                offset += Character.charCount(cp);
                continue;
            }
            int end = offset;
            while (end < input.length()) {
                int next = input.codePointAt(end);
                if (!isMyanmarRunCodePoint(next)) break;
                end += Character.charCount(next);
            }
            output.append(reorderRun(input.substring(offset, end)));
            offset = end;
        }
        return output.toString();
    }

    private static String reorderRun(String run) {
        int[] cps = run.codePoints().toArray();
        StringBuilder out = new StringBuilder(run.length());
        java.util.ArrayList<Integer> pending = new java.util.ArrayList<>();
        int i = 0;
        while (i < cps.length) {
            int cp = cps[i];
            if (isCombiningMark(cp)) {
                // Visual-order medials and Thawetho may precede their base.
                pending.add(cp);
                i++;
                continue;
            }
            if (!isBase(cp)) {
                appendSorted(out, pending);
                out.appendCodePoint(cp);
                i++;
                continue;
            }

            StringBuilder cluster = new StringBuilder();
            cluster.appendCodePoint(cps[i++]);

            // Keep a kinzi sequence and its following base inside this
            // consonant cluster before appending medials and vowel signs.
            while (i + 3 < cps.length && cps[i] == 0x1004
                    && cps[i + 1] == 0x103A && cps[i + 2] == 0x1039
                    && isBase(cps[i + 3])) {
                cluster.appendCodePoint(cps[i++]);
                cluster.appendCodePoint(cps[i++]);
                cluster.appendCodePoint(cps[i++]);
                cluster.appendCodePoint(cps[i++]);
                while (i + 1 < cps.length && cps[i] == 0x1039 && isBase(cps[i + 1])) {
                    cluster.appendCodePoint(cps[i++]);
                    cluster.appendCodePoint(cps[i++]);
                }
            }
            // Keep ordinary stacked consonants immediately after their parent.
            while (i + 1 < cps.length && cps[i] == 0x1039 && isBase(cps[i + 1])) {
                cluster.appendCodePoint(cps[i++]);
                cluster.appendCodePoint(cps[i++]);
            }

            java.util.ArrayList<Integer> marks = new java.util.ArrayList<>(pending);
            pending.clear();
            boolean hasFinal = containsFinal(marks);
            while (i < cps.length) {
                int mark = cps[i];
                if (!isCombiningMark(mark)) break;
                // A Thawetho typed after a completed final belongs to the next
                // syllable, never to the preceding consonant.
                if (mark == 0x1031 && hasFinal) {
                    pending.add(mark);
                    i++;
                    break;
                }
                marks.add(mark);
                if (isFinal(mark)) hasFinal = true;
                i++;
            }

            // A kinzi (nga + asat + virama) can follow the first consonant's
            // medials in visual keyboard input. Keep its base and any stacked
            // consonants in the same logical cluster before emitting medials.
            while (i + 3 < cps.length && cps[i] == 0x1004
                    && cps[i + 1] == 0x103A && cps[i + 2] == 0x1039
                    && isBase(cps[i + 3])) {
                cluster.appendCodePoint(cps[i++]);
                cluster.appendCodePoint(cps[i++]);
                cluster.appendCodePoint(cps[i++]);
                cluster.appendCodePoint(cps[i++]);
                while (i + 1 < cps.length && cps[i] == 0x1039 && isBase(cps[i + 1])) {
                    cluster.appendCodePoint(cps[i++]);
                    cluster.appendCodePoint(cps[i++]);
                }
                while (i < cps.length && isCombiningMark(cps[i])) {
                    int mark = cps[i++];
                    if (mark == 0x1031 && hasFinal) {
                        pending.add(mark);
                        break;
                    }
                    marks.add(mark);
                    if (isFinal(mark)) hasFinal = true;
                }
            }

            marks.sort((a, b) -> Integer.compare(rank(a), rank(b)));
            for (int mark : marks) cluster.appendCodePoint(mark);
            out.append(cluster);
        }
        appendSorted(out, pending);
        return out.toString();
    }

    private static void appendSorted(StringBuilder out, java.util.List<Integer> marks) {
        marks.sort((a, b) -> Integer.compare(rank(a), rank(b)));
        for (int mark : marks) out.appendCodePoint(mark);
        marks.clear();
    }

    private static boolean containsFinal(java.util.List<Integer> marks) {
        for (int mark : marks) if (isFinal(mark)) return true;
        return false;
    }

    private static boolean isFinal(int cp) {
        return cp == 0x1036 || cp == 0x103A || cp == 0x1037 || cp == 0x1038;
    }

    private static int rank(int cp) {
        if (cp == 0x103B) return 1; // medial ya
        if (cp == 0x103C) return 2; // medial ra
        if (cp == 0x103D) return 3; // medial wa
        if (cp == 0x103E) return 4; // medial ha
        if (cp == 0x1031) return 5; // Thawetho
        if (cp == 0x102D || cp == 0x102E) return 6;
        if (cp == 0x102F || cp == 0x1030) return 7;
        if (cp == 0x102B || cp == 0x102C) return 8;
        if (cp == 0x1032) return 9;
        if (cp == 0x1036) return 10;
        if (cp == 0x103A) return 11;
        if (cp == 0x1037) return 12;
        if (cp == 0x1038) return 13;
        return 100;
    }

    private static boolean isCombiningMark(int cp) {
        return cp == 0x1031
                || (cp >= 0x102B && cp <= 0x1032)
                || (cp >= 0x1036 && cp <= 0x1038)
                || (cp >= 0x103A && cp <= 0x103E);
    }

    private static boolean isBase(int cp) {
        return cp >= 0x1000 && cp <= 0x102A;
    }

    private static boolean isMyanmarRunCodePoint(int cp) {
        return isBase(cp) || cp == 0x1039 || isCombiningMark(cp);
    }
}
