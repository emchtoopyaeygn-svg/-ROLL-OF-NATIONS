package com.maymi.keyboard;

import static org.junit.Assert.*;

import android.view.View;
import android.view.ViewGroup;
import android.view.Gravity;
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

            LinearLayout panel = (LinearLayout) getField(service, "panel");
            assertEquals("Panel must wrap its content", ViewGroup.LayoutParams.WRAP_CONTENT,
                    panel.getLayoutParams().height);
            assertEquals("Toolbar, separator, fixed suggestions, and body",4,panel.getChildCount());
            LinearLayout body=(LinearLayout)getField(service,"keyboardBodyContainer");
            assertEquals("Always-visible Smart Quick Panel plus English rows and bottom",5,body.getChildCount());
            assertTrue("Smart Quick Panel occupies the reserved space above English keys",body.getChildAt(0) instanceof LinearLayout);
            assertEquals(View.VISIBLE,body.getChildAt(0).getVisibility());
            assertEquals("English mode reserves the same body height as Myanmar",dp(root,284),
                    ((LinearLayout.LayoutParams)body.getLayoutParams()).height);
            assertEquals("Three-row modes align their fixed-height rows to the bottom",
                    Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL,body.getGravity());

            View toolbar = panel.getChildAt(0);
            assertEquals(View.VISIBLE, toolbar.getVisibility());
            assertEquals(dp(root, 50), toolbar.getMeasuredHeight());

            View suggestions = panel.getChildAt(2);
            assertEquals("Suggestion strip remains in the layout",View.VISIBLE,suggestions.getVisibility());
            assertEquals("Portrait suggestion strip remains fixed at 40dp",dp(root,40),suggestions.getMeasuredHeight());
            assertEquals("Idle suggestion content is transparent",0f,suggestions.getAlpha(),0.001f);

            LinearLayout row1 = (LinearLayout) body.getChildAt(1);
            LinearLayout row2 = (LinearLayout) body.getChildAt(2);
            LinearLayout row3 = (LinearLayout) body.getChildAt(3);
            LinearLayout bottom = (LinearLayout) body.getChildAt(4);

            assertEnglishRow(row1, "qwertyuiop", root);
            assertEnglishRow(row2, "asdfghjkl", root);
            assertEquals(View.VISIBLE, row3.getVisibility());
            assertTrue("Natural-height English action row remains visible",row3.getMeasuredHeight()>0);
            int row1Height=row1.getMeasuredHeight();
            int row2Height=row2.getMeasuredHeight();
            int row3Height=row3.getMeasuredHeight();
            assertEquals("Portrait English row 1 keeps natural 52dp height",dp(root,52),row1Height);
            assertEquals("Portrait English row 2 keeps natural 52dp height",dp(root,52),row2Height);
            assertEquals("Portrait English row 3 keeps natural 52dp height",dp(root,52),row3Height);
            assertEquals("Smart Quick Panel occupies the reserved area above the original English key rows",
                    body.getChildAt(0).getMeasuredHeight(),row1.getTop());
            assertEquals("Third row contains Shift, seven letters, and Backspace",
                    9, row3.getChildCount());
            assertEquals(View.VISIBLE, row3.getChildAt(0).getVisibility());
            assertEquals("Shift / Caps Lock", row3.getChildAt(0).getContentDescription());
            for (int i = 0; i < 7; i++) {
                View key = row3.getChildAt(i + 1);
                assertEquals(View.VISIBLE, key.getVisibility());
                assertTrue(key instanceof TextView);
                assertEquals(String.valueOf("zxcvbnm".charAt(i)), ((TextView) key).getText().toString());
                assertEquals(row3.getMeasuredHeight(), key.getMeasuredHeight());
            }
            assertEquals(View.VISIBLE, row3.getChildAt(8).getVisibility());
            assertEquals("Backspace", row3.getChildAt(8).getContentDescription());
            assertEquals(row3.getMeasuredHeight(), row3.getChildAt(8).getMeasuredHeight());

            assertEquals(View.VISIBLE, bottom.getVisibility());
            assertTrue("Bottom row must have a measured height", bottom.getMeasuredHeight() > 0);
            assertEquals(dp(root, 48), bottom.getMeasuredHeight());
            assertTrue("English spacebar label must be visible", containsText(bottom, "English"));
            assertEquals("Bottom row must include six controls", 6, bottom.getChildCount());

            for (int index = 0; index < 3; index++) {
                View row = body.getChildAt(index);
                assertEquals(View.VISIBLE, row.getVisibility());
                assertTrue("English row " + index + " must be measured", row.getMeasuredHeight() > 0);
            }
            assertEquals("English bottom navigation remains fixed at 48dp",dp(root,48),bottom.getMeasuredHeight());
            assertEquals("Natural-height English rows and bottom navigation do not stretch to fill the body",
                    dp(root,204),
                    row1.getMeasuredHeight()+row2.getMeasuredHeight()+row3.getMeasuredHeight()+bottom.getMeasuredHeight());

            // Activating suggestions changes only alpha, never the fixed strip height.
            Method showSuggestions = MayMiImeService.class.getDeclaredMethod(
                    "setCandidatesStripVisible", boolean.class);
            showSuggestions.setAccessible(true);
            showSuggestions.invoke(service, true);
            root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.AT_MOST));
            root.layout(0, 0, root.getMeasuredWidth(), root.getMeasuredHeight());
            assertEquals(View.VISIBLE, suggestions.getVisibility());
            assertEquals(dp(root, 40), suggestions.getMeasuredHeight());
        } finally {
            controller.destroy();
        }
    }

    @Test public void symbolsModeUsesNaturalKeyHeightsAndBottomAlignment() throws Exception {
        ServiceController<MayMiImeService> controller =
                Robolectric.buildService(MayMiImeService.class).create();
        try {
            MayMiImeService service=controller.get();
            FrameLayout root=(FrameLayout)service.onCreateInputView();
            setBoolean(service,"english",false);
            setBoolean(service,"symbols",true);
            setBoolean(service,"shift",false);
            setBoolean(service,"paliMode",false);
            invokeRebuild(service);
            float density=root.getResources().getDisplayMetrics().density;
            int width=Math.round(360*density);
            int height=Math.round(720*density);
            root.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.AT_MOST));
            root.layout(0,0,root.getMeasuredWidth(),root.getMeasuredHeight());
            LinearLayout body=(LinearLayout)getField(service,"keyboardBodyContainer");
            assertEquals(Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL,body.getGravity());
            assertEquals(dp(root,284),((LinearLayout.LayoutParams)body.getLayoutParams()).height);
            assertEquals(4,body.getChildCount());
            for(int i=0;i<3;i++){
                LinearLayout row=(LinearLayout)body.getChildAt(i);
                assertEquals(dp(root,52),row.getMeasuredHeight());
                for(int k=0;k<row.getChildCount();k++){
                    View key=row.getChildAt(k);
                    assertEquals("Every symbol key remains 52dp high",dp(root,52),key.getMeasuredHeight());
                }
            }
            assertEquals(dp(root,80),body.getChildAt(0).getTop());
            assertEquals(dp(root,48),body.getChildAt(3).getMeasuredHeight());
        } finally {
            controller.destroy();
        }
    }

    @Test public void allCharacterModesKeepNaturalLandscapeKeyHeights() throws Exception {
        ServiceController<MayMiImeService> controller =
                Robolectric.buildService(MayMiImeService.class).create();
        try {
            MayMiImeService service=controller.get();
            android.content.res.Configuration config=service.getResources().getConfiguration();
            config.orientation=android.content.res.Configuration.ORIENTATION_LANDSCAPE;
            service.getResources().updateConfiguration(config,service.getResources().getDisplayMetrics());
            FrameLayout root=(FrameLayout)service.onCreateInputView();
            float density=root.getResources().getDisplayMetrics().density;
            int width=Math.round(720*density);
            int height=Math.round(360*density);
            String[] modes={"myanmar","english","symbols"};
            for(String mode:modes){
                setBoolean(service,"english","english".equals(mode));
                setBoolean(service,"symbols","symbols".equals(mode));
                setBoolean(service,"shift",false);
                invokeRebuild(service);
                root.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.AT_MOST));
                root.layout(0,0,root.getMeasuredWidth(),root.getMeasuredHeight());
                LinearLayout body=(LinearLayout)getField(service,"keyboardBodyContainer");
                assertEquals("Fixed landscape body for "+mode,dp(root,190),
                        ((LinearLayout.LayoutParams)body.getLayoutParams()).height);
                int[] rows="myanmar".equals(mode)?new int[]{0,2,4,6}:("english".equals(mode)?new int[]{1,2,3}:new int[]{0,1,2});
                for(int i=0;i<rows.length;i++){
                    LinearLayout row=(LinearLayout)body.getChildAt(rows[i]);
                    int characterIndex=("myanmar".equals(mode)&&i==3)||("english".equals(mode)&&i==2)?1:0;
                    View key=row.getChildAt(characterIndex);
                    assertEquals(mode+" row "+i+" keeps 36dp character keys",dp(root,36),
                            ((LinearLayout.LayoutParams)key.getLayoutParams()).height);
                    assertEquals(dp(root,36),key.getMeasuredHeight());
                }
                if(!"myanmar".equals(mode)){
                    assertEquals(Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL,body.getGravity());
                    assertEquals("Panel is the first child in English mode", "english".equals(mode)?View.VISIBLE:View.VISIBLE,body.getChildAt(0).getVisibility());
                }
            }
        } finally {
            controller.destroy();
        }
    }

    private static void assertEnglishRow(LinearLayout row, String letters, View root) {
        assertEquals(View.VISIBLE, row.getVisibility());
        assertTrue("English row has no height", row.getMeasuredHeight() > 0);
        assertTrue("English row must have a measured height",row.getMeasuredHeight()>0);
        assertEquals(letters.length(), row.getChildCount());
        for (int i = 0; i < letters.length(); i++) {
            View key = row.getChildAt(i);
            assertEquals(View.VISIBLE, key.getVisibility());
            assertTrue("Key " + letters.charAt(i) + " has no measured height", key.getMeasuredHeight() > 0);
            assertEquals(row.getMeasuredHeight(), key.getMeasuredHeight());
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
