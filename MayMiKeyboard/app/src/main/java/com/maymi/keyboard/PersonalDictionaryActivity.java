package com.maymi.keyboard;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/** Offline manager for learned and manually added Myanmar/English personal entries. */
public final class PersonalDictionaryActivity extends Activity {
    private boolean englishUi;
    private boolean englishEntries;
    private LinearLayout list;
    private EditText entryInput;
    private DictionaryDatabaseHelper database;

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        SharedPreferences prefs=getSharedPreferences("maymi_keyboard_settings",MODE_PRIVATE);
        englishUi="en".equals(prefs.getString("ui_language","my"));
        englishEntries=englishUi;
        database=DictionaryDatabaseHelper.getInstance(this);
        render();
    }

    private void render() {
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18),dp(24),dp(18),dp(18));
        root.setBackgroundColor(Color.rgb(13,13,15));

        TextView title=label(englishUi?"Personal Dictionary":"ကိုယ်ပိုင်စကားစု အဘိဓာန်",22,true);
        title.setTextColor(Color.WHITE);
        root.addView(title,new LinearLayout.LayoutParams(-1,dp(48)));

        LinearLayout languageRow=new LinearLayout(this);
        languageRow.setOrientation(LinearLayout.HORIZONTAL);
        Button myanmar=button(englishUi?"Myanmar":"မြန်မာ",!englishEntries);
        Button english=button("English",englishEntries);
        languageRow.addView(myanmar,new LinearLayout.LayoutParams(0,dp(44),1));
        LinearLayout.LayoutParams englishParams=new LinearLayout.LayoutParams(0,dp(44),1);
        englishParams.leftMargin=dp(8);
        languageRow.addView(english,englishParams);
        root.addView(languageRow);
        myanmar.setOnClickListener(v->{englishEntries=false;refreshEntries();renderLanguageButtons(languageRow);});
        english.setOnClickListener(v->{englishEntries=true;refreshEntries();renderLanguageButtons(languageRow);});

        LinearLayout addCard=new LinearLayout(this);
        addCard.setOrientation(LinearLayout.VERTICAL);
        addCard.setPadding(dp(12),dp(12),dp(12),dp(12));
        addCard.setBackground(surface(Color.rgb(28,28,30),dp(14),Color.rgb(55,55,65)));
        LinearLayout.LayoutParams cardParams=new LinearLayout.LayoutParams(-1,-2);
        cardParams.topMargin=dp(14);
        root.addView(addCard,cardParams);

        entryInput=new EditText(this);
        entryInput.setSingleLine(false);
        entryInput.setMinLines(2);
        entryInput.setGravity(Gravity.TOP|Gravity.START);
        entryInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                |android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                |android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        entryInput.setTextSize(15);
        entryInput.setTextColor(Color.WHITE);
        entryInput.setHintTextColor(Color.rgb(145,148,158));
        entryInput.setHint(englishUi?"Add a word or phrase":"စကားလုံး သို့မဟုတ် စကားစု ထည့်ရန်");
        entryInput.setPadding(dp(12),0,dp(12),0);
        entryInput.setBackground(surface(Color.rgb(19,19,22),dp(10),Color.rgb(65,65,74)));
        addCard.addView(entryInput,new LinearLayout.LayoutParams(-1,dp(80)));

        Button add=button(englishUi?"Add":"ထည့်မည်",true);
        LinearLayout.LayoutParams addParams=new LinearLayout.LayoutParams(-1,dp(44));
        addParams.topMargin=dp(8);
        addCard.addView(add,addParams);
        add.setOnClickListener(v->addEntry());

        TextView section=label(englishUi?"Saved entries":"သိမ်းထားသော စကားစုများ",14,true);
        section.setTextColor(Color.rgb(171,181,255));
        section.setPadding(dp(2),dp(18),0,dp(8));
        root.addView(section);

        ScrollView scroll=new ScrollView(this);
        list=new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);
        refreshEntries();
    }

    private void renderLanguageButtons(LinearLayout row) {
        row.removeAllViews();
        Button myanmar=button(englishUi?"Myanmar":"မြန်မာ",!englishEntries);
        Button english=button("English",englishEntries);
        row.addView(myanmar,new LinearLayout.LayoutParams(0,dp(44),1));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(44),1);
        p.leftMargin=dp(8);row.addView(english,p);
        myanmar.setOnClickListener(v->{englishEntries=false;refreshEntries();renderLanguageButtons(row);});
        english.setOnClickListener(v->{englishEntries=true;refreshEntries();renderLanguageButtons(row);});
    }

    private void addEntry() {
        String value=entryInput.getText()==null?"":entryInput.getText().toString();
        if(!database.addPersonalEntry(value,englishEntries)) {
            Toast.makeText(this,englishUi?"Enter a valid word or phrase.":"မှန်ကန်သော စကားလုံး သို့မဟုတ် စကားစု ထည့်ပါ။",Toast.LENGTH_SHORT).show();
            return;
        }
        entryInput.setText("");
        Toast.makeText(this,englishUi?"Saved":"သိမ်းပြီးပါပြီ",Toast.LENGTH_SHORT).show();
        refreshEntries();
    }

    private void refreshEntries() {
        if(list==null)return;
        list.removeAllViews();
        List<String> values=database.getPersonalEntries(englishEntries);
        if(values.isEmpty()) {
            TextView empty=label(englishUi?"No saved entries yet.":"သိမ်းထားသော စကားစု မရှိသေးပါ။",13,false);
            empty.setTextColor(Color.rgb(150,153,164));
            empty.setPadding(dp(4),dp(12),dp(4),dp(12));
            list.addView(empty);
            return;
        }
        for(String value:values) {
            LinearLayout row=new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(dp(50));
            row.setPadding(dp(10),dp(6),dp(8),dp(6));
            row.setBackground(surface(Color.rgb(27,27,31),dp(11),Color.rgb(48,48,56)));
            TextView word=label(value,15,false);
            word.setTextColor(Color.WHITE);
            word.setPadding(0,dp(4),0,dp(4));
            row.addView(word,new LinearLayout.LayoutParams(0,LinearLayout.LayoutParams.WRAP_CONTENT,1));
            Button remove=button(englishUi?"Delete":"ဖျက်မည်",false);
            LinearLayout.LayoutParams removeParams=new LinearLayout.LayoutParams(dp(84),dp(36));
            row.addView(remove,removeParams);
            remove.setOnClickListener(v->{
                database.deletePersonalEntry(value);
                Toast.makeText(this,englishUi?"Removed":"ဖျက်ပြီးပါပြီ",Toast.LENGTH_SHORT).show();
                refreshEntries();
            });
            LinearLayout.LayoutParams rowParams=new LinearLayout.LayoutParams(-1,LinearLayout.LayoutParams.WRAP_CONTENT);
            rowParams.bottomMargin=dp(7);
            list.addView(row,rowParams);
        }
    }

    private TextView label(String value,int size,boolean bold) {
        TextView text=new TextView(this);
        text.setText(value);text.setTextSize(size);text.setTextColor(Color.WHITE);
        if(bold)text.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        text.setGravity(Gravity.CENTER_VERTICAL);
        return text;
    }

    private Button button(String value,boolean selected) {
        Button button=new Button(this);
        button.setText(value);button.setAllCaps(false);button.setTextSize(13);
        button.setTextColor(Color.WHITE);
        button.setBackground(surface(selected?Color.rgb(62,70,103):Color.rgb(31,31,36),
                dp(10),selected?Color.rgb(130,143,198):Color.rgb(65,65,74)));
        return button;
    }

    private GradientDrawable surface(int color,int radius,int stroke) {
        GradientDrawable drawable=new GradientDrawable();
        drawable.setColor(color);drawable.setCornerRadius(radius);
        drawable.setStroke(dp(1),stroke);
        return drawable;
    }
}
