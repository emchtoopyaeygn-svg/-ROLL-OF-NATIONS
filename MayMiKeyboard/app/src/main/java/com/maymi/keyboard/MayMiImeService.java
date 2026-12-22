package com.maymi.keyboard;

import android.inputmethodservice.InputMethodService;
import android.view.Gravity;
import android.view.View;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.inputmethod.InputConnection;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.PopupWindow;
import android.widget.HorizontalScrollView;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.ColorDrawable;
import android.os.Handler;
import android.os.Looper;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Collections;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;
import com.google.mlkit.common.MlKitException;
import com.google.mlkit.common.model.DownloadConditions;
import com.google.mlkit.common.model.RemoteModelManager;
import com.google.mlkit.vision.digitalink.DigitalInkRecognition;
import com.google.mlkit.vision.digitalink.DigitalInkRecognitionModel;
import com.google.mlkit.vision.digitalink.DigitalInkRecognitionModelIdentifier;
import com.google.mlkit.vision.digitalink.DigitalInkRecognizer;
import com.google.mlkit.vision.digitalink.DigitalInkRecognizerOptions;
import com.google.mlkit.vision.digitalink.Ink;
import com.google.mlkit.vision.digitalink.RecognitionCandidate;
import com.google.mlkit.vision.digitalink.RecognitionResult;

