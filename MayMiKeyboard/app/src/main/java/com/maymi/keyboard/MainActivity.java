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

public class MainActivity extends Activity {
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(28, 36, 28, 28);
        root.setBackgroundColor(Color.rgb(248,249,252));

        TextView title = new TextView(this);
        title.setText("MayMi Keyboard\nမြန်မာ + English");
        title.setTextSize(26);
        title.setTextColor(Color.rgb(45,49,65));
        root.addView(title);

        TextView intro = new TextView(this);
        intro.setText("\nဗားရှင်း 0.2.0\n\nမြန်မာ၊ အင်္ဂလိပ်စာရိုက်နိုင်ပြီး ပါဠ်ဆင့်နှင့် ဓမ္မဆိုင်ရာ စာလုံးများကို အမြန်ထည့်နိုင်ပါတယ်။ စာလုံးအကြံပြုချက်များကို ဖုန်းထဲတွင်ပဲ လုပ်ဆောင်ပါတယ်။");
        intro.setTextSize(16);
        intro.setTextColor(Color.DKGRAY);
        root.addView(intro);

        Button settings = new Button(this);
        settings.setText("၁။ MayMi Keyboard ကို ဖွင့်ရန်");
        settings.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        root.addView(settings);

        Button choose = new Button(this);
        choose.setText("၂။ MayMi Keyboard ကို ရွေးရန်");
        choose.setOnClickListener(v -> ((InputMethodManager)getSystemService(Context.INPUT_METHOD_SERVICE)).showInputMethodPicker());
        root.addView(choose);

        TextView note = new TextView(this);
        note.setText("\nမှတ်ချက် — ယခုဗားရှင်းရှိ စာလုံးအကြံပြုချက်များသည် စမ်းသပ်အဘိဓာန်အသေးစားကိုသာ အသုံးပြုထားပါတယ်။ မြန်မာစာသတ်ပုံကျမ်း၏ နောက်ဆုံးတရားဝင်မူနှင့် အပြည့်အဝ ကိုက်ညီကြောင်း မကြေညာသေးပါ။");
        note.setTextSize(14);
        note.setTextColor(Color.GRAY);
        root.addView(note);
        setContentView(root);
    }
}
