package com.maymi.keyboard;

import static org.junit.Assert.*;

import android.content.res.Configuration;
import android.inputmethodservice.InputMethodService;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.inputmethod.EditorInfo;
import android.widget.TextView;
import android.widget.LinearLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;

/** Regression coverage for landscape IME creation and game-chat fullscreen extraction. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "land-hdpi")
public class MayMiLandscapeCrashTest {

    @Test public void landscapeLifecycleRendersKeyboardWithoutRecoveryState() throws Exception {
        ServiceController<MayMiImeService> controller =
                Robolectric.buildService(MayMiImeService.class).create();
        try {
            MayMiImeService service = controller.get();
            // ServiceController.create() invokes InputMethodService.onCreate().
            View root = service.onCreateInputView();
            assertNotNull("input view must be created", root);

            service.onStartInputView(new EditorInfo(), false);
            Configuration landscape = new Configuration(service.getResources().getConfiguration());
            landscape.orientation = Configuration.ORIENTATION_LANDSCAPE;
            service.onConfigurationChanged(landscape);

            assertFalse("fullscreen extract mode must stay disabled",
                    service.onEvaluateFullscreenMode());
            assertNull("Android extract editor must not create the white OK bar",
                    service.onCreateExtractTextView());

            assertEquals("test must exercise landscape resource configuration",
                    Configuration.ORIENTATION_LANDSCAPE,
                    service.getResources().getConfiguration().orientation);

            // Measure and lay out the real IME host before inspecting any child bounds.
            root.measure(View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(480, View.MeasureSpec.AT_MOST));
            root.layout(0, 0, root.getMeasuredWidth(), root.getMeasuredHeight());
            assertTrue("IME root must have positive width", root.getMeasuredWidth() > 0);
            assertTrue("IME root must have positive height", root.getMeasuredHeight() > 0);

            View panel = getField(service, "panel");
            assertNotNull("keyboard panel must remain attached", panel);
            assertTrue("keyboard panel must contain its normal controls",
                    panel instanceof ViewGroup && ((ViewGroup) panel).getChildCount() > 0);
            assertNoRecoveryPlaceholder(panel);
            assertEquals("keyboard panel must remain visible inside the IME host",
                    View.VISIBLE, panel.getVisibility());
            assertTrue("landscape keyboard panel must have positive width",
                    panel.getMeasuredWidth() > 0);
            assertTrue("landscape keyboard panel must have positive height",
                    panel.getMeasuredHeight() > 0);

            View candidates = getField(service, "candidates");
            assertEquals("idle landscape suggestion strip must collapse to 0dp",
                    0, candidates.getLayoutParams().height);
            java.lang.reflect.Method keyDp = MayMiImeService.class.getDeclaredMethod("keyDp", int.class);
            keyDp.setAccessible(true);
            int expectedRowHeight = (Integer) keyDp.invoke(service, 34);
            assertTrue("compact 34dp character row must render with measurable key labels",
                    hasCompactCharacterRow(panel, expectedRowHeight));

        } finally {
            controller.destroy();
        }
    }

    @Test public void keyDpUsesSafePositiveDensityInLandscape() throws Exception {
        ServiceController<MayMiImeService> controller =
                Robolectric.buildService(MayMiImeService.class).create();
        try {
            MayMiImeService service = controller.get();
            java.lang.reflect.Method method =
                    MayMiImeService.class.getDeclaredMethod("keyDp", int.class);
            method.setAccessible(true);
            int result = (Integer) method.invoke(service, 34);
            assertTrue("key height must remain positive", result > 0);
        } finally {
            controller.destroy();
        }
    }

    private static View getField(MayMiImeService service, String name) throws Exception {
        java.lang.reflect.Field field = MayMiImeService.class.getDeclaredField(name);
        field.setAccessible(true);
        return (View) field.get(service);
    }

    private static void assertNoRecoveryPlaceholder(View view) {
        if (view instanceof TextView) {
            assertFalse("IME must not enter the recovery placeholder state",
                    ((TextView) view).getText().toString().contains("ကီးဘုတ် ပြန်လည်စတင်နေသည်"));
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                assertNoRecoveryPlaceholder(group.getChildAt(i));
            }
        }
    }
    private static boolean hasCompactCharacterRow(View view, int expectedHeight) {
        if (view instanceof ViewGroup) {
            ViewGroup row = (ViewGroup) view;
            int compactVisibleTextKeys = 0;
            for (int i = 0; i < row.getChildCount(); i++) {
                View child = row.getChildAt(i);
                if (child instanceof TextView && child.getVisibility() == View.VISIBLE
                        && ((TextView) child).getText().length() > 0) {
                    ViewGroup.LayoutParams keyParams = child.getLayoutParams();
                    if (keyParams != null && keyParams.height == expectedHeight) {
                        compactVisibleTextKeys++;
                    }
                }
            }
            // Verify the actual key cells, not the wrapper row: the first Myanmar
            // number row intentionally has a 37dp wrapper around 34dp key cells.
            if (compactVisibleTextKeys >= 5) return true;
            for (int i = 0; i < row.getChildCount(); i++) {
                if (hasCompactCharacterRow(row.getChildAt(i), expectedHeight)) return true;
            }
        }
        return false;
    }

    private static boolean hasMeasuredTextLabel(View view) {
        if (view instanceof TextView) {
            TextView label = (TextView) view;
            return label.getVisibility() == View.VISIBLE
                    && label.getMeasuredWidth() > 0
                    && label.getMeasuredHeight() > 0
                    && label.getTextSize() > 0;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                if (hasMeasuredTextLabel(group.getChildAt(i))) return true;
            }
        }
        return false;
    }

    private static void setBoolean(Object target, String name, boolean value) throws Exception {
        java.lang.reflect.Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.setBoolean(target, value);
    }

    private static void invokeRebuild(Object target) throws Exception {
        java.lang.reflect.Method method = target.getClass().getDeclaredMethod("rebuild");
        method.setAccessible(true);
        method.invoke(target);
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        java.lang.reflect.Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

}
