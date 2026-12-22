package com.maymi.keyboard;

import android.inputmethodservice.InputMethodService;
import android.view.Gravity;
import android.view.View;
import android.view.HapticFeedbackConstants;
import android.view.inputmethod.InputConnection;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.PopupWindow;
import android.os.Handler;
import android.os.Looper;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class MayMiImeService extends InputMethodService {
    private boolean english=false, symbols=false, shift=false;
    private LinearLayout panel, candidates;
    private String composing="";
    private PopupWindow keyPreview;
    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private final int bg=Color.rgb(244,246,251), white=Color.WHITE, pale=Color.rgb(226,231,243), ink=Color.rgb(35,39,53), accent=Color.rgb(85,93,150);

    // Complete 33 basic Myanmar consonants, arranged across four rows.
    private static final String[][] MY = {
        {"က","ခ","ဂ","ဃ","င","စ","ဆ","ဇ","ဈ"},
        {"ဉ","ည","ဋ","ဌ","ဍ","ဎ","ဏ","တ","ထ"},
        {"ဒ","ဓ","န","ပ","ဖ","ဗ","ဘ","မ"},
        {"ယ","ရ","လ","ဝ","သ","ဟ","ဠ","အ"}
    };
    // Vowels, medials, tones, stacker and common punctuation.
    private static final String[][] MARKS = {
        {"ါ","ာ","ိ","ီ","ု","ူ","ေ","ဲ","ံ"},
        {"့","း","်","္","ျ","ြ","ွ","ှ","ဿ"},
        {"င်္","၊","။","၌","၍","၎","၏"}
    };
    private static final String[][] EN = {
        {"1","2","3","4","5","6","7","8","9","0"},
        {"q","w","e","r","t","y","u","i","o","p"},
        {"a","s","d","f","g","h","j","k","l"},
        {"z","x","c","v","b","n","m"}
    };
    private static final String[][] SYM = {
        {"1","2","3","4","5","6","7","8","9","0"},
        {"@","#","$","%","&","-","+","(",")","/"},
        {"*","quote","' ",":",";","!","?","၊","။"},
        {"~","|","•","√","π","÷","×","="}
    };
    // Offline starter lexicon; not the official Myanmar spelling dictionary.
    private static final String[] WORDS = {
        "မင်္ဂလာပါ","ကျေးဇူး","ကျေးဇူးတင်ပါတယ်","ကျေးဇူးပါ","နေကောင်းလား","နေကောင်းပါတယ်","ဟုတ်ကဲ့","ဟုတ်တယ်","မဟုတ်ဘူး","ဟုတ်ပါတယ်",
        "မင်္ဂလာနံနက်ခင်းပါ","ကောင်းသောညပါ","ကျွန်တော်","ကျွန်မ","ကိုကို","မေမီ","မြန်မာ","မြန်မာစာ","မြန်မာနိုင်ငံ","စာ","စာလုံး","စာလုံးပေါင်း","သတ်ပုံ","စကားလုံး",
        "ရေးသား","ဖတ်ရှု","နားလည်","သင်ယူ","အကြံပြုချက်","ဘုရား","တရား","သံဃာ","သံဃာတော်","ရတနာသုံးပါး","ဗုဒ္ဓ","ဗုဒ္ဓမြတ်စွာ","ဗုဒ္ဓဘာသာ",
        "ဓမ္မ","ဓမ္မစကြာ","ဓမ္မစကြာတရား","ပါဠိ","ပါဠ်","ပါဠ်ဆင့်","ပရိတ်","ပရိတ်တရား","ပဋ္ဌာန်း","အဘိဓမ္မာ","ပိဋကတ်","သုတ်","ဝိနည်း",
        "သင်္ကန်း","သင်္ဃာ","သင်္ခါရ","ကမ္မ","ကမ္မဋ္ဌာန်း","သမ္မာ","သမ္မာသမ္ဗုဒ္ဓ","နိဗ္ဗာန်","အနိစ္စ","ဒုက္ခ","အနတ္တ",
        "မေတ္တာ","ကရုဏာ","မုဒိတာ","ဥပေက္ခာ","သီလ","သမာဓိ","ပညာ","သဒ္ဓါ","သစ္စာ","သတိ","ဝိပဿနာ","ဒါန","ဘာဝနာ","ကုသိုလ်","အကုသိုလ်",
        "မင်္ဂလာ","သုခ","ငြိမ်းချမ်း","ကျန်းမာပါစေ","အောင်မြင်ပါစေ","အဆင်ပြေပါစေ","ချစ်တယ်","တွေ့ရတာဝမ်းသာပါတယ်","ဘာလုပ်နေလဲ","ဘယ်သွားမလဲ","ဘယ်လိုနေလဲ",
        "အခု","မနက်","နေ့လယ်","ည","ဒီနေ့","မနက်ဖြန်","အိမ်","ကျောင်း","အလုပ်","မိသားစု","သူငယ်ချင်း","စာအုပ်","ဖုန်း","အချိန်","ကောင်းတယ်","လှတယ်","မှန်တယ်","မှားတယ်","တောင်းပန်ပါတယ်","ရပါတယ်","မသိဘူး","သိပါတယ်"
    };
    private static final String[] COMMON={"မင်္ဂလာပါ","ကျေးဇူးတင်ပါတယ်","ဟုတ်ကဲ့","ဗုဒ္ဓ","ဓမ္မ","ပါဠ်ဆင့်"};

    @Override public View onCreateInputView() {
        panel=new LinearLayout(this); panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(5),dp(4),dp(5),dp(5)); panel.setBackgroundColor(bg);
        rebuild(); return panel;
    }
    @Override public void onStartInputView(android.view.inputmethod.EditorInfo info, boolean restarting) {
        super.onStartInputView(info,restarting); composing=""; refreshCandidates();
    }
    private void rebuild() {
        if(panel==null)return;
        panel.removeAllViews();
        LinearLayout top=new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand=new TextView(this); brand.setText("MayMi"); brand.setTextColor(accent); brand.setTextSize(15); brand.setTypeface(Typeface.DEFAULT_BOLD); brand.setPadding(dp(8),0,dp(4),0);
        top.addView(brand,new LinearLayout.LayoutParams(0,dp(32),1));
        addTop(top,symbols?"ABC":"⋯",()->{symbols=!symbols;rebuild();},.8f);
        addTop(top,"⚙",()->{try{startActivity(new android.content.Intent(this,MainActivity.class).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));}catch(Exception ignored){}},.65f);
        panel.addView(top,new LinearLayout.LayoutParams(-1,dp(30)));
        candidates=new LinearLayout(this); candidates.setGravity(Gravity.CENTER_VERTICAL); candidates.setPadding(dp(2),0,dp(2),0);
        panel.addView(candidates,new LinearLayout.LayoutParams(-1,dp(34))); refreshCandidates();

        String[][] rows=symbols?SYM:(english?EN:MY);
        for(String[] row:rows)addRow(row,false);
        if(!english&&!symbols)for(String[] row:MARKS)addRow(row,true);

        LinearLayout bottom=new LinearLayout(this); bottom.setGravity(Gravity.CENTER);
        addBottom(bottom,english?"မြန်မာ":"EN",1.12f,()->{english=!english;symbols=false;composing="";rebuild();},true);
        addBottom(bottom,english?"⇧":"၁၂၃",.68f,()->{
            if(english){shift=!shift;}else{symbols=!symbols;}
            rebuild();
        },true);
        addBottom(bottom,"☺",.72f,()->finishWith("😊"),true);
        addBottom(bottom,"space",2.35f,()->finishWith(" "),false);
        addBottom(bottom,"⌫",.88f,this::backspace,true);
        addBottom(bottom,"↵",.88f,this::enterAction,true);
        panel.addView(bottom,new LinearLayout.LayoutParams(-1,dp(36)));
    }
    private void addTop(LinearLayout row,String label,Runnable action,float weight){
        TextView v=key(label,true,13); LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(30),weight);p.setMargins(dp(2),0,dp(2),0);row.addView(v,p);v.setOnClickListener(w->action.run());
    }
    private void addRow(String[] keys,boolean compact){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER);
        for(String k:keys){TextView v=key(k,compact,compact?15:18);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(compact?28:36),1);p.setMargins(dp(2),dp(2),dp(2),dp(2));row.addView(v,p);
            v.setOnClickListener(w->{String value=k.equals("quote")?"\"":k;if(english&&shift&&value.length()==1)value=value.toUpperCase();typeText(value);if(english&&shift){shift=false;}});}
        panel.addView(row,new LinearLayout.LayoutParams(-1,dp(compact?31:39)));
    }
    private void addBottom(LinearLayout row,String label,float weight,Runnable action,boolean special){
        TextView v=key(label,special,label.length()>4?12:15);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(35),weight);p.setMargins(dp(2),dp(1),dp(2),dp(1));row.addView(v,p);v.setOnClickListener(w->action.run());
    }
    private TextView key(String label,boolean special,int size){
        TextView v=new TextView(this);v.setText(label);v.setTextSize(size);v.setTextColor(ink);v.setGravity(Gravity.CENTER);v.setSingleLine(true);v.setTypeface(Typeface.DEFAULT);v.setIncludeFontPadding(false);
        GradientDrawable d=new GradientDrawable();d.setColor(special?pale:white);d.setCornerRadius(dp(7));v.setBackground(d);v.setElevation(dp(special?0:1.5f));
        v.setOnTouchListener((view,event)->{
            if(event.getAction()==android.view.MotionEvent.ACTION_DOWN){
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                view.setScaleX(.96f);view.setScaleY(.96f);showKeyPreview(view,label);
            }else if(event.getAction()==android.view.MotionEvent.ACTION_UP||event.getAction()==android.view.MotionEvent.ACTION_CANCEL){
                view.setScaleX(1f);view.setScaleY(1f);hideKeyPreview();
            }
            return false;
        });
        return v;
    }
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private void showKeyPreview(View anchor,String label){
        hideKeyPreview();
        TextView bubble=new TextView(this);
        bubble.setText(label.equals("quote")?"\\"":label);
        bubble.setTextSize(25);bubble.setTextColor(ink);bubble.setGravity(Gravity.CENTER);
        bubble.setBackground(roundPopup());
        keyPreview=new PopupWindow(bubble,dp(54),dp(58),false);
        keyPreview.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        keyPreview.setElevation(dp(5));
        int[] pos=new int[2];anchor.getLocationOnScreen(pos);
        keyPreview.showAtLocation(panel,Gravity.NO_GRAVITY,pos[0]+anchor.getWidth()/2-dp(27),Math.max(dp(4),pos[1]-dp(62)));
    }
    private android.graphics.drawable.Drawable roundPopup(){
        GradientDrawable d=new GradientDrawable();d.setColor(Color.WHITE);d.setCornerRadius(dp(12));d.setStroke(dp(1),Color.rgb(205,210,225));return d;
    }
    private void hideKeyPreview(){if(keyPreview!=null){try{keyPreview.dismiss();}catch(Exception ignored){}keyPreview=null;}}
    // Commit each Unicode code point immediately. This avoids replacing a live composing
    // region while Myanmar medial/vowel signs are being reordered by the renderer.
    private void typeText(String value){
        InputConnection ic=getCurrentInputConnection();
        if(ic!=null)ic.commitText(value,1);
        composing+=value;
        refreshCandidates();
    }
    private void finishWith(String value){InputConnection ic=getCurrentInputConnection();if(ic!=null)ic.commitText(value,1);composing="";refreshCandidates();}
    private void enterAction(){
        InputConnection ic=getCurrentInputConnection();
        if(ic!=null){int action=getCurrentInputEditorInfo()==null?0:getCurrentInputEditorInfo().imeOptions&0xff;
            if(action==android.view.inputmethod.EditorInfo.IME_ACTION_GO||action==android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH||action==android.view.inputmethod.EditorInfo.IME_ACTION_SEND||action==android.view.inputmethod.EditorInfo.IME_ACTION_NEXT||action==android.view.inputmethod.EditorInfo.IME_ACTION_DONE){if(!composing.isEmpty())ic.commitText(composing,1);ic.performEditorAction(action);}
            else finishWith("\n");
        }composing="";refreshCandidates();
    }
    private void backspace(){
        if(!composing.isEmpty()){int end=composing.offsetByCodePoints(composing.length(),-1);composing=composing.substring(0,end);InputConnection ic=getCurrentInputConnection();if(ic!=null)ic.deleteSurroundingTextInCodePoints(1,0);refreshCandidates();}
        else{InputConnection ic=getCurrentInputConnection();if(ic!=null)ic.deleteSurroundingTextInCodePoints(1,0);}
    }
    private void chooseCandidate(String word){
        InputConnection ic=getCurrentInputConnection();if(ic!=null){int count=composing.codePointCount(0,composing.length());if(count>0)ic.deleteSurroundingTextInCodePoints(count,0);ic.commitText(word,1);}composing="";refreshCandidates();
    }
    private void refreshCandidates(){
        if(candidates==null)return;candidates.removeAllViews();List<String> found=new ArrayList<>();
        if(composing.isEmpty())found.addAll(Arrays.asList(COMMON));
        else{for(String word:WORDS){if(!word.equals(composing)&&(word.startsWith(composing)||word.contains(composing))&&!found.contains(word)){found.add(word);if(found.size()==3)break;}}if(found.isEmpty())found.add(composing);}
        for(String word:found){TextView t=new TextView(this);t.setText(word);t.setTextSize(13);t.setTextColor(ink);t.setGravity(Gravity.CENTER);t.setSingleLine(true);t.setEllipsize(android.text.TextUtils.TruncateAt.END);t.setPadding(dp(5),0,dp(5),0);
            GradientDrawable d=new GradientDrawable();d.setColor(Color.rgb(232,235,245));d.setCornerRadius(dp(8));t.setBackground(d);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(30),1);p.setMargins(dp(2),dp(2),dp(2),dp(2));candidates.addView(t,p);t.setOnClickListener(v->chooseCandidate(word));}
    }
}
