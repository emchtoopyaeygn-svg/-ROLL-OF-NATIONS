package com.maymi.keyboard;

import android.app.Activity;
import android.app.AlertDialog;
import android.Manifest;
import android.content.pm.PackageManager;
import android.widget.Toast;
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
        Button voice = makeButton("၃။ အသံနဲ့ စာရိုက်ရန် ဖွင့်မည်");
        voice.setOnClickListener(v -> showVoiceSetupDialog());
        root.addView(voice);

        TextView voiceNote = new TextView(this);
        voiceNote.setText("အသံနဲ့ စာရိုက်တဲ့အခါ ရွေးချယ်ထားတဲ့ အသံမှတ်သားဝန်ဆောင်မှုက အသံကို အွန်လိုင်းပို့နိုင်ပါတယ်။ မိုက်ခရိုဖုန်းကို ကိုယ်တိုင်နှိပ်မှသာ စတင်ပါမယ်။ ဝန်ဆောင်မှုပေးသူရဲ့ ကိုယ်ရေးလုံခြုံမှုစည်းမျဉ်းလည်း သက်ဆိုင်ပါတယ်။");
        voiceNote.setTextSize(13);
        voiceNote.setTextColor(Color.rgb(105,108,120));
        voiceNote.setPadding(0,dp(8),0,0);
        root.addView(voiceNote);

        setContentView(root);
        if (getIntent().getBooleanExtra("setup_voice", false)) {
            root.post(this::showVoiceSetupDialog);
        }
    }

    private void showVoiceSetupDialog() {
        boolean alreadyConsented = getSharedPreferences("maymi_privacy", MODE_PRIVATE)
                .getBoolean("voice_provider_consent", false);
        AlertDialog.Builder dialog = new AlertDialog.Builder(this)
                .setTitle("အသံနဲ့ စာရိုက်ခြင်း")
                .setMessage("မိုက်ခရိုဖုန်းခလုတ်ကို ကိုယ်တိုင်နှိပ်မှသာ အသံဖမ်းယူပါမယ်။ Android ရဲ့ Speech Recognition ဝန်ဆောင်မှုက အသံကို အွန်လိုင်းဆာဗာသို့ ပို့နိုင်ပါတယ်။ MayMi က အသံဖိုင်ကို ကိုယ်တိုင်သိမ်းဆည်းမထားပါဘူး၊ ဒါပေမဲ့ ဝန်ဆောင်မှုပေးသူရဲ့ ဒေတာစည်းမျဉ်းတွေ သက်ဆိုင်ပါတယ်။ မြန်မာဘာသာ ရရှိနိုင်မှုက ဖုန်းနဲ့ ဝန်ဆောင်မှုပေါ် မူတည်ပါတယ်။ ဆက်လုပ်မလား။")
                .setNegativeButton("မလုပ်တော့ပါ", (d, w) -> {});
        dialog.setPositiveButton(alreadyConsented ? "ဆက်လုပ်မည်" : "သဘောတူပြီး ဖွင့်မည်",
                (d, w) -> {
                    getSharedPreferences("maymi_privacy", MODE_PRIVATE)
                            .edit().putBoolean("voice_provider_consent", true).apply();
                    requestMicrophonePermissionIfNeeded();
                });
        if (alreadyConsented) {
            dialog.setNeutralButton("ခွင့်ပြုချက် ပိတ်မည်", (d, w) -> {
                getSharedPreferences("maymi_privacy", MODE_PRIVATE)
                        .edit().putBoolean("voice_provider_consent", false).apply();
                Toast.makeText(this, "အသံဝန်ဆောင်မှု သဘောတူညီချက် ပိတ်ပြီးပါပြီ။", Toast.LENGTH_SHORT).show();
            });
        }
        dialog.show();
    }

    private void requestMicrophonePermissionIfNeeded() {
        if (android.os.Build.VERSION.SDK_INT < 23 ||
                checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "အသံနဲ့ စာရိုက်နိုင်ပါပြီ။ ကီးဘုတ်ပေါ်က 🎙 ကိုနှိပ်ပါ။", Toast.LENGTH_LONG).show();
            return;
        }
        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 7102);
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 7102) {
            boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            Toast.makeText(this, granted
                    ? "မိုက်ခရိုဖုန်းခွင့်ပြုချက် ရပါပြီ။ ကီးဘုတ်ပေါ်က 🎙 ကိုနှိပ်ပါ။"
                    : "မိုက်ခရိုဖုန်းခွင့်ပြုချက် မရသေးပါ။ ဖွင့်မှသာ အသံရိုက်နိုင်ပါမယ်။",
                    Toast.LENGTH_LONG).show();
        }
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
