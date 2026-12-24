package com.maymi.keyboard;

import android.inputmethodservice.InputMethodService;
import android.view.Gravity;
import android.view.View;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import java.text.BreakIterator;
import java.util.Locale;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.PopupWindow;
import android.widget.HorizontalScrollView;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.ColorDrawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Collections;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

public class MayMiImeService extends InputMethodService {
    private boolean english=false, symbols=false, shift=false;
    private LinearLayout panel, candidates;
    private String typedBuffer="";
    private int currentSelStart=-1, currentSelEnd=-1;
    private boolean backspaceHoldConsumed=false;
    private long backspaceDownAt=0L;
    private final Runnable heldBackspaceWord=new Runnable(){
        @Override public void run(){
            if(backspaceDownAt>0L && SystemClock.uptimeMillis()-backspaceDownAt<1200L){
                deleteWordBeforeCursor();
                handler.postDelayed(this,250L);
            }
        }
    };
    private boolean hasPendingThawetho=false;
    private final Runnable heldBackspaceClear=()->{
        backspaceHoldConsumed=true;
        selectAllAndDelete();
    };
    private PopupWindow previewPopup, alternatePopup;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final List<String> paliWords=new ArrayList<>();
    private volatile boolean paliLoaded=false;
    private final int bg=Color.rgb(18,19,24), keyBg=Color.rgb(38,40,47),
        functionBg=Color.rgb(54,57,66), ink=Color.WHITE, muted=Color.rgb(190,194,205),
        accent=Color.rgb(151,169,255);

    // Frozen/Zawgyi-Old inspired QWERTY map. Values are Unicode, not Zawgyi bytes.
    // All 33 Myanmar basic consonants are directly accessible on the main page.
    // The shift page contains vowels, medials, signs and common punctuation.
    private static final String[][] MM = {
        // Familiar Zawgyi/Frozen-style high-frequency positions first.
        {"ဆ","တ","န","မ","အ","ပ","က","င","သ","စ"},
        {"ဖ","ထ","ခ","လ","ဗ","ဘ","ဉ","ယ","ရ"},
        // Less frequently used consonants remain directly available below.
        {"ဂ","ဃ","ဇ","ဈ","ဋ","ဌ","ဍ"},
        {"ဎ","ဏ","ဒ","ဓ","ဝ","ဟ","ဠ"}
    };
    private static final String[][] MM_SHIFT = {
        {"ေ","ဲ","ိ","ီ","ု","ူ","ါ","ာ","ံ"},
        {"့","း","်","ျ","ြ","ွ","ှ","္"},
        {"ဣ","ဤ","ဥ","ဦ","ဧ","ဩ","ဪ","၌","၍"},
        {"၏","၎","။","၊"}
    };
    private static final String[][] EN = {
        {"q","w","e","r","t","y","u","i","o","p"},
        {"a","s","d","f","g","h","j","k","l"},
        {"z","x","c","v","b","n","m"}
    };
    private static final String[][] SYM = {
        {"1","2","3","4","5","6","7","8","9","0"},
        {"@","#","$","%","&","-","+","(",")"},
        {"*","'","\"",";",":","!","?","၊","။"}
    };
    private static final String[] COMMON={
        "မင်္ဂလာပါ","ကျေးဇူးတင်ပါတယ်","နေကောင်းလား","ဟုတ်ကဲ့","ဟုတ်ပါတယ်","ဗုဒ္ဓ","ဓမ္မ","ပါဠ်ဆင့်"
    };
    private static final String[] WORDS={
        "မင်္ဂလာပါ","ကျေးဇူး","ကျေးဇူးတင်ပါတယ်","ကျေးဇူးပါ","နေကောင်းလား","နေကောင်းပါတယ်","ဟုတ်ကဲ့","ဟုတ်တယ်","မဟုတ်ဘူး","ဟုတ်ပါတယ်",
        "ကျွန်တော်","ကျွန်မ","ကိုကို","မေမီ","မြန်မာ","မြန်မာစာ","မြန်မာနိုင်ငံ","စာလုံးပေါင်း","သတ်ပုံ","စကားလုံး",
        "ဘုရား","တရား","သံဃာ","သံဃာတော်","ရတနာသုံးပါး","ဗုဒ္ဓ","ဗုဒ္ဓဘာသာ","ဓမ္မ","ပါဠိ","ပါဠ်ဆင့်","ပရိတ်","ပဋ္ဌာန်း",
        "အဘိဓမ္မာ","ပိဋကတ်","သုတ်","ဝိနည်း","သင်္ကန်း","သင်္ခါရ","ကမ္မ","ကမ္မဋ္ဌာန်း","နိဗ္ဗာန်","အနိစ္စ","ဒုက္ခ","အနတ္တ",
        "မေတ္တာ","ကရုဏာ","မုဒိတာ","ဥပေက္ခာ","သီလ","သမာဓိ","ပညာ","သဒ္ဓါ","သစ္စာ","သတိ","ဝိပဿနာ","ဒါန","ဘာဝနာ",
        "ကုသိုလ်","အကုသိုလ်","မင်္ဂလာ","ငြိမ်းချမ်း","ကျန်းမာပါစေ","အောင်မြင်ပါစေ","အဆင်ပြေပါစေ","ချစ်တယ်",
        "ဘာလုပ်နေလဲ","ဘယ်သွားမလဲ","ဒီနေ့","မနက်ဖြန်","မိသားစု","သူငယ်ချင်း","စာအုပ်","ဖုန်း","ကောင်းတယ်","တောင်းပန်ပါတယ်"
    };
    private static final String[] PALI={
        "က္","ဂ္","စ္","ဇ္","ဋ္","ဌ္","ဏ္","တ္","ဒ္","န္","ပ္","ဗ္","မ္","ယျ","လ္","ဝ္","သ္","ဟ္",
        "က္က","က္ခ","ဂ္ဂ","စ္စ","ဋ္ဋ","ဏ္ဏ","တ္တ","ဒ္ဒ","န္ဒ","န္တ","ပ္ပ","ဗ္ဗ","မ္မ","လ္လ","သ္သ","ဒ္ဓ","ဗ္ဘ"
    };

