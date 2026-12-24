package com.maymi.keyboard;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class MayMiFunctionButtonsTest {
    private static View find(View root,String textOrDescription){
        if(root==null)return null;
        if(root.getContentDescription()!=null&&textOrDescription.contentEquals(root.getContentDescription()))return root;
        if(root instanceof TextView&&textOrDescription.contentEquals(((TextView)root).getText()))return root;
        if(root instanceof ViewGroup){
            ViewGroup group=(ViewGroup)root;
            for(int i=0;i<group.getChildCount();i++){
                View found=find(group.getChildAt(i),textOrDescription);
                if(found!=null)return found;
            }
        }
        return null;
    }
    private static void tap(View view){
        if(view==null)throw new AssertionError("Missing expected function key");
        view.layout(0,0,220,100);
        long now=android.os.SystemClock.uptimeMillis();
        view.dispatchTouchEvent(MotionEvent.obtain(now,now,MotionEvent.ACTION_DOWN,110,50,0));
        view.dispatchTouchEvent(MotionEvent.obtain(now,now+35,MotionEvent.ACTION_UP,110,50,0));
    }
    private static boolean state(MayMiImeService service,String name)throws Exception{
        Field field=MayMiImeService.class.getDeclaredField(name);field.setAccessible(true);return field.getBoolean(service);
    }

    @Test public void smartQuickPanelOpensAndClipboardHistoryRemainsAccessible()throws Exception{
        MayMiImeService service=Robolectric.buildService(MayMiImeService.class).create().get();
        View root=service.onCreateInputView();
        tap(find(root,"Smart Quick Panel ဖွင့်ရန်"));
        assertTrue("Quick panel must open from the toolbar",state(service,"smartQuickOpen"));
        tap(find(root,"📋 Clipboard"));
        assertTrue("Clipboard history remains available from Quick Quick Panel",state(service,"clipboardOpen"));
        assertFalse("Opening clipboard closes Quick Panel",state(service,"smartQuickOpen"));
    }

    @Test public void globeSwitchesMyanmarToEnglish()throws Exception{
        MayMiImeService service=Robolectric.buildService(MayMiImeService.class).create().get();
        View root=service.onCreateInputView();
        assertFalse(state(service,"english"));
        tap(find(root,"ဘာသာစကားပြောင်းရန်"));
        assertTrue("Globe ACTION_UP must switch to English",state(service,"english"));
    }

    @Test public void spacebarSwipeKeepsTypingLanguageMode()throws Exception{
        MayMiImeService service=Robolectric.buildService(MayMiImeService.class).create().get();
        View root=service.onCreateInputView();
        View space=find(root,"လက်ရှိစာရိုက်ပုံစံ: မြန်မာ။ ဘယ်ညာပွတ်၍ cursor ရွှေ့ရန်");
        if(space==null)throw new AssertionError("Myanmar spacebar not found");
        space.layout(0,0,240,90);
        long now=android.os.SystemClock.uptimeMillis();
        space.dispatchTouchEvent(MotionEvent.obtain(now,now,MotionEvent.ACTION_DOWN,15,45,0));
        space.dispatchTouchEvent(MotionEvent.obtain(now,now+30,MotionEvent.ACTION_UP,130,45,0));
        assertFalse("Spacebar swipe is the cursor trackpad; language changes only with Globe",state(service,"english"));
    }

    @Test public void paliHandwritingAndSettingsRespond()throws Exception{
        MayMiImeService service=Robolectric.buildService(MayMiImeService.class).create().get();
        View root=service.onCreateInputView();
        tap(find(root,"ကီးဘုတ် ဆက်တင်များ ဖွင့်ရန်"));
        tap(find(root,"ပါဠ်ဆင့်စာလုံးများ ဖွင့်ရန်"));
        assertTrue("Pali toolbar action must open Pali panel",state(service,"paliMode"));

        View back=find(root,"စာရိုက်ရန် ကီးဘုတ်သို့ ပြန်သွားရန်");
        tap(back);
        root=service.onCreateInputView();
        tap(find(root,"လက်ရေးထည့်သွင်းမှု"));
        assertTrue("Handwriting toolbar action must open handwriting panel",state(service,"handwriting"));

        root=service.onCreateInputView();
    }
}