public class MayMiImeService extends InputMethodService {
    private boolean english=false, symbols=false, shift=false;
    private LinearLayout panel, candidates;
    private String typedBuffer="";
    private PopupWindow previewPopup, alternatePopup;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final List<String> paliWords=new ArrayList<>();
    private volatile boolean paliLoaded=false;
    private boolean handwriting=false;
    private String handwritingLanguage="my";
    private String handwritingModelTag="";
    private String handwritingRecognizerTag="";
    private String handwritingDownloadTag="";
    private DigitalInkRecognitionModel handwritingModel;
    private DigitalInkRecognizer handwritingRecognizer;
    private HandwritingCanvasView handwritingCanvas;
    private LinearLayout handwritingCandidateRow;
    private TextView handwritingStatus;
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
        panel.setPadding(dp(4),dp(4),dp(4),dp(5)); panel.setBackgroundColor(bg);
        rebuild(); return panel;
    }
    @Override public void onStartInputView(android.view.inputmethod.EditorInfo info,boolean restarting){
        super.onStartInputView(info,restarting); typedBuffer=""; refreshCandidates();
    }
    private void rebuild(){
        if(panel==null)return; panel.removeAllViews();
        if(handwriting){buildHandwritingPanel();return;}
        LinearLayout top=new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand=new TextView(this); brand.setText("MayMi"); brand.setTextColor(accent);
        brand.setTextSize(15); brand.setTypeface(Typeface.DEFAULT_BOLD); brand.setPadding(dp(9),0,0,0);
        top.addView(brand,new LinearLayout.LayoutParams(0,dp(30),1));
        addFunction(top,symbols?"ABC":"123",()->{symbols=!symbols;shift=false;rebuild();},.65f);
        addFunction(top,"္",()->showPaliPanel(),.65f);
        addFunction(top,"✍",()->{handwriting=true;rebuild();},.65f);
        addFunction(top,"⚙",()->{
            try{startActivity(new android.content.Intent(this,MainActivity.class).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));}
            catch(Exception ignored){}
        },.65f);
        panel.addView(top,new LinearLayout.LayoutParams(-1,dp(31)));

        candidates=new LinearLayout(this); candidates.setGravity(Gravity.CENTER_VERTICAL);
        panel.addView(candidates,new LinearLayout.LayoutParams(-1,dp(37))); refreshCandidates();

        String[][] rows=symbols?SYM:(english?EN:(shift?MM_SHIFT:MM));
        for(String[] row:rows)addKeyRow(row);

        LinearLayout bottom=new LinearLayout(this); bottom.setGravity(Gravity.CENTER);
        addBottom(bottom,english?"မြန်မာ":"ABC",1.05f,()->{english=!english;symbols=false;shift=false;typedBuffer="";rebuild();});
        addBottom(bottom,"⇧",.72f,()->{shift=!shift;rebuild();});
        addBottom(bottom,"☺",.72f,()->finishWith("😊"));
        addBottom(bottom,"space",2.25f,()->finishWith(" "));
        addBottom(bottom,"⌫",.85f,this::backspace);
        addBottom(bottom,"↵",.85f,this::enterAction);
        panel.addView(bottom,new LinearLayout.LayoutParams(-1,dp(43)));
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
        v.setIncludeFontPadding(false); v.setBackground(round(function?functionBg:keyBg,dp(7)));
        v.setElevation(dp(function?0:2));
        v.setOnTouchListener((view,event)->{
            if(event.getAction()==MotionEvent.ACTION_DOWN){
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                view.setScaleX(.96f);view.setScaleY(.96f);showPreview(view,label);
            }else if(event.getAction()==MotionEvent.ACTION_UP||event.getAction()==MotionEvent.ACTION_CANCEL){
                view.setScaleX(1f);view.setScaleY(1f);
                handler.postDelayed(this::hidePreview,80);
            }
            return false;
        });
        return v;
    }
    private GradientDrawable round(int color,int radius){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(radius);
        d.setStroke(dp(1),Color.rgb(66,69,78));return d;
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

    private String handwritingModelLanguage(){
        return "en-US".equals(handwritingLanguage) ? "en-US" : "my";
    }
    private void setHandwritingLanguage(String language){
        handwritingLanguage=language;
        rebuild();
    }
    private TextView handwritingModeButton(String label,boolean selected,Runnable action){
        TextView button=key(label,true,13);
        button.setBackground(round(selected?Color.rgb(75,101,160):functionBg,dp(8)));
        button.setTextColor(ink);
        button.setOnClickListener(v->action.run());
        return button;
    }
    private void buildHandwritingPanel(){
        LinearLayout header=new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand=new TextView(this);
        brand.setText("MayMi ✍");brand.setTextColor(accent);brand.setTextSize(15);
        brand.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(brand,new LinearLayout.LayoutParams(0,dp(34),1));
        TextView back=handwritingModeButton("⌨",false,()->{handwriting=false;rebuild();});
        header.addView(back,new LinearLayout.LayoutParams(dp(48),dp(34)));
        panel.addView(header,new LinearLayout.LayoutParams(-1,dp(38)));

        LinearLayout modes=new LinearLayout(this);
        modes.setGravity(Gravity.CENTER);
        String current=handwritingLanguage;
        TextView mm=handwritingModeButton("မြန်မာ","my".equals(current),()->setHandwritingLanguage("my"));
        TextView en=handwritingModeButton("English","en-US".equals(current),()->setHandwritingLanguage("en-US"));
        TextView pali=handwritingModeButton("ပါဠိ","pali".equals(current),()->setHandwritingLanguage("pali"));
        for(TextView v:new TextView[]{mm,en,pali}){
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(37),1);
            p.setMargins(dp(3),dp(2),dp(3),dp(2));modes.addView(v,p);
        }
        panel.addView(modes,new LinearLayout.LayoutParams(-1,dp(42)));

        handwritingStatus=new TextView(this);
        handwritingStatus.setTextColor(muted);handwritingStatus.setTextSize(12);
        handwritingStatus.setGravity(Gravity.CENTER);handwritingStatus.setText("စာရေးပြီး ဖတ်ရန်ကို နှိပ်ပါ။");
        panel.addView(handwritingStatus,new LinearLayout.LayoutParams(-1,dp(27)));

        handwritingCandidateRow=new LinearLayout(this);
        handwritingCandidateRow.setGravity(Gravity.CENTER);
        panel.addView(handwritingCandidateRow,new LinearLayout.LayoutParams(-1,dp(39)));

        handwritingCanvas=new HandwritingCanvasView(this);
        LinearLayout.LayoutParams canvasParams=new LinearLayout.LayoutParams(-1,0,1);
        canvasParams.setMargins(dp(2),dp(3),dp(2),dp(3));
        panel.addView(handwritingCanvas,canvasParams);

        LinearLayout actions=new LinearLayout(this);
        actions.setGravity(Gravity.CENTER);
        addBottom(actions,"ဖတ်ရန်",1.15f,this::recognizeHandwriting);
        addBottom(actions,"နောက်ပြန်",.95f,()->{
            if(handwritingCanvas!=null)handwritingCanvas.undo();
        });
        addBottom(actions,"ရှင်းရန်",.9f,()->{
            if(handwritingCanvas!=null)handwritingCanvas.clear();
            if(handwritingCandidateRow!=null)handwritingCandidateRow.removeAllViews();
        });
        panel.addView(actions,new LinearLayout.LayoutParams(-1,dp(43)));
        ensureHandwritingRecognizer();
    }
    private void setHandwritingStatus(String message){
        if(handwritingStatus!=null)handwritingStatus.setText(message);
    }
    private void ensureHandwritingRecognizer(){
        if(!handwriting || panel==null)return;
        final String tag=handwritingModelLanguage();
        if(tag.equals(handwritingRecognizerTag) && handwritingRecognizer!=null){
            setHandwritingStatus("လက်ရေးဖတ်ရန် အသင့်ဖြစ်ပါပြီ။");
            return;
        }
        if(tag.equals(handwritingDownloadTag)){
            setHandwritingStatus("လက်ရေးမော်ဒယ် ဒေါင်းလုဒ်လုပ်နေပါတယ်…");
            return;
        }
        final DigitalInkRecognitionModel model;
        try{
            DigitalInkRecognitionModelIdentifier identifier=
                    DigitalInkRecognitionModelIdentifier.fromLanguageTag(tag);
            if(identifier==null){
                setHandwritingStatus("ဒီဘာသာစကားအတွက် မော်ဒယ်မတွေ့ပါ။");
                return;
            }
            model=DigitalInkRecognitionModel.builder(identifier).build();
        }catch(MlKitException e){
            setHandwritingStatus("မော်ဒယ်ရွေးချယ်မှု မအောင်မြင်ပါ။");
            return;
        }
        if(tag.equals(handwritingDownloadTag))return;
        handwritingModel=model;handwritingModelTag=tag;
        handwritingDownloadTag=tag;
        setHandwritingStatus("လက်ရေးမော်ဒယ် စစ်ဆေးနေပါတယ်…");
        RemoteModelManager manager=RemoteModelManager.getInstance();
        manager.isModelDownloaded(model).addOnSuccessListener(downloaded->{
            if(!handwriting || !tag.equals(handwritingModelLanguage())){if(tag.equals(handwritingDownloadTag))handwritingDownloadTag="";return;}
            if(Boolean.TRUE.equals(downloaded)){
                if(tag.equals(handwritingDownloadTag))handwritingDownloadTag="";
                activateHandwritingRecognizer(model,tag);
            }else{
                setHandwritingStatus("ပထမဆုံးအသုံးပြုမှုအတွက် မော်ဒယ် ဒေါင်းလုဒ်လုပ်နေပါတယ်…");
                manager.download(model,new DownloadConditions.Builder().build())
                    .addOnSuccessListener(done->{
                        if(tag.equals(handwritingDownloadTag))handwritingDownloadTag="";
                        if(handwriting && tag.equals(handwritingModelLanguage()))
                            activateHandwritingRecognizer(model,tag);
                    })
                    .addOnFailureListener(error->{
                        if(tag.equals(handwritingDownloadTag))handwritingDownloadTag="";
                        if(handwriting && tag.equals(handwritingModelLanguage()))
                            setHandwritingStatus("မော်ဒယ်ဒေါင်းလုဒ် မအောင်မြင်ပါ။ အင်တာနက်ချိတ်ပြီး ပြန်စမ်းပါ။");
                    });
            }
        }).addOnFailureListener(error->{
            if(tag.equals(handwritingDownloadTag))handwritingDownloadTag="";
            if(handwriting && tag.equals(handwritingModelLanguage()))
                setHandwritingStatus("မော်ဒယ်စစ်ဆေးမှု မအောင်မြင်ပါ။");
        });
    }
    private void activateHandwritingRecognizer(DigitalInkRecognitionModel model,String tag){
        try{
            if(handwritingRecognizer!=null){handwritingRecognizer.close();handwritingRecognizer=null;}
            handwritingRecognizer=DigitalInkRecognition.getClient(
                    DigitalInkRecognizerOptions.builder(model).build());
            handwritingRecognizerTag=tag;
            setHandwritingStatus("လက်ရေးဖတ်ရန် အသင့်ဖြစ်ပါပြီ။");
        }catch(Exception e){
            setHandwritingStatus("လက်ရေးဖတ်စနစ် စတင်မရပါ။");
        }
    }
    private int paliCandidateScore(String candidate){
        if(!paliLoaded)return 0;
        int score=0;
        String[] words=candidate.trim().split("[\\s၊။]+");
        synchronized(paliWords){
            for(String word:words){
                if(!word.isEmpty() && Collections.binarySearch(paliWords,word)>=0)score++;
            }
        }
        return score;
    }
    private void recognizeHandwriting(){
        if(handwritingCanvas==null || handwritingCanvas.getStrokeCount()==0){
            setHandwritingStatus("အရင်ဆုံး လက်ရေးရေးပေးပါဦး။");return;
        }
        if(handwritingRecognizer==null){
            ensureHandwritingRecognizer();
            setHandwritingStatus("မော်ဒယ်အသင့်ဖြစ်လာမှ ဖတ်ပေးပါမယ်။");
            return;
        }
        setHandwritingStatus("လက်ရေးဖတ်နေပါတယ်…");
        Ink ink=handwritingCanvas.getInk();
        handwritingRecognizer.recognize(ink)
            .addOnSuccessListener(result->{
                List<String> words=new ArrayList<>();
                for(RecognitionCandidate candidate:result.getCandidates()){
                    String value=candidate.getText();
                    if(value!=null && !value.trim().isEmpty() && !words.contains(value))
                        words.add(value);
                }
                if("pali".equals(handwritingLanguage) && words.size()>1){
                    words.sort((a,b)->Integer.compare(paliCandidateScore(b),paliCandidateScore(a)));
                }
                showHandwritingCandidates(words);
            })
            .addOnFailureListener(error->setHandwritingStatus("ဖတ်မရသေးပါ။ ပိုရှင်းအောင်ရေးပြီး ပြန်စမ်းပါ။"));
    }
    private void showHandwritingCandidates(List<String> words){
        if(handwritingCandidateRow==null)return;
        handwritingCandidateRow.removeAllViews();
        int count=Math.min(4,words.size());
        if(count==0){setHandwritingStatus("စာလုံးမတွေ့ပါ။ ထပ်ရေးကြည့်ပါ။");return;}
        setHandwritingStatus("မှန်တဲ့စာလုံးကို ရွေးနှိပ်ပါ။");
        for(int i=0;i<count;i++){
            final String value=words.get(i);
            TextView option=key(value,false,17);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(36),1);
            p.setMargins(dp(2),dp(1),dp(2),dp(1));
            handwritingCandidateRow.addView(option,p);
            option.setOnClickListener(v->{
                InputConnection ic=getCurrentInputConnection();
                if(ic!=null)ic.commitText(value,1);
                typedBuffer=value;
                if(handwritingCanvas!=null)handwritingCanvas.clear();
                handwritingCandidateRow.removeAllViews();
                setHandwritingStatus("ထည့်ပြီးပါပြီ။ ဆက်ရေးနိုင်ပါတယ်။");
                refreshCandidates();
            });
        }
    }
    @Override public void onDestroy(){
        if(handwritingRecognizer!=null){handwritingRecognizer.close();handwritingRecognizer=null;}
        super.onDestroy();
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
        if(!english && "\u1031".equals(value) && !typedBuffer.isEmpty()){
            int base=lastMyanmarBaseIndex(typedBuffer);
            if(base>=0 && (base==0 || typedBuffer.codePointBefore(base)!=0x1031)){
                String corrected=typedBuffer.substring(0,base)+"\u1031"+typedBuffer.substring(base);
                int count=typedBuffer.codePointCount(0,typedBuffer.length());
                ic.deleteSurroundingTextInCodePoints(count,0);
                ic.commitText(corrected,1);
                typedBuffer=corrected;
            }else{
                ic.commitText(value,1);
                typedBuffer+=value;
            }
        }else{
            ic.commitText(value,1);
            if(value.equals(" ")||value.equals("\n"))typedBuffer="";
            else typedBuffer+=value;
        }
        if(typedBuffer.length()>40)typedBuffer=typedBuffer.substring(typedBuffer.length()-40);
        refreshCandidates();
    }
    private void finishWith(String value){typeText(value);}
    private void backspace(){
        InputConnection ic=getCurrentInputConnection();if(ic==null)return;
        ic.deleteSurroundingTextInCodePoints(1,0);
        if(!typedBuffer.isEmpty()){
            int end=typedBuffer.offsetByCodePoints(typedBuffer.length(),-1);
            typedBuffer=typedBuffer.substring(0,end);
        }
        refreshCandidates();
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
        if(count>0)ic.deleteSurroundingTextInCodePoints(count,0);
        ic.commitText(word,1);typedBuffer="";refreshCandidates();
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