package com.maymi.keyboard;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.content.ComponentName;
import android.view.accessibility.AccessibilityManager;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.Switch;

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import org.json.JSONObject;
import org.json.JSONArray;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

public class TranslatorActivity extends Activity {
    private static final int PICK_SCREENSHOT = 8412;
    private final Handler main = new Handler(Looper.getMainLooper());
    private EditText input;
    private TextView output;
    private TextView status;
    private LinearLayout screenSentences;
    private Button direction;
    private boolean myanmarToEnglish = true;
    private boolean busy = false;
    private boolean pendingQuickReplyInsert = false;
    private boolean gameScanMode = false;
    private Button overlayStepButton;
    private Button accessibilityStepButton;
    private OfflineDictionaryDb translationDb;
    private static final OkHttpClient HTTP = new OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS).readTimeout(12, TimeUnit.SECONDS)
            .callTimeout(15, TimeUnit.SECONDS).build();

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        translationDb = new OfflineDictionaryDb(this);
        buildUi();
        handleIncomingIntent(getIntent());
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIncomingIntent(intent);
    }

    @Override protected void onResume(){
        super.onResume();
        updateTranslatorSetupButtons();
        if(GameTranslatorSetup.isEnabled(this)
                && GameTranslatorSetup.hasOverlayPermission(this)
                && GameTranslatorSetup.isAccessibilityEnabled(this)){
            ScreenTextAccessibilityService.startGameOverlay();
        }
    }

    private boolean isScreenAccessibilityEnabled() {
        AccessibilityManager manager=(AccessibilityManager)getSystemService(ACCESSIBILITY_SERVICE);
        if(manager==null)return false;
        String expected=new ComponentName(this,ScreenTextAccessibilityService.class).flattenToString();
        for(AccessibilityServiceInfo info:manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK))
            if(expected.equalsIgnoreCase(info.getId()))return true;
        return false;
    }

    private void updateTranslatorSetupButtons() {
        int density=Math.round(getResources().getDisplayMetrics().density);
        SetupStatusBadge.apply(overlayStepButton,android.os.Build.VERSION.SDK_INT<23||Settings.canDrawOverlays(this),density);
        SetupStatusBadge.apply(accessibilityStepButton,isScreenAccessibilityEnabled(),density);
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.rgb(22,25,32));
        scroll.setFitsSystemWindows(true);
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            scroll.setOnApplyWindowInsetsListener((view, insets) -> {
                view.setPadding(0, insets.getSystemWindowInsetTop(), 0, 0);
                return insets;
            });
        }
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16),dp(18),dp(16),dp(20));
        scroll.addView(root);
        if (android.os.Build.VERSION.SDK_INT >= 20) scroll.requestApplyInsets();

        TextView title = new TextView(this);
        title.setText("MayMi  •  ဘာသာပြန်");
        title.setTextColor(Color.rgb(171,181,255));
        title.setTextSize(22);
        title.setTypeface(null,Typeface.BOLD);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("မြန်မာ ↔ English   |   Online + အခြေခံ Offline");
        subtitle.setTextColor(Color.rgb(198,205,218));
        subtitle.setTextSize(13);
        subtitle.setPadding(0,dp(5),0,dp(14));
        root.addView(subtitle);

        direction = button("မြန်မာ → English");
        direction.setOnClickListener(v -> {
            myanmarToEnglish = !myanmarToEnglish;
            direction.setText(myanmarToEnglish ? "မြန်မာ → English" : "English → မြန်မာ");
            status.setText("ဘာသာပြန်မည့် ဦးတည်ချက် ပြောင်းပြီးပါပြီ။");
        });
        root.addView(direction, matchWrap());

        input = new EditText(this);
        input.setTextColor(Color.WHITE);
        input.setHintTextColor(Color.rgb(145,153,169));
        input.setHint("ဘာသာပြန်ချင်တဲ့စာကို ဒီမှာရေးပါ…");
        input.setTextSize(16);
        input.setGravity(Gravity.TOP|Gravity.START);
        input.setMinLines(4);
        input.setPadding(dp(12),dp(12),dp(12),dp(12));
        input.setBackground(round(Color.rgb(43,48,59)));
        LinearLayout.LayoutParams editParams = matchWrap();
        editParams.topMargin = dp(12);
        root.addView(input,editParams);

        LinearLayout editActions=new LinearLayout(this);
        editActions.setGravity(Gravity.CENTER);
        Button clear=button("Clear");
        clear.setOnClickListener(v->{input.setText("");output.setText("");});
        editActions.addView(clear,new LinearLayout.LayoutParams(0,dp(42),1));
        Button paste=button("Paste");
        paste.setOnClickListener(v->{
            ClipboardManager manager=(ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
            if(manager!=null&&manager.hasPrimaryClip()&&manager.getPrimaryClip()!=null&&manager.getPrimaryClip().getItemCount()>0){
                CharSequence clip=manager.getPrimaryClip().getItemAt(0).coerceToText(this);
                if(clip!=null)input.setText(clip);
            }
        });
        LinearLayout.LayoutParams pasteParams=new LinearLayout.LayoutParams(0,dp(42),1);
        pasteParams.leftMargin=dp(8);editActions.addView(paste,pasteParams);
        LinearLayout.LayoutParams editActionsParams=matchWrap();editActionsParams.topMargin=dp(8);
        root.addView(editActions,editActionsParams);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER);
        Button translate = actionButton("ဘာသာပြန်");
        translate.setOnClickListener(v -> translateText());
        actions.addView(translate,new LinearLayout.LayoutParams(0,dp(52),1));
        Button screenshot = actionButton("Screenshot ဖတ်ရန်");
        screenshot.setOnClickListener(v -> chooseScreenshot());
        LinearLayout.LayoutParams screenshotParams = new LinearLayout.LayoutParams(0,dp(52),1.25f);
        screenshotParams.leftMargin = dp(8);
        actions.addView(screenshot,screenshotParams);
        Button scanGame=actionButton("Start Screen Translator");
        scanGame.setOnClickListener(v->scanScreenTranslator());
        LinearLayout.LayoutParams scanParams=new LinearLayout.LayoutParams(0,dp(52),1.15f);
        scanParams.leftMargin=dp(8);actions.addView(scanGame,scanParams);
        Button readScreen=actionButton("Read Screen Text");
        readScreen.setOnClickListener(v->readScreenText());
        LinearLayout.LayoutParams readerParams=new LinearLayout.LayoutParams(0,dp(48),1.15f);
        readerParams.leftMargin=dp(8);actions.addView(readScreen,readerParams);
        LinearLayout.LayoutParams actionsParams = matchWrap();
        actionsParams.topMargin = dp(10);
        root.addView(actions,actionsParams);

        TextView gameTranslatorTitle=new TextView(this);
        gameTranslatorTitle.setText("Floating Screen Translator");
        gameTranslatorTitle.setTextColor(Color.rgb(171,181,255));
        gameTranslatorTitle.setTextSize(15);
        gameTranslatorTitle.setTypeface(null,Typeface.BOLD);
        LinearLayout.LayoutParams gameTitleParams=matchWrap();gameTitleParams.topMargin=dp(18);
        root.addView(gameTranslatorTitle,gameTitleParams);

        TextView gameTranslatorNote=new TextView(this);
        gameTranslatorNote.setText("文 ခလုတ်ကို Facebook၊ Messenger၊ TikTok၊ Telegram၊ Chrome၊ PDF နဲ့ ဂိမ်းတွေထဲက စာသားပေါ် ဆွဲချပြီး App မပြောင်းဘဲ ဘာသာပြန်နိုင်ပါတယ်။ တစ်ချက်နှိပ်ရင် မြင်နေရတဲ့ မျက်နှာပြင်စာသားကို ဘာသာပြန်ပေးပါမယ်။");
        gameTranslatorNote.setTextColor(Color.rgb(190,198,214));
        gameTranslatorNote.setTextSize(12);
        gameTranslatorNote.setPadding(0,dp(5),0,dp(6));
        root.addView(gameTranslatorNote,matchWrap());

        LinearLayout gameToggleRow=new LinearLayout(this);
        gameToggleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView gameToggleLabel=new TextView(this);
        gameToggleLabel.setText("Floating Screen Translator ဖွင့်ရန်");
        gameToggleLabel.setTextColor(Color.WHITE);
        gameToggleLabel.setTextSize(14);
        gameToggleRow.addView(gameToggleLabel,new LinearLayout.LayoutParams(0,dp(52),1));
        Switch gameToggle=new Switch(this);
        gameToggle.setChecked(GameTranslatorSetup.isEnabled(this));
        gameToggle.setOnCheckedChangeListener((button,checked)->{
            GameTranslatorSetup.setEnabled(this,checked);
            if(!checked)return;
            if(!GameTranslatorSetup.hasOverlayPermission(this)){
                Toast.makeText(this,"အဆင့် ၁ — Floating Overlay ခွင့်ပြုချက်ကို ဖွင့်ပါ။",Toast.LENGTH_LONG).show();
                GameTranslatorSetup.requestOverlayPermission(this);
            }else if(!GameTranslatorSetup.isAccessibilityEnabled(this)){
                Toast.makeText(this,"အဆင့် ၂ — MayMi Screen Text Reader ကို ဖွင့်ပါ။",Toast.LENGTH_LONG).show();
                GameTranslatorSetup.openAccessibilitySettings(this);
            }else if(!ScreenTextAccessibilityService.startGameOverlay()){
                Toast.makeText(this,"Bubble မစတင်နိုင်သေးပါ။ ခွင့်ပြုချက်များကို ပြန်စစ်ပါ။",Toast.LENGTH_LONG).show();
            }
        });
        gameToggleRow.addView(gameToggle);
        LinearLayout.LayoutParams gameToggleParams=matchWrap();gameToggleParams.topMargin=dp(3);
        root.addView(gameToggleRow,gameToggleParams);

        overlayStepButton=button("၁။ Overlay ခွင့်ပြုချက် ဖွင့်ရန်");
        Button overlayStep=overlayStepButton;
        overlayStep.setOnClickListener(v->GameTranslatorSetup.requestOverlayPermission(this));
        LinearLayout.LayoutParams overlayStepParams=matchWrap();overlayStepParams.topMargin=dp(4);
        root.addView(overlayStep,overlayStepParams);
        accessibilityStepButton=button("၂။ Accessibility Settings ဖွင့်ရန်");
        Button accessibilityStep=accessibilityStepButton;
        accessibilityStep.setOnClickListener(v->GameTranslatorSetup.openAccessibilitySettings(this));
        LinearLayout.LayoutParams accessibilityStepParams=matchWrap();accessibilityStepParams.topMargin=dp(4);
        root.addView(accessibilityStep,accessibilityStepParams);

        TextView restrictedTip=new TextView(this);
        restrictedTip.setText("APK ကို ကိုယ်တိုင်ထည့်သွင်းထားလို့ Accessibility ခလုတ် မီးခိုးရောင်ဖြစ်နေရင် App Info ထဲက “Allow restricted settings” ကို အရင်နှိပ်ပြီး Accessibility Settings ကို ပြန်ဝင်ပါ။");
        restrictedTip.setTextColor(Color.rgb(155,162,178));
        restrictedTip.setTextSize(12);
        restrictedTip.setPadding(0,dp(6),0,dp(4));
        root.addView(restrictedTip,matchWrap());

        TextView offlineInfo = new TextView(this);
        offlineInfo.setText("Offline: SQLite Dictionary + Phrasebook (<10MB)  •  Online: Google Translate REST + Local Cache");
        offlineInfo.setTextColor(Color.rgb(171,181,255));
        offlineInfo.setTextSize(12);
        offlineInfo.setPadding(0,dp(10),0,dp(4));
        root.addView(offlineInfo);

        status = new TextView(this);
        status.setText("Gallery မှ Screenshot ရွေးနိုင်သလို အခြား App မှ ပုံအဖြစ် Share လုပ်နိုင်ပါတယ်။");
        status.setTextColor(Color.rgb(171,181,255));
        status.setTextSize(12);
        status.setPadding(0,dp(10),0,dp(8));
        root.addView(status);

        screenSentences=new LinearLayout(this);
        screenSentences.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams sentenceParams=matchWrap();sentenceParams.topMargin=dp(4);
        root.addView(screenSentences,sentenceParams);

        TextView resultLabel = new TextView(this);
        resultLabel.setText("ဘာသာပြန်ရလဒ်");
        resultLabel.setTextColor(Color.rgb(198,205,218));
        resultLabel.setTextSize(14);
        root.addView(resultLabel);

        output = new TextView(this);
        output.setText("ရလဒ် ဒီနေရာမှာ ပေါ်ပါမယ်။");
        output.setTextColor(Color.WHITE);
        output.setTextSize(17);
        output.setLineSpacing(dp(3),1f);
        output.setPadding(dp(12),dp(14),dp(12),dp(14));
        output.setMinHeight(dp(100));
        output.setBackground(round(Color.rgb(43,48,59)));
        LinearLayout.LayoutParams outputParams = matchWrap();
        outputParams.topMargin = dp(6);
        root.addView(output,outputParams);

        TextView replyLabel=new TextView(this);
        replyLabel.setText("Quick Reply  •  မြန်မာ → English");
        replyLabel.setTextColor(Color.rgb(171,181,255));replyLabel.setTextSize(14);
        LinearLayout.LayoutParams replyLabelParams=matchWrap();replyLabelParams.topMargin=dp(14);
        root.addView(replyLabel,replyLabelParams);
        EditText quickReply=new EditText(this);
        quickReply.setTextColor(Color.WHITE);quickReply.setHintTextColor(Color.rgb(145,153,169));
        quickReply.setHint("မြန်မာလို ပြန်စာရေးပါ…");quickReply.setMinLines(2);
        quickReply.setGravity(Gravity.TOP|Gravity.START);quickReply.setPadding(dp(12),dp(10),dp(12),dp(10));
        quickReply.setBackground(round(Color.rgb(43,48,59)));
        LinearLayout.LayoutParams quickReplyParams=matchWrap();quickReplyParams.topMargin=dp(6);
        root.addView(quickReply,quickReplyParams);
        Button translateReply=button("Reply ကို English ပြန်ပြီး Insert လုပ်ရန်");
        translateReply.setOnClickListener(v->{
            String reply=quickReply.getText().toString().trim();
            if(reply.isEmpty()){status.setText("ပြန်စာကို မြန်မာလို အရင်ရေးပါ။");return;}
            pendingQuickReplyInsert=!gameScanMode;
            input.setText(reply);myanmarToEnglish=true;
            if(direction!=null)direction.setText("မြန်မာ → English");
            translateText();
        });
        LinearLayout.LayoutParams translateReplyParams=matchWrap();translateReplyParams.topMargin=dp(6);
        root.addView(translateReply,translateReplyParams);

        Button copy = button("ရလဒ်ကို ကူးယူရန်");
        copy.setOnClickListener(v -> {
            String value = output.getText().toString();
            if (value.isEmpty() || value.equals("ရလဒ် ဒီနေရာမှာ ပေါ်ပါမယ်။")) return;
            ClipboardManager manager = (ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
            manager.setPrimaryClip(ClipData.newPlainText("MayMi translation",value));
            Toast.makeText(this,"ကူးယူပြီးပါပြီ။",Toast.LENGTH_SHORT).show();
        });
        LinearLayout.LayoutParams copyParams = matchWrap();
        copyParams.topMargin = dp(10);
        root.addView(copy,copyParams);

        Button insert=button("Insert into current app");
        insert.setOnClickListener(v->{
            String value=output.getText().toString();
            if(value.isEmpty()||value.equals("ရလဒ် ဒီနေရာမှာ ပေါ်ပါမယ်။"))return;
            if(gameScanMode){
                ScreenTextAccessibilityService.stopGameOverlay();
                finish();
                new Handler(Looper.getMainLooper()).postDelayed(()->{
                    boolean inserted=MayMiImeService.insertTextIntoCurrentEditor(value);
                    if(!inserted){
                        ClipboardManager manager=(ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
                        if(manager!=null)manager.setPrimaryClip(ClipData.newPlainText("MayMi screen translation",value));
                        Toast.makeText(getApplicationContext(),"Paste လုပ်နိုင်အောင် စာသားကို Clipboard ထဲ သိမ်းထားပါတယ်။",Toast.LENGTH_LONG).show();
                    }else Toast.makeText(getApplicationContext(),"စာသား ထည့်ပြီးပါပြီ။",Toast.LENGTH_LONG).show();
                },900);
            }else{
                boolean inserted=MayMiImeService.insertTextIntoCurrentEditor(value);
                Toast.makeText(this,inserted?"စာသား ထည့်ပြီးပါပြီ။":"လက်ရှိစာရိုက်နေတဲ့နေရာ မရရှိသေးပါ။ ကီးဘုတ်ကို ပြန်ဖွင့်ပြီး ထပ်စမ်းပါ။",Toast.LENGTH_LONG).show();
            }
        });
        LinearLayout.LayoutParams insertParams=matchWrap();insertParams.topMargin=dp(8);
        root.addView(insert,insertParams);

        TextView privacy = new TextView(this);
        privacy.setText("လက်ရှိစနစ်သည် SQLite Offline Dictionary/Phrasebook နှင့် Online Google Translate REST ကို အသုံးပြုပါသည်။ Online ဘာသာပြန်ရလဒ်များကို ဖုန်းအတွင်း SQLite Cache ထဲ သိမ်းပြီး နောက်တစ်ကြိမ် အင်တာနက်မရှိလည်း ပြန်သုံးနိုင်ပါသည်။ Online အသုံးပြုသည့်အခါ ထည့်သွင်းထားသောစာသားကို Google Translate endpoint သို့ ပို့ပါမည်။ Screen Reader ကို ဖွင့်ပါက မြင်ရသော အခြားအက်ပ်စာသားများကို MayMi ထဲတွင် ပြသပါမည်။");
        privacy.setTextColor(Color.rgb(150,158,174));
        privacy.setTextSize(11);
        privacy.setPadding(0,dp(14),0,0);
        root.addView(privacy);
        setContentView(scroll);
    }

    private void scanScreenTranslator(){
        if(android.os.Build.VERSION.SDK_INT<30){status.setText("မျက်နှာပြင် Screenshot OCR အတွက် Android 11 နှင့်အထက် လိုအပ်ပါတယ်။");return;}
        if(!ScreenTextAccessibilityService.isEnabled(this)){
            status.setText("မျက်နှာပြင်စာသား ဖတ်ရန် MayMi Screen Reader Accessibility ကို ဖွင့်ပေးပါ။");
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));return;
        }
        if(!ScreenTextAccessibilityService.startGameOverlay()){
            status.setText("Screen Translator ကို စတင်မရပါ။ Accessibility Service ကို ပြန်ဖွင့်ပါ။");return;
        }
        Toast.makeText(this,"မည်သည့် App မဆို 文 ခလုတ်ကို ဆွဲချ သို့မဟုတ် တစ်ချက်နှိပ်ပြီး စာသားကို ဘာသာပြန်နိုင်ပါပြီ။",Toast.LENGTH_LONG).show();
        finish();
    }

    private void runGameOcr(android.graphics.Bitmap bitmap){
        if(bitmap==null){status.setText("Screenshot မရရှိပါ။");return;}
        status.setText("ML Kit က မျက်နှာပြင်စာသားကို ဖတ်နေပါတယ်…");
        TextRecognizer recognizer=TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        recognizer.process(InputImage.fromBitmap(bitmap,0)).addOnSuccessListener(result->{
            StringBuilder lines=new StringBuilder();
            for(com.google.mlkit.vision.text.Text.TextBlock block:result.getTextBlocks()){
                for(com.google.mlkit.vision.text.Text.Line line:block.getLines()){
                    String value=line.getText().trim();
                    if(value.matches("(?s).*\\p{IsLatin}.*") && value.length()>1){
                        if(lines.length()>0)lines.append('\n');lines.append(value);
                    }
                }
            }
            if(lines.length()==0){status.setText("ဒီမျက်နှာပြင်မှာ OCR ဖတ်လို့ရတဲ့ စာသား မတွေ့ပါ။");return;}
            String captured=lines.toString();input.setText(captured);setDirectionForText(captured);
            status.setText("မျက်နှာပြင်စာသား "+result.getTextBlocks().size()+" block ဖတ်ပြီး ဘာသာပြန်နေပါတယ်…");
            translateText();
        }).addOnFailureListener(error->status.setText("ML Kit OCR မအောင်မြင်ပါ။")).addOnCompleteListener(task->{recognizer.close();bitmap.recycle();});
    }

    private void readScreenText(){
        if(!ScreenTextAccessibilityService.isEnabled(this)){
            status.setText("Screen Text ဖတ်ရန် Android Accessibility ခွင့်ပြုချက်ကို ဖွင့်ပေးပါ။");
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            return;
        }
        String captured=getSharedPreferences("maymi_screen_reader",MODE_PRIVATE)
                .getString("last_screen_text","");
        if(captured.trim().isEmpty()){
            status.setText("ဖတ်လို့ရတဲ့စာ မတွေ့သေးပါ။ မူရင်းအက်ပ်ကို ပြန်ဖွင့်ပြီး စာသားပေါ်မှာ ခဏရွှေ့ကြည့်ပါ။");
            return;
        }
        screenSentences.removeAllViews();
        String[] lines=captured.split("\\R+");
        int shown=0;
        for(String line:lines){
            String sentence=line.trim();
            if(sentence.isEmpty()||shown>=40)continue;
            TextView item=new TextView(this);
            item.setText(sentence);item.setTextColor(Color.WHITE);item.setTextSize(14);
            item.setPadding(dp(10),dp(9),dp(10),dp(9));
            item.setBackground(round(Color.rgb(43,48,59)));
            LinearLayout.LayoutParams lp=matchWrap();lp.topMargin=dp(4);
            screenSentences.addView(item,lp);
            item.setOnClickListener(v->{input.setText(sentence);setDirectionForText(sentence);status.setText("ရွေးထားတဲ့စာကြောင်းကို ဘာသာပြန်နေပါတယ်…");translateText();});
            shown++;
        }
        status.setText("မျက်နှာပြင်စာသား "+shown+" ကြောင်း ရရှိပါပြီ။ ဘာသာပြန်လိုတဲ့ စာကြောင်းကို ရွေးပါ။");
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(-1,-2);
    }

    private android.graphics.drawable.GradientDrawable round(int color) {
        android.graphics.drawable.GradientDrawable shape = new android.graphics.drawable.GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(10));
        shape.setStroke(dp(1),Color.rgb(82,91,108));
        return shape;
    }

    private Button button(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(13);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setBackground(round(Color.rgb(57,65,79)));
        return b;
    }

    private Button actionButton(String label) {
        Button b=button(label);
        b.setMinHeight(dp(52));
        b.setPadding(dp(6),dp(6),dp(6),dp(6));
        b.setMaxLines(2);
        b.setGravity(Gravity.CENTER);
        b.setIncludeFontPadding(false);
        androidx.core.widget.TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(
                b,9,12,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        return b;
    }

    private void chooseScreenshot() {
        Intent pick = new Intent(Intent.ACTION_GET_CONTENT);
        pick.setType("image/*");
        pick.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(Intent.createChooser(pick,"Screenshot ရွေးပါ"),PICK_SCREENSHOT);
    }

    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data) {
        super.onActivityResult(requestCode,resultCode,data);
        if(requestCode == PICK_SCREENSHOT && resultCode == RESULT_OK && data != null && data.getData() != null) {
            readScreenshot(data.getData());
        }
    }

    private void handleIncomingIntent(Intent intent) {
        if(intent == null) return;
        String sourceText=intent.getStringExtra("source_text");
        gameScanMode=intent.getBooleanExtra("game_scan",false);
        if(sourceText!=null&&!sourceText.trim().isEmpty()){
            input.setText(sourceText);setDirectionForText(sourceText);
            status.setText("မျက်နှာပြင်စာသား ရရှိပါပြီ။ ဘာသာပြန်နေပါတယ်…");
            main.post(this::translateText);
        }
        String action = intent.getAction();
        if(Intent.ACTION_PROCESS_TEXT.equals(action)) {
            CharSequence selected = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT);
            if(selected != null) { input.setText(selected); setDirectionForText(selected.toString()); }
        } else if(Intent.ACTION_SEND.equals(action) && intent.getType() != null && intent.getType().startsWith("image/")) {
            Uri uri = intent.getParcelableExtra(Intent.EXTRA_STREAM);
            if(uri != null) readScreenshot(uri);
        }
    }

    private void readScreenshot(Uri uri) {
        status.setText("ပုံထဲက စာသားကို ဖတ်နေပါတယ်…");
        try {
            InputImage image = InputImage.fromFilePath(this,uri);
            TextRecognizer recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
            recognizer.process(image)
                    .addOnSuccessListener(result -> {
                        StringBuilder text = new StringBuilder();
                        for(com.google.mlkit.vision.text.Text.TextBlock block : result.getTextBlocks()) {
                            if(text.length() > 0) text.append('\n');
                            text.append(block.getText());
                        }
                        if(text.length() == 0) {
                            status.setText("ပုံထဲမှာ ဖတ်လို့ရတဲ့စာ မတွေ့ပါ။ ပိုကြည်လင်တဲ့ Screenshot စမ်းပါ။");
                        } else {
                            input.setText(text.toString());
                            setDirectionForText(text.toString());
                            status.setText("စာသား ဖတ်ပြီးပါပြီ။ ဘာသာပြန်နိုင်ပါပြီ။");
                        }
                    })
                    .addOnFailureListener(error -> status.setText("ပုံဖတ်မရပါ။ နောက်တစ်ပုံ စမ်းကြည့်ပါ။"))
                    .addOnCompleteListener(task -> recognizer.close());
        } catch(Exception error) {
            status.setText("ဒီပုံကို ဖွင့်မရပါ။");
        }
    }

    private void setDirectionForText(String text) {
        if(text==null)return;
        int myanmar=0,latin=0;
        for(int i=0;i<text.length();){
            int cp=text.codePointAt(i);
            i+=Character.charCount(cp);
            if((cp>=0x1000&&cp<=0x109F)||(cp>=0xAA60&&cp<=0xAA7F))myanmar++;
            else if((cp>='A'&&cp<='Z')||(cp>='a'&&cp<='z'))latin++;
        }
        if(myanmar==0&&latin==0)return;
        myanmarToEnglish=myanmar>=latin;
        if(direction!=null)direction.setText(myanmarToEnglish?"မြန်မာ → English":"English → မြန်မာ");
    }

    private void translateText() {
        if(busy) return;
        String source = input.getText().toString().trim();
        if(source.isEmpty()) {
            status.setText("ဘာသာပြန်မယ့်စာကို အရင်ထည့်ပါ။");
            return;
        }
        if(source.length() > 450) {
            status.setText("တစ်ကြိမ်လျှင် စာလုံး ၄၅၀ အထိသာ ပို့နိုင်ပါတယ်။");
            return;
        }
        final String from = myanmarToEnglish ? "my" : "en";
        final String to = myanmarToEnglish ? "en" : "my";
        String cached = translationDb.getCachedTranslation(source, from, to);
        if(cached != null && !cached.trim().isEmpty()) {
            output.setText(cached);
            status.setText("SQLite Cache မှ ချက်ချင်းပြန်ပြထားပါတယ်။ Offline အသုံးပြုနိုင်ပါတယ်။");
            insertPendingReply(cached);
            return;
        }
        String offline = offlineDictionaryTranslation(source,myanmarToEnglish);
        if(offline!=null&&!offline.trim().isEmpty()){
            output.setText(offline);
            status.setText("စက်တွင်း SQLite Dictionary မှ ပြန်ဆိုထားပါတယ်။ အင်တာနက်မလိုပါ။");
            insertPendingReply(offline);
            return;
        }
        busy = true;
        status.setText("Dictionary မှာ မတွေ့ပါ။ Online ဘာသာပြန်နေပါတယ်…");
        new Thread(() -> {
            String translated = requestOnlineTranslation(source,from,to);
            if(translated != null && !translated.trim().isEmpty()) {
                try { translationDb.putCachedTranslation(source, from, to, translated); } catch(Exception ignored) {}
            }
            final String result = translated == null || translated.trim().isEmpty() ? offline : translated;
            main.post(() -> {
                busy = false;
                if(result == null || result.trim().isEmpty()) {
                    output.setText("ဒီစာအတွက် Offline စကားစု မရှိသေးပါ။ အင်တာနက်ချိတ်ဆက်ပြီး ထပ်စမ်းပါ။");
                    status.setText("Online ဝန်ဆောင်မှု မရနိုင်ပါ။");
                    pendingQuickReplyInsert=false;
                } else {
                    output.setText(result);
                    status.setText(translated == null ? "Offline အခြေခံစကားစုမှ ပြန်ဆိုထားပါတယ်။" : "Online ဘာသာပြန်ပြီးပါပြီ။");
                    insertPendingReply(result);
                }
            });
        }).start();
    }

    private void insertPendingReply(String value){
        if(gameScanMode){pendingQuickReplyInsert=false;return;}
        if(!pendingQuickReplyInsert)return;
        pendingQuickReplyInsert=false;
        boolean inserted=MayMiImeService.insertTextIntoCurrentEditor(value);
        Toast.makeText(this,inserted?"English ပြန်စာကို ထည့်ပြီးပါပြီ။":"ဂိမ်း chat ထဲက စာရိုက်ကွက်ကို အရင်ဖွင့်ပါ။",Toast.LENGTH_LONG).show();
    }

    private String requestOnlineTranslation(String text,String from,String to) {
        try {
            String query = URLEncoder.encode(text, StandardCharsets.UTF_8.name());
            String endpoint = "https://translate.googleapis.com/translate_a/single?client=gtx&sl="
                    + from + "&tl=" + to + "&dt=t&q=" + query;
            Request request = new Request.Builder().url(endpoint).get()
                    .header("Accept", "application/json").build();
            try (Response response = HTTP.newCall(request).execute()) {
                if (!response.isSuccessful() || response.body() == null) return null;
                JSONArray root = new JSONArray(response.body().string());
                JSONArray segments = root.optJSONArray(0);
                if (segments == null) return null;
                StringBuilder translated = new StringBuilder();
                for (int i=0; i<segments.length(); i++) {
                    JSONArray segment = segments.optJSONArray(i);
                    if (segment != null && segment.length() > 0) {
                        String part = segment.optString(0, "");
                        if (!part.isEmpty()) translated.append(part);
                    }
                }
                String result = translated.toString().trim();
                return result.isEmpty() ? null : result;
            }
        } catch (Exception ignored) {
            return null;
        }
    }

    private String offlineDictionaryTranslation(String text,boolean myToEn) {
        if(translationDb==null)return null;
        String clean=text.trim();
        OfflineDictionaryDb.Entry exact=myToEn
                ?translationDb.findMyanmarTranslation(clean)
                :translationDb.findEnglish(clean);
        if(exact!=null){
            if(myToEn&&exact.englishMeaning!=null&&!exact.englishMeaning.trim().isEmpty())
                return exact.englishMeaning;
            return exact.script;
        }
        // Small phrase dictionary fallback: translate known English words or Myanmar phrases
        // without sending text to the network. Unknown tokens are preserved rather than guessed.
        String[] tokens=clean.split("\\s+");
        if(tokens.length>1&&tokens.length<=12){
            StringBuilder translated=new StringBuilder();
            int hits=0;
            for(String token:tokens){
                OfflineDictionaryDb.Entry entry=myToEn
                        ?translationDb.findMyanmarTranslation(token)
                        :translationDb.findEnglish(token.replaceAll("^[^\\p{L}]+|[^\\p{L}']+$",""));
                String value=null;
                if(entry!=null){
                    value=myToEn?entry.englishMeaning:entry.script;
                }
                if(value==null||value.trim().isEmpty())value=token;
                else hits++;
                if(translated.length()>0)translated.append(' ');
                translated.append(value);
            }
            if(hits>0)return translated.toString();
        }
        return null;
    }
}