    @Override public View onCreateInputView(){
        loadPaliDictionaryAsync();
        panel=new LinearLayout(this); panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(4),dp(4),dp(4),dp(14));
        applyPanelFrame(panel);
        panel.setMinimumHeight(0);
        panel.setLayoutParams(new android.view.ViewGroup.LayoutParams(-1,-2));
        rebuild(); return panel;
    }
    @Override public void onStartInputView(android.view.inputmethod.EditorInfo info,boolean restarting){
        super.onStartInputView(info,restarting); typedBuffer="";
        currentSelStart=-1; currentSelEnd=-1; refreshCandidates();
    }

    @Override public void onUpdateSelection(int oldSelStart,int oldSelEnd,int newSelStart,int newSelEnd,int candidatesStart,int candidatesEnd){
        super.onUpdateSelection(oldSelStart,oldSelEnd,newSelStart,newSelEnd,candidatesStart,candidatesEnd);
        boolean cursorJump = newSelStart==newSelEnd && oldSelStart>=0 &&
                Math.abs(newSelStart-oldSelStart)>1;
        if(cursorJump){ typedBuffer=""; }
        currentSelStart=newSelStart; currentSelEnd=newSelEnd;
        if(cursorJump) refreshCandidates();
    }
    private void rebuild(){
        if(panel==null)return;
        panel.removeAllViews();
        panel.setMinimumHeight(0);
        panel.setLayoutParams(new android.view.ViewGroup.LayoutParams(-1,-2));

        LinearLayout top=new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setContentDescription("keyboard-top-toolbar");
        TextView brand=new TextView(this); brand.setText("MayMi"); brand.setTextColor(accent);
        brand.setTextSize(15); brand.setTypeface(Typeface.DEFAULT_BOLD); brand.setPadding(dp(9),0,0,0);
        top.addView(brand,new LinearLayout.LayoutParams(0,dp(38),1));
        addFunction(top,symbols?"ABC":"123",()->{symbols=!symbols;shift=false;rebuild();},.65f);
        addFunction(top,"္",()->showPaliPanel(),.65f);
        addFunction(top,"⚙",()->{
            try{startActivity(new android.content.Intent(this,MainActivity.class).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));}
            catch(Exception ignored){}
        },.65f);
        panel.addView(top,new LinearLayout.LayoutParams(-1,dp(42)));

        candidates=new LinearLayout(this);
        candidates.setGravity(Gravity.CENTER_VERTICAL);
        candidates.setContentDescription("keyboard-suggestion-bar");
        refreshCandidates();

        if(english && !symbols){
            buildEnglishKeyboard();
        }else{
            if(candidates.getVisibility()!=View.GONE)
                panel.addView(candidates,new LinearLayout.LayoutParams(-1,dp(38)));
            String[][] rows=symbols?SYM:(shift?MM_SHIFT:MM);
            for(int i=0;i<rows.length;i++)addKeyRow(rows[i]);
            buildDefaultBottomRow();
        }
    }

    private void buildEnglishKeyboard(){
        // The suggestion bar is truly absent while idle; it must not reserve a blank row.
        if(candidates.getChildCount()>0){
            candidates.setVisibility(View.VISIBLE);
            panel.addView(candidates,new LinearLayout.LayoutParams(-1,dp(38)));
        }else{
            candidates.setVisibility(View.GONE);
        }

        addEnglishLetterRow(EN[0],"english-row-1",false);
        addEnglishLetterRow(EN[1],"english-row-2",true);

        LinearLayout third=new LinearLayout(this);
        third.setGravity(Gravity.CENTER);
        third.setContentDescription("english-row-3");
        addEnglishSpecialKey(third,shift?"⇧":"⇧",1.35f,()->{shift=!shift;rebuild();});
        for(String letter:EN[2]){
            final String value=letter;
            TextView key=key(shift?value.toUpperCase():value,false,17);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(54),1f);
            lp.setMargins(dp(2),dp(2),dp(2),dp(2));
            third.addView(key,lp);
            key.setOnClickListener(v->{typeText(shift?value.toUpperCase():value);if(shift){shift=false;rebuild();}});
        }
        addEnglishSpecialKey(third,"⌫",1.35f,this::backspace);
        panel.addView(third,new LinearLayout.LayoutParams(-1,dp(58)));

        LinearLayout bottom=new LinearLayout(this);
        bottom.setGravity(Gravity.CENTER);
        bottom.setContentDescription("english-bottom-row");
        addEnglishBottom(bottom,"123",1.0f,()->{symbols=true;shift=false;rebuild();});
        addEnglishBottom(bottom,"☺",.9f,()->finishWith("😊"));
        addEnglishBottom(bottom,"🌐",.9f,()->{english=false;symbols=false;shift=false;typedBuffer="";rebuild();});
        addEnglishBottom(bottom,"English",2.65f,()->finishWith(" "));
        addEnglishBottom(bottom,".",.75f,()->finishWith("."));
        addEnglishBottom(bottom,"↵",.9f,this::enterAction);
        LinearLayout.LayoutParams bottomLp=new LinearLayout.LayoutParams(-1,dp(48));
        panel.addView(bottom,bottomLp);
    }

    private void addEnglishLetterRow(String[] letters,String description,boolean centered){
        LinearLayout row=new LinearLayout(this);
        row.setGravity(Gravity.CENTER);
        row.setContentDescription(description);
        if(centered){
            row.setPadding(dp(5),0,dp(5),0);
        }
        for(String value:letters){
            TextView key=key(shift?value.toUpperCase():value,false,17);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(54),1f);
            lp.setMargins(dp(centered?0.5f:2f),dp(2),dp(centered?0.5f:2f),dp(2));
            row.addView(key,lp);
            key.setOnClickListener(v->{typeText(shift?value.toUpperCase():value);if(shift){shift=false;rebuild();}});
            key.setOnLongClickListener(v->{showAlternates(key,value);return true;});
        }
        LinearLayout.LayoutParams rowLp=new LinearLayout.LayoutParams(-1,dp(58));
        panel.addView(row,rowLp);
    }

    private void addEnglishSpecialKey(LinearLayout row,String label,float weight,Runnable action){
        TextView key=key(label,true,16);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(54),weight);
        lp.setMargins(dp(2),dp(2),dp(2),dp(2));
        row.addView(key,lp);
        key.setOnClickListener(v->action.run());
    }

    private void addEnglishBottom(LinearLayout row,String label,float weight,Runnable action){
        TextView key=key(label,true,label.length()>5?11:(label.length()>3?12:15));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(48),weight);
        lp.setMargins(dp(2),0,dp(2),0);
        row.addView(key,lp);
        key.setOnClickListener(v->action.run());
    }

    private void buildDefaultBottomRow(){
        LinearLayout bottom=new LinearLayout(this);
        bottom.setGravity(Gravity.CENTER);
        bottom.setContentDescription("keyboard-bottom-row");
        addBottom(bottom,english?"မြန်မာ":"ABC",1.05f,()->{english=!english;symbols=false;shift=false;typedBuffer="";rebuild();});
        addBottom(bottom,"⇧",.72f,()->{shift=!shift;rebuild();});
        addBottom(bottom,"☺",.72f,()->finishWith("😊"));
        addBottom(bottom,"space",2.25f,()->finishWith(" "));
        addBottom(bottom,"⌫",.85f,this::backspace);
        addBottom(bottom,"↵",.85f,this::enterAction);
        panel.addView(bottom,new LinearLayout.LayoutParams(-1,dp(48)));
    }
    private void addFunction(LinearLayout row,String label,Runnable action,float weight){
        TextView v=key(label,true,15); LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(29),weight);
        p.setMargins(dp(2),0,dp(2),0); row.addView(v,p); v.setOnClickListener(w->action.run());
    }
    private void addKeyRow(String[] keys){
        LinearLayout row=new LinearLayout(this); row.setGravity(Gravity.CENTER);
        for(String value:keys){
            TextView v=key(value,false,english?17:19);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(47),1);
            p.setMargins(dp(2),dp(3),dp(2),dp(3)); row.addView(v,p);
            v.setOnClickListener(w->{
                String out=value;
                if(english&&shift&&out.length()==1)out=out.toUpperCase();
                typeText(out);
                if(english&&shift){shift=false;rebuild();}
            });
            v.setOnLongClickListener(w->{showAlternates(v,value);return true;});
        }
        panel.addView(row,new LinearLayout.LayoutParams(-1,dp(53)));
    }
    private void addBottom(LinearLayout row,String label,float weight,Runnable action){
        TextView v=key(label,true,label.length()>4?12:15);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(40),weight);
        p.setMargins(dp(2),dp(1),dp(2),dp(1)); row.addView(v,p); v.setOnClickListener(w->action.run());
    }
    private TextView key(String label,boolean function,int size){
        TextView v=new TextView(this); v.setText(label); v.setTextSize(size); v.setTextColor(ink);
        v.setGravity(Gravity.CENTER); v.setSingleLine(true); v.setTypeface(Typeface.DEFAULT);
        v.setIncludeFontPadding(false); v.setBackground(create3DKeyBackground(function?functionBg:keyBg,dp(7)));
        v.setElevation(dp(function?0:2));
        v.setOnTouchListener((view,event)->{
            if(event.getAction()==MotionEvent.ACTION_DOWN){
                if("⌫".equals(label)){
                    backspaceHoldConsumed=false;
                    backspaceDownAt=SystemClock.uptimeMillis();
                    handler.removeCallbacks(heldBackspaceWord);
                    handler.removeCallbacks(heldBackspaceClear);
                    handler.postDelayed(heldBackspaceWord,600L);
                    handler.postDelayed(heldBackspaceClear,1200L);
                }
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                view.setScaleX(.96f);view.setScaleY(.96f);showPreview(view,label);
            }else if(event.getAction()==MotionEvent.ACTION_UP||event.getAction()==MotionEvent.ACTION_CANCEL){
                if("⌫".equals(label)){
                    backspaceDownAt=0L;
                    handler.removeCallbacks(heldBackspaceWord);
                    handler.removeCallbacks(heldBackspaceClear);
                }
                view.setScaleX(1f);view.setScaleY(1f);
                handler.postDelayed(this::hidePreview,80);
                if("⌫".equals(label) && backspaceHoldConsumed){ backspaceHoldConsumed=false; return true; }
            }
            return false;
        });
        return v;
    }
    private static final int THEME_LIGHT=0, THEME_DARK=1, THEME_GLASS=2;

    private int resolvedKeyboardTheme(){
        android.content.SharedPreferences prefs=getSharedPreferences("maymi_settings",MODE_PRIVATE);
        String value=prefs.getString("keyboard_theme",prefs.getString("theme","System"));
        if(value==null)value="System";
        String normalized=value.trim().toLowerCase(Locale.ROOT);
        if(normalized.contains("glass"))return THEME_GLASS;
        if(normalized.equals("light"))return THEME_LIGHT;
        if(normalized.equals("dark"))return THEME_DARK;
        int night=getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        return night==android.content.res.Configuration.UI_MODE_NIGHT_YES?THEME_DARK:THEME_LIGHT;
    }

    private int keyBorderColor(){
        switch(resolvedKeyboardTheme()){
            case THEME_LIGHT:return Color.rgb(100,116,139); // #64748B
            case THEME_GLASS:return Color.argb(115,255,255,255); // #73FFFFFF
            default:return Color.rgb(91,103,125); // #5B677D
        }
    }

    private void applyPanelFrame(LinearLayout target){
        int theme=resolvedKeyboardTheme();
        int fill,border;
        if(theme==THEME_LIGHT){
            fill=Color.rgb(226,232,240); border=Color.rgb(148,163,184);
        }else if(theme==THEME_GLASS){
            fill=Color.argb(204,18,23,36); border=Color.argb(128,255,255,255);
        }else{
            fill=Color.rgb(17,22,34); border=Color.rgb(71,85,105);
        }
        GradientDrawable frame=new GradientDrawable();
        frame.setColor(fill);
        float r=dp(16);
        frame.setCornerRadii(new float[]{r,r,r,r,0,0,0,0});
        frame.setStroke(Math.max(2,Math.round(1.5f*getResources().getDisplayMetrics().density)),border);
        target.setBackground(frame);
        target.setClipToOutline(true);
    }

    /** One crisp outline on the key face; the 3.5dp depth lip has no stroke. */
    private Drawable create3DKeyBackground(int color,int radius){
        float density=getResources().getDisplayMetrics().density;
        int stroke=Math.max(2,Math.round(1.2f*density));
        int lipHeight=dp(3.5f);
        GradientDrawable lip=new GradientDrawable();
        lip.setColor(resolvedKeyboardTheme()==THEME_LIGHT?Color.rgb(148,163,184):Color.rgb(8,11,18));
        lip.setCornerRadius(radius);
        GradientDrawable face=new GradientDrawable();
        face.setColor(color);
        face.setCornerRadius(radius);
        face.setStroke(stroke,keyBorderColor());
        LayerDrawable layers=new LayerDrawable(new Drawable[]{lip,face});
        layers.setLayerInset(1,0,0,0,lipHeight);
        return layers;
    }

    private GradientDrawable round(int color,int radius){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(radius);
        d.setStroke(Math.max(2,Math.round(1.2f*getResources().getDisplayMetrics().density)),keyBorderColor());return d;
    }
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private void showPreview(View anchor,String value){
        hidePreview();
        TextView bubble=new TextView(this);bubble.setText(value);bubble.setTextSize(27);
        bubble.setTextColor(Color.rgb(30,31,36));bubble.setGravity(Gravity.CENTER);
        bubble.setBackground(round(Color.WHITE,dp(12)));
        int popupWidth=dp(58), popupHeight=dp(62);
        previewPopup=new PopupWindow(bubble,popupWidth,popupHeight,false);
        previewPopup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));previewPopup.setElevation(dp(8));
        // Anchor the preview to the exact key being pressed. Center it over that
        // key and place it immediately above the key, not at a fixed keyboard position.
        try{
            previewPopup.showAsDropDown(anchor,(anchor.getWidth()-popupWidth)/2,
                    -anchor.getHeight()-popupHeight);
        }catch(Exception ignored){}
    }
    private void hidePreview(){if(previewPopup!=null){try{previewPopup.dismiss();}catch(Exception ignored){}previewPopup=null;}}
    private void showAlternates(View anchor,String base){
        hidePreview(); if(alternatePopup!=null)alternatePopup.dismiss();
        String[] options=alternates(base);
        LinearLayout choices=new LinearLayout(this);choices.setPadding(dp(5),dp(5),dp(5),dp(5));
        choices.setBackground(round(Color.rgb(48,50,58),dp(12)));
        for(String option:options){
            TextView t=new TextView(this);t.setText(option);t.setTextSize(19);t.setTextColor(Color.WHITE);
            t.setGravity(Gravity.CENTER);t.setPadding(dp(9),dp(7),dp(9),dp(7));
            choices.addView(t);t.setOnClickListener(v->{typeText(option);alternatePopup.dismiss();alternatePopup=null;});
        }
        alternatePopup=new PopupWindow(choices,-2,-2,true);alternatePopup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        alternatePopup.setElevation(dp(9));int[] pos=new int[2];anchor.getLocationOnScreen(pos);
        try{alternatePopup.showAtLocation(panel,Gravity.NO_GRAVITY,Math.max(0,pos[0]-dp(35)),Math.max(dp(2),pos[1]-dp(62)));}
        catch(Exception ignored){}
    }
    private String[] alternates(String key){
        if(key.equals("ေ"))return new String[]{"ေ","ဲ","ံ","ိ","ီ","ု","ူ"};
        if(key.equals("်"))return new String[]{"်","့","း","္"};
        if(key.equals("ိ"))return new String[]{"ိ","ီ","ဲ"};
        if(key.equals("ု"))return new String[]{"ု","ူ","ို"};
        if(key.equals("္"))return PALI;
        if(key.equals("ျ"))return new String[]{"ျ","ြ","ွ","ှ"};
        if(key.equals("က"))return new String[]{"က","ခ","ဂ","ဃ","င"};
        if(key.equals("ဆ"))return new String[]{"ဆ","စ","ဇ","ဈ"};
        if(key.equals("စ"))return new String[]{"စ","ဆ","ဇ","ဈ"};
        if(key.equals("တ"))return new String[]{"တ","ထ","ဒ","ဓ","ဋ","ဌ","ဍ","ဎ","ဏ"};
        if(key.equals("န"))return new String[]{"န","ဏ","ဉ","ည"};
        if(key.equals("မ"))return new String[]{"မ","ပ","ဖ","ဗ","ဘ"};
        if(key.equals("အ"))return new String[]{"အ","ဣ","ဤ","ဥ","ဦ","ဧ","ဩ","ဪ"};
        if(key.equals("၌"))return new String[]{"၌","၍","၎","၏"};
        if(key.equals("သ"))return new String[]{"သ","ဟ","ဠ","ဿ"};
        if(key.equals("လ"))return new String[]{"လ","ဠ"};
        if(key.equals("ရ"))return new String[]{"ရ","ယ","ဝ"};
        if(key.equals("တ"))return new String[]{"တ","ထ","ဒ","ဓ","န"};
        if(key.equals("န"))return new String[]{"န","ဏ","ဉ","ည"};
        if(key.equals("မ"))return new String[]{"မ","ပ","ဖ","ဗ","ဘ"};
        return new String[]{key};
    }
    private void addPaliSection(LinearLayout container,String heading,int from,int to){
        TextView title=new TextView(this);
        title.setText(heading);title.setTextColor(accent);title.setTextSize(12);
        title.setTypeface(Typeface.DEFAULT_BOLD);title.setPadding(dp(5),dp(7),dp(5),dp(4));
        container.addView(title,new LinearLayout.LayoutParams(-1,dp(27)));
        int columns=4;
        for(int i=from;i<to;i+=columns){
            LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER);
            for(int j=i;j<Math.min(i+columns,to);j++){
                final String syllable=PALI[j];
                TextView key=key(syllable,false,18);
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(39),1);
                lp.setMargins(dp(3),dp(3),dp(3),dp(3));row.addView(key,lp);
                key.setOnClickListener(v->{
                    typeText(syllable);
                    if(alternatePopup!=null){alternatePopup.dismiss();alternatePopup=null;}
                });
            }
            container.addView(row,new LinearLayout.LayoutParams(-1,dp(45)));
        }
    }
    private void showPaliPanel(){
        if(alternatePopup!=null)alternatePopup.dismiss();
        LinearLayout content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(7),dp(5),dp(7),dp(7));
        content.setBackground(round(bg,dp(14)));
        TextView heading=new TextView(this);heading.setText("ပါဠ်ဆင့် စာလုံးများ");
        heading.setTextColor(ink);heading.setTextSize(15);heading.setTypeface(Typeface.DEFAULT_BOLD);
        heading.setGravity(Gravity.CENTER_VERTICAL);heading.setPadding(dp(5),dp(3),dp(5),dp(5));
        content.addView(heading,new LinearLayout.LayoutParams(-1,dp(31)));
        // Separate the virama starters from ready-made stacked consonants.
        addPaliSection(content,"အဆင့်ဆင့် ရိုက်ရန် (္)",0,18);
        addPaliSection(content,"အသင့်သုံး ပါဠ်ဆင့်တွဲများ",18,PALI.length);
        android.widget.ScrollView scroll=new android.widget.ScrollView(this);
        scroll.setFillViewport(false);scroll.setVerticalScrollBarEnabled(false);scroll.addView(content);
        alternatePopup=new PopupWindow(scroll,dp(318),dp(250),true);
        alternatePopup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        alternatePopup.setElevation(dp(10));alternatePopup.setOutsideTouchable(true);
        try{alternatePopup.showAtLocation(panel,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL,0,dp(86));}
        catch(Exception ignored){}
    }
    // Myanmar Unicode U+1031 (ေ) is stored before its base consonant.
    // If users tap a consonant first and then the ေ key, move ေ to the
    // correct logical position instead of committing malformed order.
    private int lastMyanmarBaseIndex(String text){
        for(int i=text.length();i>0;){
            int cp=text.codePointBefore(i);
            int start=i-Character.charCount(cp);
            if((cp>=0x1000&&cp<=0x1021)||(cp>=0x1023&&cp<=0x102A)||
               (cp>=0x1050&&cp<=0x1055)||(cp>=0x105A&&cp<=0x105D)) return start;
            i=start;
        }
        return -1;
    }
    private void typeText(String value){
        InputConnection ic=getCurrentInputConnection();if(ic==null)return;
        CharSequence beforeSeq=ic.getTextBeforeCursor(24,0);
        String before=beforeSeq==null?"":beforeSeq.toString();
        String commit=value;
        int replaceBefore=0;

        // Preserve Myanmar ေ reordering, but only rewrite the single
        // immediately preceding consonant at the live cursor—not the stale
        // in-memory buffer or any text elsewhere in the paragraph.
        if(!english && "\\u1031".equals(value) && !before.isEmpty()){
            int base=lastMyanmarBaseIndex(before);
            if(base>=0){
                String tail=before.substring(base);
                int cp=tail.codePointAt(0);
                boolean onlyBase=tail.codePointCount(0,tail.length())==1 &&
                        ((cp>=0x1000&&cp<=0x1021)||(cp>=0x1023&&cp<=0x102A)||
                         (cp>=0x1050&&cp<=0x1055)||(cp>=0x105A&&cp<=0x105D));
                if(onlyBase){ replaceBefore=tail.length(); commit="\\u1031"+tail; }
            }
        }
        ic.beginBatchEdit();
        try{
            if(replaceBefore>0)ic.deleteSurroundingText(replaceBefore,0);
            ic.commitText(commit,1);
        }finally{ ic.endBatchEdit(); }
        if(value.equals(" ")||value.equals("\\n")) typedBuffer="";
        else typedBuffer+=commit;
        if(typedBuffer.length()>40)typedBuffer=typedBuffer.substring(typedBuffer.length()-40);
        refreshCandidates();
    }
    private void finishWith(String value){typeText(value);}

    private boolean hasSelection(InputConnection ic){
        if(currentSelStart>=0 && currentSelEnd>=0 && currentSelStart!=currentSelEnd)return true;
        try{
            CharSequence selected=ic.getSelectedText(0);
            return selected!=null && selected.length()>0;
        }catch(Exception ignored){return false;}
    }

    private boolean deleteSelection(InputConnection ic){
        if(!hasSelection(ic))return false;
        ic.beginBatchEdit();
        try{ ic.commitText("",1); }
        finally{ ic.endBatchEdit(); }
        typedBuffer=""; hasPendingThawetho=false;
        currentSelStart=-1; currentSelEnd=-1;
        return true;
    }

    private boolean selectAllText(){
        InputConnection ic=getCurrentInputConnection();if(ic==null)return false;
        try{
            if(ic.performContextMenuAction(android.R.id.selectAll))return true;
        }catch(Exception ignored){}
        try{
            ExtractedTextRequest request=new ExtractedTextRequest();
            request.token=1;
            ExtractedText extracted=ic.getExtractedText(request,0);
            if(extracted!=null && extracted.text!=null){
                return ic.setSelection(0,extracted.text.length());
            }
        }catch(Exception ignored){}
        return false;
    }

    private boolean selectAllAndDelete(){
        if(!selectAllText())return false;
        InputConnection ic=getCurrentInputConnection();
        return ic!=null && deleteSelectionAfterSelectAll(ic);
    }

    private boolean deleteSelectionAfterSelectAll(InputConnection ic){
        ic.beginBatchEdit();
        try{ic.commitText("",1);}
        finally{ic.endBatchEdit();}
        typedBuffer=""; hasPendingThawetho=false;
        currentSelStart=-1; currentSelEnd=-1;
        refreshCandidates();
        return true;
    }

    private void backspace(){
        InputConnection ic=getCurrentInputConnection();if(ic==null)return;
        if(deleteSelection(ic)){refreshCandidates();return;}
        CharSequence beforeSeq=ic.getTextBeforeCursor(32,0);
        if(beforeSeq==null || beforeSeq.length()==0){refreshCandidates();return;}
        String before=beforeSeq.toString();
        int deleteStart=CursorEditUtils.previousDeletionStart(before);
        if(deleteStart<0 || deleteStart>=before.length())return;
        int deleteCount=before.length()-deleteStart;
        ic.beginBatchEdit();
        try{ ic.deleteSurroundingText(deleteCount,0); }
        finally{ ic.endBatchEdit(); }
        typedBuffer="";
        hasPendingThawetho=false;
        refreshCandidates();
    }

    private void deleteWordBeforeCursor(){
        InputConnection ic=getCurrentInputConnection();if(ic==null)return;
        if(deleteSelection(ic))return;
        CharSequence beforeSeq=ic.getTextBeforeCursor(256,0);
        if(beforeSeq==null || beforeSeq.length()==0)return;
        String before=beforeSeq.toString();
        int end=before.length(), start=end;
        while(start>0 && Character.isWhitespace(before.charAt(start-1)))start--;
        while(start>0 && !Character.isWhitespace(before.charAt(start-1)))start--;
        if(start==end)start=CursorEditUtils.previousDeletionStart(before);
        if(start<0)return;
        ic.beginBatchEdit();
        try{ic.deleteSurroundingText(end-start,0);}
        finally{ic.endBatchEdit();}
        typedBuffer=""; hasPendingThawetho=false; refreshCandidates();
    }

    private void enterAction(){
        InputConnection ic=getCurrentInputConnection();if(ic==null)return;
        int action=getCurrentInputEditorInfo()==null?0:getCurrentInputEditorInfo().imeOptions&0xff;
        if(action==android.view.inputmethod.EditorInfo.IME_ACTION_GO||action==android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH||
           action==android.view.inputmethod.EditorInfo.IME_ACTION_SEND||action==android.view.inputmethod.EditorInfo.IME_ACTION_NEXT||
           action==android.view.inputmethod.EditorInfo.IME_ACTION_DONE)ic.performEditorAction(action);
        else typeText("\n");
        typedBuffer="";
    }
    private void chooseCandidate(String word){
        InputConnection ic=getCurrentInputConnection();if(ic==null)return;
        int count=typedBuffer.codePointCount(0,typedBuffer.length());
        boolean selected=hasSelection(ic);
        if(!selected && count>0){
            CharSequence before=ic.getTextBeforeCursor(Math.max(24,typedBuffer.length()+4),0);
            if(before==null || !before.toString().endsWith(typedBuffer))count=0;
        }
        ic.beginBatchEdit();
        try{
            if(!selected && count>0)ic.deleteSurroundingTextInCodePoints(count,0);
            ic.commitText(word,1);
        }finally{ic.endBatchEdit();}
        typedBuffer=""; hasPendingThawetho=false;
        currentSelStart=-1; currentSelEnd=-1;
        refreshCandidates();
    }
    private void loadPaliDictionaryAsync(){
        if(paliLoaded)return;
        new Thread(()->{
            List<String> loaded=new ArrayList<>();
            try(BufferedReader reader=new BufferedReader(new InputStreamReader(
                    getAssets().open("pali_words.jsonl"), StandardCharsets.UTF_8), 65536)){
                String line;
                while((line=reader.readLine())!=null){
                    try{
                        String word=new JSONObject(line).optString("pali_word","");
                        if(!word.isEmpty())loaded.add(word);
                    }catch(Exception ignored){}
                }
                // Add the MIT-licensed Myanmar word lists (nouns, verbs, adjectives, etc.).
                String[] files={"adjectives.json","adverbs.json","conjunctions.json","nouns.json",
                        "particles.json","postpositions.json","pronouns.json","verbs.json"};
                for(String file:files){
                    try(BufferedReader wordReader=new BufferedReader(new InputStreamReader(
                            getAssets().open("myanmar_words/"+file), StandardCharsets.UTF_8))){
                        StringBuilder json=new StringBuilder(); String part;
                        while((part=wordReader.readLine())!=null)json.append(part);
                        org.json.JSONArray words=new org.json.JSONArray(json.toString());
                        for(int i=0;i<words.length();i++){
                            String word=words.optString(i,"");
                            if(!word.isEmpty())loaded.add(word);
                        }
                    }catch(Exception ignored){}
                }
                // Add Kanaung word list derived from the 2003 Myanmar Spelling Book.
                // Supplemental suggestions only; this is not the latest official edition.
                try(BufferedReader wordReader=new BufferedReader(new InputStreamReader(
                        getAssets().open("kanaung_wordlists.list"), StandardCharsets.UTF_8), 65536)){
                    String word;
                    while((word=wordReader.readLine())!=null){
                        word=word.replace("\uFEFF","").trim();
                        if(!word.isEmpty())loaded.add(word);
                    }
                }catch(Exception ignored){}
                // Remove duplicates before binary-search prefix suggestions.
                java.util.Set<String> unique=new java.util.TreeSet<>(loaded);
                loaded.clear(); loaded.addAll(unique);
                synchronized(paliWords){paliWords.clear();paliWords.addAll(loaded);}
                paliLoaded=true;
                handler.post(this::refreshCandidates);
            }catch(Exception ignored){
                // Keep the built-in starter Pali terms available if the optional asset is missing.
            }
        },"MayMi-Pali-Lexicon").start();
    }

    private void refreshCandidates(){
        if(candidates==null)return;candidates.removeAllViews();
        InputConnection editor=getCurrentInputConnection();
        boolean editorHasText=false;
        if(editor!=null){
            CharSequence b=editor.getTextBeforeCursor(1,0), a=editor.getTextAfterCursor(1,0);
            editorHasText=(b!=null&&b.length()>0)||(a!=null&&a.length()>0);
        }
        if(english && !symbols && typedBuffer.isEmpty() && !editorHasText){
            candidates.setVisibility(View.GONE);
            return;
        }
        candidates.setVisibility(View.VISIBLE);
        if(editorHasText){
            TextView selectAll=new TextView(this); selectAll.setText("အားလုံးရွေး");
            selectAll.setTextSize(12); selectAll.setTextColor(accent); selectAll.setGravity(Gravity.CENTER);
            selectAll.setSingleLine(true); selectAll.setPadding(dp(7),0,dp(7),0);
            selectAll.setBackground(round(functionBg,dp(8)));
            LinearLayout.LayoutParams chip=new LinearLayout.LayoutParams(-2,dp(31));
            chip.setMargins(dp(2),dp(2),dp(4),dp(2)); candidates.addView(selectAll,chip);
            selectAll.setOnClickListener(v->selectAllText());
        }
        List<String> found=new ArrayList<>();
        if(typedBuffer.isEmpty())found.addAll(Arrays.asList(COMMON));
        else{
            // Prefix lookup in the sorted 220k-word Pali lexicon; no full scan per keystroke.
            if(paliLoaded){
                synchronized(paliWords){
                    int index=Collections.binarySearch(paliWords,typedBuffer);
                    if(index<0)index=-index-1;
                    while(index<paliWords.size()&&found.size()<3){
                        String word=paliWords.get(index++);
                        if(!word.startsWith(typedBuffer))break;
                        if(!word.equals(typedBuffer)&&!found.contains(word))found.add(word);
                    }
                }
            }
            for(String word:WORDS){
                if(found.size()>=3)break;
                if(!word.equals(typedBuffer)&&(word.startsWith(typedBuffer)||word.contains(typedBuffer))&&!found.contains(word))found.add(word);
            }
            if(found.isEmpty())found.add(typedBuffer);
        }
        for(String word:found){
            TextView t=new TextView(this);t.setText(word);t.setTextSize(13);t.setTextColor(ink);
            t.setGravity(Gravity.CENTER);t.setSingleLine(true);t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            t.setPadding(dp(6),0,dp(6),0);t.setBackground(round(functionBg,dp(8)));
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(31),1);
            p.setMargins(dp(2),dp(2),dp(2),dp(2));candidates.addView(t,p);
            t.setOnClickListener(v->chooseCandidate(word));
        }
    }
}
// Build trigger: authorized MayMi Keyboard APK build.
