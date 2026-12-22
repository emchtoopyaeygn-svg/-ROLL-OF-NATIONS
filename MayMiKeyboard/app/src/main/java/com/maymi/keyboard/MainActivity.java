package com.maymi.keyboard;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(28, 36, 28, 28);
        TextView title = new TextView(this);
        title.setText("MayMi Keyboard\nမြန်မာ + English • ပါဠ်ဆင့်");
        title.setTextSize(24);
        root.addView(title);
        Button settings = new Button(this);
        settings.setText("၁။ Enable MayMi Keyboard");
        settings.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        root.addView(settings);
        Button choose = new Button(this);
        choose.setText("၂။ Choose MayMi Keyboard");
        choose.setOnClickListener(v -> ((InputMethodManager)getSystemService(Context.INPUT_METHOD_SERVICE)).showInputMethodPicker());
        root.addView(choose);
        TextView note = new TextView(this);
        note.setText("\nစမ်းသပ်ဗားရှင်း 0.1.1\nပါဠ်ဆင့် အမြန်ခလုတ်များ ပါဝင်သည်။ သတ်ပုံကျမ်းအပြည့်အစုံနှင့် အလိုအလျောက်ပြင်ဆင်မှုကို နောက်ဗားရှင်းများတွင် ထည့်သွင်းမည်။");
        note.setTextSize(16);
        root.addView(note);
        setContentView(root);
    }
}
