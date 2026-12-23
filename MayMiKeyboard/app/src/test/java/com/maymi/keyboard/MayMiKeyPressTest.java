package com.maymi.keyboard;

import static org.junit.Assert.assertTrue;

import android.inputmethodservice.InputMethodService;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputConnection;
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
@Config(sdk = 28)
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

    @Test public void backspaceAndEnterDispatchToInputConnection() throws Exception {
        MayMiImeService service = Robolectric.buildService(MayMiImeService.class).create().get();
        RecordingConnection recording = new RecordingConnection();
        attachConnection(service, recording.proxy());
        View root = service.onCreateInputView();

        tap(find(root, "Backspace"));
        assertTrue("Backspace must dispatch a delete operation",
                recording.calls.contains("deleteSurroundingText")
                        || recording.calls.contains("deleteSurroundingTextInCodePoints"));

        tap(find(root, "Enter"));
        assertTrue("Enter must dispatch an editor action, key event, or newline text",
                recording.calls.contains("performEditorAction")
                        || recording.calls.contains("sendKeyEvent")
                        || recording.calls.contains("commitText"));
    }
}
