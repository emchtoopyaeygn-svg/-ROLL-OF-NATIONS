package com.maymi.keyboard;

import android.inputmethodservice.InputMethodService;
import android.view.View;
import android.view.Gravity;
import android.view.inputmethod.InputConnection;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.graphics.Color;
import android.graphics.Typeface;
import android.content.res.ColorStateList;
import java.util.ArrayList;
import java.util.List;

public class MayMiImeService extends InputMethodService {
    private boolean english = false;
    private LinearLayout panel, candidates;
    private TextView modeLabel;
    private String composing = "";
    private int bg = Color.rgb(239,241,247);
    private int keyBg = Color.WHITE;
    private int ink = Color.rgb(35,39,52);

    private static final String[][] MY = {
        {"၁","၂","၃","၄","၅","၆","၇","၈","၉","၀"},
        {"ဆ","တ","န","မ","အ","ပ","က","င","သ","စ"},
        {"ျ","ြ","ွ","ှ","ါ","ာ","ိ","ီ","ု","ူ"},
        {"ေ","ဲ","ံ","့","း","်","္","ဋ","ဌ"}
    };
    private static final String[][] EN = {
        {"1","2","3","4","5","6","7","8","9","0"},
        {"q","w","e","r","t","y","u","i","o","p"},
        {"a","s","d","f","g","h","j","k","l"},
        {"z","x","c","v","b","n","m"}
    };

    // Small built-in starter vocabulary. This is NOT the official spelling dictionary.
    private static final String[] WORDS = {
        "ဗုဒ္ဓ","ဗုဒ္ဓဘာသာ","ဗုဒ္ဓမြတ်စွာ","ဓမ္မ","ဓမ္မစကြာ","ဓမ္မစကြာတရား",
        "သံဃာ","သင်္ဃာ","သင်္ကန်း","သင်္ခါရ","သင်္ခါရတရား","သမ္မာ","သမ္မာသမ္ဗုဒ္ဓ",
        "ကမ္မ","ကမ္မဋ္ဌာန်း","မေတ္တာ","ကရုဏာ","မုဒိတာ","ဥပေက္ခာ","သီလ","သမာဓိ","ပညာ",
        "သဒ္ဓါ","သစ္စာ","နိဗ္ဗာန်","နိဗ္ဗာန","အနိစ္စ","ဒုက္ခ","အနတ္တ","သတိ","ဝိပဿနာ",
        "ဘုရား","တရား","သံဃာတော်","ရတနာသုံးပါး","ပရိတ်","ပရိတ်တရား","ပဋ္ဌာန်း",
        "ပဋိစ္စသမုပ္ပါဒ်","အဘိဓမ္မာ","သုတ်","ဝိနည်း","ပိဋကတ်","ပါဠိ","ပါဠ်ဆင့်",
        "ကျေးဇူး","ကျေးဇူးတင်ပါတယ်","မင်္ဂလာပါ","နေကောင်းလား","ကျန်းမာပါစေ",
        "ဟုတ်ကဲ့","ဟုတ်တယ်","မဟုတ်ဘူး","ကျွန်တော်","ကျွန်မ","ကိုကို","မေမီ",
        "မြန်မာ","မြန်မာစာ","စာလုံး","စာလုံးပေါင်း","သတ်ပုံ","အကြံပြုချက်",
        "ကျောင်း","ဘုန်းကြီးကျောင်း","ဆရာတော်","တပည့်","ဒါန","သီလ","ဘာဝနာ",
        "အလှူ","ကုသိုလ်","အကုသိုလ်","သင်ယူ","ရေးသား","ဖတ်ရှု","ကျေးဇူးပါ"
    };

