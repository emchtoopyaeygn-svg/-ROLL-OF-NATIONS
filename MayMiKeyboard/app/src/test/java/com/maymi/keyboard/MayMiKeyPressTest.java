package com.maymi.keyboard;

import static org.junit.Assert.*;

import android.inputmethodservice.InputMethodService;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.EditorInfo;
import android.text.InputType;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class MayMiKeyPressTest {
    private static final class RecordingConnection implements java.lang.reflect.InvocationHandler {
        final StringBuilder committed = new StringBuilder();
        final List<String> calls = new ArrayList<>();

        InputConnection proxy() {
            return (InputConnection) Proxy.newProxyInstance(
                    InputConnection.class.getClassLoader(),
                    new Class<?>[]{InputConnection.class}, this);
        }

        @Override public Object invoke(Object proxy, java.lang.reflect.Method method, Object[] args) {
            String name = method.getName();
            calls.add(name);
            if ("commitText".equals(name) || "setComposingText".equals(name)) {
                if (args != null && args.length > 0 && args[0] != null) committed.append(args[0]);
                return true;
            }
            if ("getTextBeforeCursor".equals(name) || "getTextAfterCursor".equals(name)) return "";
            if (method.getReturnType() == boolean.class) return true;
            if (method.getReturnType() == int.class) return 0;
            if (method.getReturnType() == long.class) return 0L;
            return null;
        }
    }

    private static void attachConnection(MayMiImeService service, InputConnection connection) throws Exception {
        Field field = InputMethodService.class.getDeclaredField("mInputConnection");
        field.setAccessible(true);
        field.set(service, connection);
    }

    private static View find(View view, String textOrDescription) {
        if (view == null) return null;
        if (view.getContentDescription() != null
                && textOrDescription.contentEquals(view.getContentDescription())) return view;
        if (view instanceof TextView
                && textOrDescription.contentEquals(((TextView) view).getText())) return view;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = find(group.getChildAt(i), textOrDescription);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void tap(View view) {
        if (view == null) throw new AssertionError("Expected keyboard key was not created");
        view.layout(0, 0, 220, 100);
        long now = android.os.SystemClock.uptimeMillis();
        view.dispatchTouchEvent(MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, 110, 50, 0));
        view.dispatchTouchEvent(MotionEvent.obtain(now, now + 40, MotionEvent.ACTION_UP, 110, 50, 0));
    }

    @Test public void myanmarKeyAndSpaceCommitTextOnActionUp() throws Exception {
        MayMiImeService service = Robolectric.buildService(MayMiImeService.class).create().get();
        RecordingConnection recording = new RecordingConnection();
        attachConnection(service, recording.proxy());
        View root = service.onCreateInputView();

        tap(find(root, "ဆ"));
        assertTrue("Myanmar key press must reach InputConnection",
                recording.committed.toString().contains("ဆ"));

        tap(find(root, "မြန်မာ"));
        assertTrue("Spacebar tap must commit a space",
                recording.committed.toString().contains(" "));
    }

    @Test public void horizontalSpacebarSwipeMovesCursorInsteadOfSwitchingLanguageOrTypingSpace() throws Exception {
        MayMiImeService service = Robolectric.buildService(MayMiImeService.class).create().get();
        RecordingConnection recording = new RecordingConnection();
        attachConnection(service, recording.proxy());
        View root = service.onCreateInputView();
        View spacebar = find(root, "မြန်မာ");
        assertNotNull("Spacebar must be present", spacebar);
        spacebar.layout(0, 0, 220, 100);
        recording.calls.clear();
        long now = android.os.SystemClock.uptimeMillis();
        spacebar.dispatchTouchEvent(MotionEvent.obtain(now, now,
                MotionEvent.ACTION_DOWN, 100, 50, 0));
        spacebar.dispatchTouchEvent(MotionEvent.obtain(now, now + 30,
                MotionEvent.ACTION_MOVE, 140, 50, 0));
        spacebar.dispatchTouchEvent(MotionEvent.obtain(now, now + 60,
                MotionEvent.ACTION_UP, 140, 50, 0));
        assertTrue("Horizontal spacebar swipe must move the editor cursor",
                recording.calls.contains("sendKeyEvent"));
        assertFalse("Trackpad swipe must not insert a space",
                recording.committed.toString().contains(" "));
    }

    @Test public void backspaceAndEnterDispatchToInputConnection() throws Exception {
        MayMiImeService service = Robolectric.buildService(MayMiImeService.class).create().get();
        RecordingConnection recording = new RecordingConnection();
        attachConnection(service, recording.proxy());
        View root = service.onCreateInputView();

        tap(find(root, "Backspace"));
        assertTrue("Backspace must dispatch a delete operation",
                recording.calls.contains("deleteSurroundingText")
                        || recording.calls.contains("deleteSurroundingTextInCodePoints"));

        recording.calls.clear();
        View enter = find(root, "Enter");
        if (enter == null) enter = find(root, "ရိုက်သွင်းရန်");
        tap(enter);
        assertTrue("Enter must dispatch to InputConnection; calls were: "+recording.calls,
                !recording.calls.isEmpty());
    } 
    @Test public void multilineEnterCommitsOneRealNewlineCharacter() throws Exception {
        MayMiImeService service = Robolectric.buildService(MayMiImeService.class).create().get();
        RecordingConnection recording = new RecordingConnection();
        attachConnection(service, recording.proxy());

        EditorInfo editorInfo = new EditorInfo();
        editorInfo.inputType = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE;
        editorInfo.imeOptions = EditorInfo.IME_ACTION_NONE | EditorInfo.IME_FLAG_NO_ENTER_ACTION;
        Field editorField = InputMethodService.class.getDeclaredField("mInputEditorInfo");
        editorField.setAccessible(true);
        editorField.set(service, editorInfo);

        java.lang.reflect.Method enter = MayMiImeService.class.getDeclaredMethod("enterActionInternal");
        enter.setAccessible(true);
        enter.invoke(service);

        assertEquals("multiline Enter must commit exactly one character", 1, recording.committed.length());
        assertEquals("multiline Enter must commit LF (U+000A)", 10, recording.committed.charAt(0));
        assertFalse("Enter must never commit the literal backslash+n pair",
                recording.committed.toString().contains("\\n"));
    }

}
