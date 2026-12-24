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
@Config(sdk = 33)
public class MayMiImeLayoutTest {

    @Test public void keyboardModesMeasureOnCompactAndLargeScreens() throws Exception {
        verifyConfiguration("w360dp-h640dp", 360, 640);
        verifyConfiguration("w412dp-h915dp", 412, 915);
        verifyConfiguration("w640dp-h360dp-land", 640, 360);
    }

    @Test public void shiftedMyanmarThirdRowUsesRequestedKeyWeightsAndReadableAutoSize() throws Exception {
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

            LinearLayout panel = activeBody(service);
            LinearLayout row = (LinearLayout) panel.getChildAt(4);
            String[] expected = {"ဍ", "ဏ္ဍ", "ဋ", "၎", "ဩ", "ဪ", "ဦ", "ဧ", "ဤ"};
            
            assertEquals(8.85f, row.getWeightSum(), 0.001f);
            assertEquals(expected.length, row.getChildCount());
            float[] expectedWeights = {1.0f, 1.0f, 0.90f, 0.90f, 1.0f, 1.35f, 0.90f, 0.90f, 0.90f};
            for (int i = 0; i < expected.length; i++) {
                android.widget.TextView key = (android.widget.TextView) row.getChildAt(i);
                LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) key.getLayoutParams();
                assertEquals(expected[i], key.getText().toString());
                assertEquals("requested weight for " + expected[i], expectedWeights[i], params.weight, 0.001f);
                assertEquals("minimum font size for " + expected[i], Math.round(16 * key.getResources().getDisplayMetrics().density),
                        androidx.core.widget.TextViewCompat.getAutoSizeMinTextSize(key));
                assertEquals("maximum font size for " + expected[i], Math.round(21 * key.getResources().getDisplayMetrics().density),
                        androidx.core.widget.TextViewCompat.getAutoSizeMaxTextSize(key));
            }
        } finally {
            controller.destroy();
        }
    }

    private static LinearLayout activeBody(MayMiImeService service) throws Exception {
        FrameLayout container=(FrameLayout)getField(service,"keyboardBodyContainer");
        for(int i=0;i<container.getChildCount();i++){
            View mode=container.getChildAt(i);
            if(mode.getVisibility()!=View.VISIBLE || !(mode instanceof FrameLayout))continue;
            FrameLayout frame=(FrameLayout)mode;
            for(int j=0;j<frame.getChildCount();j++){
                View layer=frame.getChildAt(j);
                if(layer.getVisibility()!=View.VISIBLE)continue;
                if(layer instanceof FrameLayout)return (LinearLayout)((FrameLayout)layer).getChildAt(0);
                if(layer instanceof LinearLayout)return (LinearLayout)layer;
            }
        }
        throw new AssertionError("No active cached keyboard body");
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
                // Toolbar structure and its individual weights are covered by
                // MayMiKeyboardErgonomicsTest. This test focuses on measuring
                // the complete keyboard across modes and screen configurations.
            }
        } finally {
            controller.destroy();
        }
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
        assertTreeHasUsableBounds(keyboardPanel,true);
        assertNoSiblingOverlap(keyboardPanel);
    }

    private void assertTreeHasUsableBounds(View view,boolean ancestorsVisible) {
        boolean visible=ancestorsVisible&&view.getVisibility()==View.VISIBLE;
        ViewGroup.LayoutParams params = view.getLayoutParams();
        // A zero-height placeholder is an intentional layout primitive (for example,
        // the collapsed idle suggestion strip in landscape), not a rendered key.
        boolean intentionalZeroHeight = params != null && params.height == 0;
        boolean rendered = visible && !intentionalZeroHeight;
        if (rendered) {
            assertTrue("visible view has zero width: " + view.getClass().getSimpleName(), view.getMeasuredWidth() > 0);
            assertTrue("visible view has zero height: " + view.getClass().getSimpleName(), view.getMeasuredHeight() > 0);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) assertTreeHasUsableBounds(group.getChildAt(i),visible);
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
