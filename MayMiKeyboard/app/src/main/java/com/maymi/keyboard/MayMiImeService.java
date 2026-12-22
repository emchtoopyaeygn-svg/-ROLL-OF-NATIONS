package com.maymi.keyboard;

import android.inputmethodservice.InputMethodService;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.inputmethod.InputConnection;

public class MayMiImeService extends InputMethodService {
    private boolean english = false;
    private LinearLayout panel;
    private TextView language;
    private final String[][] MY = {
        {"၁","၂","၃","၄","၅","၆","၇","၈","၉","၀"},
        {"ဆ","တ","န","မ","အ","ပ","က","င","သ"},
        {"ျ","ြ","ွ","ှ","ါ","ာ","ိ","ီ","ု","ူ"},
        {"ေ","ဲ","ံ","့","း","်","္","။","၊"}
    };
    private final String[][] EN = {
        {"1","2","3","4","5","6","7","8","9","0"},
        {"q","w","e","r","t","y","u","i","o","p"},
        {"a","s","d","f","g","h","j","k","l"},
        {"z","x","c","v","b","n","m"}
    };
    @Override public View onCreateInputView() {
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(4,6,4,6);
        panel.setBackgroundColor(Color.rgb(239,240,245));
        rebuild();
        return panel;
    }
    private void rebuild() {
        if (panel == null) return;
        panel.removeAllViews();
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        language = new TextView(this);
        language.setText(english ? "  English" : "  မြန်မာ");
        language.setTextColor(Color.DKGRAY); language.setTextSize(15);
        top.addView(language, new LinearLayout.LayoutParams(0,48,1));
        addTopButton(top, "ပါဠ်ဆင့်", "က္");
        addTopButton(top, "ဉာ", "ဉာ");
        addTopButton(top, "တြ", "တြ");
        panel.addView(top);
        String[][] rows = english ? EN : MY;
        for (String[] row : rows) {
            LinearLayout line = new LinearLayout(this);
            line.setGravity(Gravity.CENTER);
            for (String key : row) addKey(line,key,1f);
            panel.addView(line);
        }
        LinearLayout bottom = new LinearLayout(this);
        addKey(bottom, english ? "မြန်မာ" : "EN",1.25f).setOnClickListener(v->{english=!english;rebuild();});
        addKey(bottom,",",0.7f);
        addKey(bottom,"☺",0.7f);
        addKey(bottom,"space",4f).setOnClickListener(v->commit(" "));
        addKey(bottom,"⌫",1.1f).setOnClickListener(v->{InputConnection ic=getCurrentInputConnection();if(ic!=null)ic.deleteSurroundingText(1,0);});
        addKey(bottom,"↵",1f).setOnClickListener(v->commit("\n"));
        panel.addView(bottom);
    }
    private void addTopButton(LinearLayout row,String label,String value) {
        Button b=button(label); row.addView(b,new LinearLayout.LayoutParams(0,44,1));
        b.setOnClickListener(v->commit(value));
    }
    private Button addKey(LinearLayout row,String label,float weight) {
        Button b=button(label);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,48,weight);
        p.setMargins(2,3,2,3); row.addView(b,p);
        if (!label.equals("EN") && !label.equals("မြန်မာ") && !label.equals("space") && !label.equals("⌫") && !label.equals("↵")) b.setOnClickListener(v->commit(label));
        return b;
    }
    private Button button(String s) {
        Button b=new Button(this); b.setText(s); b.setAllCaps(false); b.setTextSize(17);
        b.setTextColor(Color.rgb(35,38,48)); b.setTypeface(Typeface.DEFAULT);
        b.setPadding(0,0,0,0); b.setMinHeight(0); b.setMinimumHeight(0);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.WHITE));
        return b;
    }
    private void commit(String s) {
        InputConnection ic=getCurrentInputConnection(); if(ic!=null) ic.commitText(s,1);
    }
}
