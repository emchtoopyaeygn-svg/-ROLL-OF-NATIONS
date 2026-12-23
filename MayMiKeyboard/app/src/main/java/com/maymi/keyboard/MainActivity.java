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
import android.content.SharedPreferences;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.RadioGroup;
import android.widget.RadioButton;
import android.widget.Switch;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;

public class MainActivity extends Activity {
    private static final String PREFS = "maymi_keyboard_settings";
    private int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        HandwritingModelUpdateScheduler.schedule(this);
        SharedPreferences prefs=getSharedPreferences(PREFS,MODE_PRIVATE);
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20),dp(28),dp(20),dp(28));
        root.setBackgroundColor(Color.rgb(22,22,24));

        android.widget.ScrollView scroll=new android.widget.ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(root);

        TextView title=label("MayMi Keyboard",25,Color.WHITE,true);
        root.addView(title);
        TextView subtitle=label("ကီးဘုတ် ဆက်တင်များ",14,Color.rgb(171,181,255),false);
        subtitle.setPadding(0,dp(4),0,dp(20));
        root.addView(subtitle);

        section(root,"ကီးဘုတ် စတင်အသုံးပြုရန်");
        Button enable=makeButton("၁။ ကီးဘုတ်ကို ဖွင့်ရန်");
        enable.setOnClickListener(v->startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        root.addView(enable);
        Button choose=makeButton("၂။ ကီးဘုတ်ကို ရွေးရန်");
        choose.setOnClickListener(v->((InputMethodManager)getSystemService(Context.INPUT_METHOD_SERVICE)).showInputMethodPicker());
        LinearLayout.LayoutParams chooseParams=match();
        chooseParams.topMargin=dp(8);
        root.addView(choose,chooseParams);

        section(root,"အရောင်အပြင်အဆင်");
        RadioGroup themes=new RadioGroup(this);
        themes.setOrientation(RadioGroup.VERTICAL);
        String current=prefs.getString("keyboard_theme","dark");
        String[][] choices={{"System Default","system"},{"iOS Light Mode","light"},{"iOS Dark Mode","dark"}};
        int selectedId=0;
        for(String[] choice:choices){
            RadioButton radio=new RadioButton(this);
            radio.setId(View.generateViewId());
            radio.setText(choice[0]);
            radio.setTextColor(Color.WHITE);
            radio.setTextSize(14);
            radio.setButtonTintList(android.content.res.ColorStateList.valueOf(Color.rgb(171,181,255)));
            radio.setTag(choice[1]);
            themes.addView(radio,new RadioGroup.LayoutParams(-1,dp(43)));
            if(current.equals(choice[1]))selectedId=radio.getId();
        }
        themes.check(selectedId);
        themes.setOnCheckedChangeListener((group,id)->{
            RadioButton selected=findViewById(id);
            if(selected!=null)prefs.edit().putString("keyboard_theme",String.valueOf(selected.getTag())).apply();
        });
        root.addView(themes);

        section(root,"ခလုတ်တုံ့ပြန်မှု");
        addSwitch(root,prefs,"Keypress Sound","ခလုတ်နှိပ်သံ","key_sound",true);
        addSwitch(root,prefs,"Haptic Vibration","တုန်ခါမှု","key_vibration",true);
        section(root,"စာရိုက်အကူအညီ");
        addSwitch(root,prefs,"Key Popup Preview","ခလုတ်ဖိထားစဉ် စာလုံးအကြီးပြ","key_popup",true);
        addSwitch(root,prefs,"Word Suggestions","စကားလုံး အကြံပြုချက်","word_suggestions",true);
        addSwitch(root,prefs,"Myanmar Auto-Correction","မြန်မာစာ သတ်ပုံအလိုအလျောက် ပြင်ဆင်ရန်","auto_correct",true);

        section(root,"ဂိမ်းအတွင်း ဘာသာပြန်ခြင်း");
        TextView gameNote=label("Mobile Legends အပါအဝင် Landscape ဂိမ်းများတွင် Bubble ကိုနှိပ်မှသာ Chat ကို Screenshot ဖတ်ပြီး ဘာသာပြန်ပါမယ်။",12,Color.rgb(190,198,214),false);
        gameNote.setPadding(0,0,0,dp(8));
        root.addView(gameNote);
        LinearLayout gameToggleRow=new LinearLayout(this);
        gameToggleRow.setOrientation(LinearLayout.HORIZONTAL);
        gameToggleRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView gameToggleLabel=label("Floating Game Translator\nဂိမ်းပေါ်က ဘာသာပြန် Bubble",14,Color.WHITE,false);
        gameToggleRow.addView(gameToggleLabel,new LinearLayout.LayoutParams(0,dp(58),1));
        Switch gameToggle=new Switch(this);
        gameToggle.setChecked(GameTranslatorSetup.isEnabled(this));
        gameToggle.setOnCheckedChangeListener((button,checked)->{
            GameTranslatorSetup.setEnabled(this,checked);
            if(!checked)return;
            if(!GameTranslatorSetup.hasOverlayPermission(this)){
                Toast.makeText(this,"အဆင့် ၁ — အပေါ်မှာပြရန် ခွင့်ပြုချက်ကို အရင်ဖွင့်ပါ။",Toast.LENGTH_LONG).show();
                GameTranslatorSetup.requestOverlayPermission(this);
            }else if(!GameTranslatorSetup.isAccessibilityEnabled(this)){
                Toast.makeText(this,"အဆင့် ၂ — MayMi Screen Text Reader ကို ဖွင့်ပါ။",Toast.LENGTH_LONG).show();
                GameTranslatorSetup.openAccessibilitySettings(this);
            }else if(!ScreenTextAccessibilityService.startGameOverlay()){
                Toast.makeText(this,"Bubble မစတင်နိုင်သေးပါ။ ခွင့်ပြုချက်များကို ပြန်စစ်ပါ။",Toast.LENGTH_LONG).show();
            }
        });
        gameToggleRow.addView(gameToggle);
        root.addView(gameToggleRow,new LinearLayout.LayoutParams(-1,dp(62)));
        Button overlayPermission=makeButton("၁။ Floating Overlay ခွင့်ပြုချက် ဖွင့်ရန်");
        overlayPermission.setOnClickListener(v->GameTranslatorSetup.requestOverlayPermission(this));
        root.addView(overlayPermission);
        Button accessibilityPermission=makeButton("၂။ Accessibility ခွင့်ပြုချက် ဖွင့်ရန်");
        accessibilityPermission.setOnClickListener(v->GameTranslatorSetup.openAccessibilitySettings(this));
        root.addView(accessibilityPermission);
        TextView restrictedTip=label("မှတ်ချက် — APK ကို ကိုယ်တိုင်ထည့်သွင်းထားလို့ Accessibility ခလုတ် မဖွင့်နိုင်/မီးခိုးရောင်ဖြစ်နေရင် App Info ထဲဝင်ပြီး “Allow restricted settings” ကို အရင်နှိပ်ပါ။ ပြီးမှ Accessibility Settings ကို ပြန်ဖွင့်ပါ။",12,Color.rgb(155,162,178),false);
        restrictedTip.setPadding(0,dp(8),0,dp(4));
        root.addView(restrictedTip);

        section(root,"အသံဖြင့် စာရိုက်ခြင်း");
        Button voice=makeButton("အသံနဲ့ စာရိုက်ရန် ခွင့်ပြုချက်");
        voice.setOnClickListener(v->showVoiceSetupDialog());
        root.addView(voice);
        TextView voiceNote=label("အသံကို ဖုန်းထဲမှာပဲ စာပြောင်းရန် ပထမဆုံးအကြိမ်တွင် မော်ဒယ်ဒေါင်းလုဒ်လုပ်ရပါမယ်။",12,Color.rgb(155,162,178),false);
        voiceNote.setPadding(0,dp(8),0,0);
        root.addView(voiceNote);

        TextView note=label("မှတ်ချက် — တရားဝင်သတ်ပုံကျမ်းအပြည့်အစုံနှင့် အော့ဖ်လိုင်းဘာသာပြန်အင်ဂျင်တို့ကို သီးခြားစစ်ဆေးအတည်ပြုရန် ကျန်ရှိနေပါသေးတယ်။",12,Color.rgb(155,162,178),false);
        note.setPadding(0,dp(20),0,0);
        root.addView(note);
        setContentView(scroll);
        if(getIntent().getBooleanExtra("setup_voice",false))root.post(this::showVoiceSetupDialog);
    }

    @Override protected void onResume(){
        super.onResume();
        if(GameTranslatorSetup.isEnabled(this)
                && GameTranslatorSetup.hasOverlayPermission(this)
                && GameTranslatorSetup.isAccessibilityEnabled(this)){
            ScreenTextAccessibilityService.startGameOverlay();
        }
    }

    private void addSwitch(LinearLayout root,SharedPreferences prefs,String title,String burmese,String key,boolean defaultValue){
        LinearLayout row=new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView text=label(title+"\n"+burmese,14,Color.WHITE,false);
        row.addView(text,new LinearLayout.LayoutParams(0,dp(56),1));
        Switch toggle=new Switch(this);
        toggle.setButtonTintList(android.content.res.ColorStateList.valueOf(Color.rgb(171,181,255)));
        toggle.setChecked(prefs.getBoolean(key,defaultValue));
        toggle.setOnCheckedChangeListener((button,checked)->prefs.edit().putBoolean(key,checked).apply());
        row.addView(toggle);
        root.addView(row,new LinearLayout.LayoutParams(-1,dp(58)));
    }

    private void section(LinearLayout root,String title){
        TextView heading=label(title,15,Color.rgb(171,181,255),true);
        heading.setPadding(0,dp(20),0,dp(8));
        root.addView(heading);
    }
    private TextView label(String value,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        return t;
    }
    private LinearLayout.LayoutParams match(){return new LinearLayout.LayoutParams(-1,dp(50));}

    private void showVoiceSetupDialog() {
        boolean alreadyConsented=getSharedPreferences("maymi_privacy",MODE_PRIVATE)
                .getBoolean("voice_provider_consent",false);
        AlertDialog.Builder dialog=new AlertDialog.Builder(this)
                .setTitle("အသံနဲ့ စာရိုက်ခြင်း")
                .setMessage("MayMi ရဲ့ စက်တွင်းအသံမှတ်သားအင်ဂျင်က အသံကို ဖုန်းထဲမှာပဲ စာပြောင်းပေးပါမယ်။ ပထမဆုံးအသုံးပြုချိန်မှာ မြန်မာအသံမော်ဒယ် (၂၆၅ MB ခန့်) ကို တစ်ကြိမ်ဒေါင်းလုဒ်လုပ်ရပါမယ်။ ဒေါင်းလုဒ်ပြီးရင် အသံဖိုင်ကို အွန်လိုင်းမပို့ဘဲ Offline သုံးနိုင်ပါတယ်။ မိုက်ခရိုဖုန်းကို ကိုယ်တိုင်နှိပ်မှသာ အသံဖမ်းပါမယ်။ ဆက်လုပ်မလား။")
                .setNegativeButton("မလုပ်တော့ပါ",(d,w)->{});
        dialog.setPositiveButton(alreadyConsented?"ဆက်လုပ်မည်":"သဘောတူပြီး ဖွင့်မည်",(d,w)->{
            getSharedPreferences("maymi_privacy",MODE_PRIVATE).edit()
                    .putBoolean("voice_provider_consent",true).apply();
            requestMicrophonePermissionIfNeeded();
        });
        if(alreadyConsented)dialog.setNeutralButton("ခွင့်ပြုချက် ပိတ်မည်",(d,w)->{
            getSharedPreferences("maymi_privacy",MODE_PRIVATE).edit()
                    .putBoolean("voice_provider_consent",false).apply();
            Toast.makeText(this,"အသံဝန်ဆောင်မှု သဘောတူညီချက် ပိတ်ပြီးပါပြီ။",Toast.LENGTH_SHORT).show();
        });
        dialog.show();
    }

    private void requestMicrophonePermissionIfNeeded(){
        if(android.os.Build.VERSION.SDK_INT<23||checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED){
            requestNotificationPermissionIfNeeded();
            Toast.makeText(this,"အသံနဲ့ စာရိုက်နိုင်ပါပြီ။ ကီးဘုတ်ပေါ်က 🎙 ကိုနှိပ်ပါ။",Toast.LENGTH_LONG).show();return;
        }
        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},7102);
    }
    private void requestNotificationPermissionIfNeeded(){
        if(android.os.Build.VERSION.SDK_INT>=33
                &&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},7103);
        }
    }
    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] grantResults){
        super.onRequestPermissionsResult(requestCode,permissions,grantResults);
        if(requestCode==7102){
            boolean granted=grantResults.length>0&&grantResults[0]==PackageManager.PERMISSION_GRANTED;
            Toast.makeText(this,granted?"မိုက်ခရိုဖုန်းခွင့်ပြုချက် ရပါပြီ။":"မိုက်ခရိုဖုန်းခွင့်ပြုချက် မရသေးပါ။",Toast.LENGTH_LONG).show();
            if(granted)requestNotificationPermissionIfNeeded();
        }
    }
    private Button makeButton(String text){
        Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setTextSize(14);b.setTextColor(Color.WHITE);
        GradientDrawable d=new GradientDrawable();d.setColor(Color.rgb(44,44,46));d.setCornerRadius(dp(12));
        d.setStroke(dp(1),Color.rgb(75,75,82));b.setBackground(d);
        LinearLayout.LayoutParams p=match();p.topMargin=dp(6);b.setLayoutParams(p);return b;
    }
}
