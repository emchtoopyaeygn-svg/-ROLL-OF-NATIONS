package com.maymi.keyboard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.os.Looper;
import android.text.InputType;
import android.view.inputmethod.EditorInfo;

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
public class MayMiOtpSuggestionTest {
    private static Object get(Object target,String name)throws Exception{
        Field field=target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }
    private static void set(Object target,String name,Object value)throws Exception{
        Field field=target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target,value);
    }
    private static boolean eligible(MayMiImeService service,EditorInfo info)throws Exception{
        Method method=MayMiImeService.class.getDeclaredMethod("isOtpEligibleInput",EditorInfo.class);
        method.setAccessible(true);
        return (Boolean)method.invoke(service,info);
    }
    private static void detect(MayMiImeService service)throws Exception{
        Method method=MayMiImeService.class.getDeclaredMethod("detectClipboardOtpForCurrentField");
        method.setAccessible(true);
        method.invoke(service);
    }

    @Test public void numericAndVisiblePasswordFieldsAreOtpEligible()throws Exception{
        MayMiImeService service=Robolectric.buildService(MayMiImeService.class).create().get();
        try{
            EditorInfo number=new EditorInfo();number.inputType=InputType.TYPE_CLASS_NUMBER;
            EditorInfo visiblePassword=new EditorInfo();
            visiblePassword.inputType=InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD;
            EditorInfo ordinaryText=new EditorInfo();ordinaryText.inputType=InputType.TYPE_CLASS_TEXT;
            assertTrue(eligible(service,number));
            assertTrue(eligible(service,visiblePassword));
            assertFalse(eligible(service,ordinaryText));
        }finally{service.onDestroy();}
    }

    @Test public void clipboardOtpExtractsFourToEightDigitsAndExpiresAfterSixtySeconds()throws Exception{
        MayMiImeService service=Robolectric.buildService(MayMiImeService.class).create().get();
        try{
            ClipboardManager clipboard=(ClipboardManager)RuntimeEnvironment.getApplication()
                    .getSystemService("clipboard");
            clipboard.setPrimaryClip(ClipData.newPlainText("verification","Your verification code is 123456."));
            set(service,"otpEligibleField",true);
            detect(service);
            assertEquals("123456",get(service,"clipboardOtpCode"));

            Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(60));
            assertEquals(null,get(service,"clipboardOtpCode"));
        }finally{service.onDestroy();}
    }

    @Test public void clipboardOtpRejectsNumbersOutsideFourToEightDigits()throws Exception{
        MayMiImeService service=Robolectric.buildService(MayMiImeService.class).create().get();
        try{
            ClipboardManager clipboard=(ClipboardManager)RuntimeEnvironment.getApplication()
                    .getSystemService("clipboard");
            clipboard.setPrimaryClip(ClipData.newPlainText("short","Code 123"));
            set(service,"otpEligibleField",true);
            detect(service);
            assertEquals(null,get(service,"clipboardOtpCode"));
        }finally{service.onDestroy();}
    }
}
