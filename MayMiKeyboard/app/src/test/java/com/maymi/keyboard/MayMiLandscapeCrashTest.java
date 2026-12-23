package com.maymi.keyboard;

import static org.junit.Assert.*;

import android.content.res.Configuration;
import android.inputmethodservice.InputMethodService;
import android.view.View;
import android.view.ViewGroup;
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
@Config(sdk = 35, qualifiers = "land-hdpi")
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
            View panel = getField(service, "panel");
            assertNotNull("keyboard panel must remain attached", panel);
            assertTrue("keyboard panel must contain its normal controls",
                    panel instanceof ViewGroup && ((ViewGroup) panel).getChildCount() > 0);
            assertNoRecoveryPlaceholder(panel);
            assertEquals("keyboard panel must remain visible inside the IME host",
                    View.VISIBLE, panel.getVisibility());

            View candidates = getField(service, "candidates");
            assertEquals("idle landscape suggestion strip must collapse to 0dp",
                    0, candidates.getLayoutParams().height);
            setBoolean(service, "english", true);
            setBoolean(service, "symbols", false);
            setBoolean(service, "shift", false);
            LinearLayout testPanel = new LinearLayout(service);
            setField(service, "panel", testPanel);
            java.lang.reflect.Method addRow = MayMiImeService.class.getDeclaredMethod(
                    "addKeyRow", String[].class, int.class, int.class);
            addRow.setAccessible(true);
            addRow.invoke(service, new String[]{"a", "b", "c"}, 0, 1);
            assertEquals("one compact character row should be built", 1, testPanel.getChildCount());
            ViewGroup row = (ViewGroup) testPanel.getChildAt(0);
            float density = service.getResources().getDisplayMetrics().density;
            assertEquals("landscape character row height must be 34dp",
                    Math.round(34 * density), row.getLayoutParams().height);
            TextView firstKey = (TextView) row.getChildAt(0);
            assertEquals("landscape key labels must use 17sp", 17f,
                    firstKey.getTextSize() / service.getResources().getDisplayMetrics().scaledDensity,
                    0.2f);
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
            assertNotEquals("IME must not enter the recovery placeholder state",
                    "ကီးဘုတ် ပြန်လည်စတင်နေသည်…",
                    ((TextView) view).getText().toString());
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                assertNoRecoveryPlaceholder(group.getChildAt(i));
            }
        }
    }
    private static boolean hasCompactCharacterRow(View view, int expectedHeight, MayMiImeService service) {
        if (!(view instanceof ViewGroup)) return false;
        ViewGroup group = (ViewGroup) view;
        ViewGroup.LayoutParams params = group.getLayoutParams();
        if (params != null && params.height == expectedHeight && group.getChildCount() > 0
                && group.getChildAt(0) instanceof TextView) {
            TextView firstKey = (TextView) group.getChildAt(0);
            float textSp = firstKey.getTextSize()
                    / service.getResources().getDisplayMetrics().scaledDensity;
            if (Math.abs(textSp - 17f) < 0.2f) return true;
        }
        for (int i = 0; i < group.getChildCount(); i++) {
            if (hasCompactCharacterRow(group.getChildAt(i), expectedHeight, service)) return true;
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
