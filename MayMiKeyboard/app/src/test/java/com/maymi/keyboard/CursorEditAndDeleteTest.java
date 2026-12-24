package com.maymi.keyboard;

import org.junit.Test;
import static org.junit.Assert.*;

public class CursorEditAndDeleteTest {
    private static String backspace(String text, int cursor) {
        String before = text.substring(0, cursor);
        int start = CursorEditUtils.previousDeletionStart(before);
        if (start < 0) return text;
        return text.substring(0, start) + text.substring(cursor);
    }

    @Test public void selectAllThenBackspaceClearsAndTypingStartsFresh() {
        String editor = "အရင်စာသား မင်္ဂလာပါ";
        editor = CursorEditUtils.deleteRange(editor, 0, editor.length());
        assertEquals("", editor);
        editor = CursorEditUtils.insertAtCursor(editor, 0, "မင်္ဂလာပါ");
        assertEquals("မင်္ဂလာပါ", editor);
    }

    @Test public void typingAtMiddleCursorPreservesBothSides() {
        String editor = "မင်္ဂလာပါ";
        int cursor = "မင်္ဂလာ".length();
        editor = CursorEditUtils.insertAtCursor(editor, cursor, "နေကောင်းလား");
        assertEquals("မင်္ဂလာနေကောင်းလားပါ", editor);
    }

    @Test public void stackedConjunctNeverLeavesOrphanVirama() {
        String editor = "မေတ္တာ";
        editor = backspace(editor, editor.length());
        assertEquals("မေတ္တ", editor);
        editor = backspace(editor, editor.length());
        assertEquals("မေတ", editor);
        assertFalse(editor.indexOf('\u1039') >= 0);
    }

    @Test public void kinziInsideMyanmarWordNeverLeavesOrphanSigns() {
        String editor = "သင်္ကေတ";
        int attempts = 0;
        while (editor.indexOf('\u1039') >= 0 && attempts++ < 6) {
            editor = backspace(editor, editor.length());
        }
        assertEquals("သ", editor);
        assertFalse(editor.indexOf('\u1039') >= 0);
        assertFalse(editor.indexOf('\u103A') >= 0);
    }

    @Test public void englishDeletesOneCharacterAtCursor() {
        String editor = "Hello";
        editor = backspace(editor, editor.length());
        assertEquals("Hell", editor);
    }

    @Test public void familyEmojiDeletesAsOneGrapheme() {
        String family = "👨‍👩‍👧‍👦";
        String editor = "A" + family + "B";
        int cursor = ("A" + family).length();
        editor = backspace(editor, cursor);
        assertEquals("AB", editor);
    }
}
