package com.maymi.keyboard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.view.ViewGroup;
import android.view.MotionEvent;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class MayMiKeyboardErgonomicsTest {
    private static Object field(Object target,String name)throws Exception{
        Field f=target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(target);
    }
    private static int dp(View view,float value){
        return Math.round(value*view.getResources().getDisplayMetrics().density);
    }
    private static int dp(android.content.Context context,float value){
        return Math.round(value*context.getResources().getDisplayMetrics().density);
    }
    private static View find(View root,String description){
        if(root==null)return null;
        if(description.equals(root.getContentDescription()))return root;
        if(root instanceof ViewGroup){
            ViewGroup group=(ViewGroup)root;
            for(int i=0;i<group.getChildCount();i++){
                View found=find(group.getChildAt(i),description);
                if(found!=null)return found;
            }
        }
        return null;
    }
    private static boolean containsText(View view,String expected){
        if(view instanceof TextView && expected.contentEquals(((TextView)view).getText()))return true;
        if(view instanceof ViewGroup){
            ViewGroup group=(ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++)if(containsText(group.getChildAt(i),expected))return true;
        }
        return false;
    }

    private static void tap(View view){
        if(view==null)throw new AssertionError("Missing control");
        view.layout(0,0,220,90);
        long now=android.os.SystemClock.uptimeMillis();
        view.dispatchTouchEvent(MotionEvent.obtain(now,now,MotionEvent.ACTION_DOWN,110,45,0));
        view.dispatchTouchEvent(MotionEvent.obtain(now,now+30,MotionEvent.ACTION_UP,110,45,0));
    }

    @Test public void mainKeyboardUsesSpecifiedErgonomicDimensions()throws Exception{
        MayMiImeService service=Robolectric.buildService(MayMiImeService.class).create().get();
        FrameLayout root=(FrameLayout)service.onCreateInputView();
        LinearLayout panel=(LinearLayout)field(service,"panel");
        assertEquals(dp(root,4),panel.getPaddingLeft());
        assertEquals(dp(root,4),panel.getPaddingRight());
        assertTrue("Gesture inset must reserve at least 14dp",root.getPaddingBottom()>=dp(root,14));
        assertEquals(dp(root,50),((LinearLayout.LayoutParams)panel.getChildAt(0).getLayoutParams()).height);
        View suggestionStrip=panel.getChildAt(2);
        assertEquals("Suggestion strip keeps a stable visible layout slot",View.VISIBLE,suggestionStrip.getVisibility());
        assertEquals("Portrait suggestion strip stays fixed at 40dp",dp(root,40),
                ((LinearLayout.LayoutParams)suggestionStrip.getLayoutParams()).height);
        assertEquals("Idle suggestion content is transparent",0f,suggestionStrip.getAlpha(),0.001f);
        java.lang.reflect.Method setSuggestionVisibility=MayMiImeService.class.getDeclaredMethod(
                "setCandidatesStripVisible",boolean.class);
        setSuggestionVisibility.setAccessible(true);
        setSuggestionVisibility.invoke(service,true);
        assertEquals("Suggestion strip height must not change when activated",dp(root,40),
                ((LinearLayout.LayoutParams)suggestionStrip.getLayoutParams()).height);
        assertEquals(1f,suggestionStrip.getAlpha(),0.001f);
        LinearLayout toolbar=(LinearLayout)panel.getChildAt(0);
        assertEquals("Toolbar must contain exactly three equal tabs",3,toolbar.getChildCount());
        String[] toolbarLabels={"ပါဠ်ဆင့်","လက်ရေး"};
        for(int i=0;i<toolbarLabels.length;i++){
            View tab=toolbar.getChildAt(i);
            LinearLayout.LayoutParams tabParams=(LinearLayout.LayoutParams)tab.getLayoutParams();
            assertEquals("Main toolbar tab "+i+" must share equal width",1f,tabParams.weight,0.001f);
            assertEquals("Portrait toolbar tabs are 42dp high",dp(root,42),tabParams.height);
            assertTrue("Toolbar tab label missing: "+toolbarLabels[i],
                    containsText(tab,toolbarLabels[i]));
        }
        View settings=toolbar.getChildAt(2);
        LinearLayout.LayoutParams toolsParams=(LinearLayout.LayoutParams)settings.getLayoutParams();
        assertEquals("Clipboard and settings tools stay compact and unweighted",0f,toolsParams.weight,0.001f);
        assertEquals("Top-right tools width is 81dp",dp(service,81),toolsParams.width);
        assertEquals("Top-right tools height is 38dp",dp(service,38),toolsParams.height);
        assertEquals("Top-right tools must contain clipboard, divider, and settings",3,((ViewGroup)settings).getChildCount());
        View clipboardButton=((ViewGroup)settings).getChildAt(0);
        LinearLayout.LayoutParams clipboardParams=(LinearLayout.LayoutParams)clipboardButton.getLayoutParams();
        assertEquals("Clipboard button width is 38dp",dp(service,38),clipboardParams.width);
        assertEquals("Clipboard button height is 40dp",dp(service,40),clipboardParams.height);
        View divider=((ViewGroup)settings).getChildAt(1);
        LinearLayout.LayoutParams dividerParams=(LinearLayout.LayoutParams)divider.getLayoutParams();
        assertEquals("Clipboard/settings divider is a hairline",Math.max(1,dp(service,0.8f)),dividerParams.width);
        View settingsButton=((ViewGroup)settings).getChildAt(2);
        LinearLayout.LayoutParams settingsParams=(LinearLayout.LayoutParams)settingsButton.getLayoutParams();
        assertEquals("Settings button width is 36dp",dp(service,36),settingsParams.width);
        assertEquals("Settings button height is 38dp",dp(service,38),settingsParams.height);
        assertEquals("ကီးဘုတ် ဆက်တင်များ ဖွင့်ရန်",String.valueOf(settingsButton.getContentDescription()));
        LinearLayout body=(LinearLayout)field(service,"keyboardBodyContainer");
        assertEquals("Portrait keyboard body is fixed to the four-row Myanmar height",dp(root,284),
                ((LinearLayout.LayoutParams)body.getLayoutParams()).height);
        int[] rowIndices={0,2,4,6};
        for(int i=0;i<rowIndices.length;i++){
            int rowIndex=rowIndices[i];
            LinearLayout row=(LinearLayout)body.getChildAt(rowIndex);
            assertEquals("Main key row "+(i+1)+" must be 56dp",
                    dp(root,56),((LinearLayout.LayoutParams)row.getLayoutParams()).height);
            if(i<3){
                View firstKey=row.getChildAt(0);
                assertEquals("3D keycap height must remain 52dp",dp(root,52),
                        ((LinearLayout.LayoutParams)firstKey.getLayoutParams()).height);
                assertEquals("Inter-row gap must be 4dp",dp(root,4),
                        ((LinearLayout.LayoutParams)body.getChildAt(rowIndex+1).getLayoutParams()).height);
            }
        }
        assertEquals("Bottom navigation remains 48dp",dp(root,48),
                ((LinearLayout.LayoutParams)body.getChildAt(7).getLayoutParams()).height);
    }

    @Test public void landscapeUsesFullscreenOkBarAndCompactWideKeyboard()throws Exception{
        MayMiImeService service=Robolectric.buildService(MayMiImeService.class).create().get();
        android.content.res.Configuration config=service.getResources().getConfiguration();
        config.orientation=android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        service.getResources().updateConfiguration(config,service.getResources().getDisplayMetrics());
        assertFalse("Landscape must not enable Android extracted-text UI",service.onEvaluateFullscreenMode());
        FrameLayout root=(FrameLayout)service.onCreateInputView();
        LinearLayout panel=(LinearLayout)field(service,"panel");
        assertEquals("Landscape panel keeps the 18dp safe side inset",dp(root,18),panel.getPaddingLeft());
        assertEquals("Landscape panel keeps the 18dp safe side inset",dp(root,18),panel.getPaddingRight());
        assertEquals("Landscape bottom padding must be 2dp",dp(root,2),root.getPaddingBottom());
        LinearLayout toolbar=(LinearLayout)panel.getChildAt(0);
        assertEquals(dp(root,50),((LinearLayout.LayoutParams)toolbar.getLayoutParams()).height);
        assertEquals(3,toolbar.getChildCount());
        LinearLayout body=(LinearLayout)field(service,"keyboardBodyContainer");
        assertEquals("Landscape keyboard body remains fixed",dp(root,190),
                ((LinearLayout.LayoutParams)body.getLayoutParams()).height);
        int[] rowIndices={0,2,4,6};
        for(int i=0;i<rowIndices.length;i++){
            LinearLayout row=(LinearLayout)body.getChildAt(rowIndices[i]);
            int expectedRowHeight=i==0?40:36;
            assertEquals(dp(root,expectedRowHeight),((LinearLayout.LayoutParams)row.getLayoutParams()).height);
            if(i<3)assertEquals(dp(root,36),((LinearLayout.LayoutParams)row.getChildAt(0).getLayoutParams()).height);
        }
        assertEquals("Landscape bottom navigation remains 33dp",dp(root,33),
                ((LinearLayout.LayoutParams)body.getChildAt(7).getLayoutParams()).height);
    }

    @Test public void suggestionSlotsStayVisibleAndFadeWithoutLayoutChanges()throws Exception{
        MayMiImeService service=Robolectric.buildService(MayMiImeService.class).create().get();
        service.onCreateInputView();
        TextView[] slots=(TextView[])field(service,"candidateSlots");
        java.lang.reflect.Method update=MayMiImeService.class.getDeclaredMethod(
                "setCandidateSlot",int.class,String.class,Object.class,boolean.class);
        update.setAccessible(true);
        for(int i=0;i<3;i++){
            assertEquals(View.VISIBLE,slots[i].getVisibility());
            LinearLayout.LayoutParams params=(LinearLayout.LayoutParams)slots[i].getLayoutParams();
            assertEquals(1f,params.weight,0.001f);
            update.invoke(service,i,"",null,false);
            assertEquals(View.VISIBLE,slots[i].getVisibility());
            assertEquals(0f,slots[i].getAlpha(),0.001f);
            update.invoke(service,i,"candidate", "candidate",true);
            assertEquals(View.VISIBLE,slots[i].getVisibility());
            assertEquals(1f,slots[i].getAlpha(),0.001f);
        }
    }

    @Test public void handwritingAndEmojiPanelsKeepSameHeight()throws Exception{
        MayMiImeService service=Robolectric.buildService(MayMiImeService.class).create().get();
        FrameLayout root=(FrameLayout)service.onCreateInputView();
        Field handwritingMode=MayMiImeService.class.getDeclaredField("handwriting");
        handwritingMode.setAccessible(true);
        handwritingMode.setBoolean(service,true);
        MayMiImeService.class.getDeclaredMethod("rebuild").setAccessible(true);
        java.lang.reflect.Method rebuild=MayMiImeService.class.getDeclaredMethod("rebuild");
        rebuild.setAccessible(true);
        rebuild.invoke(service);
        LinearLayout handwriting=(LinearLayout)field(service,"handwritingContainer");
        assertEquals(dp(root,352),((LinearLayout.LayoutParams)handwriting.getLayoutParams()).height);

        handwritingMode.setBoolean(service,false);
        rebuild.invoke(service);
        java.lang.reflect.Method emoji=MayMiImeService.class.getDeclaredMethod("showEmojiPicker");
        emoji.setAccessible(true);
        emoji.invoke(service);
        LinearLayout panel=(LinearLayout)field(service,"panel");
        assertEquals(dp(root,352),((FrameLayout.LayoutParams)panel.getLayoutParams()).height);
    }
}
