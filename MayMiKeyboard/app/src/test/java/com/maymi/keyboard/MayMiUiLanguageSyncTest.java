package com.maymi.keyboard;

import static org.junit.Assert.assertTrue;

import android.content.SharedPreferences;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class MayMiUiLanguageSyncTest {
    private static Object field(Object target,String name)throws Exception{
        Field field=target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    private static void setBoolean(Object target,String name,boolean value)throws Exception{
        Field field=target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.setBoolean(target,value);
    }

    private static void invoke(Object target,String name)throws Exception{
        Method method=target.getClass().getDeclaredMethod(name);
        method.setAccessible(true);
        method.invoke(target);
    }

    private static boolean containsText(View view,String expected){
        if(view instanceof TextView && expected.contentEquals(((TextView)view).getText()))return true;
        if(view instanceof ViewGroup){
            ViewGroup group=(ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++)
                if(containsText(group.getChildAt(i),expected))return true;
        }
        return false;
    }

    @Test public void appUiLanguageChangeImmediatelyRefreshesLiveKeyboard()throws Exception{
        SharedPreferences prefs=RuntimeEnvironment.getApplication()
                .getSharedPreferences("maymi_keyboard_settings",0);
        prefs.edit().putString("app_ui_lang","my").apply();

        MayMiImeService service=Robolectric.buildService(MayMiImeService.class).create().get();
        try{
            FrameLayout root=(FrameLayout)service.onCreateInputView();
            LinearLayout panel=(LinearLayout)field(service,"panel");
            assertTrue("Burmese toolbar tab must render initially",containsText(panel,"ပါဠ်ဆင့်"));
            assertTrue("Burmese handwriting tab must render initially",containsText(panel,"လက်ရေး"));
            invoke(service,"renderQuickPhraseChips");
            assertTrue("Burmese idle phrase must render",containsText(panel,"မင်္ဂလာပါ"));

            prefs.edit().putString("app_ui_lang","en").apply();
            Shadows.shadowOf(Looper.getMainLooper()).idle();

            panel=(LinearLayout)field(service,"panel");
            assertTrue("English conjuncts tab must refresh immediately",containsText(panel,"Conjuncts"));
            assertTrue("English handwriting tab must refresh immediately",containsText(panel,"Handwriting"));
            invoke(service,"renderQuickPhraseChips");
            assertTrue("English idle phrase must render",containsText(panel,"Hello"));
            assertTrue("English thank-you phrase must render",containsText(panel,"Thank you"));
            assertTrue("English okay phrase must render",containsText(panel,"Okay"));

            setBoolean(service,"paliMode",true);
            invoke(service,"rebuild");
            panel=(LinearLayout)field(service,"panel");
            assertTrue("Pali header must use English UI language",containsText(panel,"Stacked Conjuncts"));

            prefs.edit().putString("app_ui_lang","my").apply();
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            setBoolean(service,"paliMode",false);
            invoke(service,"rebuild");
            panel=(LinearLayout)field(service,"panel");
            assertTrue("Burmese conjuncts tab must return after switching back",containsText(panel,"ပါဠ်ဆင့်"));
        }finally{
            service.onDestroy();
        }
    }
}
