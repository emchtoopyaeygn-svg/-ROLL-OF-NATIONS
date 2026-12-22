package com.maymi.keyboard;

/**
 * Reorders Myanmar combining signs into the application's explicit Unicode
 * storage order. This is an input-method ordering policy, not a replacement
 * for Unicode NFC normalization.
 */
public final class MyanmarUnicodeOrder {
    private MyanmarUnicodeOrder() {}

    public static String canonicalize(String input) {
        if (input == null || input.isEmpty()) return input == null ? "" : input;
        StringBuilder output = new StringBuilder(input.length());
        int offset = 0;
        while (offset < input.length()) {
            int cp = input.codePointAt(offset);
            int width = Character.charCount(cp);
            if (!isMyanmarRunCodePoint(cp)) {
                output.appendCodePoint(cp);
                offset += width;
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
        int i = 0;
        StringBuilder pendingE = new StringBuilder();

        while (i < cps.length) {
            if (cps[i] == 0x1031 && hasBaseAhead(cps, i + 1)) {
                pendingE.appendCodePoint(cps[i++]);
                continue;
            }
            if (!isBase(cps[i])) {
                out.append(pendingE);
                pendingE.setLength(0);
                out.appendCodePoint(cps[i++]);
                continue;
            }

            StringBuilder cluster = new StringBuilder();

            cluster.appendCodePoint(cps[i++]);

            // Keep each stacked consonant sequence intact immediately after base.
            while (i + 1 < cps.length && cps[i] == 0x1039 && isBase(cps[i + 1])) {
                cluster.appendCodePoint(cps[i++]);
                cluster.appendCodePoint(cps[i++]);
            }

            java.util.ArrayList<Integer> marks = new java.util.ArrayList<>();
            for (int eOffset = 0; eOffset < pendingE.length();) {
                int e = pendingE.codePointAt(eOffset);
                marks.add(e);
                eOffset += Character.charCount(e);
            }
            pendingE.setLength(0);
            while (i < cps.length && isCombiningMark(cps[i])) {
                marks.add(cps[i++]);
            }

            // A kinzi belongs after its preceding base and before the following
            // consonant/stacked sequence; dependent marks follow that sequence.
            if (i + 3 < cps.length && cps[i] == 0x1004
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
                    marks.add(cps[i++]);
                }
            }

            marks.sort((a, b) -> Integer.compare(rank(a), rank(b)));
            for (int mark : marks) cluster.appendCodePoint(mark);
            out.append(cluster);
        }
        out.append(pendingE);
        return out.toString();
    }

    private static boolean hasBaseAhead(int[] cps, int from) {
        for (int i = from; i < cps.length; i++) {
            if (isBase(cps[i])) return true;
            if (!isCombiningMark(cps[i]) && cps[i] != 0x1039) return false;
        }
        return false;
    }

    private static int rank(int cp) {
        if (cp == 0x103B) return 1; // medial ya
        if (cp == 0x103C) return 2; // medial ra
        if (cp == 0x103D) return 3; // medial wa
        if (cp == 0x103E) return 4; // medial ha
        if (cp == 0x1031) return 5; // e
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
        return (cp >= 0x102B && cp <= 0x1032)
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
