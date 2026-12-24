package com.maymi.keyboard;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Intent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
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
        if(view==null)throw new AssertionError("Missing expected function key; caller must assert the exact expected key before tapping");
        view.layout(0,0,220,100);
        long now=android.os.SystemClock.uptimeMillis();
        view.dispatchTouchEvent(MotionEvent.obtain(now,now,MotionEvent.ACTION_DOWN,110,50,0));
        view.dispatchTouchEvent(MotionEvent.obtain(now,now+35,MotionEvent.ACTION_UP,110,50,0));
    }
    private static View findEither(View root,String first,String second){
        View found=find(root,first);
        return found!=null?found:find(root,second);
    }
    private static EditText findEditText(View root){
        if(root instanceof EditText)return (EditText)root;
        if(root instanceof ViewGroup){
            ViewGroup group=(ViewGroup)root;
            for(int i=0;i<group.getChildCount();i++){
                EditText found=findEditText(group.getChildAt(i));
                if(found!=null)return found;
            }
        }
        return null;
    }
    private static View firstChild(View view){
        if(!(view instanceof ViewGroup)||((ViewGroup)view).getChildCount()==0)return view;
        return ((ViewGroup)view).getChildAt(0);
    }
    private static String stringState(MayMiImeService service,String name)throws Exception{
        Field field=MayMiImeService.class.getDeclaredField(name);field.setAccessible(true);return (String)field.get(service);
    }
    private static void setBoolean(MayMiImeService service,String name,boolean value)throws Exception{
        Field field=MayMiImeService.class.getDeclaredField(name);field.setAccessible(true);field.setBoolean(service,value);
    }
    private static void rebuild(MayMiImeService service)throws Exception{
        java.lang.reflect.Method method=MayMiImeService.class.getDeclaredMethod("rebuild");method.setAccessible(true);method.invoke(service);
    }
    private static boolean state(MayMiImeService service,String name)throws Exception{
        Field field=MayMiImeService.class.getDeclaredField(name);field.setAccessible(true);return field.getBoolean(service);
    }

    @Test public void smartQuickPanelOpensAndClipboardHistoryRemainsAccessible()throws Exception{
        MayMiImeService service=Robolectric.buildService(MayMiImeService.class).create().get();
        View root=service.onCreateInputView();
        setBoolean(service,"english",true);
        rebuild(service);
        root=service.onCreateInputView();
        assertTrue("Translate-only inline panel title is visible",
                findEither(root,"Translate","ဘာသာပြန်")!=null);
        assertTrue("Translate input field is available",findEditText(root)!=null);
        assertTrue("Translate action is available",
                findEither(root,"Translate entered text","ထည့်ထားသောစာသားကို ဘာသာပြန်ရန်")!=null);
        tap(firstChild(find(root,"ကူးထားသောစာများ")));
        assertTrue("Clipboard toolbar button still opens clipboard history",state(service,"clipboardOpen"));
        assertFalse("Clipboard remains independent of the always-visible panel",state(service,"smartQuickOpen"));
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
        tap(firstChild(find(root,"ကီးဘုတ် ဆက်တင်များ ဖွင့်ရန်")));
        Intent settingsIntent=Shadows.shadowOf(RuntimeEnvironment.getApplication()).getNextStartedActivity();
        assertTrue("Settings toolbar button must launch MainActivity",
                settingsIntent!=null&&settingsIntent.getComponent()!=null
                        &&MainActivity.class.getName().equals(settingsIntent.getComponent().getClassName()));
        tap(find(root,"ပါဠ်ဆင့်"));
        assertTrue("Pali toolbar action must open Pali panel",state(service,"paliMode"));

        View back=find(root,"စာရိုက်ရန် ကီးဘုတ်သို့ ပြန်သွားရန်");
        tap(back);
        root=service.onCreateInputView();
        tap(find(root,"လက်ရေး"));
        assertTrue("Handwriting toolbar action must open handwriting panel",state(service,"handwriting"));
        root=service.onCreateInputView();
        tap(find(root,"English"));
        assertTrue("English handwriting tab updates its selected recognition language",
                "en-US".equals(stringState(service,"handwritingLanguage")));
        root=service.onCreateInputView();
        tap(find(root,"ပါဠိ"));
        assertTrue("Pali handwriting tab updates its selected language",
                "pali".equals(stringState(service,"handwritingLanguage")));
        root=service.onCreateInputView();
        tap(find(root,"မြန်မာ"));
        assertTrue("Myanmar handwriting tab restores Myanmar recognition",
                "my".equals(stringState(service,"handwritingLanguage")));
    }
}