    @Override public View onCreateInputView() {
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(4),dp(5),dp(4),dp(5));
        panel.setBackgroundColor(bg);
        rebuild();
        return panel;
    }

    @Override public void onStartInputView(android.view.inputmethod.EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        composing = "";
        refreshCandidates();
    }

    private void rebuild() {
        if (panel == null) return;
        panel.removeAllViews();
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        modeLabel = new TextView(this);
        modeLabel.setText(english ? "  English" : "  မြန်မာ");
        modeLabel.setTextColor(ink);
        modeLabel.setTextSize(15);
        modeLabel.setTypeface(Typeface.DEFAULT_BOLD);
        top.addView(modeLabel, new LinearLayout.LayoutParams(0,dp(42),1));
        addTool(top, "ပါဠ်", "ပါဠ်ဆင့်", 1f);
        addTool(top, "ဓမ္မ", "ဓမ္မ", 1f);
        addTool(top, "ဗုဒ္ဓ", "ဗုဒ္ဓ", 1f);
        panel.addView(top);

        candidates = new LinearLayout(this);
        candidates.setGravity(Gravity.CENTER_VERTICAL);
        candidates.setPadding(2,0,2,0);
        panel.addView(candidates, new LinearLayout.LayoutParams(-1,dp(38)));
        refreshCandidates();

        String[][] rows = english ? EN : MY;
        for (String[] row : rows) {
            LinearLayout line = new LinearLayout(this);
            line.setGravity(Gravity.CENTER);
            for (String key : row) addKey(line,key,1f);
            panel.addView(line);
        }

        LinearLayout bottom = new LinearLayout(this);
        bottom.setGravity(Gravity.CENTER);
        addActionKey(bottom, english ? "မြန်မာ" : "EN", 1.35f, () -> {
            english = !english; composing = ""; rebuild();
        });
        addActionKey(bottom, "၊", .65f, () -> finishWith("၊"));
        addActionKey(bottom, "☺", .7f, () -> finishWith("😊"));
        addActionKey(bottom, "space", 2.6f, () -> finishWith(" "));
        addActionKey(bottom, "⌫", 1f, this::backspace);
        addActionKey(bottom, "↵", 1f, () -> finishWith("\n"));
        panel.addView(bottom);
    }

    private void addTool(LinearLayout row, String label, String value, float weight) {
        Button b = makeButton(label, true);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,dp(38),weight);
        p.setMargins(dp(3),dp(2),dp(3),dp(2));
        row.addView(b,p);
        b.setOnClickListener(v -> finishWith(value));
    }

    private void addKey(LinearLayout row, String label, float weight) {
        Button b = makeButton(label, false);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,dp(48),weight);
        p.setMargins(dp(3),dp(3),dp(3),dp(3));
        row.addView(b,p);
        b.setOnClickListener(v -> typeText(label));
    }

    private void addActionKey(LinearLayout row, String label, float weight, Runnable action) {
        Button b = makeButton(label, true);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,dp(42),weight);
        p.setMargins(dp(2),dp(2),dp(2),dp(2));
        row.addView(b,p);
        b.setOnClickListener(v -> action.run());
    }

    private int dp(float value) {\n        return Math.round(value * getResources().getDisplayMetrics().density);\n    }\n\n    private Button makeButton(String label, boolean special) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(label.length() > 4 ? 12 : 16);
        b.setTextColor(ink);
        b.setTypeface(Typeface.DEFAULT);
        b.setPadding(dp(2),dp(2),dp(2),dp(2));
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setBackgroundTintList(ColorStateList.valueOf(special ? Color.rgb(225,229,239) : keyBg));
        return b;
    }

    private void typeText(String value) {
        if (value.length() == 1 && value.charAt(0) < 128 && english) {
            composing += value;
        } else {
            composing += value;
        }
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.setComposingText(composing,1);
        refreshCandidates();
    }

    private void finishWith(String value) {
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) {
            if (!composing.isEmpty()) ic.commitText(composing,1);
            ic.commitText(value,1);
        }
        composing = "";
        refreshCandidates();
    }

    private void backspace() {
        if (!composing.isEmpty()) {
            int end = composing.offsetByCodePoints(composing.length(), -1);
            composing = composing.substring(0,end);
            InputConnection ic = getCurrentInputConnection();
            if (ic != null) {
                if (composing.isEmpty()) ic.setComposingText("",1);
                else ic.setComposingText(composing,1);
            }
            refreshCandidates();
        } else {
            InputConnection ic = getCurrentInputConnection();
            if (ic != null) ic.deleteSurroundingText(1,0);
        }
    }

    private void chooseCandidate(String word) {
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) ic.commitText(word,1);
        composing = "";
        refreshCandidates();
    }

    private void refreshCandidates() {
        if (candidates == null) return;
        candidates.removeAllViews();
        if (composing.isEmpty()) {
            addCandidate("အကြံပြုစာလုံး", false);
            addCandidate("ပါဠ်ဆင့်", true);
            addCandidate("သင်္ကန်း", true);
            return;
        }
        List<String> found = new ArrayList<>();
        for (String word : WORDS) {
            if (word.startsWith(composing) && !word.equals(composing)) {
                found.add(word);
                if (found.size() == 3) break;
            }
        }
        if (found.isEmpty()) addCandidate(composing, false);
        else for (String word : found) addCandidate(word, true);
    }

    private void addCandidate(String word, boolean clickable) {
        TextView t = new TextView(this);
        t.setText(word);
        t.setTextSize(14);
        t.setTextColor(ink);
        t.setGravity(Gravity.CENTER);
        t.setPadding(8,0,8,0);
        candidates.addView(t, new LinearLayout.LayoutParams(0,-1,1));
        if (clickable) t.setOnClickListener(v -> chooseCandidate(word));
    }
}
