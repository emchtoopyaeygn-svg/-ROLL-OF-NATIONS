package com.maymi.keyboard;

import org.junit.Test;
import static org.junit.Assert.*;

public class MyanmarDirectCommitPolicyTest {
    private String simulateDirectCommit(String input) {
        StringBuilder editor = new StringBuilder();
        StringBuilder active = new StringBuilder();
        boolean pendingE = false;
        for (int i = 0; i < input.length();) {
            int cp = input.codePointAt(i);
            String unit = new String(Character.toChars(cp));
            if (Character.isWhitespace(cp) || cp == 0x104A || cp == 0x104B) {
                editor.append(unit);
                active.setLength(0);
                pendingE = false;
                i += Character.charCount(cp);
                continue;
            }
            if (MyanmarDirectCommitPolicy.startsNewSyllable(active, unit, pendingE)) {
                active.setLength(0);
                pendingE = false;
            }
            int replaceLength = active.length();
            String prefix = null;
            if (MyanmarDirectCommitPolicy.shouldPromoteTrailingBase(active, cp)) {
                int split = MyanmarDirectCommitPolicy.lastBaseStart(active);
                prefix = active.substring(0, split);
                String trailing = active.substring(split);
                active.setLength(0);
                active.append(trailing);
            }
            int previousLength = prefix == null ? active.length() : replaceLength;
            pendingE = MyanmarComposingBuffer.append(active, unit, pendingE);
            if (previousLength > 0) editor.setLength(editor.length() - previousLength);
            if (prefix != null) editor.append(prefix);
            editor.append(active);
            i += Character.charCount(cp);
        }
        return editor.toString();
    }

    @Test public void directCommitPreservesLongMyanmarSentence() {
        String value = "မင်းနဲ့ စာရိုက်ရင်းပျက်တာ";
        assertEquals(value, simulateDirectCommit(value));
    }
    @Test public void directCommitPreservesPreposedAndVowelOrdering() {
        assertEquals("ပြောင်းလဲ", simulateDirectCommit("ပြောင်းလဲ"));
        assertEquals("သုံး", simulateDirectCommit("သုံး"));
    }
    @Test public void directCommitPreservesKinziAndStacking() {
        assertEquals("သင်္ကေတ", simulateDirectCommit("သင်္ေကတ"));
    }
    @Test public void directCommitPreservesPreviouslyReportedSyllableSequence() {
        assertEquals("ခုနကဆို", simulateDirectCommit("ခုနကဆို"));
    }
}
