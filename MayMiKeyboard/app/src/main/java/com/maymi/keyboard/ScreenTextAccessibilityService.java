package com.maymi.keyboard;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.hardware.HardwareBuffer;
import android.view.Display;
import android.view.WindowManager;
import android.graphics.PixelFormat;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.content.Intent;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import android.os.Build;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.lang.ref.WeakReference;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityWindowInfo;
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
    private WindowManager windowManager;
    private View gameOverlay;
    private boolean overlayEnabled=false;

    public interface CaptureCallback { void onCaptured(Bitmap bitmap); void onError(int errorCode); }

    @Override public void onCreate(){super.onCreate();activeService=new WeakReference<>(this);windowManager=(WindowManager)getSystemService(WINDOW_SERVICE);}

    public static boolean startGameOverlay(){ScreenTextAccessibilityService service=activeService.get();if(service==null)return false;return service.showGameOverlay();}
    public static void stopGameOverlay(){ScreenTextAccessibilityService service=activeService.get();if(service!=null)service.removeGameOverlay();}

    private boolean showGameOverlay(){
        if(overlayEnabled)return true;
        if(windowManager==null)return false;
        LinearLayout bar=new LinearLayout(this);bar.setOrientation(LinearLayout.HORIZONTAL);bar.setGravity(Gravity.CENTER_VERTICAL);bar.setPadding(8,4,8,4);
        GradientDrawable bg=new GradientDrawable();bg.setColor(Color.rgb(27,30,39));bg.setCornerRadius(28);bg.setStroke(1,Color.rgb(110,120,150));bar.setBackground(bg);
        TextView scan=overlayButton("MayMi • SCAN");scan.setOnClickListener(v->captureAndRecognizeGameChat());bar.addView(scan,new LinearLayout.LayoutParams(-2,48));
        TextView close=overlayButton("×");close.setTextSize(22);close.setOnClickListener(v->removeGameOverlay());LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(48,48);cp.leftMargin=5;bar.addView(close,cp);
        WindowManager.LayoutParams params=new WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT);
        params.gravity=Gravity.TOP|Gravity.END;params.x=dp(12);params.y=dp(100);
        try{windowManager.addView(bar,params);gameOverlay=bar;overlayEnabled=true;return true;}catch(Exception ignored){gameOverlay=null;overlayEnabled=false;return false;}
    }
    private TextView overlayButton(String label){TextView t=new TextView(this);t.setText(label);t.setTextColor(Color.WHITE);t.setTextSize(14);t.setTypeface(null,Typeface.BOLD);t.setGravity(Gravity.CENTER);t.setPadding(12,0,12,0);return t;}
    private int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private void removeGameOverlay(){if(gameOverlay!=null){try{windowManager.removeView(gameOverlay);}catch(Exception ignored){}gameOverlay=null;}overlayEnabled=false;}
    private void captureAndRecognizeGameChat(){
        if(Build.VERSION.SDK_INT<30)return;
        captureScreen(new CaptureCallback(){
            @Override public void onCaptured(Bitmap bitmap){
                TextRecognizer recognizer=TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
                recognizer.process(InputImage.fromBitmap(bitmap,0)).addOnSuccessListener(result->{
                    StringBuilder lines=new StringBuilder();
                    for(com.google.mlkit.vision.text.Text.TextBlock block:result.getTextBlocks())for(com.google.mlkit.vision.text.Text.Line line:block.getLines()){
                        String value=line.getText().trim();
                        if(value.length()>1&&value.matches("(?s).*\\p{IsLatin}.*")&&!value.equalsIgnoreCase("MayMi • SCAN")){
                            if(lines.length()>0)lines.append('\\n');lines.append(value);
                        }
                    }
                    if(lines.length()==0)return;
                    Intent intent=new Intent(ScreenTextAccessibilityService.this,TranslatorActivity.class);
                    intent.putExtra("source_text",lines.toString());intent.putExtra("game_scan",true);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    startActivity(intent);
                }).addOnCompleteListener(task->{recognizer.close();bitmap.recycle();});
            }
            @Override public void onError(int code){}
        });
    }
    @Override public void onDestroy(){removeGameOverlay();if(activeService.get()==this)activeService=new WeakReference<>(null);super.onDestroy();}

    /** Captures the current display for user-initiated OCR scans on Android 11+. */
    public static void captureScreen(CaptureCallback callback){
        ScreenTextAccessibilityService service=activeService.get();
        if(service==null||Build.VERSION.SDK_INT<30){if(callback!=null)callback.onError(-1);return;}
        TakeScreenshotCallback screenshotCallback=new TakeScreenshotCallback(){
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
        };
        if(Build.VERSION.SDK_INT>=34){
            int gameWindowId=-1;
            for(AccessibilityWindowInfo window:service.getWindows()){
                if(window.getType()!=AccessibilityWindowInfo.TYPE_APPLICATION)continue;
                AccessibilityNodeInfo root=window.getRoot();
                boolean external=root!=null&&root.getPackageName()!=null&&!service.getPackageName().contentEquals(root.getPackageName());
                if(root!=null)root.recycle();
                if(external){gameWindowId=window.getId();break;}
            }
            if(gameWindowId>=0){service.takeScreenshotOfWindow(gameWindowId,SCREENSHOT_EXECUTOR,screenshotCallback);return;}
        }
        service.takeScreenshot(Display.DEFAULT_DISPLAY,SCREENSHOT_EXECUTOR,screenshotCallback);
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
