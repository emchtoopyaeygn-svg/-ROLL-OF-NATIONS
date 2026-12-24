package com.maymi.keyboard;

import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class MayMiEnglishLayoutTest {

    private MayMiImeService createEnglishKeyboard() throws Exception {
        MayMiImeService service = Robolectric.buildService(MayMiImeService.class).create().get();
        Field english = MayMiImeService.class.getDeclaredField("english");
        english.setAccessible(true);
        english.setBoolean(service, true);
        Field symbols = MayMiImeService.class.getDeclaredField("symbols");
        symbols.setAccessible(true);
        symbols.setBoolean(service, false);
        Method rebuild = MayMiImeService.class.getDeclaredMethod("rebuild");
        rebuild.setAccessible(true);
        rebuild.invoke(service);
        return service;
    }

    private View findRow(ViewGroup panel, String description) {
        for (int i = 0; i < panel.getChildCount(); i++) {
            View child = panel.getChildAt(i);
            if (description.equals(child.getContentDescription())) return child;
        }
        return null;
    }

    private void assertKey(ViewGroup row, String label) {
        for (int i = 0; i < row.getChildCount(); i++) {
            View child = row.getChildAt(i);
            if (child instanceof TextView && label.contentEquals(((TextView) child).getText())) {
                assertEquals(View.VISIBLE, child.getVisibility());
                assertTrue("Key " + label + " must have positive measured height", child.getMeasuredHeight() > 0);
                return;
            }
        }
        fail("Missing English key: " + label);
    }

    @Test public void englishModeRendersAllRowsAndBottomWithoutSpacerViews() throws Exception {
        MayMiImeService service = createEnglishKeyboard();
        Field panelField = MayMiImeService.class.getDeclaredField("panel");
        panelField.setAccessible(true);
        LinearLayout panel = (LinearLayout) panelField.get(service);
        // onCreateInputView rebuilds in the service's current English mode.
        int width = 1080;
        panel.measure(
                View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.AT_MOST));
        panel.layout(0, 0, panel.getMeasuredWidth(), panel.getMeasuredHeight());

        View toolbar = findRow(panel, "keyboard-top-toolbar");
        assertNotNull("Top toolbar must be present", toolbar);
        assertEquals(View.VISIBLE, toolbar.getVisibility());
        assertTrue(toolbar.getMeasuredHeight() > 0);

        View row1 = findRow(panel, "english-row-1");
        View row2 = findRow(panel, "english-row-2");
        View row3 = findRow(panel, "english-row-3");
        View bottom = findRow(panel, "english-bottom-row");

        assertNotNull("QWERTY row must be attached to panel", row1);
        assertNotNull("Home row must be attached to panel", row2);
        assertNotNull("Shift/ZXCVBNM/Backspace row must be attached to panel", row3);
        assertNotNull("English bottom row must be attached to panel", bottom);

        for (View row : new View[]{row1, row2, row3, bottom}) {
            assertEquals(View.VISIBLE, row.getVisibility());
            assertTrue("Every English row must have positive height", row.getMeasuredHeight() > 0);
        }

        assertKey((ViewGroup) row1, "q");
        assertKey((ViewGroup) row1, "p");
        assertKey((ViewGroup) row2, "a");
        assertKey((ViewGroup) row2, "l");
        assertKey((ViewGroup) row3, "⇧");
        assertKey((ViewGroup) row3, "z");
        assertKey((ViewGroup) row3, "m");
        assertKey((ViewGroup) row3, "⌫");
        assertKey((ViewGroup) bottom, "English");

        View suggestions = findRow(panel, "keyboard-suggestion-bar");
        assertTrue("Idle English suggestion bar must be GONE, not an empty spacer",
                suggestions == null || suggestions.getVisibility() == View.GONE);

        // The panel contains only the toolbar, three letter rows and bottom row.
        assertEquals("No blank spacer views may be inserted", 5, panel.getChildCount());
        for (int i = 0; i < panel.getChildCount(); i++) {
            View child = panel.getChildAt(i);
            assertTrue("Panel child " + i + " must have visible measured content",
                    child.getVisibility() == View.VISIBLE && child.getMeasuredHeight() > 0);
            if (i > 0) {
                View previous = panel.getChildAt(i - 1);
                assertEquals("Rows must touch vertically with no empty gap",
                        previous.getBottom(), child.getTop());
            }
        }
    }
}
