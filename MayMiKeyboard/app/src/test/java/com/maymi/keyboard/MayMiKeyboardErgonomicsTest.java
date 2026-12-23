package com.maymi.keyboard;

import static org.junit.Assert.assertEquals;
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
@Config(sdk = 28)
public class MayMiKeyboardErgonomicsTest {
    private static Object field(Object target,String name)throws Exception{
        Field f=target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(target);
    }
    private static int dp(View view,float value){
        return Math.round(value*view.getResources().getDisplayMetrics().density);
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
        assertEquals(dp(root,42),((LinearLayout.LayoutParams)panel.getChildAt(0).getLayoutParams()).height);
        assertEquals(dp(root,42),((LinearLayout.LayoutParams)panel.getChildAt(1).getLayoutParams()).height);
        int[] rowIndices={2,4,6,8};
        for(int i=0;i<rowIndices.length;i++){
            int rowIndex=rowIndices[i];
            assertEquals("Main keycap row "+(i+1)+" must be 52dp",
                    dp(root,52),((LinearLayout.LayoutParams)panel.getChildAt(rowIndex).getLayoutParams()).height);
            View firstKey=((ViewGroup)panel.getChildAt(rowIndex)).getChildAt(0);
            assertEquals(dp(root,52),((LinearLayout.LayoutParams)firstKey.getLayoutParams()).height);
            if(i<3)assertEquals("Inter-row gap must be 4dp",dp(root,4),
                    ((LinearLayout.LayoutParams)panel.getChildAt(rowIndex+1).getLayoutParams()).height);
        }
        int last=panel.getChildCount()-1;
        assertEquals(dp(root,48),((LinearLayout.LayoutParams)panel.getChildAt(last).getLayoutParams()).height);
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
