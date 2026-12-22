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
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class TranslatorActivity extends Activity {
    private static final int PICK_SCREENSHOT = 8412;
    private final Handler main = new Handler(Looper.getMainLooper());
    private EditText input;
    private TextView output;
    private TextView status;
    private Button direction;
    private boolean myanmarToEnglish = true;
    private boolean busy = false;

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        buildUi();
        handleIncomingIntent(getIntent());
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIncomingIntent(intent);
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.rgb(22,25,32));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16),dp(18),dp(16),dp(20));
        scroll.addView(root);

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

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER);
        Button translate = button("ဘာသာပြန်");
        translate.setOnClickListener(v -> translateText());
        actions.addView(translate,new LinearLayout.LayoutParams(0,dp(48),1));
        Button screenshot = button("Screenshot ဖတ်ရန်");
        screenshot.setOnClickListener(v -> chooseScreenshot());
        LinearLayout.LayoutParams screenshotParams = new LinearLayout.LayoutParams(0,dp(48),1.25f);
        screenshotParams.leftMargin = dp(8);
        actions.addView(screenshot,screenshotParams);
        LinearLayout.LayoutParams actionsParams = matchWrap();
        actionsParams.topMargin = dp(10);
        root.addView(actions,actionsParams);

        status = new TextView(this);
        status.setText("Gallery မှ Screenshot ရွေးနိုင်သလို အခြား App မှ ပုံအဖြစ် Share လုပ်နိုင်ပါတယ်။");
        status.setTextColor(Color.rgb(171,181,255));
        status.setTextSize(12);
        status.setPadding(0,dp(10),0,dp(8));
        root.addView(status);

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

        TextView privacy = new TextView(this);
        privacy.setText("Online ဘာသာပြန်ရာတွင် စာသားကို MyMemory ဝန်ဆောင်မှုသို့ ပို့ပါမယ်။ လျှို့ဝှက်စာများ မပို့ပါနှင့်။ Offline စနစ်မှာ လက်ရှိ အခြေခံစကားစုအနည်းငယ်သာ ပါဝင်ပြီး အပြည့်အစုံ AI ဘာသာပြန်မဟုတ်သေးပါ။");
        privacy.setTextColor(Color.rgb(150,158,174));
        privacy.setTextSize(11);
        privacy.setPadding(0,dp(14),0,0);
        root.addView(privacy);
        setContentView(scroll);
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
        String action = intent.getAction();
        if(Intent.ACTION_PROCESS_TEXT.equals(action)) {
            CharSequence selected = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT);
            if(selected != null) input.setText(selected);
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
                            myanmarToEnglish = false;
                            direction.setText("English → မြန်မာ");
                            status.setText("စာသား ဖတ်ပြီးပါပြီ။ English → မြန်မာ ဘာသာပြန်နိုင်ပါပြီ။");
                        }
                    })
                    .addOnFailureListener(error -> status.setText("ပုံဖတ်မရပါ။ နောက်တစ်ပုံ စမ်းကြည့်ပါ။"))
                    .addOnCompleteListener(task -> recognizer.close());
        } catch(Exception error) {
            status.setText("ဒီပုံကို ဖွင့်မရပါ။");
        }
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
        String offline = offlineTranslation(source,myanmarToEnglish);
        busy = true;
        status.setText("Online ဘာသာပြန်နေပါတယ်…");
        final String from = myanmarToEnglish ? "my" : "en";
        final String to = myanmarToEnglish ? "en" : "my";
        new Thread(() -> {
            String translated = requestOnlineTranslation(source,from,to);
            final String result = translated == null || translated.trim().isEmpty() ? offline : translated;
            main.post(() -> {
                busy = false;
                if(result == null || result.trim().isEmpty()) {
                    output.setText("ဒီစာအတွက် Offline စကားစု မရှိသေးပါ။ အင်တာနက်ချိတ်ဆက်ပြီး ထပ်စမ်းပါ။");
                    status.setText("Online ဝန်ဆောင်မှု မရနိုင်ပါ။");
                } else {
                    output.setText(result);
                    status.setText(translated == null ? "Offline အခြေခံစကားစုမှ ပြန်ဆိုထားပါတယ်။" : "Online ဘာသာပြန်ပြီးပါပြီ။");
                }
            });
        }).start();
    }

    private String requestOnlineTranslation(String text,String from,String to) {
        HttpURLConnection connection = null;
        try {
            String query = URLEncoder.encode(text,StandardCharsets.UTF_8.name());
            URL url = new URL("https://api.mymemory.translated.net/get?q="+query+"&langpair="+from+"%7C"+to);
            connection = (HttpURLConnection)url.openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(12000);
            connection.setReadTimeout(12000);
            connection.setRequestProperty("Accept","application/json");
            int code = connection.getResponseCode();
            if(code < 200 || code >= 300) return null;
            try(InputStream stream = connection.getInputStream();
                BufferedReader reader = new BufferedReader(new InputStreamReader(stream,StandardCharsets.UTF_8))) {
                StringBuilder body = new StringBuilder();
                String line;
                while((line=reader.readLine())!=null) body.append(line);
                JSONObject json = new JSONObject(body.toString());
                JSONObject data = json.optJSONObject("responseData");
                if(data == null || json.optInt("responseStatus",0) != 200) return null;
                String translated = data.optString("translatedText","");
                return translated.replace("&#39;","'").replace("&quot;","\"").replace("&amp;","&");
            }
        } catch(Exception ignored) {
            return null;
        } finally {
            if(connection != null) connection.disconnect();
        }
    }

    private String offlineTranslation(String text,boolean myToEn) {
        Map<String,String> map = new HashMap<>();
        if(myToEn) {
            map.put("မင်္ဂလာပါ","Hello.");
            map.put("ကျေးဇူးတင်ပါတယ်","Thank you.");
            map.put("ငါ့ကိုစောင့်ပါ။ အခုမတိုက်ခိုက်သေးနဲ့။","Wait for me. Don't attack yet!");
            map.put("Lord ကို အရင်ယူကြမယ်။","Let's take the Lord first.");
            map.put("စောင့်ပါ","Wait.");
            map.put("တိုက်ခိုက်ပါ","Attack.");
        } else {
            map.put("hello","မင်္ဂလာပါ။");
            map.put("thank you","ကျေးဇူးတင်ပါတယ်။");
            map.put("wait for me. don't attack yet!","ငါ့ကိုစောင့်ပါ။ အခုမတိုက်ခိုက်သေးနဲ့။");
            map.put("let's take the lord first.","Lord ကို အရင်ယူကြမယ်။");
            map.put("wait","စောင့်ပါ။");
            map.put("attack","တိုက်ခိုက်ပါ။");
        }
        String exact = map.get(text);
        if(exact != null) return exact;
        return map.get(text.toLowerCase(Locale.ROOT));
    }
}
