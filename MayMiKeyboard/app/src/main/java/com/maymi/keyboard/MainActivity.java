package com.maymi.keyboard;

import android.app.Activity;
import android.Manifest;
import android.widget.Toast;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.provider.Settings;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.widget.Button;
import android.widget.EditText;
import java.util.List;
import java.util.Locale;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.RadioGroup;
import android.widget.RadioButton;
import android.widget.Switch;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class MainActivity extends Activity {
    private static final String PREFS = "maymi_keyboard_settings";
    private int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    private android.widget.ScrollView settingsScroll;
    private EditText unlockCodeInput;
    private LinearLayout premiumCard;
    private TextView keyboardEnabledStatus, keyboardSelectedStatus;
    private Button enableKeyboardButton, selectKeyboardButton, smsOtpPermissionButton;
    private TextView notificationAccessLabel;
    private Switch notificationAccessSwitch;
    private static final int SMS_PERMISSION_REQUEST=2417;
    private TextView premiumStatus;
    private static final String PREMIUM_CODE="PeaceOverEverything25101997";
    private boolean liquidSettingsTheme=false;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        SmsOtpStore.clearLegacyDiskCache(this);
        HandwritingModelUpdateScheduler.schedule(this);
        SharedPreferences prefs=getSharedPreferences(PREFS,MODE_PRIVATE);
        if(!prefs.contains("app_ui_lang")){
            prefs.edit().putString("app_ui_lang",prefs.getString("ui_language","my")).apply();
        }
        renderSettingsScreen();
    }

    private String ui(int id) {
        String language=getSharedPreferences(PREFS,MODE_PRIVATE).getString("ui_language","my");
        Configuration config=new Configuration(getResources().getConfiguration());
        config.setLocale(new Locale("en".equals(language)?"en":"my"));
        return createConfigurationContext(config).getResources().getString(id);
    }

    private void renderSettingsScreen() {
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

        addLanguageSelector(root,prefs);
        TextView title=label(ui(R.string.settings_title),27,Color.WHITE,true);
        root.addView(title);
        TextView subtitle=label(ui(R.string.header_subtitle),14,Color.rgb(171,181,255),false);
        subtitle.setPadding(0,dp(4),0,dp(17));root.addView(subtitle);

        premiumCard=card(root);
        buildPremiumCard(prefs);
        buildSmartServicesCard(root,prefs);

        TextView setupHeading=sectionTitle(ui(R.string.section_getting_started));
        root.addView(setupHeading);
        LinearLayout setup=card(root);
        enableKeyboardButton=makeButton(ui(R.string.enable_keyboard));
        Button enable=enableKeyboardButton;
        enable.setOnClickListener(v->startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        setup.addView(enable,match());
        selectKeyboardButton=makeButton(ui(R.string.select_keyboard));
        Button choose=selectKeyboardButton;
        choose.setOnClickListener(v->((InputMethodManager)getSystemService(Context.INPUT_METHOD_SERVICE)).showInputMethodPicker());
        LinearLayout.LayoutParams chooseParams=match();chooseParams.topMargin=dp(7);setup.addView(choose,chooseParams);
        keyboardEnabledStatus=label("",12,Color.rgb(148,163,184),true);
        keyboardEnabledStatus.setPadding(dp(2),dp(9),0,0);setup.addView(keyboardEnabledStatus);
        keyboardSelectedStatus=label("",12,Color.rgb(148,163,184),true);
        keyboardSelectedStatus.setPadding(dp(2),dp(3),0,0);setup.addView(keyboardSelectedStatus);
        updateKeyboardSetupStatus();
        smsOtpPermissionButton=makeButton("");
        refreshSmsOtpPermissionButton();
        LinearLayout.LayoutParams smsOtpParams=match();smsOtpParams.topMargin=dp(8);
        setup.addView(smsOtpPermissionButton,smsOtpParams);
        smsOtpPermissionButton.setOnClickListener(v->{
            if(android.os.Build.VERSION.SDK_INT>=23){
                java.util.ArrayList<String> missing=new java.util.ArrayList<>();
                if(checkSelfPermission(Manifest.permission.RECEIVE_SMS)!=PackageManager.PERMISSION_GRANTED)missing.add(Manifest.permission.RECEIVE_SMS);
                if(checkSelfPermission(Manifest.permission.READ_SMS)!=PackageManager.PERMISSION_GRANTED)missing.add(Manifest.permission.READ_SMS);
                if(missing.isEmpty()){refreshSmsOtpPermissionButton();Toast.makeText(this,isEnglishUi()?"SMS OTP permission is already granted":"မက်ဆေ့ချ် အတည်ပြုကုဒ် ဖတ်ရှုခွင့် ရရှိပြီးပါပြီ",Toast.LENGTH_SHORT).show();}
                else requestPermissions(missing.toArray(new String[0]),SMS_PERMISSION_REQUEST);
            }else refreshSmsOtpPermissionButton();
        });

        LinearLayout notificationAccessRow=new LinearLayout(this);
        notificationAccessRow.setOrientation(LinearLayout.HORIZONTAL);
        notificationAccessRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        notificationAccessRow.setMinimumHeight(dp(48));
        notificationAccessRow.setPadding(dp(12),0,dp(8),0);
        notificationAccessRow.setBackground(surface(Color.rgb(28,31,39),dp(13),Color.rgb(65,72,91)));
        notificationAccessLabel=label("",14,Color.WHITE,true);
        notificationAccessLabel.setGravity(android.view.Gravity.CENTER_VERTICAL);
        notificationAccessLabel.setIncludeFontPadding(false);
        LinearLayout.LayoutParams notificationLabelParams=new LinearLayout.LayoutParams(0,LinearLayout.LayoutParams.WRAP_CONTENT,1f);
        notificationLabelParams.gravity=android.view.Gravity.CENTER_VERTICAL;
        notificationAccessRow.addView(notificationAccessLabel,notificationLabelParams);
        notificationAccessSwitch=new Switch(this);
        notificationAccessSwitch.setButtonTintList(android.content.res.ColorStateList.valueOf(Color.rgb(171,181,255)));
        notificationAccessRow.addView(notificationAccessSwitch);
        LinearLayout.LayoutParams notificationAccessParams=match();notificationAccessParams.topMargin=dp(8);
        setup.addView(notificationAccessRow,notificationAccessParams);
        notificationAccessRow.setOnClickListener(v->openNotificationAccessSettings());
        notificationAccessSwitch.setOnCheckedChangeListener((button,checked)->openNotificationAccessSettings());
        refreshNotificationAccessButton();

        root.addView(sectionTitle(ui(R.string.section_appearance)));
        LinearLayout themeCard=card(root);
        RadioGroup themes=new RadioGroup(this);themes.setOrientation(RadioGroup.VERTICAL);
        String current=prefs.getString("keyboard_theme","dark");
        String[][] choices={{ui(R.string.theme_system),"system"},{ui(R.string.theme_light),"light"},{ui(R.string.theme_dark),"dark"},{ui(R.string.theme_glass),"liquid_glass"}};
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
        final boolean[] revertingThemeSelection={false};
        themes.setOnCheckedChangeListener((group,id)->{
            if(revertingThemeSelection[0])return;
            RadioButton selected=null;
            for(int i=0;i<themes.getChildCount();i++){
                RadioButton item=(RadioButton)themes.getChildAt(i);
                if(item.getId()==id){selected=item;break;}
            }
            if(selected==null)return;
            String theme=String.valueOf(selected.getTag());
            if("liquid_glass".equals(theme)&&!prefs.getBoolean("isPremiumUnlocked",false)){
                int previous=0;
                for(int i=0;i<themes.getChildCount();i++){
                    RadioButton item=(RadioButton)themes.getChildAt(i);
                    if(prefs.getString("keyboard_theme","dark").equals(item.getTag()))previous=item.getId();
                }
                revertingThemeSelection[0]=true;
                if(previous!=0)themes.check(previous);
                revertingThemeSelection[0]=false;
                unlockCodeInput.requestFocus();
                settingsScroll.smoothScrollTo(0,premiumCard.getTop());
                Toast.makeText(this,ui(R.string.premium_code_prompt),Toast.LENGTH_LONG).show();
                return;
            }
            // Commit before recreating Settings so the IME preference listener
            // and the next keyboard session both read the selected theme.
            if(!prefs.edit().putString("keyboard_theme",theme).commit()){
                Toast.makeText(this,isEnglishUi()?"Could not save keyboard theme":"ကီးဘုတ်အပြင်အဆင် သိမ်းမရပါ",Toast.LENGTH_SHORT).show();
                return;
            }
            recreate();
        });
        themeCard.addView(themes);

        LinearLayout testKeyboardCard=card(root);
        TextView testKeyboardTitle=label(ui(R.string.test_keyboard_title),15,Color.rgb(171,181,255),true);
        testKeyboardTitle.setPadding(0,0,0,dp(9));
        testKeyboardCard.addView(testKeyboardTitle);
        LinearLayout testInputRow=new LinearLayout(this);
        testInputRow.setOrientation(LinearLayout.HORIZONTAL);
        testInputRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        EditText testKeyboardInput=new EditText(this);
        testKeyboardInput.setTextColor(Color.WHITE);
        testKeyboardInput.setHintTextColor(Color.rgb(145,148,158));
        testKeyboardInput.setHint(ui(R.string.test_keyboard_hint));
        testKeyboardInput.setGravity(android.view.Gravity.TOP|android.view.Gravity.START);
        testKeyboardInput.setTextSize(15);
        testKeyboardInput.setMinLines(3);
        testKeyboardInput.setMaxLines(5);
        testKeyboardInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                |android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                |android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        testKeyboardInput.setPadding(dp(12),dp(10),dp(12),dp(10));
        testKeyboardInput.setBackground(surface(Color.rgb(20,20,24),dp(12),Color.rgb(65,65,74)));
        testInputRow.addView(testKeyboardInput,new LinearLayout.LayoutParams(0,dp(112),1f));
        Button clearTestInput=makeButton(ui(R.string.clear));
        LinearLayout.LayoutParams clearParams=new LinearLayout.LayoutParams(dp(76),LinearLayout.LayoutParams.WRAP_CONTENT);
        clearParams.leftMargin=dp(8);
        clearTestInput.setMinHeight(dp(46));
        clearTestInput.setPadding(dp(12),dp(10),dp(12),dp(10));
        clearTestInput.setGravity(android.view.Gravity.CENTER);
        clearTestInput.setMaxLines(1);
        clearTestInput.setTextSize(13f);
        testInputRow.addView(clearTestInput,clearParams);
        clearTestInput.setOnClickListener(v->testKeyboardInput.setText(""));
        testKeyboardCard.addView(testInputRow);

        root.addView(sectionTitle(ui(R.string.section_feedback)));
        LinearLayout feedback=card(root);
        addSwitch(feedback,prefs,"♫",ui(R.string.keypress_sound),ui(R.string.keypress_sound),"key_sound",true);
        addSwitch(feedback,prefs,"◉",ui(R.string.haptic_vibration),ui(R.string.haptic_vibration),"key_vibration",true);
        root.addView(sectionTitle(ui(R.string.section_typing)));
        LinearLayout typing=card(root);
        addSwitch(typing,prefs,"⌕",ui(R.string.key_popup_preview),ui(R.string.key_popup_preview),"key_popup",true);
        addSwitch(typing,prefs,"✧",ui(R.string.word_suggestions),ui(R.string.word_suggestions),"word_suggestions",true);
        addSwitch(typing,prefs,"✓",ui(R.string.myanmar_auto_correction),ui(R.string.myanmar_auto_correction),"auto_correct",true);

        LinearLayout personalDictionaryCard=card(root);
        LinearLayout personalDictionaryRow=new LinearLayout(this);
        personalDictionaryRow.setOrientation(LinearLayout.HORIZONTAL);
        personalDictionaryRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView personalDictionaryTitle=label(
                "en".equals(prefs.getString("ui_language","my"))?"Personal Dictionary":"ကိုယ်ပိုင်စကားစု အဘိဓာန်",
                15,Color.WHITE,true);
        personalDictionaryRow.addView(personalDictionaryTitle,new LinearLayout.LayoutParams(0,dp(48),1f));
        TextView personalDictionaryArrow=label("›",25,Color.rgb(171,181,255),true);
        personalDictionaryArrow.setGravity(android.view.Gravity.CENTER);
        personalDictionaryRow.addView(personalDictionaryArrow,new LinearLayout.LayoutParams(dp(28),dp(48)));
        personalDictionaryCard.addView(personalDictionaryRow,new LinearLayout.LayoutParams(-1,dp(48)));
        personalDictionaryCard.setOnClickListener(v->startActivity(
                new Intent(MainActivity.this,PersonalDictionaryActivity.class)));

        TextView note=label(ui(R.string.pending_validation_note),12,Color.rgb(155,162,178),false);
        note.setPadding(0,dp(18),0,0);root.addView(note);
        setContentView(settingsScroll);
        final int baseLeft=root.getPaddingLeft(),baseTop=root.getPaddingTop(),baseRight=root.getPaddingRight(),baseBottom=root.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(root,(view,insets)->{
            int topInset=insets.getInsets(WindowInsetsCompat.Type.statusBars()).top;
            root.setPadding(baseLeft,baseTop+topInset,baseRight,baseBottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(root);
    }

    private void addLanguageSelector(LinearLayout root, SharedPreferences prefs) {
        LinearLayout selectorCard=card(root);
        LinearLayout choices=new LinearLayout(this);
        choices.setOrientation(LinearLayout.HORIZONTAL);
        choices.setPadding(dp(3),dp(3),dp(3),dp(3));
        choices.setBackground(surface(Color.rgb(35,35,40),dp(13),Color.rgb(65,65,74)));
        String selected=prefs.getString("ui_language","my");
        TextView burmese=label(ui(R.string.language_burmese),14,Color.WHITE,true);
        TextView english=label(ui(R.string.language_english),14,Color.WHITE,true);
        burmese.setGravity(android.view.Gravity.CENTER);
        english.setGravity(android.view.Gravity.CENTER);
        updateLanguageSegment(burmese,"my".equals(selected));
        updateLanguageSegment(english,"en".equals(selected));
        choices.addView(burmese,new LinearLayout.LayoutParams(0,dp(42),1));
        choices.addView(english,new LinearLayout.LayoutParams(0,dp(42),1));
        burmese.setOnClickListener(v->changeUiLanguage("my"));
        english.setOnClickListener(v->changeUiLanguage("en"));
        selectorCard.addView(choices,new LinearLayout.LayoutParams(-1,dp(48)));
    }

    private void updateLanguageSegment(TextView view, boolean selected) {
        view.setTextColor(selected?Color.WHITE:Color.rgb(165,170,183));
        view.setBackground(selected?surface(Color.rgb(73,82,119),dp(10),Color.rgb(121,135,190)):new GradientDrawable());
    }

    private void changeUiLanguage(String language) {
        getSharedPreferences(PREFS,MODE_PRIVATE).edit()
                .putString("ui_language",language)
                .putString("app_ui_lang",language)
                .apply();
        renderSettingsScreen();
    }


    private EditText smartServiceField(String value,String hint,boolean secret){
        EditText field=new EditText(this);field.setSingleLine(true);field.setTextSize(13);
        field.setTextColor(Color.WHITE);field.setHintTextColor(Color.rgb(145,148,158));
        field.setHint(hint);field.setText(value==null?"":value);field.setPadding(dp(12),0,dp(12),0);
        field.setInputType(secret?android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD:
                android.text.InputType.TYPE_CLASS_TEXT);
        field.setBackground(surface(Color.rgb(27,27,31),dp(10),Color.rgb(65,65,72)));
        return field;
    }
    private void buildSmartServicesCard(LinearLayout root,SharedPreferences prefs){
        root.addView(sectionTitle("Smart Quick Panel • Online Services"));
        LinearLayout services=card(root);
        TextView note=label("AI Translate / AI Writing use an OpenAI-compatible API. GIF / Sticker search uses GIPHY. Keys stay on this device and are not included in the APK.",12,Color.rgb(175,185,204),false);
        note.setPadding(0,0,0,dp(8));services.addView(note);
        TextView endpointLabel=label("AI API endpoint",12,Color.rgb(171,181,255),true);
        services.addView(endpointLabel);
        EditText endpoint=smartServiceField(prefs.getString("smart_ai_endpoint","https://api.openai.com/v1/chat/completions"),"https://api.openai.com/v1/chat/completions",false);
        services.addView(endpoint,new LinearLayout.LayoutParams(-1,dp(46)));
        TextView modelLabel=label("AI model",12,Color.rgb(171,181,255),true);
        modelLabel.setPadding(0,dp(7),0,0);services.addView(modelLabel);
        EditText model=smartServiceField(prefs.getString("smart_ai_model","gpt-4o-mini"),"gpt-4o-mini",false);
        services.addView(model,new LinearLayout.LayoutParams(-1,dp(46)));
        TextView aiKeyLabel=label("AI API Key",12,Color.rgb(171,181,255),true);
        aiKeyLabel.setPadding(0,dp(7),0,0);services.addView(aiKeyLabel);
        EditText aiKey=smartServiceField(prefs.getString("smart_ai_api_key",""),"Paste your AI API key",true);
        services.addView(aiKey,new LinearLayout.LayoutParams(-1,dp(46)));
        TextView giphyLabel=label("GIPHY API Key",12,Color.rgb(171,181,255),true);
        giphyLabel.setPadding(0,dp(7),0,0);services.addView(giphyLabel);
        EditText giphyKey=smartServiceField(prefs.getString("giphy_api_key",""),"Paste your GIPHY API key",true);
        services.addView(giphyKey,new LinearLayout.LayoutParams(-1,dp(46)));
        Button save=makeButton("Save Smart Services");
        LinearLayout.LayoutParams saveParams=match();saveParams.topMargin=dp(9);services.addView(save,saveParams);
        save.setOnClickListener(v->{
            prefs.edit().putString("smart_ai_endpoint",endpoint.getText().toString().trim())
                    .putString("smart_ai_model",model.getText().toString().trim())
                    .putString("smart_ai_api_key",aiKey.getText().toString().trim())
                    .putString("giphy_api_key",giphyKey.getText().toString().trim()).apply();
            Toast.makeText(this,"Smart Services settings saved",Toast.LENGTH_SHORT).show();
        });
    }

    private void buildPremiumCard(SharedPreferences prefs){
        TextView heading=label(ui(R.string.premium_title),18,Color.WHITE,true);premiumCard.addView(heading);
        TextView sub=label(ui(R.string.premium_subtitle),12,Color.rgb(171,181,255),false);
        sub.setPadding(0,dp(3),0,dp(12));premiumCard.addView(sub);
        premiumStatus=label("",13,Color.rgb(170,225,195),true);
        boolean unlocked=prefs.getBoolean("isPremiumUnlocked",false);
        if(unlocked){
            premiumStatus.setText(ui(R.string.premium_active));
            premiumCard.addView(premiumStatus);
            return;
        }
        unlockCodeInput=new EditText(this);unlockCodeInput.setSingleLine(true);
        unlockCodeInput.setTextSize(14);unlockCodeInput.setTextColor(Color.WHITE);
        unlockCodeInput.setHintTextColor(Color.rgb(145,148,158));
        unlockCodeInput.setHint(ui(R.string.premium_code_hint));
        unlockCodeInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        unlockCodeInput.setPadding(dp(13),0,dp(13),0);
        GradientDrawable field=surface(Color.rgb(27,27,31),dp(11),Color.rgb(65,65,72));
        unlockCodeInput.setBackground(field);
        premiumCard.addView(unlockCodeInput,new LinearLayout.LayoutParams(-1,dp(48)));
        premiumCard.addView(premiumStatus);
        premiumStatus.setTextColor(Color.rgb(255,135,145));
        premiumStatus.setPadding(dp(2),dp(6),0,dp(1));
        Button activate=makeButton(ui(R.string.premium_activate));
        LinearLayout.LayoutParams bp=match();bp.topMargin=dp(8);premiumCard.addView(activate,bp);
        activate.setOnClickListener(v->{
            String entered=unlockCodeInput.getText()==null?"":unlockCodeInput.getText().toString().trim();
            if(!PREMIUM_CODE.equals(entered)){
                premiumStatus.setText(ui(R.string.premium_invalid_code));return;
            }
            prefs.edit().putBoolean("isPremiumUnlocked",true)
                    .putString("keyboard_theme","liquid_glass").apply();
            unlockCodeInput.setVisibility(View.GONE);activate.setVisibility(View.GONE);
            premiumStatus.setTextColor(Color.rgb(170,235,205));
            premiumStatus.setText(ui(R.string.premium_active));
            premiumCard.setBackground(surface(Color.rgb(24,31,42),dp(16),Color.rgb(92,145,190)));
            premiumCard.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM);
            Toast.makeText(this,ui(R.string.premium_success),Toast.LENGTH_LONG).show();
            recreate();
        });
    }

    private boolean isKeyboardEnabled(){
        InputMethodManager imm=(InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);
        if(imm==null)return false;
        for(android.view.inputmethod.InputMethodInfo info:imm.getEnabledInputMethodList())
            if(getPackageName().equals(info.getPackageName()))return true;
        return false;
    }

    private boolean isKeyboardSelected(){
        String current=Settings.Secure.getString(getContentResolver(),Settings.Secure.DEFAULT_INPUT_METHOD);
        return current!=null&&current.startsWith(getPackageName()+"/");
    }


    private void updateSetupButtonStates(){
        int density=Math.round(getResources().getDisplayMetrics().density);
        SetupStatusBadge.apply(enableKeyboardButton,isKeyboardEnabled(),density);
        SetupStatusBadge.apply(selectKeyboardButton,isKeyboardSelected(),density);
        updateKeyboardSetupStatus();
    }

    private boolean isEnglishUi(){
        return "en".equals(getSharedPreferences(PREFS,MODE_PRIVATE).getString("ui_language","my"));
    }

    private void refreshSmsOtpPermissionButton(){
        if(smsOtpPermissionButton==null)return;
        boolean granted=android.os.Build.VERSION.SDK_INT<23
                ||(checkSelfPermission(Manifest.permission.RECEIVE_SMS)==PackageManager.PERMISSION_GRANTED
                &&checkSelfPermission(Manifest.permission.READ_SMS)==PackageManager.PERMISSION_GRANTED);
        String text;
        if(isEnglishUi()){
            text=granted?"✓ SMS OTP Permission (Granted)":"Grant SMS OTP Permission";
        }else{
            text=granted?"✓ မက်ဆေ့ချ် အတည်ပြုကုဒ် ဖတ်ရှုခွင့် (ခွင့်ပြုပြီး)":"မက်ဆေ့ချ် အတည်ပြုကုဒ် ဖတ်ရှုခွင့် ဖွင့်ရန်";
        }
        smsOtpPermissionButton.setText(text);
        smsOtpPermissionButton.setTextColor(granted?Color.rgb(34,197,94):Color.WHITE);
        smsOtpPermissionButton.setBackground(surface(Color.rgb(28,38,32),dp(13),granted?Color.rgb(34,197,94):Color.rgb(83,91,125)));
    }

    private boolean hasOtpNotificationAccess(){
        String enabled=Settings.Secure.getString(getContentResolver(),"enabled_notification_listeners");
        String component=new android.content.ComponentName(this,MayMiNotificationOtpService.class).flattenToString();
        return enabled!=null&&enabled.contains(component);
    }

    private void openNotificationAccessSettings(){
        try{startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));}
        catch(Exception ignored){Toast.makeText(this,isEnglishUi()?"Unable to open Notification Access settings":"အသိပေးချက် ဖတ်ရှုခွင့် ဆက်တင်ကို ဖွင့်မရပါ",Toast.LENGTH_SHORT).show();}
    }

    private void refreshNotificationAccessButton(){
        if(notificationAccessSwitch==null||notificationAccessLabel==null)return;
        boolean enabled=hasOtpNotificationAccess();
        notificationAccessLabel.setText(isEnglishUi()
                ?(enabled?"✓ OTP Notification Access":"Enable OTP Notification Access")
                :(enabled?"✓ အသိပေးချက် အတည်ပြုကုဒ် ဖတ်ရှုခွင့်":"အသိပေးချက် အတည်ပြုကုဒ် ဖတ်ရှုခွင့် ဖွင့်ရန်"));
        notificationAccessLabel.setTextColor(enabled?Color.rgb(34,197,94):Color.WHITE);
        notificationAccessSwitch.setOnCheckedChangeListener(null);
        notificationAccessSwitch.setChecked(enabled);
        notificationAccessSwitch.setOnCheckedChangeListener((button,checked)->openNotificationAccessSettings());
    }

    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] grantResults){
        super.onRequestPermissionsResult(requestCode,permissions,grantResults);
        if(requestCode==SMS_PERMISSION_REQUEST){
            refreshSmsOtpPermissionButton();
            boolean all=android.os.Build.VERSION.SDK_INT<23
                    ||(checkSelfPermission(Manifest.permission.RECEIVE_SMS)==PackageManager.PERMISSION_GRANTED
                    &&checkSelfPermission(Manifest.permission.READ_SMS)==PackageManager.PERMISSION_GRANTED);
            Toast.makeText(this,isEnglishUi()
                    ?(all?"SMS OTP can now be read automatically":"Both SMS permissions are required for OTP reading")
                    :(all?"မက်ဆေ့ချ် အတည်ပြုကုဒ်ကို အလိုအလျောက် ဖတ်နိုင်ပါပြီ":"အတည်ပြုကုဒ်ဖတ်ရန် မက်ဆေ့ချ်ခွင့်ပြုချက် ၂ ခုလုံး လိုအပ်ပါတယ်"),Toast.LENGTH_LONG).show();
        }
    }

    private void updateKeyboardSetupStatus(){
        boolean enabled=isKeyboardEnabled(),selected=isKeyboardSelected();
        if(keyboardEnabledStatus!=null){
            keyboardEnabledStatus.setText((enabled?"● ":"○ ")+ui(enabled?R.string.status_enabled:R.string.status_not_enabled));
            keyboardEnabledStatus.setTextColor(enabled?Color.rgb(34,197,94):Color.rgb(148,163,184));
            keyboardEnabledStatus.setShadowLayer(enabled?dp(5):0,0,0,enabled?0xAA22C55E:Color.TRANSPARENT);
        }
        if(keyboardSelectedStatus!=null){
            keyboardSelectedStatus.setText((selected?"● ":"○ ")+ui(selected?R.string.status_selected:R.string.status_not_selected));
            keyboardSelectedStatus.setTextColor(selected?Color.rgb(34,197,94):Color.rgb(148,163,184));
            keyboardSelectedStatus.setShadowLayer(selected?dp(5):0,0,0,selected?0xAA22C55E:Color.TRANSPARENT);
        }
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

    @Override public void onWindowFocusChanged(boolean hasFocus){
        super.onWindowFocusChanged(hasFocus);
        if(hasFocus)updateSetupButtonStates();
    }

    @Override protected void onResume(){
        super.onResume();
        updateSetupButtonStates();
        refreshSmsOtpPermissionButton();
        refreshNotificationAccessButton();
    }

    private void addSwitch(LinearLayout root,SharedPreferences prefs,String icon,String title,String burmese,String key,boolean defaultValue){
        LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView badge=label(icon,17,Color.rgb(171,181,255),true);
        badge.setGravity(android.view.Gravity.CENTER);
        GradientDrawable badgeBg=surface(Color.rgb(43,43,51),dp(8),Color.rgb(65,65,76));
        badge.setBackground(badgeBg);
        LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(dp(28),dp(28));ip.rightMargin=dp(11);row.addView(badge,ip);
        TextView text=label(title,14,Color.WHITE,false);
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
        GradientDrawable d=liquidSettingsTheme
                ?new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0xCC71839F,0xAA34445F})
                :new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{Color.rgb(56,62,91),Color.rgb(43,47,67)});
        d.setCornerRadius(dp(13));
        d.setStroke(dp(1),liquidSettingsTheme?0xBBDCEBFF:Color.rgb(83,91,125));
        b.setBackground(d);b.setElevation(dp(liquidSettingsTheme?4:1));return b;
    }


}
