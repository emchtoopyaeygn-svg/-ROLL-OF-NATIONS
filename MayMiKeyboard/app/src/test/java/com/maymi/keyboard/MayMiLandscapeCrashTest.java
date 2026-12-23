package com.maymi.keyboard;

import static org.junit.Assert.*;

import android.content.res.Configuration;
import android.inputmethodservice.InputMethodService;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.TextView;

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

            View panel = getField(service, "panel");
            assertNotNull("keyboard panel must remain attached", panel);
            assertTrue("keyboard panel must contain its normal controls",
                    panel instanceof ViewGroup && ((ViewGroup) panel).getChildCount() > 0);
            assertNoRecoveryPlaceholder(panel);
            assertTrue("landscape keyboard root must remain visible",
                    root.getVisibility() == View.VISIBLE);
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
}
