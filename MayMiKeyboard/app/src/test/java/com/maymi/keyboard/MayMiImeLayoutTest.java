package com.maymi.keyboard;

import static org.junit.Assert.*;

import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class MayMiImeLayoutTest {

    @Test public void keyboardModesMeasureOnCompactAndLargeScreens() throws Exception {
        verifyConfiguration("w360dp-h640dp", 360, 640);
        verifyConfiguration("w412dp-h915dp", 412, 915);
        verifyConfiguration("w640dp-h360dp-land", 640, 360);
    }

    @Test public void shiftedMyanmarThirdRowUsesReadableAutoSizeAndRequestedWeights() throws Exception {
        RuntimeEnvironment.setQualifiers("w360dp-h640dp");
        ServiceController<MayMiImeService> controller =
                Robolectric.buildService(MayMiImeService.class).create();
        try {
            MayMiImeService service = controller.get();
            View root = service.onCreateInputView();
            setBoolean(service, "english", false);
            setBoolean(service, "symbols", false);
            setBoolean(service, "shift", true);
            invokeRebuild(service);

            LinearLayout panel = (LinearLayout) getField(service, "panel");
            LinearLayout row = (LinearLayout) panel.getChildAt(6);
            String[] expected = {"ဍ", "ဏ္ဍ", "ဋ", "၎", "ဩ", "ဪ", "ဦ", "ဧ", "ဤ"};
            float[] weights = {1.0f, 1.15f, 0.92f, 0.92f, 1.0f, 1.25f, 0.92f, 0.92f, 0.92f};
            assertEquals(9.0f, row.getWeightSum(), 0.001f);
            assertEquals(expected.length, row.getChildCount());
            for (int i = 0; i < expected.length; i++) {
                android.widget.TextView key = (android.widget.TextView) row.getChildAt(i);
                LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) key.getLayoutParams();
                assertEquals(expected[i], key.getText().toString());
                assertEquals("weight for " + expected[i], weights[i], params.weight, 0.001f);
                assertEquals("minimum font size for " + expected[i], Math.round(16 * key.getResources().getDisplayMetrics().density),
                        androidx.core.widget.TextViewCompat.getAutoSizeMinTextSize(key));
                assertEquals("maximum font size for " + expected[i], Math.round(21 * key.getResources().getDisplayMetrics().density),
                        androidx.core.widget.TextViewCompat.getAutoSizeMaxTextSize(key));
            }
        } finally {
            controller.destroy();
        }
    }

    private void verifyConfiguration(String qualifiers, int widthDp, int heightDp) throws Exception {
        RuntimeEnvironment.setQualifiers(qualifiers);
        ServiceController<MayMiImeService> controller =
                Robolectric.buildService(MayMiImeService.class).create();
        try {
            MayMiImeService service = controller.get();
            View root = service.onCreateInputView();
            assertNotNull(root);

            String[][] modes = {
                    {"english", "false", "symbols", "false"},
                    {"english", "true", "symbols", "false"},
                    {"english", "false", "symbols", "true"}
            };
            for (String[] mode : modes) {
                setBoolean(service, "english", Boolean.parseBoolean(mode[1]));
                setBoolean(service, "symbols", Boolean.parseBoolean(mode[3]));
                setBoolean(service, "shift", false);
                invokeRebuild(service);
                measureAndCheck(root, widthDp, heightDp);
                LinearLayout panel = (LinearLayout) getField(service, "panel");
                LinearLayout top = findFeatureToolbar(panel);
                assertNotNull("feature toolbar should exist", top);
                assertEquals("two feature tabs plus Settings", 3, top.getChildCount());
                LinearLayout.LayoutParams paliParams = (LinearLayout.LayoutParams) top.getChildAt(0).getLayoutParams();
                LinearLayout.LayoutParams handwritingParams = (LinearLayout.LayoutParams) top.getChildAt(1).getLayoutParams();
                LinearLayout.LayoutParams settingsParams = (LinearLayout.LayoutParams) top.getChildAt(2).getLayoutParams();
                assertEquals(1.0f, paliParams.weight, 0.001f);
                assertEquals(1.0f, handwritingParams.weight, 0.001f);
                assertEquals(0.0f, settingsParams.weight, 0.001f);
                assertEquals(paliParams.height, handwritingParams.height);
                assertEquals(Math.round(38 * RuntimeEnvironment.getApplication().getResources().getDisplayMetrics().density), settingsParams.width);
            }
        } finally {
            controller.destroy();
        }
    }

    private LinearLayout findFeatureToolbar(View view) {
        if (view instanceof LinearLayout) {
            LinearLayout candidate = (LinearLayout) view;
            if (candidate.getChildCount() == 3) {
                View first = candidate.getChildAt(0);
                View second = candidate.getChildAt(1);
                View third = candidate.getChildAt(2);
                if (first.getLayoutParams() instanceof LinearLayout.LayoutParams
                        && second.getLayoutParams() instanceof LinearLayout.LayoutParams
                        && third.getLayoutParams() instanceof LinearLayout.LayoutParams) {
                    LinearLayout.LayoutParams a = (LinearLayout.LayoutParams) first.getLayoutParams();
                    LinearLayout.LayoutParams b = (LinearLayout.LayoutParams) second.getLayoutParams();
                    LinearLayout.LayoutParams c = (LinearLayout.LayoutParams) third.getLayoutParams();
                    if (a.weight > 0 && b.weight > 0 && c.weight == 0) return candidate;
                }
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                LinearLayout found = findFeatureToolbar(group.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    private void measureAndCheck(View root, int widthDp, int heightDp) {
        float density = RuntimeEnvironment.getApplication().getResources().getDisplayMetrics().density;
        int width = Math.round(widthDp * density);
        int heightLimit = Math.round(heightDp * density);
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(heightLimit, View.MeasureSpec.AT_MOST));
        root.layout(0, 0, root.getMeasuredWidth(), root.getMeasuredHeight());
        int allowedHeight = heightLimit;
        android.content.res.Configuration config = RuntimeEnvironment.getApplication().getResources().getConfiguration();
        // InputMethodService's FrameLayout host may occupy the full available IME viewport.
        // The actual keyboard is the WRAP_CONTENT panel centered inside that host.
        View keyboardPanel = root instanceof ViewGroup && ((ViewGroup) root).getChildCount() > 0
                ? ((ViewGroup) root).getChildAt(0) : root;
        System.out.println("LAYOUT_DIAG screen=" + widthDp + "x" + heightDp + " density=" + density
                + " config=" + config.screenWidthDp + "x" + config.screenHeightDp + " orientation=" + config.orientation
                + " host=" + root.getMeasuredWidth() + "x" + root.getMeasuredHeight()
                + " panel=" + keyboardPanel.getMeasuredWidth() + "x" + keyboardPanel.getMeasuredHeight()
                + " allowed=" + allowedHeight + "px");
        assertTrue("keyboard panel height " + keyboardPanel.getMeasuredHeight() + "px exceeds available screen height " + allowedHeight
                        + "px (screen=" + widthDp + "x" + heightDp + "dp, density=" + density
                        + ", panel=" + keyboardPanel.getMeasuredWidth() + "x" + keyboardPanel.getMeasuredHeight() + "px)",
                keyboardPanel.getMeasuredHeight() <= allowedHeight);
        assertTreeHasUsableBounds(keyboardPanel);
        assertNoSiblingOverlap(keyboardPanel);
    }

    private void assertTreeHasUsableBounds(View view) {
        if (view.getVisibility() != View.GONE) {
            assertTrue("visible view has zero width: " + view.getClass().getSimpleName(), view.getMeasuredWidth() > 0);
            assertTrue("visible view has zero height: " + view.getClass().getSimpleName(), view.getMeasuredHeight() > 0);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) assertTreeHasUsableBounds(group.getChildAt(i));
        }
    }

    private void assertNoSiblingOverlap(View view) {
        if (!(view instanceof ViewGroup)) return;
        ViewGroup group = (ViewGroup) view;
        boolean horizontal = group instanceof LinearLayout
                && ((LinearLayout) group).getOrientation() == LinearLayout.HORIZONTAL;
        boolean vertical = group instanceof LinearLayout
                && ((LinearLayout) group).getOrientation() == LinearLayout.VERTICAL;
        if (horizontal || vertical) {
            int previousEnd = Integer.MIN_VALUE;
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                if (child.getVisibility() == View.GONE) continue;
                int start = horizontal ? child.getLeft() : child.getTop();
                int end = horizontal ? child.getRight() : child.getBottom();
                if (previousEnd != Integer.MIN_VALUE) assertTrue("overlapping sibling views", start >= previousEnd);
                previousEnd = end;
            }
        }
        for (int i = 0; i < group.getChildCount(); i++) assertNoSiblingOverlap(group.getChildAt(i));
    }

    private static void setBoolean(Object target, String name, boolean value) throws Exception {
        java.lang.reflect.Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.setBoolean(target, value);
    }

    private static Object getField(Object target, String name) throws Exception {
        java.lang.reflect.Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    private static void invokeRebuild(Object target) throws Exception {
        java.lang.reflect.Method method = target.getClass().getDeclaredMethod("rebuild");
        method.setAccessible(true);
        method.invoke(target);
    }
}
