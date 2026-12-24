package com.maymi.keyboard;

import static org.junit.Assert.*;

import android.content.Context;
import android.widget.EditText;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class CursorEditAndDeleteTest {

    @Test public void selectAllClearResetsBuffersAndAllowsFreshMyanmarTyping() throws Exception {
        Context context=org.robolectric.RuntimeEnvironment.getApplication();
        EditText editor=new EditText(context);
        editor.setText("မင်္ဂလာပါ");
        editor.setFocusable(true);
        editor.setFocusableInTouchMode(true);
        InputConnection ic=editor.onCreateInputConnection(new EditorInfo());
        editor.selectAll();
        assertEquals(0,editor.getSelectionStart());
        assertEquals(editor.getText().length(),editor.getSelectionEnd());
        ic.beginBatchEdit();
        try{ic.commitText("",1);}finally{ic.endBatchEdit();}
        assertEquals("",editor.getText().toString());

        MayMiImeService service=Robolectric.buildService(MayMiImeService.class).create().get();
        try{
            Field builder=MayMiImeService.class.getDeclaredField("activeSyllableBuilder");
            builder.setAccessible(true);
            ((StringBuilder)builder.get(service)).append("မင်္");
            Field pending=MayMiImeService.class.getDeclaredField("hasPendingThawetho");
            pending.setAccessible(true);pending.setBoolean(service,true);
            Method clear=MayMiImeService.class.getDeclaredMethod("clearEditingBuffers");
            clear.setAccessible(true);clear.invoke(service);
            assertEquals(0,((StringBuilder)builder.get(service)).length());
            assertFalse(pending.getBoolean(service));
            ic.commitText("မင်္ဂလာပါ",1);
            assertEquals("မင်္ဂလာပါ",editor.getText().toString());
        }finally{service.onDestroy();}
    }

    @Test public void typingAtMiddleCursorPreservesTextOnBothSides(){
        EditText editor=new EditText(org.robolectric.RuntimeEnvironment.getApplication());
        editor.setText("မင်္ဂလာပါ");
        editor.setFocusable(true);
        editor.setFocusableInTouchMode(true);
        InputConnection ic=editor.onCreateInputConnection(new EditorInfo());
        editor.setSelection("မင်္ဂလာ".length());
        ic.beginBatchEdit();
        try{ic.commitText("နေကောင်းလား",1);}finally{ic.endBatchEdit();}
        assertEquals("မင်္ဂလာနေကောင်းလားပါ",editor.getText().toString());
    }

    @Test public void backspaceBoundaryKeepsMyanmarStackAndKinziTogether(){
        assertEquals(2,MayMiImeService.cursorDeleteCodePointCount("မေတ္တ"));
        assertEquals(3,MayMiImeService.cursorDeleteCodePointCount("သင်္"));
    }

    @Test public void backspaceBoundaryHandlesEnglishAndCompoundEmoji(){
        assertEquals(1,MayMiImeService.cursorDeleteCodePointCount("Hello"));
        String family="👨‍👩‍👧‍👦";
        assertEquals(family.codePointCount(0,family.length()),
                MayMiImeService.cursorDeleteCodePointCount(family));
        String flag="🇲🇲";
        assertEquals(2,MayMiImeService.cursorDeleteCodePointCount(flag));
    }

    @Test public void stackedPaliDeletionNeverLeavesOrphanVirama(){
        String text="မေတ္တာ";
        int first=MayMiImeService.cursorDeleteCodePointCount(text);
        int end=text.length();
        for(int i=0;i<first;i++)end-=Character.charCount(Character.codePointBefore(text,end));
        String afterFirst=text.substring(0,end);
        assertEquals("မေတ္တ",afterFirst);
        int second=MayMiImeService.cursorDeleteCodePointCount(afterFirst);
        end=afterFirst.length();
        for(int i=0;i<second;i++)end-=Character.charCount(Character.codePointBefore(afterFirst,end));
        String afterSecond=afterFirst.substring(0,end);
        assertEquals("မေတ",afterSecond);
        assertFalse(afterSecond.endsWith("\u1039"));
    }
}
