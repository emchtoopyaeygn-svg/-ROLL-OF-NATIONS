package com.maymi.keyboard;

import static org.junit.Assert.*;

import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class MayMiEnglishLayoutTest {

    @Test public void englishModeRendersThreeRowsAndBottomWithoutReservedSpacer() throws Exception {
        ServiceController<MayMiImeService> controller =
                Robolectric.buildService(MayMiImeService.class).create();
        try {
            MayMiImeService service = controller.get();
            FrameLayout root = (FrameLayout) service.onCreateInputView();
            setBoolean(service, "english", true);
            setBoolean(service, "symbols", false);
            setBoolean(service, "shift", false);
            setBoolean(service, "paliMode", false);
            setString(service, "typedBuffer", "");
            invokeRebuild(service);

            float density = root.getResources().getDisplayMetrics().density;
            int width = Math.round(360 * density);
            int height = Math.round(720 * density);
            root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.AT_MOST));
            root.layout(0, 0, root.getMeasuredWidth(), root.getMeasuredHeight());

            LinearLayout shell = (LinearLayout) getField(service, "panel");
            assertEquals("Keyboard shell remains wrap-content", ViewGroup.LayoutParams.WRAP_CONTENT,
                    shell.getLayoutParams().height);
            assertEquals("Persistent toolbar, separator, suggestions and cached body",4,shell.getChildCount());
            LinearLayout panel = activeBody(service);
            assertEquals("English cache contains three rows, three gaps and bottom row",7,panel.getChildCount());

            View toolbar = shell.getChildAt(0);
            assertEquals(View.VISIBLE, toolbar.getVisibility());
            assertEquals(dp(root, 50), toolbar.getMeasuredHeight());

            View suggestions = shell.getChildAt(2);
            assertEquals("Idle English suggestions must be fully collapsed", View.GONE,
                    suggestions.getVisibility());
            assertEquals(0, suggestions.getMeasuredHeight());

            LinearLayout row1 = (LinearLayout) panel.getChildAt(0);
            LinearLayout row2 = (LinearLayout) panel.getChildAt(2);
            LinearLayout row3 = (LinearLayout) panel.getChildAt(4);
            LinearLayout bottom = (LinearLayout) panel.getChildAt(6);

            assertEnglishRow(row1, "qwertyuiop", root);
            assertEnglishRow(row2, "asdfghjkl", root);
            assertEquals(View.VISIBLE, row3.getVisibility());
            assertEquals(dp(root, 54), row3.getMeasuredHeight());
            assertEquals("Third row contains Shift, seven letters, and Backspace",
                    9, row3.getChildCount());
            assertEquals(View.VISIBLE, row3.getChildAt(0).getVisibility());
            assertEquals("Shift / Caps Lock", row3.getChildAt(0).getContentDescription());
            for (int i = 0; i < 7; i++) {
                View key = row3.getChildAt(i + 1);
                assertEquals(View.VISIBLE, key.getVisibility());
                assertTrue(key instanceof TextView);
                assertEquals(String.valueOf("zxcvbnm".charAt(i)), ((TextView) key).getText().toString());
                assertEquals(dp(root, 54), key.getMeasuredHeight());
            }
            assertEquals(View.VISIBLE, row3.getChildAt(8).getVisibility());
            assertEquals("Backspace", row3.getChildAt(8).getContentDescription());
            assertEquals(dp(root, 54), row3.getChildAt(8).getMeasuredHeight());

            assertEquals(View.VISIBLE, bottom.getVisibility());
            assertTrue("Bottom row must have a measured height", bottom.getMeasuredHeight() > 0);
            assertEquals(dp(root, 48), bottom.getMeasuredHeight());
            assertTrue("English spacebar label must be visible", containsText(bottom, "English"));
            assertEquals("Bottom row must include six controls", 6, bottom.getChildCount());

            // The only direct children between keyboard rows are the intentional
            // 4dp row gaps. There must be no 18dp/20dp reserved fourth-row spacer.
            int[] gapIndices = {1, 3, 5};
            for (int index : gapIndices) {
                View gap = panel.getChildAt(index);
                assertEquals(View.VISIBLE, gap.getVisibility());
                assertEquals(dp(root, 4), gap.getMeasuredHeight());
            }
            for (int index : new int[]{0, 2, 4}) {
                View row = panel.getChildAt(index);
                assertEquals(View.VISIBLE, row.getVisibility());
                assertTrue("English row " + index + " must be measured", row.getMeasuredHeight() > 0);
                assertEquals(dp(root, 54), row.getMeasuredHeight());
            }
            FrameLayout bodyContainer=(FrameLayout)getField(service,"keyboardBodyContainer");
            assertEquals("Keyboard body keeps its fixed cached height",
                    dp(root,56*4+12+48),bodyContainer.getMeasuredHeight());

            // Active suggestion content may occupy exactly 38dp, never the old
            // 42dp spacer. The idle state above remains fully collapsed.
            Method showSuggestions = MayMiImeService.class.getDeclaredMethod(
                    "setCandidatesStripVisible", boolean.class);
            showSuggestions.setAccessible(true);
            showSuggestions.invoke(service, true);
            root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.AT_MOST));
            root.layout(0, 0, root.getMeasuredWidth(), root.getMeasuredHeight());
            assertEquals(View.VISIBLE, suggestions.getVisibility());
            assertEquals(dp(root, 38), suggestions.getMeasuredHeight());
        } finally {
            controller.destroy();
        }
    }

    private static LinearLayout activeBody(MayMiImeService service) throws Exception {
        FrameLayout container = (FrameLayout) getField(service, "keyboardBodyContainer");
        for (int i=0;i<container.getChildCount();i++) {
            View mode=container.getChildAt(i);
            if(mode.getVisibility()==View.VISIBLE && mode instanceof FrameLayout) {
                FrameLayout frame=(FrameLayout)mode;
                for(int j=0;j<frame.getChildCount();j++) {
                    View layer=frame.getChildAt(j);
                    if(layer.getVisibility()==View.VISIBLE && layer instanceof FrameLayout)
                        return (LinearLayout)((FrameLayout)layer).getChildAt(0);
                    if(layer.getVisibility()==View.VISIBLE && layer instanceof LinearLayout)
                        return (LinearLayout)layer;
                }
            }
        }
        throw new AssertionError("No active cached keyboard body");
    }
    private static void assertEnglishRow(LinearLayout row, String letters, View root) {
        assertEquals(View.VISIBLE, row.getVisibility());
        assertTrue("English row has no height", row.getMeasuredHeight() > 0);
        assertEquals(dp(root, 54), row.getMeasuredHeight());
        assertEquals(letters.length(), row.getChildCount());
        for (int i = 0; i < letters.length(); i++) {
            View key = row.getChildAt(i);
            assertEquals(View.VISIBLE, key.getVisibility());
            assertTrue("Key " + letters.charAt(i) + " has no measured height", key.getMeasuredHeight() > 0);
            assertEquals(dp(root, 54), key.getMeasuredHeight());
            assertTrue("Missing key label " + letters.charAt(i),
                    key instanceof TextView && ((TextView) key).getText().toString()
                            .equals(String.valueOf(letters.charAt(i))));
        }
    }

    private static boolean containsText(View view, String value) {
        if (view instanceof TextView && value.contentEquals(((TextView) view).getText())) return true;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++)
                if (containsText(group.getChildAt(i), value)) return true;
        }
        return false;
    }

    private static int dp(View view, float value) {
        return Math.round(value * view.getResources().getDisplayMetrics().density);
    }

    private static Object getField(Object target, String name) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    private static void setBoolean(Object target, String name, boolean value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.setBoolean(target, value);
    }

    private static void setString(Object target, String name, String value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static void invokeRebuild(Object target) throws Exception {
        Method method = target.getClass().getDeclaredMethod("rebuild");
        method.setAccessible(true);
        method.invoke(target);
    }
}
