package com.maymi.keyboard;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.graphics.Color;
import android.graphics.Typeface;

/**
 * Receives text only when the user explicitly shares/selects it for MayMi.
 * It never reads another app's messages in the background and never sends replies.
 */
public class MyanglishShareActivity extends Activity {
    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        String original = extractSharedText(getIntent());
        boolean looksMyanmar = containsMyanmar(original);
        MyanglishEngine.Result result;
        OfflineDictionaryDb dictionary = new OfflineDictionaryDb(this);
        try {
            OfflineDictionaryDb.Entry entry = looksMyanmar
                    ? dictionary.findMyanmar(original) : dictionary.findRoman(original);
            if (entry != null) {
                result = looksMyanmar
                        ? MyanglishEngine.Result.fromDictionary(original, original, null, entry.roman)
                        : MyanglishEngine.Result.fromDictionary(original, entry.script,
                                entry.englishMeaning, null);
            } else {
                result = looksMyanmar
                        ? MyanglishEngine.renderMyanmarReply(original)
                        : MyanglishEngine.interpretIncoming(original);
            }
        } catch (RuntimeException databaseError) {
            // A damaged/unavailable local database must not disable the phrase fallback.
            result = looksMyanmar
                    ? MyanglishEngine.renderMyanmarReply(original)
                    : MyanglishEngine.interpretIncoming(original);
        } finally {
            dictionary.close();
        }
        showResult(original, result, looksMyanmar);
    }

    private String extractSharedText(Intent intent) {
        if (intent == null) return "";
        CharSequence selected = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT);
        if (selected != null) return selected.toString();
        CharSequence shared = intent.getCharSequenceExtra(Intent.EXTRA_TEXT);
        return shared == null ? "" : shared.toString();
    }

    private boolean containsMyanmar(String value) {
        if (value == null) return false;
        for (int i = 0; i < value.length();) {
            int cp = value.codePointAt(i);
            if (cp >= 0x1000 && cp <= 0x109F) return true;
            i += Character.charCount(cp);
        }
        return false;
    }

    private void showResult(String original, MyanglishEngine.Result result, boolean inputMyanmar) {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(24), dp(20), dp(24));
        root.setBackgroundColor(Color.rgb(245, 247, 252));

        TextView title = new TextView(this);
        title.setText("MayMi Myanglish");
        title.setTextSize(25);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(Color.rgb(65, 73, 130));
        root.addView(title);

        addLabel(root, "မူရင်းစာသား");
        addValue(root, original.isEmpty() ? "စာသားမရရှိပါ။" : original);

        if (result.supported && inputMyanmar) {
            addLabel(root, "Myanglish ရေးပုံ");
            addValue(root, result.myanglish);
            addCopyButton(root, "Myanglish ကို ကူးယူရန်", result.myanglish);
            addLabel(root, "မှတ်ချက်");
            addValue(root, "ဒီစာလုံး/စကားစုကိုသာ လက်ရှိစတင်အဆင့် စကားစုစာရင်းထဲမှာ တွေ့ရှိပါတယ်။");
        } else if (result.supported) {
            addLabel(root, "မြန်မာ Unicode အဓိပ္ပာယ်ဖော်ပြချက်");
            addValue(root, result.myanmar);
            addCopyButton(root, "မြန်မာစာကို ကူးယူရန်", result.myanmar);
            addLabel(root, "အင်္ဂလိပ်အဓိပ္ပာယ်");
            addValue(root, result.englishMeaning);
        } else {
            addLabel(root, "ရလဒ်");
            addValue(root, "ဒီစာသားအတွက် ယုံကြည်စိတ်ချရတဲ့ ပြောင်းလဲမှုကို မရရှိသေးပါ။ မှားယွင်းတဲ့ အဓိပ္ပာယ်ကို မခန့်မှန်းထားပါဘူး။");
            addLabel(root, "လက်ရှိအခြေအနေ");
            addValue(root, "အခုစတင်အဆင့်မှာ အသုံးများတဲ့ စကားစုအချို့ကိုသာ အော့ဖ်လိုင်း ပံ့ပိုးထားပါတယ်။ စာသားအပြည့်အစုံ၊ ပါဠိနဲ့ အခြား Myanglish စာလုံးပေါင်းပုံစံများကို နောက်ထပ်တိုးချဲ့စမ်းသပ်ရပါဦးမယ်။");
        }

        addLabel(root, "ကိုယ်ရေးလုံခြုံမှု");
        addValue(root, "ကိုကိုက Share သို့မဟုတ် Select လုပ်ပြီး MayMi ကို ပေးပို့ထားတဲ့ စာသားကိုပဲ ဒီနေရာမှာ ပြသပါတယ်။ အခြားအက်ပ်က စာတွေကို နောက်ကွယ်ကနေ ဖတ်ခြင်း၊ အလိုအလျောက် ပြန်ပို့ခြင်း မလုပ်ပါဘူး။");
        Button close = new Button(this);
        close.setText("ပိတ်မည်");
        close.setAllCaps(false);
        close.setOnClickListener(v -> finish());
        root.addView(close);
        scroll.addView(root);
        setContentView(scroll);
    }

    private void addLabel(LinearLayout root, String text) {
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextSize(14);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setTextColor(Color.rgb(83, 91, 151));
        label.setPadding(0, dp(18), 0, dp(5));
        root.addView(label);
    }

    private void addValue(LinearLayout root, String text) {
        TextView value = new TextView(this);
        value.setText(text == null ? "" : text);
        value.setTextSize(17);
        value.setTextColor(Color.rgb(45, 48, 60));
        value.setPadding(dp(12), dp(11), dp(12), dp(11));
        value.setBackgroundColor(Color.WHITE);
        root.addView(value);
    }

    private void addCopyButton(LinearLayout root, String label, String text) {
        Button copy = new Button(this);
        copy.setText(label);
        copy.setAllCaps(false);
        copy.setOnClickListener(v -> {
            ClipboardManager manager = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (manager != null) {
                manager.setPrimaryClip(ClipData.newPlainText("MayMi", text));
                android.widget.Toast.makeText(this, "ကူးယူပြီးပါပြီ။", android.widget.Toast.LENGTH_SHORT).show();
            }
        });
        root.addView(copy);
    }
}
