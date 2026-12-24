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

            assertTrue("landscape must enable Android extracted-text OK bar",
                    service.onEvaluateFullscreenMode());
            assertNotNull("Android extract editor should use the platform default OK bar",
                    service.onCreateExtractTextView());

            assertEquals("test must exercise landscape resource configuration",
                    Configuration.ORIENTATION_LANDSCAPE,
                    service.getResources().getConfiguration().orientation);

            // Measure and lay out the real IME host before inspecting any child bounds.
            root.measure(View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(480, View.MeasureSpec.AT_MOST));
            root.layout(0, 0, 800, 480);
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
            int expectedRowHeight = (Integer) keyDp.invoke(service, 33);
            boolean compactRowFound = hasCompactCharacterRow(panel, expectedRowHeight);
            assertTrue("compact 33dp character row must render with measurable key labels; "
                            + "expectedRowHeight=" + expectedRowHeight
                            + ", root=" + root.getMeasuredWidth() + "x" + root.getMeasuredHeight()
                            + ", panel=" + panel.getMeasuredWidth() + "x" + panel.getMeasuredHeight()
                            + ", lastImeFailure=" + service.getLastImeFailureForTests()
                            + ", tree=" + describeTree(panel),
                    compactRowFound);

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
        if (!(view instanceof ViewGroup)) return false;

        ViewGroup candidateRow = (ViewGroup) view;
        ViewGroup.LayoutParams rowParams = candidateRow.getLayoutParams();
        int rowHeight = rowParams == null ? 0 : rowParams.height;

        // Landscape character rows and key cells use the compact 33dp target.
        // Accept that small wrapper allowance, but reject unrelated full-height panels.
        boolean compactPositiveRow = rowHeight > 0
                && rowHeight <= expectedHeight + Math.max(1, expectedHeight / 10);
        if (compactPositiveRow) {
            // Robolectric can measure the panel while leaving weighted row children
            // at zero width until that row receives its own exact-width layout pass.
            int rowWidth = candidateRow.getMeasuredWidth();
            if (rowWidth <= 0 && candidateRow.getParent() instanceof View) {
                rowWidth = ((View) candidateRow.getParent()).getMeasuredWidth();
            }
            if (rowWidth > 0) {
                candidateRow.measure(
                        View.MeasureSpec.makeMeasureSpec(rowWidth, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(rowHeight, View.MeasureSpec.EXACTLY));
                candidateRow.layout(0, 0, rowWidth, rowHeight);
                if (countMeasuredKeyLabels(candidateRow) >= 5) {
                    return true;
                }
            }
        }

        for (int i = 0; i < candidateRow.getChildCount(); i++) {
            if (hasCompactCharacterRow(candidateRow.getChildAt(i), expectedHeight)) {
                return true;
            }
        }
        return false;
    }

    private static String describeTree(View view) {
        StringBuilder out = new StringBuilder();
        describeTree(view, out, 0);
        return out.toString();
    }

    private static void describeTree(View view, StringBuilder out, int depth) {
        if (depth > 5) return;
        for (int i = 0; i < depth; i++) out.append('.');
        ViewGroup.LayoutParams params = view.getLayoutParams();
        out.append(view.getClass().getSimpleName())
                .append("{visibility=").append(view.getVisibility())
                .append(", measured=").append(view.getMeasuredWidth()).append('x')
                .append(view.getMeasuredHeight())
                .append(", lp=").append(params == null ? "null" : params.width + "x" + params.height);
        if (view instanceof TextView) {
            out.append(", text=").append(((TextView) view).getText());
        }
        out.append("};");
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                describeTree(group.getChildAt(i), out, depth + 1);
            }
        }
    }

    private static int countMeasuredKeyLabels(View view) {
        if (view instanceof TextView) {
            TextView label = (TextView) view;
            CharSequence text = label.getText();
            return label.getVisibility() == View.VISIBLE
                    && text != null
                    && text.length() > 0
                    && label.getMeasuredWidth() > 0
                    && label.getMeasuredHeight() > 0 ? 1 : 0;
        }
        if (!(view instanceof ViewGroup)) return 0;

        int count = 0;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) {
            count += countMeasuredKeyLabels(group.getChildAt(i));
        }
        return count;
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
