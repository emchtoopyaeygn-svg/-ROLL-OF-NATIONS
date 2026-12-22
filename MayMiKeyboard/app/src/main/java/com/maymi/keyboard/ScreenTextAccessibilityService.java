package com.maymi.keyboard;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.hardware.HardwareBuffer;
import android.view.Display;
import android.os.Build;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.lang.ref.WeakReference;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Opt-in screen text reader. Captures visible, non-password text from other apps
 * only while the user has enabled Android Accessibility access for MayMi.
 */
public final class ScreenTextAccessibilityService extends AccessibilityService {
    private static final String PREFS="maymi_screen_reader";
    private static final int MAX_CHARS=8000;
    private static volatile WeakReference<ScreenTextAccessibilityService> activeService=new WeakReference<>(null);
    private static final Executor SCREENSHOT_EXECUTOR=Executors.newSingleThreadExecutor();

    public interface CaptureCallback { void onCaptured(Bitmap bitmap); void onError(int errorCode); }

    @Override public void onCreate(){super.onCreate();activeService=new WeakReference<>(this);}
    @Override public void onDestroy(){if(activeService.get()==this)activeService=new WeakReference<>(null);super.onDestroy();}

    /** Captures the current display for user-initiated OCR scans on Android 11+. */
    public static void captureScreen(CaptureCallback callback){
        ScreenTextAccessibilityService service=activeService.get();
        if(service==null||Build.VERSION.SDK_INT<30){if(callback!=null)callback.onError(-1);return;}
        service.takeScreenshot(Display.DEFAULT_DISPLAY,SCREENSHOT_EXECUTOR,new TakeScreenshotCallback(){
            @Override public void onSuccess(ScreenshotResult result){
                Bitmap bitmap=null;
                try{
                    HardwareBuffer buffer=result.getHardwareBuffer();
                    if(buffer!=null){bitmap=Bitmap.wrapHardwareBuffer(buffer,result.getColorSpace());}
                    if(bitmap==null){callback.onError(-2);return;}
                    callback.onCaptured(bitmap.copy(Bitmap.Config.ARGB_8888,false));
                    bitmap.recycle();
                }catch(Exception error){if(callback!=null)callback.onError(-3);}
                finally{if(result.getHardwareBuffer()!=null)result.getHardwareBuffer().close();}
            }
            @Override public void onFailure(int errorCode){if(callback!=null)callback.onError(errorCode);}
        });
    }

    @Override public void onServiceConnected(){
        super.onServiceConnected();
        AccessibilityServiceInfo info=new AccessibilityServiceInfo();
        info.eventTypes=AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                |AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
                |AccessibilityEvent.TYPE_VIEW_SCROLLED;
        info.feedbackType=AccessibilityServiceInfo.FEEDBACK_GENERIC;
        info.flags=AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
                |AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;
        info.notificationTimeout=180;
        setServiceInfo(info);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event){
        if(event==null||event.getPackageName()==null
                ||getPackageName().contentEquals(event.getPackageName()))return;
        AccessibilityNodeInfo root=getRootInActiveWindow();
        if(root==null)return;
        String snapshot=extractVisibleText(root);
        root.recycle();
        if(!snapshot.isEmpty()){
            getSharedPreferences(PREFS,MODE_PRIVATE).edit()
                    .putString("last_screen_text",snapshot)
                    .putLong("captured_at",System.currentTimeMillis())
                    .apply();
        }
    }

    private String extractVisibleText(AccessibilityNodeInfo root){
        StringBuilder out=new StringBuilder();
        Set<String> unique=new LinkedHashSet<>();
        collect(root,unique,0);
        for(String value:unique){
            if(out.length()+value.length()+1>MAX_CHARS)break;
            if(out.length()>0)out.append('\n');
            out.append(value);
        }
        return out.toString().trim();
    }

    private void collect(AccessibilityNodeInfo node,Set<String> output,int depth){
        if(node==null||depth>30||output.size()>180)return;
        if(node.isVisibleToUser()&&!node.isPassword()){
            add(output,node.getText());
            add(output,node.getContentDescription());
            if(android.os.Build.VERSION.SDK_INT>=26)add(output,node.getHintText());
        }
        for(int i=0;i<node.getChildCount();i++){
            AccessibilityNodeInfo child=node.getChild(i);
            if(child!=null){
                collect(child,output,depth+1);
                child.recycle();
            }
        }
    }

    private void add(Set<String> output,CharSequence text){
        if(text==null)return;
        String value=text.toString().trim();
        if(value.length()>1&&!value.equals(getString(android.R.string.copy))
                &&!value.equals(getString(android.R.string.paste)))output.add(value);
    }

    @Override public void onInterrupt(){}

    public static boolean isEnabled(Context context){
        String enabled=Settings.Secure.getString(context.getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if(TextUtils.isEmpty(enabled))return false;
        ComponentName component=new ComponentName(context,ScreenTextAccessibilityService.class);
        TextUtils.SimpleStringSplitter splitter=new TextUtils.SimpleStringSplitter(':');
        splitter.setString(enabled);
        String expected=component.flattenToString();
        for(String item:splitter)if(expected.equalsIgnoreCase(item))return true;
        return false;
    }
}
