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
import android.widget.EditText;
import java.util.List;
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

    private android.widget.ScrollView settingsScroll;
    private EditText unlockCodeInput;
    private LinearLayout premiumCard;
    private TextView keyboardSetupStatus;
    private TextView premiumStatus;
    private static final String PREMIUM_CODE="PeaceOverEverything25101997";
    private boolean liquidSettingsTheme=false;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        HandwritingModelUpdateScheduler.schedule(this);
        SharedPreferences prefs=getSharedPreferences(PREFS,MODE_PRIVATE);
        liquidSettingsTheme=prefs.getBoolean("isPremiumUnlocked",false)&&"liquid_glass".equals(prefs.getString("keyboard_theme","dark"));
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18),dp(24),dp(18),dp(30));
        if(liquidSettingsTheme){
            GradientDrawable appGlass=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{Color.rgb(35,45,66),Color.rgb(13,17,27)});
            root.setBackground(appGlass);
        }else root.setBackgroundColor(Color.rgb(13,13,15));
        settingsScroll=new android.widget.ScrollView(this);
        settingsScroll.setFillViewport(true);
        settingsScroll.addView(root);

        TextView title=label("MayMi Keyboard",27,Color.WHITE,true);
        root.addView(title);
        TextView subtitle=label("ကီးဘုတ် ဆက်တင်များ",14,Color.rgb(171,181,255),false);
        subtitle.setPadding(0,dp(4),0,dp(17));root.addView(subtitle);

        premiumCard=card(root);
        buildPremiumCard(prefs);

        TextView setupHeading=sectionTitle("ကီးဘုတ် စတင်အသုံးပြုရန်");
        root.addView(setupHeading);
        LinearLayout setup=card(root);
        Button enable=makeButton("၁။ ကီးဘုတ်ကို ဖွင့်ရန်");
        enable.setOnClickListener(v->startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        setup.addView(enable,match());
        Button choose=makeButton("၂။ ကီးဘုတ်ကို ရွေးရန်");
        choose.setOnClickListener(v->((InputMethodManager)getSystemService(Context.INPUT_METHOD_SERVICE)).showInputMethodPicker());
        LinearLayout.LayoutParams chooseParams=match();chooseParams.topMargin=dp(7);setup.addView(choose,chooseParams);
        keyboardSetupStatus=label("",12,Color.rgb(160,210,180),true);
        keyboardSetupStatus.setPadding(dp(2),dp(9),0,0);setup.addView(keyboardSetupStatus);
        updateKeyboardSetupStatus(keyboardSetupStatus);

        root.addView(sectionTitle("အရောင်အပြင်အဆင်"));
        LinearLayout themeCard=card(root);
        RadioGroup themes=new RadioGroup(this);themes.setOrientation(RadioGroup.VERTICAL);
        String current=prefs.getString("keyboard_theme","dark");
        String[][] choices={{"System Default","system"},{"iOS Light Mode","light"},{"iOS Dark Mode","dark"},{"Liquid Glass (Premium)","liquid_glass"}};
        int selectedId=0;
        for(String[] choice:choices){
            RadioButton radio=new RadioButton(this);
            radio.setId(View.generateViewId());radio.setText(choice[0]);radio.setTextColor(Color.WHITE);
            radio.setTextSize(14);radio.setPadding(dp(3),0,dp(3),0);
            radio.setButtonTintList(android.content.res.ColorStateList.valueOf(Color.rgb(171,181,255)));
            radio.setTag(choice[1]);themes.addView(radio,new RadioGroup.LayoutParams(-1,dp(46)));
            if(current.equals(choice[1])&&(!"liquid_glass".equals(choice[1])||prefs.getBoolean("isPremiumUnlocked",false)))selectedId=radio.getId();
        }
        themes.check(selectedId);
        themes.setOnCheckedChangeListener((group,id)->{
            RadioButton selected=findViewById(id);if(selected==null)return;
            String theme=String.valueOf(selected.getTag());
            if("liquid_glass".equals(theme)&&!prefs.getBoolean("isPremiumUnlocked",false)){
                int previous=0;
                for(int i=0;i<themes.getChildCount();i++){
                    RadioButton item=(RadioButton)themes.getChildAt(i);
                    if(prefs.getString("keyboard_theme","dark").equals(item.getTag()))previous=item.getId();
                }
                if(previous!=0)themes.check(previous);
                unlockCodeInput.requestFocus();
                settingsScroll.smoothScrollTo(0,premiumCard.getTop());
                Toast.makeText(this,"Liquid Glass ကိုဖွင့်ရန် Premium Code ထည့်ပါ။",Toast.LENGTH_LONG).show();
                return;
            }
            prefs.edit().putString("keyboard_theme",theme).apply();
            recreate();
        });
        themeCard.addView(themes);

        root.addView(sectionTitle("ခလုတ်တုံ့ပြန်မှု"));
        LinearLayout feedback=card(root);
        addSwitch(feedback,prefs,"♫","Keypress Sound","ခလုတ်နှိပ်သံ","key_sound",true);
        addSwitch(feedback,prefs,"◉","Haptic Vibration","တုန်ခါမှု","key_vibration",true);
        root.addView(sectionTitle("စာရိုက်အကူအညီ"));
        LinearLayout typing=card(root);
        addSwitch(typing,prefs,"⌕","Key Popup Preview","ခလုတ်ဖိထားစဉ် စာလုံးအကြီးပြ","key_popup",true);
        addSwitch(typing,prefs,"✧","Word Suggestions","စကားလုံး အကြံပြုချက်","word_suggestions",true);
        addSwitch(typing,prefs,"✓","Myanmar Auto-Correction","မြန်မာစာ သတ်ပုံအလိုအလျောက် ပြင်ဆင်ရန်","auto_correct",true);

        root.addView(sectionTitle("ဂိမ်းအတွင်း ဘာသာပြန်ခြင်း"));
        LinearLayout gameCard=card(root);
        TextView gameNote=label("Mobile Legends အပါအဝင် Landscape ဂိမ်းများတွင် Bubble ကိုနှိပ်မှသာ Chat ကို Screenshot ဖတ်ပြီး ဘာသာပြန်ပါမယ်။",12,Color.rgb(190,198,214),false);
        gameNote.setPadding(dp(3),dp(2),dp(3),dp(8));gameCard.addView(gameNote);
        LinearLayout gameToggleRow=new LinearLayout(this);gameToggleRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView gameToggleLabel=label("Floating Game Translator\nဂိမ်းပေါ်က ဘာသာပြန် Bubble",14,Color.WHITE,false);
        gameToggleRow.addView(gameToggleLabel,new LinearLayout.LayoutParams(0,dp(58),1));
        Switch gameToggle=new Switch(this);gameToggle.setChecked(GameTranslatorSetup.isEnabled(this));
        gameToggle.setOnCheckedChangeListener((button,checked)->{
            GameTranslatorSetup.setEnabled(this,checked);if(!checked)return;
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
        gameToggleRow.addView(gameToggle);gameCard.addView(gameToggleRow,new LinearLayout.LayoutParams(-1,dp(62)));
        Button overlayPermission=makeButton("၁။ Floating Overlay ခွင့်ပြုချက် ဖွင့်ရန်");
        overlayPermission.setOnClickListener(v->GameTranslatorSetup.requestOverlayPermission(this));gameCard.addView(overlayPermission,match());
        Button accessibilityPermission=makeButton("၂။ Accessibility ခွင့်ပြုချက် ဖွင့်ရန်");
        accessibilityPermission.setOnClickListener(v->GameTranslatorSetup.openAccessibilitySettings(this));
        LinearLayout.LayoutParams ap=match();ap.topMargin=dp(7);gameCard.addView(accessibilityPermission,ap);
        TextView restrictedTip=label("မှတ်ချက် — APK ကို ကိုယ်တိုင်ထည့်သွင်းထားလို့ Accessibility ခလုတ် မဖွင့်နိုင်/မီးခိုးရောင်ဖြစ်နေရင် App Info ထဲဝင်ပြီး “Allow restricted settings” ကို အရင်နှိပ်ပါ။ ပြီးမှ Accessibility Settings ကို ပြန်ဖွင့်ပါ။",12,Color.rgb(155,162,178),false);
        restrictedTip.setPadding(dp(3),dp(8),dp(3),dp(4));gameCard.addView(restrictedTip);

        root.addView(sectionTitle("အသံဖြင့် စာရိုက်ခြင်း"));
        LinearLayout voiceCard=card(root);
        Button voice=makeButton("အသံနဲ့ စာရိုက်ရန် ခွင့်ပြုချက်");
        voice.setOnClickListener(v->showVoiceSetupDialog());voiceCard.addView(voice,match());
        TextView voiceNote=label("အသံကို ဖုန်းထဲမှာပဲ စာပြောင်းရန် ပထမဆုံးအကြိမ်တွင် မော်ဒယ်ဒေါင်းလုဒ်လုပ်ရပါမယ်။",12,Color.rgb(155,162,178),false);
        voiceNote.setPadding(dp(3),dp(8),dp(3),0);voiceCard.addView(voiceNote);
        TextView note=label("မှတ်ချက် — တရားဝင်သတ်ပုံကျမ်းအပြည့်အစုံနှင့် အော့ဖ်လိုင်းဘာသာပြန်အင်ဂျင်တို့ကို သီးခြားစစ်ဆေးအတည်ပြုရန် ကျန်ရှိနေပါသေးတယ်။",12,Color.rgb(155,162,178),false);
        note.setPadding(0,dp(18),0,0);root.addView(note);
        setContentView(settingsScroll);
        if(getIntent().getBooleanExtra("setup_voice",false))root.post(this::showVoiceSetupDialog);
    }

    private void buildPremiumCard(SharedPreferences prefs){
        TextView heading=label("MayMi Premium",18,Color.WHITE,true);premiumCard.addView(heading);
        TextView sub=label("Liquid Glass Theme · App & Live Keyboard",12,Color.rgb(171,181,255),false);
        sub.setPadding(0,dp(3),0,dp(12));premiumCard.addView(sub);
        premiumStatus=label("",13,Color.rgb(170,225,195),true);
        boolean unlocked=prefs.getBoolean("isPremiumUnlocked",false);
        if(unlocked){
            premiumStatus.setText("✨ Premium Active (Liquid Glass Unlocked)");
            premiumCard.addView(premiumStatus);
            return;
        }
        unlockCodeInput=new EditText(this);unlockCodeInput.setSingleLine(true);
        unlockCodeInput.setTextSize(14);unlockCodeInput.setTextColor(Color.WHITE);
        unlockCodeInput.setHintTextColor(Color.rgb(145,148,158));
        unlockCodeInput.setHint("Unlock Code ထည့်ပါ...");
        unlockCodeInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        unlockCodeInput.setPadding(dp(13),0,dp(13),0);
        GradientDrawable field=surface(Color.rgb(27,27,31),dp(11),Color.rgb(65,65,72));
        unlockCodeInput.setBackground(field);
        premiumCard.addView(unlockCodeInput,new LinearLayout.LayoutParams(-1,dp(48)));
        premiumCard.addView(premiumStatus);
        premiumStatus.setTextColor(Color.rgb(255,135,145));
        premiumStatus.setPadding(dp(2),dp(6),0,dp(1));
        Button activate=makeButton("Activate");
        LinearLayout.LayoutParams bp=match();bp.topMargin=dp(8);premiumCard.addView(activate,bp);
        activate.setOnClickListener(v->{
            String entered=unlockCodeInput.getText()==null?"":unlockCodeInput.getText().toString().trim();
            if(!PREMIUM_CODE.equals(entered)){
                premiumStatus.setText("ကုဒ်မှားယွင်းနေပါသည်");return;
            }
            prefs.edit().putBoolean("isPremiumUnlocked",true)
                    .putString("keyboard_theme","liquid_glass").apply();
            unlockCodeInput.setVisibility(View.GONE);activate.setVisibility(View.GONE);
            premiumStatus.setTextColor(Color.rgb(170,235,205));
            premiumStatus.setText("✨ Premium Active (Liquid Glass Unlocked)");
            premiumCard.setBackground(surface(Color.rgb(24,31,42),dp(16),Color.rgb(92,145,190)));
            premiumCard.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM);
            Toast.makeText(this,"Premium အောင်မြင်စွာ ဖွင့်လှစ်ပြီးပါပြီ! Liquid Glass Theme ရရှိပါပြီ",Toast.LENGTH_LONG).show();
            recreate();
        });
    }

    private void updateKeyboardSetupStatus(TextView status){
        InputMethodManager imm=(InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);
        String own=getPackageName()+"/"+MayMiImeService.class.getName();
        boolean enabled=false,selected=false;
        if(imm!=null){
            List<android.view.inputmethod.InputMethodInfo> list=imm.getEnabledInputMethodList();
            for(android.view.inputmethod.InputMethodInfo info:list)if(own.equals(info.getId()))enabled=true;
            String current=Settings.Secure.getString(getContentResolver(),Settings.Secure.DEFAULT_INPUT_METHOD);
            selected=own.equals(current);
        }
        status.setText((enabled?"● Enabled":"○ Not enabled")+"     "+(selected?"● Selected":"○ Not selected"));
        status.setTextColor(enabled&&selected?Color.rgb(145,225,180):Color.rgb(185,185,195));
    }

    private LinearLayout card(LinearLayout parent){
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(15),dp(13),dp(15),dp(13));
        if(liquidSettingsTheme){
            GradientDrawable glass=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0xCC303D54,0xA61A2435});
            glass.setCornerRadius(dp(16));glass.setStroke(dp(1),0x66FFFFFF);box.setBackground(glass);
        }else box.setBackground(surface(Color.rgb(28,28,30),dp(16),Color.rgb(44,44,46)));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(12);
        parent.addView(box,p);return box;
    }
    private GradientDrawable surface(int color,int radius,int stroke){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(radius);
        d.setStroke(dp(1),stroke);return d;
    }
    private TextView sectionTitle(String title){
        TextView t=label(title,14,Color.rgb(171,181,255),true);
        t.setPadding(dp(2),dp(9),0,dp(8));return t;
    }

    @Override protected void onResume(){
        super.onResume();
        if(keyboardSetupStatus!=null)updateKeyboardSetupStatus(keyboardSetupStatus);
        if(GameTranslatorSetup.isEnabled(this)
                && GameTranslatorSetup.hasOverlayPermission(this)
                && GameTranslatorSetup.isAccessibilityEnabled(this)){
            ScreenTextAccessibilityService.startGameOverlay();
        }
    }

    private void addSwitch(LinearLayout root,SharedPreferences prefs,String icon,String title,String burmese,String key,boolean defaultValue){
        LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView badge=label(icon,17,Color.rgb(171,181,255),true);
        badge.setGravity(android.view.Gravity.CENTER);
        GradientDrawable badgeBg=surface(Color.rgb(43,43,51),dp(8),Color.rgb(65,65,76));
        badge.setBackground(badgeBg);
        LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(dp(28),dp(28));ip.rightMargin=dp(11);row.addView(badge,ip);
        TextView text=label(title+"\n"+burmese,14,Color.WHITE,false);
        row.addView(text,new LinearLayout.LayoutParams(0,dp(58),1));
        Switch toggle=new Switch(this);toggle.setButtonTintList(android.content.res.ColorStateList.valueOf(Color.rgb(171,181,255)));
        toggle.setChecked(prefs.getBoolean(key,defaultValue));
        toggle.setOnCheckedChangeListener((button,checked)->prefs.edit().putBoolean(key,checked).apply());
        row.addView(toggle);
        root.addView(row,new LinearLayout.LayoutParams(-1,dp(59)));
        View divider=new View(this);divider.setBackgroundColor(Color.rgb(49,49,54));
        LinearLayout.LayoutParams line=new LinearLayout.LayoutParams(-1,dp(1));
        line.leftMargin=dp(39);root.addView(divider,line);
    }
    private TextView label(String value,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;
    }
    private LinearLayout.LayoutParams match(){return new LinearLayout.LayoutParams(-1,dp(48));}
    private Button makeButton(String text){
        Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setTextSize(14);b.setTextColor(Color.WHITE);
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.rgb(56,62,91),Color.rgb(43,47,67)});
        d.setCornerRadius(dp(13));d.setStroke(dp(1),Color.rgb(83,91,125));
        b.setBackground(d);b.setElevation(dp(1));return b;
    }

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
