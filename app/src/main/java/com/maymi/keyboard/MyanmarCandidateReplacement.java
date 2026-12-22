package com.maymi.keyboard;

/** Guards candidate replacement against stale text or a moved editor cursor. */
final class MyanmarCandidateReplacement {
    private MyanmarCandidateReplacement() {}

    static boolean matchesTypedSuffix(CharSequence textBeforeCursor, String typedBuffer) {
        if (typedBuffer == null || typedBuffer.isEmpty()) return true;
        if (textBeforeCursor == null || textBeforeCursor.length() < typedBuffer.length()) {
            return false;
        }
        int start = textBeforeCursor.length() - typedBuffer.length();
        for (int i = 0; i < typedBuffer.length(); i++) {
            if (textBeforeCursor.charAt(start + i) != typedBuffer.charAt(i)) return false;
        }
        return true;
    }
}
