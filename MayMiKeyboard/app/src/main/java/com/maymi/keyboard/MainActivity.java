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
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;

public class MainActivity extends Activity {
    private int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        HandwritingModelUpdateScheduler.schedule(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(24), dp(34), dp(24), dp(24));
        root.setBackgroundColor(Color.rgb(245,247,252));

        TextView title = new TextView(this);
        title.setText("MayMi Keyboard");
        title.setTextSize(29);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(Color.rgb(65,73,130));
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText("မြန်မာ + English  •  ဗားရှင်း 0.10.0");
        sub.setTextSize(16);
        sub.setTextColor(Color.rgb(80,84,101));
        sub.setPadding(0,dp(5),0,dp(18));
        root.addView(sub);

        TextView intro = new TextView(this);
        intro.setText("Frozen Zawgyi Old ပုံစံကို အခြေခံထားသော Unicode လက်ကွက်၊ ခလုတ်ဖိထားလျှင် အခြားစာလုံးရွေးချယ်မှု၊ ပါဠ်ဆင့်အတွဲများနှင့် အကြံပြုစာလုံးများ ပါဝင်ပါတယ်။");
        intro.setTextSize(16);
        intro.setTextColor(Color.rgb(55,59,72));
        intro.setLineSpacing(dp(4),1f);
        root.addView(intro);

        Button settings = makeButton("၁။ ကီးဘုတ်ကို ဖွင့်ရန်");
        settings.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        root.addView(settings);

        Button choose = makeButton("၂။ MayMi Keyboard ကို ရွေးရန်");
        choose.setOnClickListener(v -> ((InputMethodManager)getSystemService(Context.INPUT_METHOD_SERVICE)).showInputMethodPicker());
        root.addView(choose);

        TextView note = new TextView(this);
        note.setText("မှတ်ချက် — အကြံပြုစနစ်တွင် စမ်းသပ်အဘိဓာန်ကိုသာ အသုံးပြုထားပါတယ်။ ၂၀၁၉ ခုနှစ်ထုတ် မြန်မာစာလုံးပေါင်းသတ်ပုံကျမ်းအခြေခံသော တရားဝင်စာလုံးဒေတာအပြည့်အစုံကို ထည့်သွင်းပြီး အလိုအလျောက်ပြင်ဆင်မှုကို စမ်းသပ်အတည်ပြုရပါဦးမယ်။");
        note.setTextSize(13);
        note.setTextColor(Color.rgb(105,108,120));
        note.setPadding(0,dp(20),0,0);
        root.addView(note);
        setContentView(root);
    }

    private Button makeButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTextColor(Color.WHITE);
        GradientDrawable d = new GradientDrawable();
        d.setColor(Color.rgb(83,91,151));
        d.setCornerRadius(dp(12));
        b.setBackground(d);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1,dp(52));
        p.setMargins(0,dp(14),0,0);
        b.setLayoutParams(p);
        return b;
    }
}
