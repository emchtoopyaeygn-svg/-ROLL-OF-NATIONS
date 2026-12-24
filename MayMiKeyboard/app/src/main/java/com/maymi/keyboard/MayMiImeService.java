package com.maymi.keyboard;

// CI compile verification trigger.

import android.inputmethodservice.InputMethodService;
import android.view.Gravity;
import android.view.View;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.KeyEvent;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InlineSuggestion;
import android.view.inputmethod.InlineSuggestionsResponse;
import android.view.inputmethod.InlineSuggestionsRequest;
import android.widget.inline.InlinePresentationSpec;
import android.util.Size;
import androidx.autofill.inline.UiVersions;
import androidx.autofill.inline.v1.InlineSuggestionUi;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.ColorFilter;
import android.graphics.drawable.Drawable;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;
import android.graphics.drawable.ColorDrawable;
import android.os.Handler;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Looper;
import android.os.Bundle;
import android.content.pm.PackageManager;
import android.content.Intent;
import android.content.ClipboardManager;
import android.content.ClipData;
import android.content.ClipDescription;
import android.net.Uri;
import android.view.inputmethod.InputContentInfo;
import android.os.Build;
import android.app.AlertDialog;
import android.widget.EditText;
import android.text.InputType;
import org.json.JSONArray;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.UUID;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.os.Vibrator;
import android.view.inputmethod.InputMethodManager;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import androidx.emoji2.text.EmojiCompat;
import androidx.emoji2.bundled.BundledEmojiCompatConfig;
import androidx.emoji2.widget.EmojiTextView;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import android.util.LruCache;
import android.view.ViewGroup;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.text.BreakIterator;
import java.util.Locale;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import java.util.Collections;
import java.lang.ref.WeakReference;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;
import com.google.mlkit.common.MlKitException;
import com.google.mlkit.common.model.DownloadConditions;
import com.google.mlkit.common.model.RemoteModelManager;
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognition;
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModel;
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModelIdentifier;
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizer;
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizerOptions;
import com.google.mlkit.vision.digitalink.recognition.Ink;

public class MayMiImeService extends InputMethodService {
    private static volatile WeakReference<MayMiImeService> activeInstance;

    private static boolean safeCommitText(InputConnection connection,CharSequence text,int cursor){
        if(connection==null)return false;
        boolean began=false;
        try{
            began=connection.beginBatchEdit();
            return connection.commitText(text,cursor);
        }catch(RuntimeException ignored){return false;}
        finally{if(began){try{connection.endBatchEdit();}catch(RuntimeException ignored){}}}
    }
    public static boolean insertTextIntoCurrentEditor(String text){
        MayMiImeService service=activeInstance==null?null:activeInstance.get();
        if(service==null||text==null)return false;
        InputConnection connection=service.getCurrentInputConnection();
        if(connection==null)return false;
        if(!service.english){
            text=MyanmarSpellChecker.normalizeAndValidate(text);
            if(text.isEmpty())return false;
        }
        safeCommitText(connection,text,1);
        return true;
    }
    private boolean english=false, symbols=false, shift=false, paliMode=false;
    private boolean englishCapsLock=false;
    private long lastEnglishShiftTap=0;
    private volatile MyanmarSpellChecker myanmarSpellChecker;
    private boolean autoCorrectEnabled=true;
    private String lastAutoCorrectOriginal="",lastAutoCorrectCorrected="",lastAutoCorrectTerminator="";
    private volatile PaliPhrasePredictor paliPhrasePredictor;
    private SharedPreferences keyboardPrefs;
    private SharedPreferences.OnSharedPreferenceChangeListener preferenceListener;
    private ClipboardManager clipboardManager;
    private ClipboardManager.OnPrimaryClipChangedListener clipboardListener;
    private final List<String> clipboardHistory=new ArrayList<>();
    private boolean clipboardOpen=false;
    private LinearLayout clipboardBodyView;
    private boolean smartQuickOpen=false;
    private LinearLayout smartQuickBodyView,smartQuickResults;
    private EditText smartQuickInput;
    private TextView smartQuickStatus;
    private final ExecutorService smartQuickExecutor=Executors.newSingleThreadExecutor();
    private String clipboardOtpCode=null;
    private String smsOtpCode=null;
    private long smsOtpTimestamp=0L;
    private Runnable smsOtpExpiryRunnable;
    private boolean otpEligibleField=false;
    private Runnable clipboardOtpExpiryRunnable;
    private final List<InlineSuggestion> pendingInlineSuggestions=new ArrayList<>();
    private boolean inlineSuggestionsInflated=false;
    private int inlineSuggestionsGeneration=0;
    private FrameLayout inlineAutofillOverlay,inlineAutofillStrip;
    private LinearLayout inlineAutofillRow;
    private final FrameLayout[] inlineAutofillCells=new FrameLayout[3];
    private boolean soundEnabled=true, vibrationEnabled=true, popupEnabled=true, suggestionsEnabled=true, liquidGlassTheme=false;
    private volatile boolean isEnUi=false;
    private LinearLayout panel, candidates, keyboardBodyContainer;
    private final TextView[] candidateSlots=new TextView[3];
    private final List<TextView> englishLetterViews=new ArrayList<>(26);
    private final String[] englishLowerLabels=new String[26];
    private final String[] englishUpperLabels=new String[26];
    private volatile String rebuildStage="idle";
    private volatile String lastImeFailure="";
    private boolean emojiPicker=false;
    private int selectedEmojiCategory=1;
    private RecyclerView emojiRecyclerView;
    private EmojiGridAdapter emojiGridAdapter;
    private FrameLayout keyboardRoot;
    private String typedBuffer="";
    private final MyanmarPreposedInputState preposedInputState=new MyanmarPreposedInputState();
    private final StringBuilder activeSyllableBuilder=new StringBuilder(48);
    private boolean hasPendingThawetho=false;
    private final CharacterKeyUpGate characterKeyUpGate=new CharacterKeyUpGate();
    private PopupWindow previewPopup;
    private TextView previewBubble;
    private Typeface pyidaungsuTypeface;
    private Typeface pyidaungsu(){
        if(pyidaungsuTypeface==null){
            try{pyidaungsuTypeface=Typeface.createFromAsset(getAssets(),"fonts/Pyidaungsu.ttf");}
            catch(Exception e){android.util.Log.w("MayMiImeService","Pyidaungsu.ttf missing; using system regular font",e);pyidaungsuTypeface=Typeface.create("sans-serif",Typeface.NORMAL);}
        }
        return pyidaungsuTypeface;
    }
    private void applyKeyboardFont(TextView view){
        if(view!=null)view.setTypeface(pyidaungsu(),Typeface.NORMAL);
    }

    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Handler suggestionHandler=new Handler(Looper.getMainLooper());
    private Runnable pendingSuggestionRunnable;
    private final AtomicInteger latestQueryId=new AtomicInteger();
    private final StringBuilder activeWordBuffer=new StringBuilder(64);
    private String lastRenderedSuggestionKey="";
    private AudioManager cachedAudioManager;
    private Vibrator cachedVibrator;
    private InputMethodManager cachedInputMethodManager;
    private final Handler handwritingHandler=new Handler(Looper.getMainLooper());
    private boolean deletePressed=false;
    private long deleteDownTime=0;
    private boolean deleteSelectAllTriggered=false;
    private int currentSelStart=-1,currentSelEnd=-1;
    private Runnable deleteRepeatTask;
    private boolean privateInputField=false;
    private long lastSpaceTapTime=0;
    // Guard against duplicated delivery of the same character-key tap.
    private long lastTextKeyProcessAt=0;
    private final List<String> paliWords=new ArrayList<>();
    private final List<String> myanmarWords=new ArrayList<>();
    private volatile boolean paliLoaded=false;
    private volatile boolean myanmarLoaded=false;
    private volatile boolean lexiconLoadStarted=false;
    private volatile boolean serviceDestroyed=false;
    private volatile DictionaryDatabaseHelper assetDictionaryDb;
    private volatile java.util.Map<String,Integer> englishWordFrequencies=Collections.emptyMap();
    private final ExecutorService dictionaryExecutor=Executors.newSingleThreadExecutor();
    private final ThreadPoolExecutor suggestionExecutor=new ThreadPoolExecutor(1,1,0L,
            TimeUnit.MILLISECONDS,new ArrayBlockingQueue<>(1),new ThreadPoolExecutor.DiscardOldestPolicy());
    private final AtomicInteger dictionaryRequestSequence=new AtomicInteger();
    private final LruCache<String,List<String>> suggestionL1Cache=new LruCache<>(300);
    private LinearLayout handwritingContainer;
    private boolean isHandwritingMode=false;
    private boolean handwritingRecognizerClosed=true;
    private int recognitionGenerationId=0;
    private boolean handwriting=false;
    private String handwritingLanguage="my";
    private String handwritingModelTag="";
    private String handwritingRecognizerTag="";
    private String handwritingDownloadTag="";
    private boolean handwritingModelDownloaded=false;
    private DigitalInkRecognitionModel handwritingModel;
    private DigitalInkRecognizer handwritingRecognizer;
    // Ignore recognition callbacks made stale by a language/mode/canvas change.
    private final HandwritingRequestGate handwritingRequestGate=new HandwritingRequestGate();
    private HandwritingCanvasView handwritingCanvas;
    private LinearLayout handwritingCandidateRow;
    private Runnable autoCommitRunnable;
    private boolean handwritingRecognitionPending=false;
    private boolean handwritingHasCurrentResult=false;
    private String handwritingComposingText="";
    private TextView handwritingStatus;
    private android.widget.ProgressBar handwritingProgress;
    private long lastDirectMyanmarCommitAt=0L;
    private boolean browserOrAutocompleteField=false;
    private int bg=Color.rgb(17,19,24), keyBg=Color.rgb(43,45,52),
        functionBg=Color.rgb(49,63,86), ink=Color.WHITE, muted=Color.rgb(190,197,210),
        accent=Color.rgb(181,197,232);

    // Frozen/Zawgyi-Old inspired QWERTY map. Values are Unicode, not Zawgyi bytes.
    // All 33 Myanmar basic consonants are directly accessible on the main page.
    // The shift page contains vowels, medials, signs and common punctuation.
    private static final String[][] MM = {
        {"ဆ","တ","န","မ","အ","ပ","က","င","သ","စ"},
        {"ေ","ျ","ိ","်","ါ","့","ြ","ု","ူ","း"},
        {"ဖ","ထ","ခ","လ","ဘ","ည","ာ","ယ","ဥ"},
        {"ဇ","ဌ","ဃ","ဠ","ဟ","ရ","ဝ","ဂ"}
    };
    private static final String[][] MM_SHIFT = {
        {"၁","၂","၃","၄","၅","၆","၇","၈","၉","၀"},
        {"ဗ","ှ","ီ","္","ွ","ံ","ဲ","ဒ","ဓ"},
        {"ဍ","ဏ္ဍ","ဋ","၎","ဩ","ဪ","ဦ","ဧ","ဤ"},
        {"ဈ","ဉ","ဏ","ဿ","၌","၍","၏"}
    };
    private static final String[][] EN = {
        {"q","w","e","r","t","y","u","i","o","p"},
        {"a","s","d","f","g","h","j","k","l"},
        {"z","x","c","v","b","n","m"}
    };
    private static final String[][] SYM = {
        {"1","2","3","4","5","6","7","8","9","0"},
        {"@","#","$","%","&","-","+","(",")"},
        {"*","'","\"",";",":","!","?","၊","။"}
    };
    private static final String[] COMMON={
        "မင်္ဂလာပါ","ကျေးဇူးတင်ပါတယ်","နေကောင်းလား","ဟုတ်ကဲ့","ဟုတ်ပါတယ်","ဗုဒ္ဓ","ဓမ္မ","ပါဠ်ဆင့်"
    };
    private static final String[] WORDS={
        "အဆင်ပြေလား","အခုပဲ","အရမ်းကောင်းတယ်",
        "မင်္ဂလာပါ","ကျေးဇူး","ကျေးဇူးတင်ပါတယ်","ကျေးဇူးပါ","နေကောင်းလား","နေကောင်းပါတယ်","ဟုတ်ကဲ့","ဟုတ်တယ်","မဟုတ်ဘူး","ဟုတ်ပါတယ်",
        "ကျွန်တော်","ကျွန်မ","ကိုကို","မေမီ","မြန်မာ","မြန်မာစာ","မြန်မာနိုင်ငံ","စာလုံးပေါင်း","သတ်ပုံ","စကားလုံး",
        "ဘုရား","တရား","သံဃာ","သံဃာတော်","ရတနာသုံးပါး","ဗုဒ္ဓ","ဗုဒ္ဓဘာသာ","ဓမ္မ","ပါဠိ","ပါဠ်ဆင့်","ပရိတ်","ပဋ္ဌာန်း",
        "အဘိဓမ္မာ","ပိဋကတ်","သုတ်","ဝိနည်း","သင်္ကန်း","သင်္ခါရ","ကမ္မ","ကမ္မဋ္ဌာန်း","နိဗ္ဗာန်","အနိစ္စ","ဒုက္ခ","အနတ္တ",
        "မေတ္တာ","ကရုဏာ","မုဒိတာ","ဥပေက္ခာ","သီလ","သမာဓိ","ပညာ","သဒ္ဓါ","သစ္စာ","သတိ","ဝိပဿနာ","ဒါန","ဘာဝနာ",
        "ကုသိုလ်","အကုသိုလ်","မင်္ဂလာ","ငြိမ်းချမ်း","ကျန်းမာပါစေ","အောင်မြင်ပါစေ","အဆင်ပြေပါစေ","ချစ်တယ်",
        "ဘာလုပ်နေလဲ","ဘယ်သွားမလဲ","ဒီနေ့","မနက်ဖြန်","မိသားစု","သူငယ်ချင်း","စာအုပ်","ဖုန်း","ကောင်းတယ်","တောင်းပန်ပါတယ်"
    };
    private static final String[] PALI={
        "က္က","က္ခ","ဂ္ဂ","ဂ္ဃ","င်္က","င်္ခ","င်္ဂ","င်္ဃ",
        "စ္စ","စ္ဆ","ဇ္ဇ","ဇ္ဈ","ဉ္စ","ဉ္ဆ","ဉ္ဇ","ဉ္ဈ",
        "ဋ္ဋ","ဋ္ဌ","ဍ္ဍ","ဍ္ဎ","ဏ္ဋ","ဏ္ဌ","ဏ္ဍ","ဏ္ဎ","ဏ္ဏ",
        "တ္တ","တ္ထ","ဒ္ဒ","ဒ္ဓ","န္တ","န္ထ","န္ဒ","န္ဓ","န္န",
        "ပ္ပ","ပ္ဖ","ဗ္ဗ","ဗ္ဘ","မ္ပ","မ္ဖ","မ္ဗ","မ္ဘ","မ္မ",
        "လ္လ","ဿ","သ္မ","ဟ္မ","ဠှ","င်္သ",
        "က္ချ","ဂ္ဃျ","စ္ဆျ","ဇ္ဈျ","ဋ္ဌျ","တ္ထျ","ဒ္ဓျ","န္တျ","န္ဒျ","န္ဓျ",
        "ဗ္ဗျ","ဗ္ဘျ","မ္ဗျ","မ္ဘျ","မ္မျ","ဿျ","္"
    };

    @Override public boolean onEvaluateFullscreenMode(){
        return false;
    }

    @Override public void onCreate(){
        try{onCreateInternal();}catch(Throwable t){logImeFailure("onCreate",t);}
    }
    private void onCreateInternal(){
        super.onCreate();
        activeInstance=new WeakReference<>(this);
        cachedAudioManager=(AudioManager)getSystemService(AUDIO_SERVICE);
        cachedVibrator=(Vibrator)getSystemService(VIBRATOR_SERVICE);
        cachedInputMethodManager=(InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);
        keyboardPrefs=getSharedPreferences("maymi_keyboard_settings",MODE_PRIVATE);
        isEnUi="en".equals(keyboardPrefs.getString("app_ui_lang","my"));
        clipboardManager=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
        clipboardListener=()->handler.post(this::handleClipboardChanged);
        if(clipboardManager!=null)clipboardManager.addPrimaryClipChangedListener(clipboardListener);
        applyKeyboardPreferences();
        preferenceListener=(prefs,key)->{
            // Preference callbacks can originate from the Settings Activity.
            // Apply colors and rebuild the IME only on its UI thread so the
            // currently visible toolbar and keycaps cannot retain stale theme state.
            handler.post(()->{
                if(serviceDestroyed)return;
                if("app_ui_lang".equals(key))
                    isEnUi="en".equals(prefs.getString("app_ui_lang","my"));
                applyKeyboardPreferences();
                if("input_language_mode".equals(key))applyInputLanguagePreference();
                if(panel!=null)rebuild();
            });
        };
        keyboardPrefs.registerOnSharedPreferenceChangeListener(preferenceListener);
        initializeDictionaryServicesAsync();
        loadPaliDictionaryAsync();
    }

    // Keep IME creation on the main thread limited to lightweight UI/preferences work.
    // All database, asset, spell-checker and EmojiCompat setup runs off the UI thread.
    private void initializeDictionaryServicesAsync(){
        try{
            dictionaryExecutor.execute(()->{
                if(serviceDestroyed)return;
                try{
                    if(!EmojiCompat.isConfigured())EmojiCompat.init(new BundledEmojiCompatConfig(this));
                }catch(Throwable t){android.util.Log.w("MayMiImeService","EmojiCompat initialization failed",t);}
                try{
                    assetDictionaryDb=DictionaryDatabaseHelper.getInstance(this);
                    assetDictionaryDb.importAssetsAsync(dictionaryExecutor,()->{
                        try{englishWordFrequencies=assetDictionaryDb.loadEnglishWordFrequencies();}
                        catch(Throwable t){android.util.Log.w("MayMiImeService","English autocorrect dictionary unavailable",t);}
                        handler.post(()->{if(!serviceDestroyed)refreshCandidates();});
                    });
                }catch(Throwable t){android.util.Log.e("MayMiImeService","Asset dictionary initialization failed",t);}
                try{
                    myanmarSpellChecker=new MyanmarSpellChecker(this,()->handler.post(()->{
                        if(serviceDestroyed||myanmarSpellChecker==null)return;
                        synchronized(myanmarWords){
                            List<String> combined=new ArrayList<>(myanmarWords);
                            combined.addAll(myanmarSpellChecker.getOfficialWords());
                            myanmarWords.clear();
                            myanmarWords.addAll(MyanmarLexiconNormalizer.normalizeAndSort(combined));
                            myanmarLoaded=!myanmarWords.isEmpty();
                        }
                        refreshCandidates();
                    }));
                }catch(Throwable t){android.util.Log.e("MayMiImeService","Myanmar spell-checker initialization failed",t);}
                try{
                    if(assetDictionaryDb!=null)paliPhrasePredictor=new PaliPhrasePredictor(assetDictionaryDb,dictionaryExecutor);
                }catch(Throwable t){android.util.Log.e("MayMiImeService","Pali predictor initialization failed",t);}
                handler.post(()->{if(!serviceDestroyed)refreshCandidates();});
            });
        }catch(Throwable t){android.util.Log.e("MayMiImeService","Background initialization could not be scheduled",t);}
    }

    @Override public void onConfigurationChanged(android.content.res.Configuration newConfig){
        super.onConfigurationChanged(newConfig);
        try{
            applyKeyboardPreferences();
            if(panel!=null)rebuild();
            if(keyboardRoot!=null)keyboardRoot.requestLayout();
        }catch(Throwable t){
            // A transient game/landscape configuration failure must not leave
            // the IME stuck on the recovery placeholder.
            logImeFailure("onConfigurationChanged",t);
        }
    }

    private void applyKeyboardPreferences(){
        if(keyboardPrefs==null)return;
        soundEnabled=keyboardPrefs.getBoolean("key_sound",true);
        vibrationEnabled=keyboardPrefs.getBoolean("key_vibration",true);
        popupEnabled=keyboardPrefs.getBoolean("key_popup",true);
        suggestionsEnabled=keyboardPrefs.getBoolean("word_suggestions",true);
        applyInputLanguagePreference();
        String theme=keyboardPrefs.getString("keyboard_theme","dark");
        liquidGlassTheme="liquid_glass".equals(theme)&&keyboardPrefs.getBoolean("isPremiumUnlocked",false);
        if("liquid_glass".equals(theme)&&!liquidGlassTheme){
            theme="dark";
            keyboardPrefs.edit().putString("keyboard_theme","dark").apply();
        }
        boolean dark="dark".equals(theme)||liquidGlassTheme;
        if("system".equals(theme)){
            int mask=getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
            dark=mask==android.content.res.Configuration.UI_MODE_NIGHT_YES;
        }
        if(liquidGlassTheme){
            bg=0xCC121622;keyBg=0x33FFFFFF;functionBg=0x2660A5FA;
            ink=Color.WHITE;muted=Color.rgb(218,226,240);accent=Color.rgb(151,204,255);
        }else if(dark){
            bg=Color.rgb(17,19,24);keyBg=Color.rgb(43,45,52);functionBg=Color.rgb(49,63,86);
            ink=Color.WHITE;muted=Color.rgb(190,197,210);accent=Color.rgb(181,197,232);
        }else{
            bg=Color.rgb(209,211,217);keyBg=Color.WHITE;functionBg=Color.rgb(245,246,249);
            ink=Color.rgb(35,36,42);muted=Color.rgb(78,81,92);accent=Color.rgb(88,101,164);
        }
        if(panel!=null)applyPanelFrame();
        if(keyboardRoot!=null)keyboardRoot.setBackground(liquidGlassTheme?liquidPanelBackground():new ColorDrawable(bg));
        if(handwritingCanvas!=null)handwritingCanvas.setThemeColors(ink,liquidGlassTheme?0x1FFFFFFF:bg);
        if(previewPopup!=null){try{previewPopup.dismiss();}catch(Exception ignored){}previewPopup=null;initializePreviewPopup();}
    }

    private LanguageMode currentLanguageMode(){
        if(paliMode)return LanguageMode.PALI;
        return english?LanguageMode.ENGLISH:LanguageMode.MYANMAR;
    }
    private String currentLanguageModeKey(){return currentLanguageMode().name().toLowerCase(java.util.Locale.ROOT);}
    private void clearLanguageComposingState(){
        InputConnection ic=getCurrentInputConnection();
        clearPendingPreposed(ic);
        if(ic!=null)ic.finishComposingText();
        typedBuffer="";activeWordBuffer.setLength(0);activeSyllableBuilder.setLength(0);hasPendingThawetho=false;characterKeyUpGate.reset();lastRenderedSuggestionKey="";
        latestQueryId.incrementAndGet();
        dictionaryRequestSequence.incrementAndGet();
        lastAutoCorrectOriginal="";lastAutoCorrectCorrected="";lastAutoCorrectTerminator="";
    }
    private void applyInputLanguagePreference(){
        if(keyboardPrefs==null)return;
        String previousMode=currentLanguageModeKey();
        String mode=keyboardPrefs.getString("input_language_mode","");
        if("myanmar".equals(mode)){
            english=false; paliMode=false;
        }else if("english".equals(mode)){
            english=true;paliMode=false;
        }else if("pali".equals(mode)){
            paliMode=true;handwriting=false;
        }
        if(!paliMode){
            symbols=false;shift=false;englishCapsLock=false;lastEnglishShiftTap=0;
        }
        if(!previousMode.equals(currentLanguageModeKey())){
            if(handwriting)exitHandwritingMode();
            clearLanguageComposingState();
        }
    }

    private void playKeySound(int effect){
        if(!soundEnabled)return;
        try{
            AudioManager audio=cachedAudioManager;
            if(audio!=null && audio.getRingerMode()==AudioManager.RINGER_MODE_NORMAL)
                audio.playSoundEffect(effect);
        }catch(Exception ignored){}
    }

    @Override public View onCreateInputView(){
        try{return onCreateInputViewInternal();}
        catch(Throwable t){logImeFailure("onCreateInputView",t);FrameLayout fallback=new FrameLayout(this);fallback.setBackgroundColor(Color.rgb(22,22,24));return fallback;}
    }
    private View onCreateInputViewInternal(){
        panel=new LinearLayout(this); panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(isLandscape()?landscapeDp(18):4),0,dp(isLandscape()?landscapeDp(18):4),0); applyPanelFrame();
        rebuild();
        initializePreviewPopup();
        keyboardRoot=new FrameLayout(this);
        keyboardRoot.setBackground(liquidGlassTheme?liquidPanelBackground():new ColorDrawable(bg));
        keyboardRoot.setPadding(0,0,0,dp(isLandscape()?2:14));
        int screenWidthDp=getResources().getConfiguration().screenWidthDp;
        if(screenWidthDp<=0)screenWidthDp=Math.round(getResources().getDisplayMetrics().widthPixels/getResources().getDisplayMetrics().density);
        int contentWidth=dp(Math.min(screenWidthDp,520));
        FrameLayout.LayoutParams contentParams=new FrameLayout.LayoutParams(
                isLandscape()?ViewGroup.LayoutParams.MATCH_PARENT:contentWidth,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER_HORIZONTAL|Gravity.CENTER_VERTICAL);
        keyboardRoot.addView(panel,contentParams);
        inlineAutofillOverlay=new FrameLayout(this);
        inlineAutofillStrip=null;inlineAutofillRow=null;inlineSuggestionsInflated=false;
        inlineAutofillOverlay.setClipChildren(false);
        inlineAutofillOverlay.setClipToPadding(false);
        inlineAutofillOverlay.setClickable(false);
        keyboardRoot.addView(inlineAutofillOverlay,new FrameLayout.LayoutParams(-1,-1));
        ViewCompat.setOnApplyWindowInsetsListener(keyboardRoot,(view,insets)->{
            int navigationBottom=insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom;
            if(isLandscape()){
                androidx.core.graphics.Insets safeInsets=insets.getInsets(
                        WindowInsetsCompat.Type.systemBars()|WindowInsetsCompat.Type.displayCutout());
                int safeSideInset=Math.max(safeInsets.left,safeInsets.right)+dp(20);
                ViewGroup.LayoutParams rawParams=panel.getLayoutParams();
                if(rawParams instanceof FrameLayout.LayoutParams){
                    FrameLayout.LayoutParams panelParams=(FrameLayout.LayoutParams)rawParams;
                    if(panelParams.leftMargin!=safeSideInset||panelParams.rightMargin!=safeSideInset
                            ||panelParams.gravity!=(Gravity.CENTER_HORIZONTAL|Gravity.CENTER_VERTICAL)){
                        panelParams.leftMargin=safeSideInset;
                        panelParams.rightMargin=safeSideInset;
                        panelParams.gravity=Gravity.CENTER_HORIZONTAL|Gravity.CENTER_VERTICAL;
                        panel.setLayoutParams(panelParams);
                    }
                }
            }
            view.setPadding(0,0,0,isLandscape()?dp(2):Math.max(dp(14),navigationBottom));
            return insets;
        });
        ViewCompat.requestApplyInsets(keyboardRoot);
        return keyboardRoot;
    }
    @android.annotation.TargetApi(30)
    @Override public InlineSuggestionsRequest onCreateInlineSuggestionsRequest(Bundle uiExtras){
        if(android.os.Build.VERSION.SDK_INT<30||uiExtras==null)return null;
        try{
            if(!UiVersions.getVersions(uiExtras).contains(UiVersions.INLINE_UI_VERSION_1))return null;
            Bundle style=UiVersions.newStylesBuilder()
                    .addStyle(InlineSuggestionUi.newStyleBuilder().build()).build();
            InlinePresentationSpec spec=new InlinePresentationSpec.Builder(
                    new Size(dp(96),dp(30)),new Size(dp(320),dp(64)))
                    .setStyle(style).build();
            return new InlineSuggestionsRequest.Builder(Collections.singletonList(spec))
                    .setMaxSuggestionCount(3).build();
        }catch(Throwable t){
            logImeFailure("create inline autofill request",t);
            return null;
        }
    }

    @android.annotation.TargetApi(30)
    @Override public boolean onInlineSuggestionsResponse(InlineSuggestionsResponse response){
        if(android.os.Build.VERSION.SDK_INT<30||response==null)return false;
        List<InlineSuggestion> received=response.getInlineSuggestions();
        if(received==null||received.isEmpty()){
            handler.post(()->{clearInlineAutofillOverlay();refreshCandidates();});
            return false;
        }
        pendingInlineSuggestions.clear();
        pendingInlineSuggestions.addAll(received);
        inlineSuggestionsInflated=false;
        inlineSuggestionsGeneration++;
        handler.post(this::renderInlineSuggestions);
        return true;
    }

    @android.annotation.TargetApi(30)
    private void renderInlineSuggestions(){
        if(enforceOtpSuggestionLock())return;
        if(android.os.Build.VERSION.SDK_INT<30||candidates==null
                ||pendingInlineSuggestions.isEmpty()||inlineSuggestionsInflated
                ||inlineAutofillOverlay==null)return;
        inlineSuggestionsInflated=true;
        final int generation=inlineSuggestionsGeneration;
        setCandidatesStripVisible(true);
        if(inlineAutofillStrip==null){
            inlineAutofillStrip=new FrameLayout(this);
            inlineAutofillStrip.setClipChildren(false);
            inlineAutofillStrip.setClipToPadding(false);
            inlineAutofillRow=new LinearLayout(this);
            inlineAutofillRow.setGravity(Gravity.CENTER_VERTICAL);
            inlineAutofillRow.setOrientation(LinearLayout.HORIZONTAL);
            inlineAutofillRow.setClipChildren(false);
            inlineAutofillRow.setClipToPadding(false);
            inlineAutofillStrip.addView(inlineAutofillRow,new FrameLayout.LayoutParams(-1,-1));
            inlineAutofillOverlay.addView(inlineAutofillStrip);
            // Create the three overlay cells once. New Autofill responses replace
            // only each cell's content; the row and its geometry stay attached.
            for(int i=0;i<inlineAutofillCells.length;i++){
                FrameLayout cell=new FrameLayout(this);
                GradientDrawable pill=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                        new int[]{0xFF526A91,0xFF293A58});
                pill.setCornerRadius(dp(12));
                pill.setStroke(Math.max(1,dp(1)),0x66FFFFFF);
                cell.setBackground(pill);
                cell.setElevation(dp(4));
                LinearLayout.LayoutParams cellParams=new LinearLayout.LayoutParams(0,dp(34),1f);
                cellParams.setMargins(dp(2),dp(1),dp(2),dp(1));
                inlineAutofillRow.addView(cell,cellParams);
                inlineAutofillCells[i]=cell;
            }
        }
        inlineAutofillStrip.setVisibility(View.VISIBLE);
        int count=Math.min(inlineAutofillCells.length,pendingInlineSuggestions.size());
        for(int i=0;i<inlineAutofillCells.length;i++){
            final FrameLayout cell=inlineAutofillCells[i];
            if(cell==null)continue;
            // Keep the fixed cell itself; replace only the provider-owned content.
            cell.removeAllViews();
            cell.setVisibility(i<count?View.VISIBLE:View.INVISIBLE);
            if(i>=count)continue;
            final int cellIndex=i;
            InlineSuggestion suggestion=pendingInlineSuggestions.get(cellIndex);
            try{
                suggestion.inflate(this,new Size(ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT),getMainExecutor(),contentView->{
                    if(serviceDestroyed||generation!=inlineSuggestionsGeneration
                            ||inlineAutofillCells[cellIndex]!=cell||cell.getParent()!=inlineAutofillRow
                            ||inlineAutofillStrip==null||inlineAutofillStrip.getVisibility()!=View.VISIBLE)return;
                    cell.addView(contentView,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
                });
            }catch(Throwable t){logImeFailure("inflate inline autofill suggestion",t);}
        }
        // Position the independent Autofill layer over the stable candidate row.
        candidates.post(()->{
            if(serviceDestroyed||generation!=inlineSuggestionsGeneration
                    ||candidates==null||keyboardRoot==null||inlineAutofillStrip==null)return;
            int[] rowLocation=new int[2],rootLocation=new int[2];
            candidates.getLocationOnScreen(rowLocation);
            keyboardRoot.getLocationOnScreen(rootLocation);
            FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(
                    candidates.getWidth(),candidates.getHeight(),Gravity.TOP|Gravity.LEFT);
            lp.leftMargin=rowLocation[0]-rootLocation[0];
            lp.topMargin=rowLocation[1]-rootLocation[1];
            inlineAutofillStrip.setLayoutParams(lp);
        });
        lastRenderedSuggestionKey="INLINE_AUTOFILL:"+generation;
    }

    private void clearInlineAutofillOverlay(){
        pendingInlineSuggestions.clear();
        inlineSuggestionsGeneration++;
        inlineSuggestionsInflated=false;
        for(FrameLayout cell:inlineAutofillCells){
            if(cell!=null)cell.removeAllViews();
        }
        if(inlineAutofillStrip!=null)inlineAutofillStrip.setVisibility(View.GONE);
    }

    public static void notifyOtpUpdated(String code){
        if(code==null||code.isEmpty())return;
        notifySmsOtpReceived(code,System.currentTimeMillis());
    }

    public static void notifySmsOtpReceived(String code,long timestamp){
        MayMiImeService service=activeInstance==null?null:activeInstance.get();
        if(service==null)return;
        service.handler.post(()->{
            if(service.serviceDestroyed)return;
            service.smsOtpCode=code;service.smsOtpTimestamp=timestamp;
            if(service.smsOtpExpiryRunnable!=null)service.handler.removeCallbacks(service.smsOtpExpiryRunnable);
            final String expected=code;
            service.smsOtpExpiryRunnable=()->{
                if(expected.equals(service.smsOtpCode)&&System.currentTimeMillis()-service.smsOtpTimestamp>=60_000L){
                    service.smsOtpCode=null;service.smsOtpTimestamp=0L;service.smsOtpExpiryRunnable=null;
                    service.refreshCandidates();
                }
            };
            service.handler.postDelayed(service.smsOtpExpiryRunnable,60_000L);
            service.lastRenderedSuggestionKey="";service.refreshCandidates();
        });
    }

    private String getActiveOtpCode(){
        SmsOtpStore.Otp otp=SmsOtpStore.getValid(this);
        if(otp==null){
            smsOtpCode=null;smsOtpTimestamp=0L;
            if(smsOtpExpiryRunnable!=null)handler.removeCallbacks(smsOtpExpiryRunnable);
            smsOtpExpiryRunnable=null;
            return null;
        }
        if(System.currentTimeMillis()-otp.timestamp>=90_000L){
            clearSmsOtp();
            return null;
        }
        smsOtpCode=otp.code;smsOtpTimestamp=otp.timestamp;
        return smsOtpCode;
    }

    private boolean isSmsOtpActive(){return getActiveOtpCode()!=null;}

    private boolean enforceOtpSuggestionLock(){
        String otp=getActiveOtpCode();
        if(otp==null)return false;
        renderSmsOtpChip(otp);
        return true;
    }

    private void clearSmsOtp(){
        if(smsOtpExpiryRunnable!=null)handler.removeCallbacks(smsOtpExpiryRunnable);
        smsOtpExpiryRunnable=null;smsOtpCode=null;smsOtpTimestamp=0L;
        SmsOtpStore.clear(this);
    }

    private void renderSmsOtpChip(){renderSmsOtpChip(getActiveOtpCode());}

    private void renderSmsOtpChip(String activeCode){
        if(candidates==null||activeCode==null)return;
        String key="SMS_OTP:"+activeCode;
        if(key.equals(lastRenderedSuggestionKey))return;
        lastRenderedSuggestionKey=key;
        setCandidateSlot(0,"🔑 "+activeCode,"__MAYMI_OTP__:"+activeCode,true);
        setCandidateSlot(1,"",null,false);setCandidateSlot(2,"",null,false);
        setCandidatesStripVisible(true);
    }

    private boolean isOtpEligibleInput(android.view.inputmethod.EditorInfo info){
        if(info==null)return false;
        int inputClass=info.inputType&android.text.InputType.TYPE_MASK_CLASS;
        int variation=info.inputType&android.text.InputType.TYPE_MASK_VARIATION;
        return inputClass==android.text.InputType.TYPE_CLASS_NUMBER
                ||(inputClass==android.text.InputType.TYPE_CLASS_TEXT
                &&(variation==android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                ||variation==android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
                ||variation==android.text.InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD));
    }

    private void detectClipboardOtpForCurrentField(){
        clearClipboardOtp();
        if(!otpEligibleField||clipboardManager==null)return;
        try{
            if(!clipboardManager.hasPrimaryClip())return;
            ClipData clip=clipboardManager.getPrimaryClip();
            if(clip==null||clip.getItemCount()==0||clip.getDescription()==null)return;
            long copiedAt=android.os.Build.VERSION.SDK_INT>=26?clip.getDescription().getTimestamp():0L;
            long age=System.currentTimeMillis()-copiedAt;
            if(copiedAt<=0L||age<0L||age>=45_000L)return;
            CharSequence copied=clip.getItemAt(0).coerceToText(this);
            if(copied==null)return;
            if(!OtpCodeParser.isRecentClipboardCode(copied.toString(),copiedAt,System.currentTimeMillis()))return;
            clipboardOtpCode=copied.toString().trim();
            final String expected=clipboardOtpCode;
            clipboardOtpExpiryRunnable=()->{
                if(expected.equals(clipboardOtpCode)){
                    clipboardOtpCode=null;clipboardOtpExpiryRunnable=null;
                    refreshCandidates();
                }
            };
            handler.postDelayed(clipboardOtpExpiryRunnable,45_000L-age);
        }catch(Throwable t){logImeFailure("detect clipboard OTP",t);}
    }

    private boolean isClipboardOtpActive(){
        return otpEligibleField&&clipboardOtpCode!=null&&!clipboardOtpCode.isEmpty();
    }

    private void clearClipboardOtp(){
        if(clipboardOtpExpiryRunnable!=null)handler.removeCallbacks(clipboardOtpExpiryRunnable);
        clipboardOtpExpiryRunnable=null;clipboardOtpCode=null;
    }

    private void renderClipboardOtpChip(){
        if(enforceOtpSuggestionLock()||candidates==null||!isClipboardOtpActive())return;
        String key="CLIPBOARD_OTP:"+clipboardOtpCode;
        if(key.equals(lastRenderedSuggestionKey))return;
        lastRenderedSuggestionKey=key;
        setCandidateSlot(0,"🔑 "+clipboardOtpCode,"__MAYMI_OTP__:"+clipboardOtpCode,true);
        setCandidateSlot(1,"",null,false);setCandidateSlot(2,"",null,false);
        setCandidatesStripVisible(true);
    }

    private void onStartInputViewInternal(android.view.inputmethod.EditorInfo info,boolean restarting){
        super.onStartInputView(info,restarting);
        // Keep the visible keyboard available even when a game editor exposes a
        // restricted or short-lived InputConnection. Optional editor operations
        // must never replace the whole keyboard with the recovery placeholder.
        try{
            isEnUi="en".equals(keyboardPrefs.getString("app_ui_lang","my"));
            applyKeyboardPreferences();
        }catch(Throwable t){logImeFailure("load keyboard preferences on input start",t);}
        try{exitHandwritingMode();}
        catch(Throwable t){logImeFailure("exit handwriting on input start",t);}
        InputConnection inputConnection=getCurrentInputConnection();
        if(inputConnection!=null){
            try{clearPendingPreposed(inputConnection);}
            catch(Throwable t){logImeFailure("clear pending preposed on input start",t);}
            try{inputConnection.finishComposingText();}
            catch(Throwable t){logImeFailure("finish composing on input start",t);}
        }else{
            preposedInputState.cancel();
        }
        typedBuffer="";
        activeWordBuffer.setLength(0);activeSyllableBuilder.setLength(0);hasPendingThawetho=false;characterKeyUpGate.reset();lastRenderedSuggestionKey="";
        lastAutoCorrectOriginal="";lastAutoCorrectCorrected="";lastAutoCorrectTerminator="";
        lastTextKeyProcessAt=0;
        privateInputField=isPasswordInput(info);
        otpEligibleField=isOtpEligibleInput(info);
        detectClipboardOtpForCurrentField();
        browserOrAutocompleteField=isBrowserOrAutocompleteField(info);
        shift=english&&!privateInputField&&isEnglishSentenceStart();
        englishCapsLock=false;lastEnglishShiftTap=0;
        lastSpaceTapTime=0;
        // rebuild() has its own guarded fallback. Keep candidate refresh separate:
        // some third-party game chat editors do not implement all cursor APIs.
        rebuild();
        if(privateInputField&&candidates!=null)hideCandidateSlots();
        try{refreshCandidates();}
        catch(Throwable t){logImeFailure("refresh candidates on input start",t);}
        if(!pendingInlineSuggestions.isEmpty())renderInlineSuggestions();
        if(panel!=null){panel.setVisibility(View.VISIBLE);panel.setEnabled(true);}
    }
    @Override public void onUpdateSelection(int oldSelStart,int oldSelEnd,int newSelStart,int newSelEnd,
            int candidatesStart,int candidatesEnd){
        super.onUpdateSelection(oldSelStart,oldSelEnd,newSelStart,newSelEnd,candidatesStart,candidatesEnd);
        long now=android.os.SystemClock.uptimeMillis();
        currentSelStart=newSelStart;currentSelEnd=newSelEnd;
        boolean moved=oldSelStart!=newSelStart||oldSelEnd!=newSelEnd;
        long directCommitGrace=browserOrAutocompleteField?700L:450L;
        boolean directCommitCallback=android.os.SystemClock.uptimeMillis()-lastDirectMyanmarCommitAt<directCommitGrace;
        boolean manualCursorMove=moved&&newSelStart==newSelEnd
                &&Math.abs(newSelStart-oldSelStart)>1&&!directCommitCallback;
        if(manualCursorMove){
            typedBuffer="";activeWordBuffer.setLength(0);activeSyllableBuilder.setLength(0);hasPendingThawetho=false;
            latestQueryId.incrementAndGet();dictionaryRequestSequence.incrementAndGet();
            refreshCandidates();
        }
    }
    private boolean isBrowserOrAutocompleteField(android.view.inputmethod.EditorInfo info){
        if(info==null)return false;
        int variation=info.inputType&android.text.InputType.TYPE_MASK_VARIATION;
        boolean webVariation=variation==android.text.InputType.TYPE_TEXT_VARIATION_URI
                ||variation==android.text.InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT;
        boolean autocomplete=(info.inputType&android.text.InputType.TYPE_TEXT_FLAG_AUTO_COMPLETE)!=0;
        String packageName=info.packageName==null?"":info.packageName.toLowerCase(java.util.Locale.ROOT);
        boolean browserPackage=packageName.contains("chrome")||packageName.contains("browser")
                ||packageName.contains("webview")||packageName.contains("firefox")
                ||packageName.contains("edge");
        return webVariation||autocomplete||browserPackage;
    }
    private boolean isPasswordInput(android.view.inputmethod.EditorInfo info){
        if(info==null)return false;
        int inputClass=info.inputType&android.text.InputType.TYPE_MASK_CLASS;
        int variation=info.inputType&android.text.InputType.TYPE_MASK_VARIATION;
        return (inputClass==android.text.InputType.TYPE_CLASS_TEXT&&
                (variation==android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD||
                 variation==android.text.InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD))||
               (inputClass==android.text.InputType.TYPE_CLASS_NUMBER&&
                variation==android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD);
    }
    private boolean isEnglishSentenceStart(){
        if(!english||privateInputField)return false;
        InputConnection ic=getCurrentInputConnection();
        if(ic==null)return true;
        CharSequence before=ic.getTextBeforeCursor(4,0);
        if(before==null||before.length()==0)return true;
        String text=before.toString();
        return text.endsWith(". ")||text.endsWith("! ")||text.endsWith("? ");
    }
    private void updateEnglishAutoCaps(){
        if(!english||privateInputField)return;
        boolean shouldShift=isEnglishSentenceStart();
        if(shouldShift!=shift&&!englishCapsLock){shift=shouldShift;updateEnglishLetterCase();}
    }
    @Override public void onFinishInputView(boolean finishingInput){
        latestQueryId.incrementAndGet();dictionaryRequestSequence.incrementAndGet();
        suggestionHandler.removeCallbacksAndMessages(null);
        clearClipboardOtp();otpEligibleField=false;
        pendingInlineSuggestions.clear();inlineSuggestionsInflated=false;inlineSuggestionsGeneration++;
        pendingSuggestionRunnable=null;candidateRefreshRunnable=null;
        handwritingHandler.removeCallbacksAndMessages(null);
        autoCommitRunnable=null;
        cancelPendingHandwritingRecognition();
        handwritingDownloadTag="";
        exitHandwritingMode();
        InputConnection finishingConnection=getCurrentInputConnection();
        clearPendingPreposed(finishingConnection);
        if(finishingConnection!=null){try{finishingConnection.finishComposingText();}catch(RuntimeException ignored){}}
        activeSyllableBuilder.setLength(0);hasPendingThawetho=false;
        closeHandwritingRecognizer();
        dismissKeyPopups();
        stopDeleteRepeat();
        super.onFinishInputView(finishingInput);
    }
    private void rebuild(){
        try{rebuildStage="begin";rebuildInternal();rebuildStage="complete";}
        catch(Throwable t){
            lastImeFailure="stage="+rebuildStage+"; "+android.util.Log.getStackTraceString(t);
            logImeFailure("rebuild at "+rebuildStage,t);safeRebuildAfterFailure();
        }
    }
    private void rebuildInternal(){
        if(panel==null)return; panel.removeAllViews(); englishLetterViews.clear(); applyPanelFrame();
        if(keyboardRoot!=null)keyboardRoot.setBackground(liquidGlassTheme?liquidPanelBackground():new ColorDrawable(bg));
        if(handwriting){buildHandwritingPanel();return;}
        if(paliMode){buildPaliPanel();return;}
        if(emojiPicker){buildEmojiPanel();return;}

        rebuildStage="building top toolbar";
        // Premium liquid-glass toolbar. The keyboard key rows below remain untouched.
        LinearLayout top=new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(6),dp(4),dp(6),dp(4));
        top.setClipToPadding(false);
        top.setClipChildren(false);
        addPaliFunction(top);
        addHandwritingFunction(top);
        addSettingsShortcut(top);
        panel.addView(top,new LinearLayout.LayoutParams(-1,dp(isLandscape()?landscapeDp(50):50)));

        View toolbarSeparator=new View(this);
        toolbarSeparator.setBackgroundColor(isDarkToolbarTheme()?0x22FFFFFF:0xFFCBD5E1);
        panel.addView(toolbarSeparator,new LinearLayout.LayoutParams(-1,Math.max(1,dp(0.8f))));

        rebuildStage="building candidate strip";
        candidates=new LinearLayout(this);
        candidates.setGravity(Gravity.CENTER_VERTICAL);
        candidates.setPadding(0,dp(2),0,dp(2));
        candidates.setClipToPadding(false);
        candidates.setClipChildren(false);
        createCandidateSlots();
        // Keep a stable strip height; unused slots are INVISIBLE, never removed.
        panel.addView(candidates,new LinearLayout.LayoutParams(-1,dp(isLandscape()?32:40)));
        setCandidatesStripVisible(false);
        refreshCandidates();

        rebuildStage="building character rows";
        fixedBodyHeightPx=keyboardBodyHeightPx();
        keyboardBodyContainer=new LinearLayout(this);
        keyboardBodyContainer.setOrientation(LinearLayout.VERTICAL);
        keyboardBodyContainer.setClipChildren(false);
        keyboardBodyContainer.setClipToPadding(false);
        if(english||symbols)keyboardBodyContainer.setGravity(Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
        panel.addView(keyboardBodyContainer,new LinearLayout.LayoutParams(-1,fixedBodyHeightPx));
        if(symbols){
            addSymbolNumberRow();
            addKeyRow(SYM[1],1,SYM.length);
            addSymbolsActionRow(SYM[2]);
        }else if(english){
            buildEnglishKeyboard();
        }else if(shift){
            addMyanmarShiftNumberRow();addMainRowGap();
            addMyanmarFullRow(MM_SHIFT[1]);addMainRowGap();
            addCenteredMyanmarRow(MM_SHIFT[2],2);addMainRowGap();
            addMyanmarShiftActionRow();
        }else{
            addMyanmarNumberRow();addMainRowGap();
            addMyanmarFullRow(MM[1]);addMainRowGap();
            addCenteredMyanmarRow(MM[2],2);addMainRowGap();
            addMyanmarActionRow();
        }

        // Bottom navigation: Myanmar modes expose both Burmese punctuation marks.
        LinearLayout bottom=new LinearLayout(this); bottom.setGravity(Gravity.CENTER);
        String symbolLabel=symbols?(english?"ABC":"ကခဂ"):(english?"123":"၁၂၃");
        String spaceLabel=english?"English":"မြန်မာ";
        addBottom(bottom,symbolLabel,1.4f,()->{symbols=!symbols;shift=false;rebuild();});
        addBottomIcon(bottom,R.drawable.ic_keyboard_emoji,isEnUi?"Emoji":"အီမိုဂျီ",1.0f,this::showEmojiPicker);
        addBottomIcon(bottom,R.drawable.ic_keyboard_globe,isEnUi?"Switch language":"ဘာသာစကားပြောင်းရန်",1.0f,this::cycleInputMode);
        addSpacebarKey(bottom,spaceLabel,3.2f,()->{
            finishWith(" ");
        });
        if(!english){
            addPunctuationBottom(bottom,"၊",1.0f);
            addBottom(bottom,"။",1.0f,()->finishWith("။"));
        }else{
            addBottom(bottom,".",1.0f,()->finishWith("."));
        }
        addBottomIcon(bottom,R.drawable.ic_keyboard_enter,isEnUi?"Enter":"ရိုက်သွင်းရန်",1.5f,this::enterAction);
        keyboardBodyContainer.addView(bottom,new LinearLayout.LayoutParams(-1,dp(isLandscape()?landscapeBottomHeightDp():48)));
        if(clipboardOpen)renderClipboardInlinePanel();
        else if(smartQuickOpen)renderSmartQuickPanel();
    }
    private void addMainRowGap(){
        View gap=new View(this);
        keyboardBodyContainer.addView(gap,new LinearLayout.LayoutParams(-1,dp(isLandscape()?landscapeGapDp():4)));
    }

    private void showEmojiPicker(){
        
        smartQuickOpen=false;
        emojiPicker=true;
        selectedEmojiCategory=selectedEmojiCategory<0?1:selectedEmojiCategory;
        exitHandwritingMode();
        symbols=false;shift=false;paliMode=false;handwriting=false;
        rebuild();
    }

    private void closeEmojiPicker(){
        emojiPicker=false;
        emojiRecyclerView=null;
        emojiGridAdapter=null;
        if(keyboardRoot!=null&&panel!=null){
            FrameLayout.LayoutParams params=(FrameLayout.LayoutParams)panel.getLayoutParams();
            if(params!=null){params.height=FrameLayout.LayoutParams.WRAP_CONTENT;panel.setLayoutParams(params);}
        }
        rebuild();
    }

    private List<String> emojiItemsForCategory(int category){
        java.util.LinkedHashSet<String> unique=new java.util.LinkedHashSet<>();
        if(category==0){
            String saved=keyboardPrefs==null?"":keyboardPrefs.getString("emoji_recent","");
            if(saved!=null&&!saved.isEmpty()){
                for(String item:saved.split(String.valueOf((char)31)))if(!item.isEmpty())unique.add(item);
            }
        }else if(category>=0&&category<EmojiPickerData.EMOJIS.length){
            unique.addAll(Arrays.asList(EmojiPickerData.EMOJIS[category]));
        }
        return new ArrayList<>(unique);
    }

    private void rememberEmoji(String emoji){
        if(keyboardPrefs==null)return;
        List<String> recent=emojiItemsForCategory(0);
        recent.remove(emoji);
        recent.add(0,emoji);
        while(recent.size()>24)recent.remove(recent.size()-1);
        StringBuilder saved=new StringBuilder();
        for(String item:recent){
            if(saved.length()>0)saved.append((char)31);
            saved.append(item);
        }
        keyboardPrefs.edit().putString("emoji_recent",saved.toString()).apply();
    }

    private void commitEmoji(String emoji){
        InputConnection ic=getCurrentInputConnection();
        if(ic==null)return;
        clearPendingPreposed(ic);
        ic.finishComposingText();
        safeCommitText(ic,emoji,1);
        typedBuffer="";
        playKeySound(AudioManager.FX_KEYPRESS_STANDARD);
    }

    private void buildEmojiPanel(){
        // A fixed, compact keyboard-sized surface prevents the IME from expanding full-screen.
        if(keyboardRoot!=null){
            FrameLayout.LayoutParams fixed=(FrameLayout.LayoutParams)panel.getLayoutParams();
            if(fixed!=null){fixed.height=dp(352);fixed.width=dp(Math.min(
                    getResources().getConfiguration().screenWidthDp>0
                            ?getResources().getConfiguration().screenWidthDp:520,520));
                fixed.gravity=Gravity.CENTER;panel.setLayoutParams(fixed);}
        }
        applyPanelFrame();
        emojiRecyclerView=new RecyclerView(this);
        emojiRecyclerView.setLayoutManager(new GridLayoutManager(this,7));
        emojiRecyclerView.setHasFixedSize(true);
        emojiRecyclerView.setItemAnimator(null);
        emojiRecyclerView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        emojiRecyclerView.setClipToPadding(false);
        emojiRecyclerView.setPadding(dp(3),dp(3),dp(3),dp(3));
        emojiGridAdapter=new EmojiGridAdapter(emojiItemsForCategory(selectedEmojiCategory));
        emojiRecyclerView.setAdapter(emojiGridAdapter);
        panel.addView(emojiRecyclerView,new LinearLayout.LayoutParams(-1,0,1f));

        LinearLayout bottom=new LinearLayout(this);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setPadding(dp(2),dp(1),dp(2),dp(1));

        EmojiTextView language=new EmojiTextView(this);
        language.setText(english?"ABC":"ကခဂ");
        language.setTextColor(ink);language.setTextSize(13);language.setGravity(Gravity.CENTER);
        language.setSingleLine(true);language.setBackground(createKeyBackground(true));
        language.setContentDescription("Return to keyboard");
        bottom.addView(language,new LinearLayout.LayoutParams(dp(42),dp(48)));
        bindActionKey(language,this::closeEmojiPicker);

        LinearLayout icons=new LinearLayout(this);
        icons.setGravity(Gravity.CENTER);
        icons.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams iconsParams=new LinearLayout.LayoutParams(0,dp(48),1f);
        iconsParams.setMargins(dp(2),0,dp(2),0);
        bottom.addView(icons,iconsParams);
        for(int i=0;i<EmojiPickerData.CATEGORY_ICONS.length;i++){
            final int category=i;
            EmojiTextView tab=new EmojiTextView(this);
            tab.setText(EmojiPickerData.CATEGORY_ICONS[i]);
            tab.setTextSize(19);tab.setGravity(Gravity.CENTER);
            tab.setIncludeFontPadding(false);
            tab.setContentDescription(EmojiPickerData.CATEGORY_NAMES[i]);
            tab.setBackground(i==selectedEmojiCategory
                    ?round(liquidGlassTheme?functionBg:(darkThemeActive()?Color.rgb(65,69,91):Color.rgb(185,191,213)),dp(18))
                    :(liquidGlassTheme?round(functionBg,dp(18)):borderlessSelectableBackground()));
            LinearLayout.LayoutParams tabParams=new LinearLayout.LayoutParams(0,dp(isLandscape()?32:42),1f);
            tabParams.setMargins(dp(1),0,dp(1),0);
            icons.addView(tab,tabParams);
            bindActionKey(tab,()->{
                selectedEmojiCategory=category;
                if(emojiGridAdapter!=null){
                    emojiGridAdapter.items=emojiItemsForCategory(category);
                    emojiGridAdapter.notifyDataSetChanged();
                }
                for(int j=0;j<icons.getChildCount();j++){
                    View child=icons.getChildAt(j);
                    child.setBackground(j==category
                            ?round(liquidGlassTheme?functionBg:(darkThemeActive()?Color.rgb(65,69,91):Color.rgb(185,191,213)),dp(18))
                            :(liquidGlassTheme?round(functionBg,dp(18)):borderlessSelectableBackground()));
                }
            });
        }

        ImageView delete=new ImageView(this);
        delete.setImageResource(R.drawable.ic_keyboard_backspace);
        delete.setColorFilter(ink);delete.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        delete.setBackground(liquidGlassTheme?round(functionBg,dp(10)):borderlessSelectableBackground());
        delete.setContentDescription("Backspace");
        bottom.addView(delete,new LinearLayout.LayoutParams(dp(42),dp(44)));
        delete.setOnTouchListener((view,event)->{
            try{
            if(event.getActionMasked()==MotionEvent.ACTION_DOWN){
                view.setPressed(true);view.setTranslationY(dp(2));stopDeleteRepeat();deletePressed=true;
                deleteDownTime=android.os.SystemClock.uptimeMillis();deleteSelectAllTriggered=false;backspace();
                deleteRepeatTask=new Runnable(){public void run(){
                    if(!deletePressed)return;
                    long held=android.os.SystemClock.uptimeMillis()-deleteDownTime;
                    if(held>=1200){
                        if(!deleteSelectAllTriggered){deleteSelectAllTriggered=true;selectAllText();backspace();}
                    }else if(held>=600){deleteWordBeforeCursor();}else{backspace();}
                    handler.postDelayed(this,held>=600?90:65);
                }};
                handler.postDelayed(deleteRepeatTask,65);return true;
            }
            if(event.getActionMasked()==MotionEvent.ACTION_UP||event.getActionMasked()==MotionEvent.ACTION_CANCEL){
                stopDeleteRepeat();return true;
            }
            return true;
            }catch(Throwable t){logImeFailure("Backspace touch",t);stopDeleteRepeat();view.setPressed(false);view.setTranslationY(0f);return true;}
        });
        panel.addView(bottom,new LinearLayout.LayoutParams(-1,dp(48)));
    }

    private boolean darkThemeActive(){
        return (getResources().getConfiguration().uiMode
                &android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                ==android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    private android.graphics.drawable.Drawable borderlessSelectableBackground(){
        android.util.TypedValue value=new android.util.TypedValue();
        if(getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless,value,true)
                &&value.resourceId!=0)return getDrawable(value.resourceId);
        return new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT);
    }

    private final class EmojiGridAdapter extends RecyclerView.Adapter<EmojiGridAdapter.Holder>{
        private List<String> items;
        EmojiGridAdapter(List<String> values){items=values;}
        final class Holder extends RecyclerView.ViewHolder{
            final EmojiTextView emoji;
            Holder(EmojiTextView view){super(view);emoji=view;}
        }
        @Override public Holder onCreateViewHolder(ViewGroup parent,int viewType){
            EmojiTextView item=new EmojiTextView(MayMiImeService.this);
            item.setTextSize(28);
            item.setIncludeFontPadding(false);
            item.setGravity(Gravity.CENTER);
            item.setTextColor(ink);
            item.setBackground(createKeyBackground(false));
            item.setPadding(0,dp(2),0,dp(2));
            RecyclerView.LayoutParams params=new RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,dp(42));
            params.setMargins(dp(3),dp(1),dp(3),dp(1));
            item.setLayoutParams(params);
            return new Holder(item);
        }
        @Override public void onBindViewHolder(Holder holder,int position){
            String emoji=items.get(position);
            holder.emoji.setText(emoji);
            holder.emoji.setContentDescription(emoji);
            bindActionKey(holder.emoji,()->{
                rememberEmoji(emoji);
                commitEmoji(emoji);
                if(selectedEmojiCategory==0){
                    items=emojiItemsForCategory(0);
                    notifyDataSetChanged();
                }
            });
        }
        @Override public int getItemCount(){return items==null?0:items.size();}
    }

    private void addMyanmarNumberRow(){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER);
        for(String value:MM[0]){
            TextView v=key(value,false,19);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(isLandscape()?landscapeCharacterHeightDp():52),1f);
            p.setMargins(dp(isLandscape()?2:1.5f),0,dp(isLandscape()?2:1.5f),0);row.addView(v,p);
            bindCharacterKey(v,()->typeText(value),value);
        }
        keyboardBodyContainer.addView(row,new LinearLayout.LayoutParams(-1,dp(isLandscape()?landscapeNumberHeightDp():56)));
    }
    private void addMyanmarShiftNumberRow(){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER);
        for(String value:MM_SHIFT[0]){
            TextView v=key(value,false,18);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(isLandscape()?landscapeCharacterHeightDp():52),1f);
            p.setMargins(dp(isLandscape()?2:1.5f),0,dp(isLandscape()?2:1.5f),0);row.addView(v,p);
            bindCharacterKey(v,()->typeText(value),value);
            v.setOnLongClickListener(w->{showAlternates(v,value);return true;});
        }
        keyboardBodyContainer.addView(row,new LinearLayout.LayoutParams(-1,dp(isLandscape()?landscapeNumberHeightDp():56)));
    }
    private void addMyanmarFullRow(String[] values){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER);
        for(String value:values){
            TextView v=key(value,false,19);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(isLandscape()?landscapeCharacterHeightDp():52),1f);
            p.setMargins(dp(isLandscape()?2:1.5f),0,dp(isLandscape()?2:1.5f),0);row.addView(v,p);
            bindCharacterKey(v,()->typeText(value),value);
            v.setOnLongClickListener(w->{showAlternates(v,value);return true;});
        }
        keyboardBodyContainer.addView(row,new LinearLayout.LayoutParams(-1,dp(isLandscape()?landscapeCharacterHeightDp():56)));
    }
    private void addCenteredMyanmarRow(String[] values,int rowIndex){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER);
        boolean shiftedThirdRow=shift&&!english&&!symbols&&rowIndex==2;
        int inset=dp(shiftedThirdRow?12:8);
        row.setPadding(inset,0,inset,0);
        float[] shiftedWeights={1.0f,1.0f,0.90f,0.90f,1.0f,1.35f,0.90f,0.90f,0.90f};
        float shiftedWeightSum=0f;
        if(shiftedThirdRow){
            for(float weight:shiftedWeights)shiftedWeightSum+=weight;
            row.setWeightSum(shiftedWeightSum);
        }
        for(int i=0;i<values.length;i++){
            String value=values[i];
            TextView v=key(value,false,value.codePointCount(0,value.length())>2?15:18);
            if(shiftedThirdRow&&("ဪ".equals(value)||"ဏ္ဍ".equals(value))){
                v.setIncludeFontPadding(false);
                v.setGravity(Gravity.CENTER);
                v.setPadding(0,0,0,0);
            }
            float weight=shiftedThirdRow&&i<shiftedWeights.length?shiftedWeights[i]:1.0f;
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(isLandscape()?landscapeCharacterHeightDp():52),weight);
            p.setMargins(dp(isLandscape()?2:1.5f),0,dp(isLandscape()?2:1.5f),0);row.addView(v,p);
            bindCharacterKey(v,()->typeText(value),value);
            v.setOnLongClickListener(w->{showAlternates(v,value);return true;});
        }
        keyboardBodyContainer.addView(row,new LinearLayout.LayoutParams(-1,dp(isLandscape()?landscapeCharacterHeightDp():56)));
    }
    /**
     * Builds the complete three-row English QWERTY body. Keeping this separate
     * from the four-row Myanmar layout prevents reserved-row spacers and makes
     * every English key row participate in normal WRAP_CONTENT measurement.
     */
    private void buildEnglishKeyboard(){
        // Keep the English key rows in their original position and use only
        // the reserved empty space above them for the always-visible quick panel.
        addInlineSmartQuickPanel();
        addEnglishLetterRow(EN[0],0);
        addEnglishLetterRow(EN[1],1);
        addEnglishActionRow(EN[2]);
    }
    private void addInlineSmartQuickPanel(){
        int keyRowsHeight=dp((isLandscape()?landscapeCharacterHeightDp():52)*3+
                (isLandscape()?landscapeBottomHeightDp():48));
        int available=Math.max(dp(68),fixedBodyHeightPx-keyRowsHeight);

        final int fill=liquidGlassTheme?0xD91B2A40:
                (ink==Color.WHITE?0xE92A3546:0xF2F8FAFE);
        final int stroke=liquidGlassTheme?0x668FCBFF:
                (ink==Color.WHITE?0x555F7897:0x668B9AB0);
        final int primary=liquidGlassTheme?0xFF72B8FF:accent;

        LinearLayout card=new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(7),dp(2),dp(7),dp(2));
        GradientDrawable glass=new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{fill,liquidGlassTheme?0xE51C304A:fill});
        glass.setCornerRadius(dp(13));
        glass.setStroke(Math.max(1,dp(1)),stroke);
        card.setBackground(glass);
        if(liquidGlassTheme)card.setElevation(dp(3));

        LinearLayout header=new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView mark=new TextView(this);
        mark.setText("文");
        mark.setTextColor(primary);
        mark.setTextSize(14);
        mark.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        mark.setGravity(Gravity.CENTER);
        header.addView(mark,new LinearLayout.LayoutParams(dp(22),dp(20)));

        TextView title=new TextView(this);
        title.setText(isEnUi?"Translate":"ဘာသာပြန်");
        title.setTextColor(ink);
        title.setTextSize(11);
        title.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        title.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams titleParams=new LinearLayout.LayoutParams(0,dp(20),1f);
        titleParams.leftMargin=dp(3);
        header.addView(title,titleParams);

        TextView direction=new TextView(this);
        direction.setText(english?"EN  →  MY":"MY  →  EN");
        direction.setTextColor(muted);
        direction.setTextSize(8);
        direction.setGravity(Gravity.CENTER);
        GradientDrawable directionBg=new GradientDrawable();
        directionBg.setColor(liquidGlassTheme?0x334F9CEB:(ink==Color.WHITE?0x334F83C7:0x223D62A8));
        directionBg.setCornerRadius(dp(7));
        direction.setBackground(directionBg);
        direction.setPadding(dp(7),0,dp(7),0);
        header.addView(direction,new LinearLayout.LayoutParams(-2,dp(19)));
        card.addView(header,new LinearLayout.LayoutParams(-1,dp(21)));

        LinearLayout inputRow=new LinearLayout(this);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);
        smartQuickInput=new EditText(this);
        smartQuickInput.setSingleLine(true);
        smartQuickInput.setTextColor(ink);
        smartQuickInput.setHintTextColor(muted);
        smartQuickInput.setTextSize(10);
        smartQuickInput.setHint(isEnUi?"Type or paste text…":"ဘာသာပြန်မယ့်စာသား ရိုက်ထည့်ပါ…");
        smartQuickInput.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        smartQuickInput.setPadding(dp(8),0,dp(8),0);
        GradientDrawable inputBg=new GradientDrawable();
        inputBg.setColor(liquidGlassTheme?0x443E5877:(ink==Color.WHITE?0x553D4B63:Color.WHITE));
        inputBg.setCornerRadius(dp(9));
        inputBg.setStroke(Math.max(1,dp(1)),liquidGlassTheme?0x557FC5FF:(ink==Color.WHITE?0x445D6B80:0x558A96AA));
        smartQuickInput.setBackground(inputBg);
        inputRow.addView(smartQuickInput,new LinearLayout.LayoutParams(0,dp(30),1f));

        TextView translate=new TextView(this);
        translate.setText(isEnUi?"Translate  ↗":"ဘာသာပြန်  ↗");
        translate.setTextColor(Color.WHITE);
        translate.setTextSize(10);
        translate.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        translate.setGravity(Gravity.CENTER);
        translate.setContentDescription(isEnUi?"Translate entered text":"ထည့်ထားသောစာသားကို ဘာသာပြန်ရန်");
        GradientDrawable actionBg=new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{liquidGlassTheme?0xFF438DE0:0xFF526FAE,
                        liquidGlassTheme?0xFF69B9F4:0xFF718DD0});
        actionBg.setCornerRadius(dp(9));
        actionBg.setStroke(Math.max(1,dp(1)),0x55FFFFFF);
        translate.setBackground(actionBg);
        translate.setElevation(dp(1));
        LinearLayout.LayoutParams actionParams=new LinearLayout.LayoutParams(dp(100),dp(30));
        actionParams.leftMargin=dp(5);
        inputRow.addView(translate,actionParams);
        bindActionKey(translate,()->runSmartAi("translate"));
        LinearLayout.LayoutParams rowParams=new LinearLayout.LayoutParams(-1,dp(32));
        rowParams.topMargin=dp(2);
        card.addView(inputRow,rowParams);

        smartQuickStatus=new TextView(this);
        smartQuickStatus.setTextColor(muted);
        smartQuickStatus.setTextSize(8);
        smartQuickStatus.setSingleLine(true);
        smartQuickStatus.setGravity(Gravity.CENTER_VERTICAL);
        smartQuickStatus.setText(isEnUi?"Ready • tap result to insert":
                "အသင့်ဖြစ်ပါပြီ • ရလဒ်ကိုနှိပ်ပြီး စာထည့်ပါ");
        card.addView(smartQuickStatus,new LinearLayout.LayoutParams(-1,dp(12)));
        smartQuickResults=null;

        keyboardBodyContainer.addView(card,new LinearLayout.LayoutParams(-1,available));
    }

    private TextView compactSmartQuickAction(String label,Runnable action){
        TextView button=new TextView(this);
        button.setText(label);button.setTextColor(Color.WHITE);button.setTextSize(10);
        button.setGravity(Gravity.CENTER);button.setSingleLine(true);
        button.setPadding(dp(1),0,dp(1),0);
        button.setBackground(createKeyBackground(true));
        button.setContentDescription(label);
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,-1,1f);
        params.setMargins(dp(2),dp(1),dp(2),dp(1));
        button.setLayoutParams(params);
        bindActionKey(button,action);
        return button;
    }
    private void showSmartShortcutsDialog(){
        JSONArray list=readSmartShortcuts();
        ArrayList<String> labels=new ArrayList<>();
        ArrayList<String> phrases=new ArrayList<>();
        for(int i=0;i<list.length();i++){
            JSONObject item=list.optJSONObject(i);if(item==null)continue;
            String phrase=item.optString("phrase","");if(phrase.isEmpty())continue;
            String trigger=item.optString("trigger","");
            labels.add(trigger.isEmpty()?phrase:trigger+"  →  "+phrase);phrases.add(phrase);
        }
        String[] choices=labels.toArray(new String[0]);
        AlertDialog dialog=new AlertDialog.Builder(this)
                .setTitle(isEnUi?"Text Shortcuts":"စာသားအတိုကောက်များ")
                .setItems(choices,(d,which)->insertSmartText(phrases.get(which)))
                .setPositiveButton(isEnUi?"Add":"အသစ်ထည့်ရန်",(d,w)->showSmartShortcutEditor())
                .setNegativeButton(isEnUi?"Close":"ပိတ်ရန်",null).create();
        dialog.show();
    }
    private void addEnglishLetterRow(String[] values,int rowIndex){
        LinearLayout row=new LinearLayout(this);
        row.setGravity(Gravity.CENTER);
        if(rowIndex==1)row.setPadding(dp(7),0,dp(7),0);
        for(String value:values){
            boolean upper=shift||englishCapsLock;
            String lower=value.toLowerCase(java.util.Locale.ROOT);
            String upperLabel=value.toUpperCase(java.util.Locale.ROOT);
            String display=upper?upperLabel:lower;
            TextView v=key(display,false,19);
            if(englishLetterViews.size()<26){
                int index=englishLetterViews.size();
                englishLetterViews.add(v);englishLowerLabels[index]=lower;englishUpperLabels[index]=upperLabel;
            }
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(isLandscape()?landscapeCharacterHeightDp():52),1f);
            float sideMargin=rowIndex==1?0.5f:1.5f;
            p.setMargins(dp(sideMargin),0,dp(sideMargin),0);
            row.addView(v,p);
            bindCharacterKey(v,()->{
                String out=(shift||englishCapsLock)?upperLabel:lower;
                typeText(out);
                if(shift&&!englishCapsLock){shift=false;lastEnglishShiftTap=0;updateEnglishLetterCase();}
            },display);
            v.setOnLongClickListener(w->{showAlternates(v,value);return true;});
        }
        keyboardBodyContainer.addView(row,new LinearLayout.LayoutParams(-1,dp(isLandscape()?landscapeCharacterHeightDp():52)));
    }
    private void addEnglishActionRow(String[] values){
        LinearLayout row=new LinearLayout(this);
        row.setGravity(Gravity.CENTER);
        addEnglishShiftKey(row);
        for(String value:values){
            boolean upper=shift||englishCapsLock;
            String lower=value.toLowerCase(java.util.Locale.ROOT);
            String upperLabel=value.toUpperCase(java.util.Locale.ROOT);
            String display=upper?upperLabel:lower;
            TextView v=key(display,false,19);
            if(englishLetterViews.size()<26){
                int index=englishLetterViews.size();
                englishLetterViews.add(v);englishLowerLabels[index]=lower;englishUpperLabels[index]=upperLabel;
            }
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(isLandscape()?landscapeCharacterHeightDp():52),1f);
            p.setMargins(dp(isLandscape()?2:1.5f),0,dp(isLandscape()?2:1.5f),0);
            row.addView(v,p);
            bindCharacterKey(v,()->{
                String out=(shift||englishCapsLock)?upperLabel:lower;
                typeText(out);
                if(shift&&!englishCapsLock){shift=false;lastEnglishShiftTap=0;updateEnglishLetterCase();}
            },display);
            v.setOnLongClickListener(w->{showAlternates(v,value);return true;});
        }
        addActionIconKey(row,R.drawable.ic_keyboard_backspace,"Backspace",1.5f,this::backspace);
        View backspace=row.getChildAt(row.getChildCount()-1);
        LinearLayout.LayoutParams backspaceParams=(LinearLayout.LayoutParams)backspace.getLayoutParams();
        backspaceParams.height=ViewGroup.LayoutParams.MATCH_PARENT;
        backspace.setLayoutParams(backspaceParams);
        keyboardBodyContainer.addView(row,new LinearLayout.LayoutParams(-1,dp(isLandscape()?landscapeCharacterHeightDp():52)));
    }
    private void addEnglishShiftKey(LinearLayout row){
        ImageView v=new ImageView(this);v.setImageResource(R.drawable.ic_keyboard_shift);
        v.setColorFilter(englishCapsLock?accent:ink);v.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        v.setBackground(createKeyBackground(true));v.setContentDescription("Shift / Caps Lock");
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.MATCH_PARENT,1.5f);
        p.setMargins(dp(isLandscape()?2:1.5f),0,dp(isLandscape()?2:1.5f),0);row.addView(v,p);
        bindActionKey(v,()->{
            long now=android.os.SystemClock.uptimeMillis();
            if(englishCapsLock){englishCapsLock=false;shift=false;}
            else if(lastEnglishShiftTap>0&&now-lastEnglishShiftTap<=350){englishCapsLock=true;shift=true;}
            else{shift=!shift;}
            lastEnglishShiftTap=now;
            rebuild();
        });
    }
    private void addSymbolNumberRow(){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER);
        String[] values=english
                ?new String[]{"1","2","3","4","5","6","7","8","9","0"}
                :new String[]{"၁","၂","၃","၄","၅","၆","၇","၈","၉","၀"};
        String[] arabic={"1","2","3","4","5","6","7","8","9","0"};
        for(int i=0;i<values.length;i++){
            final String value=values[i];
            final String alternate=arabic[i];
            TextView v=key(value,false,17);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(isLandscape()?landscapeCharacterHeightDp():52),1f);
            p.setMargins(dp(isLandscape()?2:1.5f),0,dp(isLandscape()?2:1.5f),0);row.addView(v,p);
            bindCharacterKey(v,()->typeText(value),value);
            if(!english){
                v.setOnLongClickListener(w->{typeText(alternate);return true;});
            }
        }
        keyboardBodyContainer.addView(row,new LinearLayout.LayoutParams(-1,dp(isLandscape()?landscapeCharacterHeightDp():52)));
    }
    private void addSymbolsActionRow(String[] values){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER);
        int inset=dp(17);row.setPadding(inset,0,inset,0);
        for(String value:values){
            TextView v=key(value,false,17);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(isLandscape()?landscapeCharacterHeightDp():52),1f);
            p.setMargins(dp(isLandscape()?2:1.5f),0,dp(isLandscape()?2:1.5f),0);row.addView(v,p);
            bindCharacterKey(v,()->typeText(value),value);
            v.setOnLongClickListener(w->{showAlternates(v,value);return true;});
        }
        addActionIconKey(row,R.drawable.ic_keyboard_backspace,"Backspace",1.5f,this::backspace);
        keyboardBodyContainer.addView(row,new LinearLayout.LayoutParams(-1,dp(isLandscape()?landscapeCharacterHeightDp():52)));
    }
    private void addMyanmarActionRow(){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER);
        addActionIconKey(row,R.drawable.ic_keyboard_shift,"Shift",1.4f,()->{shift=true;rebuild();});
        for(String value:MM[3]){
            TextView v=key(value,false,19);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(isLandscape()?landscapeCharacterHeightDp():52),1f);
            p.setMargins(dp(isLandscape()?2:1.5f),0,dp(isLandscape()?2:1.5f),0);row.addView(v,p);
            bindCharacterKey(v,()->typeText(value),value);
            v.setOnLongClickListener(w->{showAlternates(v,value);return true;});
        }
        addActionIconKey(row,R.drawable.ic_keyboard_backspace,"Backspace",1.4f,this::backspace);
        keyboardBodyContainer.addView(row,new LinearLayout.LayoutParams(-1,dp(isLandscape()?landscapeCharacterHeightDp():56)));
    }
    private void addMyanmarShiftActionRow(){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER);
        addActionIconKey(row,R.drawable.ic_keyboard_shift,"Shift Active",1.4f,()->{shift=false;rebuild();});
        for(String value:MM_SHIFT[3]){
            TextView v=key(value,false,19);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(isLandscape()?landscapeCharacterHeightDp():52),1f);
            p.setMargins(dp(isLandscape()?2:1.5f),0,dp(isLandscape()?2:1.5f),0);row.addView(v,p);
            bindCharacterKey(v,()->typeText(value),value);
            v.setOnLongClickListener(w->{showAlternates(v,value);return true;});
        }
        addActionIconKey(row,R.drawable.ic_keyboard_backspace,"Backspace",1.4f,this::backspace);
        keyboardBodyContainer.addView(row,new LinearLayout.LayoutParams(-1,dp(isLandscape()?landscapeCharacterHeightDp():56)));
    }
    private void addActionIconKey(LinearLayout row,int icon,String description,float weight,Runnable action){
        ImageView v=new ImageView(this);v.setImageResource(icon);v.setColorFilter(ink);
        v.setScaleType(ImageView.ScaleType.CENTER_INSIDE);v.setBackground(createKeyBackground(true));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.MATCH_PARENT,weight);
        p.setMargins(dp(isLandscape()?2:1.5f),0,dp(isLandscape()?2:1.5f),0);row.addView(v,p);v.setContentDescription(description);
        if("Backspace".equals(description)){
            v.setOnTouchListener((view,event)->{
                try{
                if(event.getActionMasked()==MotionEvent.ACTION_DOWN){
                    stopDeleteRepeat();deletePressed=true;deleteDownTime=android.os.SystemClock.uptimeMillis();backspace();
                    deleteRepeatTask=new Runnable(){public void run(){
                        if(!deletePressed)return;
                        long held=android.os.SystemClock.uptimeMillis()-deleteDownTime;
                        if(held>=600)deleteWordBeforeCursor();else backspace();
                        handler.postDelayed(this,held>=600?90:65);
                    }};
                    handler.postDelayed(deleteRepeatTask,65);return true;
                }
                if(event.getActionMasked()==MotionEvent.ACTION_UP||event.getActionMasked()==MotionEvent.ACTION_CANCEL){view.setPressed(false);view.setTranslationY(0f);stopDeleteRepeat();return true;}
                return true;
                }catch(Throwable t){logImeFailure("Action-row Backspace touch",t);stopDeleteRepeat();view.setPressed(false);view.setTranslationY(0f);return true;}
            });
        }else{
            bindActionKey(v,action);
        }
    }
    private void sendDpadKeyEvents(InputConnection connection,int keyCode){
        if(connection==null)return;
        connection.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,keyCode));
        connection.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,keyCode));
    }

    private void addSpacebarKey(LinearLayout row,String label,float weight,Runnable tapAction){
        TextView v=key(label,true,label.length()>7?11:14);
        v.setContentDescription((isEnUi?"Typing layout: ":"လက်ရှိစာရိုက်ပုံစံ: ")+label+(isEnUi?". Swipe left or right to move the cursor.":"။ ဘယ်ညာပွတ်၍ cursor ရွှေ့ရန်"));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(isLandscape()?landscapeBottomHeightDp():48),weight);
        p.setMargins(dp(isLandscape()?2:1.5f),0,dp(isLandscape()?2:1.5f),0);row.addView(v,p);
        final float[] downX={0f},downY={0f},lastCursorX={0f};
        final boolean[] trackpad={false};
        final float cursorThreshold=dp(18),cursorStep=dp(18);
        v.setOnTouchListener((view,event)->{
            try{
            switch(event.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    downX[0]=event.getX();downY[0]=event.getY();lastCursorX[0]=event.getX();
                    trackpad[0]=false;
                    view.setPressed(true);view.setScaleX(.98f);view.setScaleY(.98f);view.setTranslationY(dp(2));return true;
                case MotionEvent.ACTION_MOVE:
                    float dx=event.getX()-downX[0];
                    if(!trackpad[0]&&Math.abs(dx)>cursorThreshold
                            &&Math.abs(event.getY()-downY[0])<dp(24)){
                        trackpad[0]=true;lastCursorX[0]=downX[0];
                    }
                    if(trackpad[0]){
                        float movement=event.getX()-lastCursorX[0];
                        int steps=(int)(Math.abs(movement)/cursorStep);
                        if(steps>0){
                            InputConnection ic=getCurrentInputConnection();
                            if(ic!=null){
                                int keyCode=movement<0?KeyEvent.KEYCODE_DPAD_LEFT:KeyEvent.KEYCODE_DPAD_RIGHT;
                                for(int i=0;i<steps;i++){
                                    sendDpadKeyEvents(ic,keyCode);
                                    if(vibrationEnabled)view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                                }
                            }
                            lastCursorX[0]+=Math.signum(movement)*steps*cursorStep;
                        }
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    view.setPressed(false);view.setScaleX(1f);view.setScaleY(1f);view.setTranslationY(0f);
                    if(!trackpad[0])tapAction.run();
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    view.setPressed(false);view.setScaleX(1f);view.setScaleY(1f);view.setTranslationY(0f);return true;
                default:return true;
            }
            }catch(Throwable t){logImeFailure("Spacebar touch",t);view.setPressed(false);view.setScaleX(1f);view.setScaleY(1f);view.setTranslationY(0f);safeRebuildAfterFailure();return true;}
        });
    }
    private void addBottomIcon(LinearLayout row,int icon,String description,float weight,Runnable action){
        ImageView v=new ImageView(this);v.setImageResource(icon);v.setColorFilter(ink);
        v.setScaleType(ImageView.ScaleType.CENTER_INSIDE);v.setBackground(createKeyBackground(true));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(isLandscape()?landscapeBottomHeightDp():48),weight);
        p.setMargins(dp(isLandscape()?2:1.5f),0,dp(isLandscape()?2:1.5f),0);row.addView(v,p);v.setContentDescription(description);
        bindActionKey(v,action);
    }
    private void cycleInputMode(){
        switchInputMode(1);
    }
    private void switchInputMode(int direction){
        clearLanguageComposingState();
        
        english=!english;
        paliMode=false;
        symbols=false;shift=false;englishCapsLock=false;lastEnglishShiftTap=0;typedBuffer="";
        rebuild();
    }


    private boolean isDarkToolbarTheme(){
        return liquidGlassTheme || ink==Color.WHITE;
    }

    private GradientDrawable toolbarGlassBackground(boolean selected,boolean capsule){
        // Every non-premium toolbar surface follows the active keyboard theme's
        // actual key/function palette. Liquid Glass alone keeps its premium glass finish.
        if(!liquidGlassTheme){
            int fill=selected?functionBg:keyBg;
            int stroke=selected?accent:(ink==Color.WHITE?0xFF596579:0xFFADB7C7);
            GradientDrawable themed=new GradientDrawable();
            themed.setColor(fill);
            themed.setCornerRadius(dp(capsule?19:17));
            themed.setStroke(Math.max(1,dp(selected?1.25f:1f)),stroke);
            return themed;
        }
        boolean dark=isDarkToolbarTheme();
        final int top,bottom,stroke;
        if(selected){
            // Preserve the original Premium Liquid Glass active-tab finish.
            top=dark?0x805ECFFF:0xFFDBF4FF;
            bottom=dark?0x503B82F6:0xFFB9E7FF;
            stroke=dark?0xE6B9E8FF:0xFF38A9E8;
        }else if(capsule){
            top=dark?0x55FFFFFF:0xFFFFFFFF;
            bottom=dark?0x2ADCEBFF:0xFFE5EDF8;
            stroke=dark?0x88FFFFFF:0xFFB8C7D9;
        }else{
            top=dark?0x48FFFFFF:0xFFFFFFFF;
            bottom=dark?0x25C9D8EE:0xFFEAF1FA;
            stroke=dark?0x70FFFFFF:0xFFB9C8DA;
        }
        GradientDrawable glass=new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,new int[]{top,bottom});
        glass.setCornerRadius(dp(capsule?19:17));
        glass.setStroke(Math.max(1,dp(selected?1.25f:1f)),stroke);
        return glass;
    }

    private Drawable toolbarGlyphDrawable(boolean handwritingIcon,int tint){
        return new ToolbarGlyphDrawable(handwritingIcon,tint,dp(16));
    }

    private final class ToolbarGlyphDrawable extends Drawable{
        private final boolean pen;
        private final int color;
        private final int size;
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        ToolbarGlyphDrawable(boolean pen,int color,int size){
            this.pen=pen;this.color=color;this.size=size;
            paint.setColor(color);paint.setStrokeWidth(1.65f);
            paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStyle(Paint.Style.STROKE);
        }
        @Override public void draw(Canvas canvas){
            Rect b=getBounds();
            if(b.isEmpty())return;
            int save=canvas.save();
            canvas.translate(b.left,b.top);
            canvas.scale((float)b.width()/24f,(float)b.height()/24f);
            paint.setColor(color);
            if(pen){
                Path nib=new Path();
                nib.moveTo(5.0f,18.7f);nib.lineTo(16.9f,6.8f);
                nib.lineTo(20.1f,10.0f);nib.lineTo(8.2f,21.0f);
                nib.close();
                canvas.drawPath(nib,paint);
                canvas.drawLine(5.0f,18.7f,3.8f,22.0f,paint);
                canvas.drawLine(3.8f,22.0f,8.2f,21.0f,paint);
                canvas.drawLine(15.4f,8.3f,18.6f,11.5f,paint);
                canvas.drawLine(13.2f,5.8f,17.5f,3.5f,paint);
            }else{
                paint.setStyle(Paint.Style.FILL);
                paint.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
                paint.setTextSize(15.5f);
                canvas.drawText("A",2.0f,16.7f,paint);
                paint.setStyle(Paint.Style.STROKE);
                canvas.drawLine(13.2f,7.2f,21.0f,7.2f,paint);
                canvas.drawLine(13.2f,11.5f,19.0f,11.5f,paint);
                canvas.drawLine(13.2f,15.8f,21.0f,15.8f,paint);
                canvas.drawCircle(19.0f,20.0f,1.2f,paint);
            }
            canvas.restoreToCount(save);
        }
        @Override public void setAlpha(int alpha){paint.setAlpha(alpha);invalidateSelf();}
        @Override public void setColorFilter(ColorFilter filter){paint.setColorFilter(filter);invalidateSelf();}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
        @Override public int getIntrinsicWidth(){return size;}
        @Override public int getIntrinsicHeight(){return size;}
    }

    // One shared premium tab renderer keeps Burmese and English UI modes visually identical.
    private void configureToolbarTab(LinearLayout tab,TextView label,boolean selected,boolean handwritingIcon){
        tab.setGravity(Gravity.CENTER);
        tab.setOrientation(LinearLayout.HORIZONTAL);
        tab.setBackground(toolbarGlassBackground(selected,false));
        tab.setElevation(dp(selected?5:2.5f));
        tab.setClipToOutline(true);
        tab.setPadding(dp(11),0,dp(11),0);
        label.setGravity(Gravity.CENTER);
        label.setIncludeFontPadding(false);
        label.setTextSize(13.5f);
        label.setMaxLines(1);
        label.setSingleLine(true);
        label.setTextColor(ink);
        if(handwritingIcon)label.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        else applyKeyboardFont(label);
        ImageView icon=new ImageView(this);
        icon.setImageDrawable(toolbarGlyphDrawable(handwritingIcon,ink==Color.WHITE?0xFFE2E8F0:0xFF475569));
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        LinearLayout.LayoutParams iconParams=new LinearLayout.LayoutParams(dp(16),dp(16));
        iconParams.setMargins(0,0,dp(6),0);
        tab.addView(icon,iconParams);
        tab.addView(label,new LinearLayout.LayoutParams(-2,-1));
    }

    private void addPaliFunction(LinearLayout row){
        LinearLayout tab=new LinearLayout(this);
        TextView label=new TextView(this);
        label.setText(isEnUi?"Conjuncts":"ပါဠ်ဆင့်");
        configureToolbarTab(tab,label,paliMode,false);
        row.addView(tab,mainToolbarTabParams());
        tab.setContentDescription(isEnUi?"Open stacked conjuncts":"ပါဠ်ဆင့်စာလုံးများ ဖွင့်ရန်");
        bindActionKey(tab,this::showPaliPanel);
    }
    private void addHandwritingFunction(LinearLayout row){
        LinearLayout tab=new LinearLayout(this);
        TextView label=new TextView(this);
        label.setText(isEnUi?"Handwriting":"လက်ရေး");
        configureToolbarTab(tab,label,handwriting,true);
        row.addView(tab,mainToolbarTabParams());
        tab.setContentDescription(isEnUi?"Handwriting input":"လက်ရေးထည့်သွင်းမှု");
        bindActionKey(tab,()->{exitHandwritingMode();handwriting=true;isHandwritingMode=true;
            handwritingLanguage=english?"en-US":"my";rebuild();});
    }
    private void addSettingsShortcut(LinearLayout row){
        LinearLayout tools=new LinearLayout(this);
        tools.setGravity(Gravity.CENTER);
        tools.setOrientation(LinearLayout.HORIZONTAL);
        tools.setBackground(toolbarGlassBackground(false,true));
        tools.setElevation(dp(3));
        tools.setClipToOutline(true);
        tools.setPadding(dp(2),0,dp(2),0);

        int toolbarIconTint=ink==Color.WHITE?0xFFE2E8F0:0xFF475569;
        FrameLayout clipboardButton=new FrameLayout(this);
        clipboardButton.setBackgroundColor(Color.TRANSPARENT);
        clipboardButton.setContentDescription(isEnUi?"Clipboard history":"ကူးထားသောစာများ");
        ImageView clipboard=new ImageView(this);
        clipboard.setImageResource(R.drawable.ic_clipboard_24);
        clipboard.setColorFilter(toolbarIconTint);
        clipboard.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        clipboardButton.addView(clipboard,new FrameLayout.LayoutParams(dp(20),dp(20),Gravity.CENTER));
        tools.addView(clipboardButton,new LinearLayout.LayoutParams(dp(38),dp(40)));
        clipboardButton.setContentDescription(isEnUi?"Clipboard history":"ကူးထားသောစာများ");
        bindActionKey(clipboardButton,this::showClipboardHistory);

        View divider=new View(this);
        divider.setBackgroundColor(isDarkToolbarTheme()?0x38FFFFFF:0xFF94A3B8);
        tools.addView(divider,new LinearLayout.LayoutParams(Math.max(1,dp(0.8f)),dp(20)));

        FrameLayout button=new FrameLayout(this);
        button.setBackgroundColor(Color.TRANSPARENT);
        button.setContentDescription(isEnUi?"Open keyboard settings":"ကီးဘုတ် ဆက်တင်များ ဖွင့်ရန်");
        ImageView gear=new ImageView(this);
        gear.setImageResource(R.drawable.ic_settings_24);
        gear.setColorFilter(toolbarIconTint);
        gear.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        button.addView(gear,new FrameLayout.LayoutParams(dp(20),dp(20),Gravity.CENTER));
        tools.addView(button,new LinearLayout.LayoutParams(dp(36),dp(38)));

        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(dp(81),dp(40));
        params.setMargins(0,0,0,0);
        row.addView(tools,params);
        bindActionKey(button,()->{
            try{
                Intent intent=new Intent(this,MainActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
                startActivity(intent);
            }catch(Exception ignored){}
        });
    }
    private void handleClipboardChanged(){
        captureClipboardText();
        if(otpEligibleField){
            detectClipboardOtpForCurrentField();
            refreshCandidates();
        }
    }

    private void captureClipboardText(){
        if(serviceDestroyed||clipboardManager==null)return;
        try{
            if(!clipboardManager.hasPrimaryClip())return;
            ClipData clip=clipboardManager.getPrimaryClip();
            if(clip==null||clip.getItemCount()==0)return;
            CharSequence text=clip.getItemAt(0).coerceToText(this);
            if(text==null)return;
            String snippet=text.toString();
            if(snippet.trim().isEmpty())return;
            synchronized(clipboardHistory){
                clipboardHistory.remove(snippet);
                clipboardHistory.add(0,snippet);
                while(clipboardHistory.size()>10)clipboardHistory.remove(clipboardHistory.size()-1);
            }
        }catch(Throwable t){logImeFailure("capture clipboard text",t);}
    }

    private void showClipboardHistory(){
        if(keyboardBodyContainer==null)return;
        captureClipboardText();
        clipboardOpen=!clipboardOpen;
        if(clipboardOpen){
            renderClipboardInlinePanel();
        }else{
            closeClipboardInlinePanel();
        }
    }

    private void renderClipboardInlinePanel(){
        if(keyboardBodyContainer==null)return;
        if(clipboardBodyView!=null&&clipboardBodyView.getParent()==keyboardBodyContainer){
            keyboardBodyContainer.removeView(clipboardBodyView);
        }
        for(int i=0;i<keyboardBodyContainer.getChildCount();i++){
            View child=keyboardBodyContainer.getChildAt(i);
            child.setVisibility(View.GONE);
        }
        LinearLayout card=new LinearLayout(this);
        clipboardBodyView=card;
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.FILL);
        card.setPadding(dp(14),dp(10),dp(14),dp(10));
        GradientDrawable background=liquidGlassTheme
                ?new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0xE64C5B78,0xE619263B})
                :new GradientDrawable();
        if(!liquidGlassTheme)background.setColor(bg);
        background.setCornerRadius(dp(14));
        background.setStroke(Math.max(1,dp(1)),liquidGlassTheme?0x99D9EEFF:(ink==Color.WHITE?0xFF596579:0xFFADB7C7));
        card.setBackground(background);
        if(liquidGlassTheme)card.setElevation(dp(5));

        LinearLayout heading=new LinearLayout(this);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        TextView title=new TextView(this);
        title.setText(isEnUi?"Clipboard History":"ကလစ်ဘုတ် မှတ်တမ်း");
        title.setTextColor(ink);
        title.setTextSize(15);
        title.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        heading.addView(title,new LinearLayout.LayoutParams(0,dp(38),1f));
        TextView close=new TextView(this);
        close.setText("✕");
        close.setTextColor(muted);
        close.setTextSize(18f);
        close.setGravity(Gravity.CENTER);
        close.setIncludeFontPadding(false);
        close.setBackground(createKeyBackground(true));
        heading.addView(close,new LinearLayout.LayoutParams(dp(38),dp(34)));
        close.setOnClickListener(v->closeClipboardInlinePanel());
        card.addView(heading,new LinearLayout.LayoutParams(-1,dp(40)));

        ScrollView scroll=new ScrollView(this);
        scroll.setFillViewport(false);
        LinearLayout items=new LinearLayout(this);
        items.setOrientation(LinearLayout.VERTICAL);
        List<String> snapshot;
        synchronized(clipboardHistory){snapshot=new ArrayList<>(clipboardHistory);}
        if(snapshot.isEmpty()){
            TextView empty=new TextView(this);
            empty.setText(isEnUi?"No copied text yet":"ကူးထားသော စာသား မရှိသေးပါ");
            empty.setTextColor(muted);
            empty.setTextSize(13);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(8),dp(18),dp(8),dp(18));
            items.addView(empty,new LinearLayout.LayoutParams(-1,-2));
        }else{
            for(String snippet:snapshot){
                TextView item=new TextView(this);
                item.setText(snippet);
                item.setTextColor(ink);
                item.setTextSize(13);
                item.setMaxLines(3);
                item.setEllipsize(android.text.TextUtils.TruncateAt.END);
                item.setPadding(dp(11),dp(8),dp(11),dp(8));
                GradientDrawable itemBackground=liquidGlassTheme
                        ?new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                            new int[]{0x665F718D,0x4433425D})
                        :new GradientDrawable();
                if(!liquidGlassTheme)itemBackground.setColor(keyBg);
                itemBackground.setCornerRadius(dp(10));
                itemBackground.setStroke(Math.max(1,dp(1)),liquidGlassTheme?0x77D8E9FF:(ink==Color.WHITE?0xFF596579:0xFFADB7C7));
                item.setBackground(itemBackground);
                if(liquidGlassTheme)item.setElevation(dp(2));
                LinearLayout.LayoutParams itemParams=new LinearLayout.LayoutParams(-1,-2);
                itemParams.setMargins(0,dp(3),0,dp(3));
                items.addView(item,itemParams);
                item.setOnClickListener(v->{
                    InputConnection ic=getCurrentInputConnection();
                    if(ic!=null)ic.commitText(snippet,1);
                    closeClipboardInlinePanel();
                });
            }
        }
        scroll.addView(items,new ScrollView.LayoutParams(-1,-2));
        card.addView(scroll,new LinearLayout.LayoutParams(-1,0,1f));
        keyboardBodyContainer.addView(card,new LinearLayout.LayoutParams(-1,fixedBodyHeightPx));
    }

    private void closeClipboardInlinePanel(){
        clipboardOpen=false;
        if(keyboardBodyContainer==null)return;
        if(clipboardBodyView!=null&&clipboardBodyView.getParent()==keyboardBodyContainer){
            keyboardBodyContainer.removeView(clipboardBodyView);
        }
        clipboardBodyView=null;
        for(int i=0;i<keyboardBodyContainer.getChildCount();i++){
            keyboardBodyContainer.getChildAt(i).setVisibility(View.VISIBLE);
        }
    }


    private void showSmartQuickPanel(){
        if(keyboardBodyContainer==null)return;
        if(smartQuickOpen){closeSmartQuickPanel();return;}
        if(clipboardOpen)closeClipboardInlinePanel();
        smartQuickOpen=true;
        renderSmartQuickPanel();
    }
    private void closeSmartQuickPanel(){
        smartQuickOpen=false;
        if(keyboardBodyContainer==null)return;
        if(smartQuickBodyView!=null&&smartQuickBodyView.getParent()==keyboardBodyContainer)
            keyboardBodyContainer.removeView(smartQuickBodyView);
        smartQuickBodyView=null;smartQuickInput=null;smartQuickResults=null;smartQuickStatus=null;
        for(int i=0;i<keyboardBodyContainer.getChildCount();i++)
            keyboardBodyContainer.getChildAt(i).setVisibility(View.VISIBLE);
    }
    private TextView smartQuickAction(String text,Runnable action){
        TextView button=new TextView(this);
        button.setText(text);button.setTextColor(Color.WHITE);button.setTextSize(12);
        button.setGravity(Gravity.CENTER);button.setSingleLine(true);
        button.setBackground(createKeyBackground(true));
        button.setContentDescription(text);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(36),1f);
        p.setMargins(dp(2),dp(2),dp(2),dp(2));
        bindActionKey(button,action);
        return button;
    }
    private void addSmartQuickRow(LinearLayout parent,String[] labels,Runnable[] actions){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);
        for(int i=0;i<labels.length;i++)row.addView(smartQuickAction(labels[i],actions[i]));
        parent.addView(row,new LinearLayout.LayoutParams(-1,dp(40)));
    }
    private void renderSmartQuickPanel(){
        if(keyboardBodyContainer==null)return;
        if(smartQuickBodyView!=null&&smartQuickBodyView.getParent()==keyboardBodyContainer)
            keyboardBodyContainer.removeView(smartQuickBodyView);
        for(int i=0;i<keyboardBodyContainer.getChildCount();i++)
            keyboardBodyContainer.getChildAt(i).setVisibility(View.GONE);

        final int panelFill=liquidGlassTheme?0xD91B2638:
                (bg==Color.WHITE||bg==0xFFD1D3D9?0xFFF7F8FC:0xF21B202B);
        final int panelStroke=liquidGlassTheme?0x668FCBFF:
                (ink==Color.WHITE?0x554F617A:0x668A96B0);
        final int primary=liquidGlassTheme?0xFF72B8FF:accent;
        final int textColor=ink;
        final int secondary=muted;

        LinearLayout card=new LinearLayout(this);smartQuickBodyView=card;
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(12),dp(8),dp(12),dp(8));
        GradientDrawable background=new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{panelFill,liquidGlassTheme?0xE51A2B42:panelFill});
        background.setCornerRadius(dp(17));
        background.setStroke(Math.max(1,dp(1)),panelStroke);
        card.setBackground(background);
        if(liquidGlassTheme)card.setElevation(dp(5));

        LinearLayout header=new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView icon=new TextView(this);
        icon.setText("文");
        icon.setTextColor(primary);
        icon.setTextSize(19);
        icon.setGravity(Gravity.CENTER);
        icon.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        GradientDrawable iconBg=new GradientDrawable();
        iconBg.setColor(liquidGlassTheme?0x337ABEFF:(ink==Color.WHITE?0x334F83C7:0x223D62A8));
        iconBg.setCornerRadius(dp(10));
        icon.setBackground(iconBg);
        header.addView(icon,new LinearLayout.LayoutParams(dp(34),dp(32)));

        LinearLayout heading=new LinearLayout(this);
        heading.setOrientation(LinearLayout.VERTICAL);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.setPadding(dp(9),0,0,0);
        TextView title=new TextView(this);
        title.setText(isEnUi?"Translate":"ဘာသာပြန်");
        title.setTextColor(textColor);
        title.setTextSize(14);
        title.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        heading.addView(title,new LinearLayout.LayoutParams(-1,-2));
        TextView subtitle=new TextView(this);
        subtitle.setText(isEnUi?"Instant AI translation":"AI ဖြင့် ချက်ချင်းဘာသာပြန်");
        subtitle.setTextColor(secondary);
        subtitle.setTextSize(9);
        heading.addView(subtitle,new LinearLayout.LayoutParams(-1,-2));
        header.addView(heading,new LinearLayout.LayoutParams(0,-1,1f));

        TextView close=new TextView(this);
        close.setText("✕");
        close.setTextColor(secondary);
        close.setTextSize(16);
        close.setGravity(Gravity.CENTER);
        close.setContentDescription(isEnUi?"Close Translate":"ဘာသာပြန်ပိတ်ရန်");
        header.addView(close,new LinearLayout.LayoutParams(dp(32),dp(32)));
        close.setOnClickListener(v->closeSmartQuickPanel());
        card.addView(header,new LinearLayout.LayoutParams(-1,dp(36)));

        smartQuickInput=new EditText(this);
        smartQuickInput.setTextColor(textColor);
        smartQuickInput.setHintTextColor(secondary);
        smartQuickInput.setTextSize(12);
        smartQuickInput.setSingleLine(false);
        smartQuickInput.setMinLines(1);
        smartQuickInput.setMaxLines(2);
        smartQuickInput.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
        smartQuickInput.setHint(isEnUi?"Type or paste text to translate…":"ဘာသာပြန်ချင်တဲ့ စာသားကို ရိုက်ထည့်ပါ…");
        smartQuickInput.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES|InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        smartQuickInput.setPadding(dp(11),dp(6),dp(11),dp(6));
        GradientDrawable inputBg=new GradientDrawable();
        inputBg.setColor(liquidGlassTheme?0x443E5877:(ink==Color.WHITE?0x553D4B63:0xFFFFFFFF));
        inputBg.setCornerRadius(dp(11));
        inputBg.setStroke(Math.max(1,dp(1)),liquidGlassTheme?0x557FC5FF:(ink==Color.WHITE?0x445D6B80:0x558A96AA));
        smartQuickInput.setBackground(inputBg);
        LinearLayout.LayoutParams inputParams=new LinearLayout.LayoutParams(-1,dp(46));
        inputParams.setMargins(0,dp(7),0,dp(6));
        card.addView(smartQuickInput,inputParams);

        TextView translate=new TextView(this);
        translate.setText(isEnUi?"↔   Translate now":"↔   အခု ဘာသာပြန်မယ်");
        translate.setTextColor(Color.WHITE);
        translate.setTextSize(12);
        translate.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        translate.setGravity(Gravity.CENTER);
        translate.setContentDescription(isEnUi?"Translate entered text":"ထည့်ထားသောစာသားကို ဘာသာပြန်ရန်");
        GradientDrawable actionBg=new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{liquidGlassTheme?0xFF438DE0:0xFF526FAE,
                        liquidGlassTheme?0xFF69B9F4:0xFF718DD0});
        actionBg.setCornerRadius(dp(11));
        actionBg.setStroke(Math.max(1,dp(1)),0x55FFFFFF);
        translate.setBackground(actionBg);
        translate.setElevation(dp(2));
        LinearLayout.LayoutParams actionParams=new LinearLayout.LayoutParams(-1,dp(39));
        card.addView(translate,actionParams);
        bindActionKey(translate,()->runSmartAi("translate"));

        smartQuickStatus=new TextView(this);
        smartQuickStatus.setTextColor(secondary);
        smartQuickStatus.setTextSize(9);
        smartQuickStatus.setGravity(Gravity.CENTER_VERTICAL);
        smartQuickStatus.setSingleLine(true);
        smartQuickStatus.setText(isEnUi?
                (english?"English → Burmese":"Burmese → English"):
                (english?"အင်္ဂလိပ် → မြန်မာ":"မြန်မာ → အင်္ဂလိပ်"));
        LinearLayout.LayoutParams statusParams=new LinearLayout.LayoutParams(-1,dp(22));
        statusParams.setMargins(dp(2),dp(2),dp(2),0);
        card.addView(smartQuickStatus,statusParams);

        ScrollView scroll=new ScrollView(this);
        scroll.setFillViewport(false);
        smartQuickResults=new LinearLayout(this);
        smartQuickResults.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(smartQuickResults,new ScrollView.LayoutParams(-1,-2));
        card.addView(scroll,new LinearLayout.LayoutParams(-1,0,1f));

        keyboardBodyContainer.addView(card,new LinearLayout.LayoutParams(-1,fixedBodyHeightPx));
    }

    private void setSmartQuickStatus(String text){
        if(smartQuickStatus!=null){smartQuickStatus.setText(text);smartQuickStatus.setOnClickListener(null);}
    }
    private void addSmartQuickResult(String title,String value,Runnable action){
        if(smartQuickResults==null){
            if(smartQuickStatus!=null){
                smartQuickStatus.setText(title);
                smartQuickStatus.setOnClickListener(v->{if(action!=null)action.run();else insertSmartText(value);});
            }
            return;
        }
        TextView item=new TextView(this);item.setText(title);item.setTextColor(ink);
        item.setTextSize(12);item.setMaxLines(2);item.setPadding(dp(9),dp(7),dp(9),dp(7));
        GradientDrawable bg=new GradientDrawable();bg.setColor(keyBg);
        bg.setCornerRadius(dp(9));bg.setStroke(dp(1),ink==Color.WHITE?0xFF596579:0xFFADB7C7);item.setBackground(bg);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);
        p.setMargins(0,dp(2),0,dp(2));smartQuickResults.addView(item,p);
        item.setOnClickListener(v->{if(action!=null)action.run();else insertSmartText(value);});
    }
    private void insertSmartText(String text){
        InputConnection ic=getCurrentInputConnection();if(ic==null||text==null)return;
        clearPendingPreposed(ic);ic.finishComposingText();safeCommitText(ic,text,1);
        typedBuffer="";playKeySound(AudioManager.FX_KEYPRESS_STANDARD);
    }
    private JSONArray readSmartShortcuts(){
        JSONArray list=new JSONArray();
        try{String raw=keyboardPrefs==null?"[]":keyboardPrefs.getString("smart_text_shortcuts","[]");
            list=new JSONArray(raw==null?"[]":raw);}catch(Exception ignored){}
        return list;
    }
    private void renderSmartShortcuts(){
        if(smartQuickResults==null)return;
        smartQuickResults.removeAllViews();
        JSONArray list=readSmartShortcuts();
        TextView add=new TextView(this);add.setText("＋ Add a text shortcut");
        add.setTextColor(accent);add.setTextSize(13);add.setPadding(dp(8),dp(7),dp(8),dp(7));
        smartQuickResults.addView(add,new LinearLayout.LayoutParams(-1,-2));
        add.setOnClickListener(v->showSmartShortcutEditor());
        if(list.length()==0){addSmartQuickResult("No shortcuts saved yet. Tap + to add one.","",null);return;}
        for(int i=0;i<list.length();i++){
            JSONObject item=list.optJSONObject(i);if(item==null)continue;
            String trigger=item.optString("trigger",""),phrase=item.optString("phrase","");
            if(phrase.isEmpty())continue;
            TextView row=new TextView(this);row.setText((trigger.isEmpty()?"":trigger+"  →  ")+phrase);
            row.setTextColor(ink);row.setTextSize(12);row.setMaxLines(2);
            row.setPadding(dp(9),dp(7),dp(9),dp(7));
            GradientDrawable bg=new GradientDrawable();bg.setColor(keyBg);bg.setCornerRadius(dp(9));
            bg.setStroke(dp(1),ink==Color.WHITE?0xFF596579:0xFFADB7C7);row.setBackground(bg);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(2),0,dp(2));
            smartQuickResults.addView(row,p);row.setOnClickListener(v->insertSmartText(phrase));
            row.setOnLongClickListener(v->{new AlertDialog.Builder(this).setMessage("Delete this shortcut?")
                    .setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->{
                        JSONArray old=readSmartShortcuts(),next=new JSONArray();
                        for(int j=0;j<old.length();j++){JSONObject o=old.optJSONObject(j);
                            if(o!=null&&!(trigger.equals(o.optString("trigger",""))&&phrase.equals(o.optString("phrase",""))))next.put(o);}
                        keyboardPrefs.edit().putString("smart_text_shortcuts",next.toString()).apply();
                        renderSmartShortcuts();
                    }).show();return true;});
        }
    }
    private void showSmartShortcutEditor(){
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(8),dp(4),dp(8),0);
        EditText trigger=new EditText(this);trigger.setSingleLine(true);trigger.setHint("Shortcut (e.g. omw)");
        EditText phrase=new EditText(this);phrase.setHint("Full text to insert");phrase.setMinLines(2);
        box.addView(trigger,new LinearLayout.LayoutParams(-1,dp(48)));
        box.addView(phrase,new LinearLayout.LayoutParams(-1,dp(78)));
        new AlertDialog.Builder(this).setTitle("New text shortcut").setView(box)
            .setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{
                String t=trigger.getText().toString().trim(),p=phrase.getText().toString();
                if(p.trim().isEmpty())return;
                JSONArray list=readSmartShortcuts();JSONObject o=new JSONObject();
                try{o.put("trigger",t);o.put("phrase",p);list.put(o);
                    keyboardPrefs.edit().putString("smart_text_shortcuts",list.toString()).apply();
                    renderSmartShortcuts();}catch(Exception ignored){}
            }).show();
    }
    private void runSmartAi(String mode){
        String prompt=smartQuickInput==null?"":smartQuickInput.getText().toString().trim();
        if(prompt.isEmpty()){setSmartQuickStatus(isEnUi?"Enter some text first":"အရင်ဆုံး စာသားထည့်ပါ");return;}
        String key=keyboardPrefs==null?"":keyboardPrefs.getString("smart_ai_api_key","");
        String endpoint=keyboardPrefs==null?"https://api.openai.com/v1/chat/completions":
                keyboardPrefs.getString("smart_ai_endpoint","https://api.openai.com/v1/chat/completions");
        String model=keyboardPrefs==null?"gpt-4o-mini":keyboardPrefs.getString("smart_ai_model","gpt-4o-mini");
        if(key==null||key.trim().isEmpty()){
            setSmartQuickStatus(isEnUi?"Add an AI API key in Settings → Smart Services":"Settings → Smart Services မှာ AI API Key ထည့်ပါ");return;
        }
        if(endpoint==null||endpoint.trim().isEmpty())endpoint="https://api.openai.com/v1/chat/completions";
        if(model==null||model.trim().isEmpty())model="gpt-4o-mini";
        final String apiUrl=endpoint.trim(),apiKey=key.trim(),modelName=model.trim();
        final String instruction="translate".equals(mode)
                ?"Translate the user's text into "+(english?"Burmese":"English")+". Return only the translation."
                :"Rewrite the user's text to be clear, natural and concise. Preserve the original meaning. Return only the rewritten text.";
        setSmartQuickStatus(isEnUi?"Contacting AI service…":"AI ဝန်ဆောင်မှုကို ချိတ်ဆက်နေပါတယ်…");
        if(smartQuickResults!=null)smartQuickResults.removeAllViews();
        smartQuickExecutor.execute(()->{
            HttpURLConnection connection=null;
            try{
                String target=apiUrl.endsWith("/chat/completions")?apiUrl:
                        (apiUrl.endsWith("/")?apiUrl.substring(0,apiUrl.length()-1):apiUrl)+"/chat/completions";
                connection=(HttpURLConnection)new URL(target).openConnection();
                connection.setRequestMethod("POST");connection.setConnectTimeout(12000);connection.setReadTimeout(20000);
                connection.setDoOutput(true);connection.setRequestProperty("Authorization","Bearer "+apiKey);
                connection.setRequestProperty("Content-Type","application/json; charset=utf-8");
                JSONObject body=new JSONObject();body.put("model",modelName);
                JSONArray messages=new JSONArray();
                messages.put(new JSONObject().put("role","system").put("content",instruction));
                messages.put(new JSONObject().put("role","user").put("content",prompt));
                body.put("messages",messages);body.put("temperature",0.25);
                connection.getOutputStream().write(body.toString().getBytes(StandardCharsets.UTF_8));
                int status=connection.getResponseCode();
                InputStream stream=status>=200&&status<300?connection.getInputStream():connection.getErrorStream();
                StringBuilder response=new StringBuilder();
                try(BufferedReader reader=new BufferedReader(new InputStreamReader(stream,StandardCharsets.UTF_8))){
                    String line;while((line=reader.readLine())!=null)response.append(line);
                }
                if(status<200||status>=300)throw new Exception("AI service HTTP "+status);
                JSONObject root=new JSONObject(response.toString());
                String answer=root.getJSONArray("choices").getJSONObject(0).getJSONObject("message").optString("content","");
                if(answer.trim().isEmpty())throw new Exception("Empty AI response");
                final String result=answer.trim();
                handler.post(()->{setSmartQuickStatus(isEnUi?"Tap the result to insert it":"ရလဒ်ကိုနှိပ်ပြီး စာထည့်နိုင်ပါတယ်");
                    addSmartQuickResult(result,result,null);});
            }catch(Exception e){handler.post(()->setSmartQuickStatus("AI: "+(e.getMessage()==null?"Connection failed":e.getMessage())));}
            finally{if(connection!=null)connection.disconnect();}
        });
    }
    private void searchGiphy(boolean stickers){
        String query=smartQuickInput==null?"":smartQuickInput.getText().toString().trim();
        if(query.isEmpty()){setSmartQuickStatus("Search term ထည့်ပါ");return;}
        String key=keyboardPrefs==null?"":keyboardPrefs.getString("giphy_api_key","");
        if(key==null||key.trim().isEmpty()){setSmartQuickStatus("Settings → Smart Services မှာ GIPHY API Key ထည့်ပါ");return;}
        final String apiKey=key.trim(),term=query;
        setSmartQuickStatus(stickers?"Searching stickers…":"Searching GIFs…");
        if(smartQuickResults!=null)smartQuickResults.removeAllViews();
        smartQuickExecutor.execute(()->{
            HttpURLConnection connection=null;
            try{
                String path=stickers?"stickers/search":"gifs/search";
                String url="https://api.giphy.com/v1/"+path+"?api_key="+URLEncoder.encode(apiKey,"UTF-8")
                        +"&q="+URLEncoder.encode(term,"UTF-8")+"&limit=12&rating=pg";
                connection=(HttpURLConnection)new URL(url).openConnection();
                connection.setConnectTimeout(10000);connection.setReadTimeout(15000);
                if(connection.getResponseCode()!=200)throw new Exception("GIPHY HTTP "+connection.getResponseCode());
                StringBuilder response=new StringBuilder();
                try(BufferedReader reader=new BufferedReader(new InputStreamReader(connection.getInputStream(),StandardCharsets.UTF_8))){
                    String line;while((line=reader.readLine())!=null)response.append(line);
                }
                JSONArray data=new JSONObject(response.toString()).optJSONArray("data");
                ArrayList<String[]> results=new ArrayList<>();
                if(data!=null)for(int i=0;i<data.length();i++){
                    JSONObject item=data.optJSONObject(i);if(item==null)continue;
                    JSONObject images=item.optJSONObject("images");if(images==null)continue;
                    JSONObject fixed=images.optJSONObject("fixed_height");if(fixed==null)fixed=images.optJSONObject("original");
                    String media=fixed==null?"":fixed.optString("url","");
                    String title=item.optString("title",stickers?"Sticker":"GIF");
                    if(!media.isEmpty())results.add(new String[]{title,media});
                }
                handler.post(()->{
                    setSmartQuickStatus(results.isEmpty()?"No results found":"Tap a result to insert the animated image");
                    for(String[] item:results)addSmartQuickResult(item[0],item[1],()->downloadAndInsertMedia(item[1],item[0]));
                });
            }catch(Exception e){handler.post(()->setSmartQuickStatus("GIPHY: "+(e.getMessage()==null?"Search failed":e.getMessage())));}
            finally{if(connection!=null)connection.disconnect();}
        });
    }
    private void downloadAndInsertMedia(String mediaUrl,String title){
        final InputConnection target=getCurrentInputConnection();
        if(Build.VERSION.SDK_INT<25||target==null){
            setSmartQuickStatus("Rich media insertion is unavailable in this editor");
            insertSmartText(mediaUrl);return;
        }
        setSmartQuickStatus("Downloading media…");
        smartQuickExecutor.execute(()->{
            HttpURLConnection connection=null;
            try{
                connection=(HttpURLConnection)new URL(mediaUrl).openConnection();
                connection.setConnectTimeout(10000);connection.setReadTimeout(20000);
                if(connection.getResponseCode()!=200)throw new Exception("Media download failed");
                String type=connection.getContentType();
                String ext=type!=null&&type.contains("webp")?".webp":
                        (mediaUrl.toLowerCase(Locale.ROOT).contains(".png")?".png":".gif");
                File dir=new File(getCacheDir(),"maymi_media");
                if(!dir.exists()&&!dir.mkdirs())throw new Exception("Cache unavailable");
                File saved=new File(dir,UUID.randomUUID().toString()+ext);
                try(InputStream in=connection.getInputStream();FileOutputStream out=new FileOutputStream(saved)){
                    byte[] buffer=new byte[8192];int count;while((count=in.read(buffer))!=-1)out.write(buffer,0,count);
                }
                final Uri uri=Uri.parse("content://com.htookeyboard.media/items/"+saved.getName());
                final String mime=ext.equals(".webp")?"image/webp":(ext.equals(".png")?"image/png":"image/gif");
                handler.post(()->{
                    try{
                        InputContentInfo content=new InputContentInfo(uri,new ClipDescription(title,new String[]{mime}),null);
                        if(!target.commitContent(content,InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION,Bundle.EMPTY)){
                            setSmartQuickStatus("Target app rejected rich media; inserting its link");
                            insertSmartText(mediaUrl);
                        }else setSmartQuickStatus("Media inserted • "+title);
                    }catch(Exception e){
                        setSmartQuickStatus("Media insertion failed; inserting its link");
                        insertSmartText(mediaUrl);
                    }
                });
            }catch(Exception e){
                handler.post(()->{setSmartQuickStatus("Media download failed; inserting its link");insertSmartText(mediaUrl);});
            }finally{if(connection!=null)connection.disconnect();}
        });
    }

    private void addIconFunction(LinearLayout row,int iconResource,String description,Runnable action,float weight){
        ImageView icon=new ImageView(this);
        icon.setImageResource(iconResource);
        icon.setColorFilter(ink);
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        icon.setPadding(dp(5),dp(3),dp(5),dp(3));
        icon.setBackground(createKeyBackground(true));
        icon.setContentDescription(description);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(36),weight);
        p.setMargins(dp(2),0,dp(2),0);
        row.addView(icon,p);
        bindActionKey(icon,action);
    }
    private android.graphics.drawable.Drawable toolbarKeyBackground(){
        return createKeyBackground(true);
    }
    private LinearLayout.LayoutParams mainToolbarTabParams(){
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,dp(42),1f);
        params.setMargins(0,0,dp(6),0);
        return params;
    }
    private void styleToolbarLabel(TextView label){
        label.setGravity(Gravity.CENTER);
        label.setTypeface(Typeface.create(label.getTypeface(),Typeface.BOLD));
        label.setTextSize(14);
        label.setIncludeFontPadding(false);
        label.setPadding(0,0,0,0);
        label.setMaxLines(1);
        label.setSingleLine(true);
    }
    private void addFunction(LinearLayout row,String label,Runnable action,float weight){
        TextView v=key(label,true,13);
        v.setGravity(Gravity.CENTER);
        v.setBackground(createKeyBackground(true));
        styleToolbarLabel(v);
        row.addView(v,mainToolbarTabParams());
        bindActionKey(v,action);
    }
    // One touch owner for each action key; press feedback and execution share
    // this listener so visual feedback can never swallow the action.
    private void logImeFailure(String operation,Throwable error){
        lastImeFailure="operation="+operation+"; "+android.util.Log.getStackTraceString(error);
        android.util.Log.e("MayMiImeService","Recovered from IME failure in "+operation,error);
    }
    String getLastImeFailureForTests(){return lastImeFailure;}
    private void safeRebuildAfterFailure(){
        // Do not replace a usable keyboard with a dead-end "restarting" label.
        // Keep the last rendered controls intact and record the original failure.
        try{
            if(panel!=null){
                panel.setVisibility(View.VISIBLE);
                panel.setEnabled(true);
                panel.requestLayout();
                panel.invalidate();
            }
        }catch(Throwable fallbackError){
            android.util.Log.e("MayMiImeService","Unable to preserve keyboard after IME failure",fallbackError);
        }
    }
    private void runKeyActionSafely(String name,Runnable action){
        try{if(action!=null)action.run();}
        catch(Throwable t){logImeFailure("touch:"+name,t);safeRebuildAfterFailure();}
    }
    private void bindActionKey(View view,Runnable action){
        if(view==null)return;
        // Toolbar controls contain decorative TextView/ImageView children. Bind the
        // same action to each non-interactive descendant so taps on the icon or
        // label are never swallowed before reaching the parent control.
        bindActionKeyTarget(view,action);
        if(view instanceof ViewGroup){
            ViewGroup group=(ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++)bindActionKey(group.getChildAt(i),action);
        }
    }
    private void bindActionKeyTarget(View view,Runnable action){
        view.setOnTouchListener((key,event)->{
            try{
                int type=event.getActionMasked();
                if(type==MotionEvent.ACTION_DOWN){
                    key.setPressed(true);key.setScaleX(.96f);key.setScaleY(.96f);key.setTranslationY(dp(2));
                    if(vibrationEnabled)key.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    playKeySound(AudioManager.FX_KEYPRESS_STANDARD);return true;
                }
                if(type==MotionEvent.ACTION_UP){
                    key.setPressed(false);key.setScaleX(1f);key.setScaleY(1f);key.setTranslationY(0f);
                    runKeyActionSafely(String.valueOf(key.getContentDescription()),action);return true;
                }
                if(type==MotionEvent.ACTION_CANCEL){
                    key.setPressed(false);key.setScaleX(1f);key.setScaleY(1f);key.setTranslationY(0f);
                    hidePreview();return true;
                }
                return true;
            }catch(Throwable t){logImeFailure("bindActionKey",t);safeRebuildAfterFailure();return true;}
        });
    }
    private void bindCharacterKey(View view,Runnable insertAction,String previewText){
        if(view==null)return;
        view.setOnTouchListener((key,event)->{
            try{
            int action=event.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN){
                key.setPressed(true);
                characterKeyUpGate.onDown(previewText);
                if(vibrationEnabled)key.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                playKeySound(AudioManager.FX_KEYPRESS_STANDARD);
                key.setScaleX(.96f);key.setScaleY(.96f);key.setTranslationY(dp(2));
                if(popupEnabled)showPreview(key,previewText);
                return true;
            }
            if(action==MotionEvent.ACTION_UP){
                key.setScaleX(1f);key.setScaleY(1f);key.setTranslationY(0f);key.setPressed(false);
                if(!characterKeyUpGate.accept(previewText)){
                    handler.postDelayed(this::hidePreview,80);
                    return true;
                }
                runKeyActionSafely("character:"+previewText,insertAction);
                handler.postDelayed(this::hidePreview,80);
                return true;
            }
            if(action==MotionEvent.ACTION_CANCEL){
                key.setScaleX(1f);key.setScaleY(1f);
                characterKeyUpGate.reset();
                handler.postDelayed(this::hidePreview,80);
                return true;
            }
            return true;
            }catch(Throwable t){logImeFailure("character touch:"+previewText,t);hidePreview();safeRebuildAfterFailure();return true;}
        });
    }
    private void addKeyRow(String[] keys,int rowIndex,int rowCount){
        LinearLayout row=new LinearLayout(this); row.setGravity(Gravity.CENTER);
        // Gboard-style staggered rows: home row and lower row are progressively inset.
        int inset;
        if(english){
            inset=rowIndex==0?0:(rowIndex==1?dp(7):dp(17));
        }else{
            inset=rowIndex==0?0:(rowIndex==1?dp(4):(rowIndex==2?dp(8):dp(12)));
        }
        row.setPadding(inset,0,inset,0);
        for(String value:keys){
            boolean latin=english;
            boolean upper=latin&&(shift||englishCapsLock)&&value.length()==1;
            String display=upper?value.toUpperCase(java.util.Locale.ROOT):value.toLowerCase(java.util.Locale.ROOT);
            TextView v=key(display,false,latin?17:19);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(isLandscape()?landscapeCharacterHeightDp():52),1f);
            p.setMargins(dp(isLandscape()?2:1.5f),0,dp(isLandscape()?2:1.5f),0); row.addView(v,p);
            if(latin&&value.length()==1&&englishLetterViews.size()<26){
                int letterIndex=englishLetterViews.size();
                englishLetterViews.add(v);
                englishLowerLabels[letterIndex]=value.toLowerCase(java.util.Locale.ROOT);
                englishUpperLabels[letterIndex]=value.toUpperCase(java.util.Locale.ROOT);
            }
            bindCharacterKey(v,()->{
                String out=value;
                if(latin&&(shift||englishCapsLock)&&out.length()==1)out=out.toUpperCase(java.util.Locale.ROOT);
                typeText(out);
                if(latin&&shift&&!englishCapsLock){shift=false;lastEnglishShiftTap=0;updateEnglishLetterCase();}
            },display);
            v.setOnLongClickListener(w->{showAlternates(v,value);return true;});
        }
        keyboardBodyContainer.addView(row,new LinearLayout.LayoutParams(-1,dp(isLandscape()?landscapeCharacterHeightDp():52)));
    }
    private void addBottom(LinearLayout row,String label,float weight,Runnable action){
        TextView v=key(label,true,label.length()>4?12:15);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(isLandscape()?landscapeBottomHeightDp():48),weight);
        p.setMargins(dp(isLandscape()?2:1.5f),0,dp(isLandscape()?2:1.5f),0);row.addView(v,p);
        if("⌫".equals(label)){
            v.setOnTouchListener((view,event)->{
                try{
                int actionType=event.getActionMasked();
                if(actionType==MotionEvent.ACTION_DOWN){
                    stopDeleteRepeat();
                    if(vibrationEnabled)view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    playKeySound(AudioManager.FX_KEYPRESS_STANDARD);
                    view.setPressed(true);view.setScaleX(.96f);view.setScaleY(.96f);view.setTranslationY(dp(2));
                    deletePressed=true;backspace();
                    deleteRepeatTask=()->{
                        if(!deletePressed)return;
                        backspace();handler.postDelayed(deleteRepeatTask,65);
                    };
                    handler.postDelayed(deleteRepeatTask,420);
                    return true;
                }
                if(actionType==MotionEvent.ACTION_UP||actionType==MotionEvent.ACTION_CANCEL){
                    stopDeleteRepeat();view.setPressed(false);view.setScaleX(1f);view.setScaleY(1f);view.setTranslationY(0f);
                    handler.postDelayed(MayMiImeService.this::hidePreview,80);
                    return true;
                }
                return true;
                }catch(Throwable t){logImeFailure("Bottom Backspace touch",t);stopDeleteRepeat();view.setPressed(false);view.setScaleX(1f);view.setScaleY(1f);view.setTranslationY(0f);return true;}
            });
        }else{
            v.setOnTouchListener((view,event)->{
                try{
                int actionType=event.getActionMasked();
                if(actionType==MotionEvent.ACTION_DOWN){
                    if(vibrationEnabled)view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    if("Space".equals(label)||"အကွာအဝေး".equals(label))playKeySound(AudioManager.FX_KEYPRESS_SPACEBAR);
                    else playKeySound(AudioManager.FX_KEYPRESS_STANDARD);
                    view.setPressed(true);view.setScaleX(.96f);view.setScaleY(.96f);view.setTranslationY(dp(2));
                    return true;
                }
                if(actionType==MotionEvent.ACTION_UP){
                    view.setPressed(false);
                    view.setScaleX(1f);view.setScaleY(1f);view.setTranslationY(0f);
                    action.run();
                    return true;
                }
                if(actionType==MotionEvent.ACTION_CANCEL){view.setPressed(false);view.setScaleX(1f);view.setScaleY(1f);view.setTranslationY(0f);hidePreview();}
                return true;
                }catch(Throwable t){logImeFailure("Bottom key touch:"+label,t);stopDeleteRepeat();view.setPressed(false);view.setScaleX(1f);view.setScaleY(1f);view.setTranslationY(0f);safeRebuildAfterFailure();return true;}
            });
        }
    }
    private void addPunctuationBottom(LinearLayout row,String value,float weight){
        addBottom(row,value,weight,()->finishWith(value));
        View keyView=row.getChildAt(row.getChildCount()-1);
        keyView.setOnLongClickListener(v->{showAlternates(v,value);return true;});
    }
    private void stopDeleteRepeat(){
        deletePressed=false;deleteDownTime=0;deleteSelectAllTriggered=false;
        if(deleteRepeatTask!=null){
            handler.removeCallbacks(deleteRepeatTask);
            deleteRepeatTask=null;
        }
    }
    private void deleteWordBeforeCursor(){
        lastTextKeyProcessAt=android.os.SystemClock.uptimeMillis();
        InputConnection ic=getCurrentInputConnection();if(ic==null)return;
        if(hasSelectedText(ic)){
            ic.beginBatchEdit();try{ic.commitText("",1);}finally{ic.endBatchEdit();}
            clearEditingBuffers();refreshCandidates();return;
        }
        CharSequence before=ic.getTextBeforeCursor(24,0);
        if(before==null||before.length()==0)return;
        int end=before.length();
        while(end>0&&Character.isWhitespace(Character.codePointBefore(before,end)))end-=Character.charCount(Character.codePointBefore(before,end));
        while(end>0&&!Character.isWhitespace(Character.codePointBefore(before,end)))end-=Character.charCount(Character.codePointBefore(before,end));
        int count=Character.codePointCount(before,end,before.length());
        if(count>0){
            ic.beginBatchEdit();try{deleteBeforeCodePoints(ic,count);}finally{ic.endBatchEdit();}
            clearEditingBuffers();refreshCandidates();
        }
    }
    private TextView key(String label,boolean function,int size){
        TextView v=new TextView(this); v.setText(label); float targetTextSize=english?19f:21f;
        boolean compactMyanmarLandscape=isLandscape()&&!english;
        if(compactMyanmarLandscape)targetTextSize=14.5f;
        else if(isLandscape()&&size>=16)targetTextSize=16;
        v.setTextSize(targetTextSize);
        v.setTextColor(ink);
        v.setGravity(Gravity.CENTER); v.setSingleLine(true); v.setMaxLines(1);
        v.setEllipsize(null); applyKeyboardFont(v);
        if(liquidGlassTheme){v.setTextColor(0xFFFFFFFF);applyKeyboardFont(v);}
        if(v.getCurrentTextColor()==Color.WHITE){
            v.setShadowLayer(dp(1.5f),0,dp(1.2f),0xB3000000);
        }
        if(compactMyanmarLandscape)v.setPadding(0,0,0,0);
        else v.setPadding(dp(2),0,dp(2),0);
        // Myanmar landscape glyphs use a fixed 14.5sp size to avoid auto-size
        // changing the glyph metrics and clipping tall ascenders/descenders.
        if(!compactMyanmarLandscape){
            androidx.core.widget.TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(
                    v,isLandscape()?16:(english?14:16),isLandscape()?17:(english?19:21),1,android.util.TypedValue.COMPLEX_UNIT_SP);
        }
        v.setGravity(Gravity.CENTER);
        v.setIncludeFontPadding(false); v.setBackground(createKeyBackground(function));
        // Flat surfaces avoid dozens of simultaneous hardware elevation layers.
        // Character keys use bindCharacterKey's single ACTION_UP listener.
        // Action/toolbar keys use their dedicated click or touch handler.
        return v;
    }
    /**
     * Builds a low-cost, three-layer mechanical keycap. The drawable is created
     * once per view/background assignment; no per-frame drawing or animation is used.
     */
    /**
     * Premium-only glass keycap. The face uses layered translucent gradients,
     * a cool spectral rim and a curved specular reflection to create real depth
     * without changing key geometry or adding per-frame animation.
     */
    private final class PremiumLiquidGlassKeyDrawable extends Drawable{
        private final boolean actionKey,pressed;
        private final android.graphics.Paint paint=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF rect=new android.graphics.RectF();
        PremiumLiquidGlassKeyDrawable(boolean actionKey,boolean pressed){
            this.actionKey=actionKey;this.pressed=pressed;
            paint.setStrokeJoin(android.graphics.Paint.Join.ROUND);
            paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
        }
        private void fill(Canvas c,int color,android.graphics.Shader shader,float radius){
            paint.setStyle(android.graphics.Paint.Style.FILL);paint.setColor(color);
            paint.setShader(shader);c.drawRoundRect(rect,radius,radius,paint);paint.setShader(null);
        }
        @Override public void draw(Canvas canvas){
            android.graphics.Rect b=getBounds();if(b.isEmpty())return;
            int save=canvas.save();
            float density=getResources().getDisplayMetrics().density;
            float inset=Math.max(1f,density*.7f),radius=8f*density;
            float pressY=pressed?1.2f*density:0f;
            rect.set(b.left+inset,b.top+inset+pressY,b.right-inset,b.bottom-inset);
            canvas.save();
            android.graphics.Path clip=new android.graphics.Path();
            clip.addRoundRect(rect,radius,radius,android.graphics.Path.Direction.CW);
            canvas.clipPath(clip);
            // Dark sapphire depth beneath the translucent face.
            android.graphics.RectF depth=new android.graphics.RectF(rect);
            depth.offset(0,pressed?1f*density:3.2f*density);
            paint.setStyle(android.graphics.Paint.Style.FILL);
            paint.setShader(new android.graphics.LinearGradient(0,depth.top,0,depth.bottom,
                    new int[]{0xFF24334D,0xFF080D18},null,android.graphics.Shader.TileMode.CLAMP));
            canvas.drawRoundRect(depth,radius,radius,paint);paint.setShader(null);
            // Transparent smoked glass, tinted differently for action keys.
            int top=actionKey?0xA85B9CEB:0x8CFFFFFF;
            int mid=actionKey?0x665C8DCE:0x4A9CCBFF;
            int bottom=actionKey?0x66313D68:0x553A5277;
            fill(canvas,Color.WHITE,new android.graphics.LinearGradient(0,rect.top,0,rect.bottom,
                    new int[]{top,mid,bottom},new float[]{0f,.48f,1f},android.graphics.Shader.TileMode.CLAMP),radius);
            // Subtle lavender/cyan refraction passing through the lower glass.
            android.graphics.RectF spectral=new android.graphics.RectF(rect);
            spectral.inset(1f*density,rect.height()*.53f);
            paint.setStyle(android.graphics.Paint.Style.FILL);
            paint.setShader(new android.graphics.LinearGradient(spectral.left,spectral.top,
                    spectral.right,spectral.bottom,new int[]{0x183E8BFF,0x365F75C9,0x1838D9E8},
                    null,android.graphics.Shader.TileMode.CLAMP));
            canvas.drawRoundRect(spectral,radius*.65f,radius*.65f,paint);paint.setShader(null);
            // Bright upper rim and restrained silver inner edge.
            paint.setStyle(android.graphics.Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f,density));
            paint.setShader(new android.graphics.LinearGradient(rect.left,rect.top,rect.right,rect.top,
                    new int[]{0x66FFFFFF,0xE8FFFFFF,0x6A9DDFFF,0xA8FFFFFF},
                    null,android.graphics.Shader.TileMode.CLAMP));
            canvas.drawRoundRect(rect,radius,radius,paint);paint.setShader(null);
            android.graphics.RectF inner=new android.graphics.RectF(rect);
            inner.inset(1.6f*density,1.6f*density);
            paint.setStrokeWidth(Math.max(.6f,density*.55f));paint.setColor(0x38FFFFFF);
            canvas.drawRoundRect(inner,radius*.78f,radius*.78f,paint);
            // Curved glossy reflection near the top, like a polished glass lens.
            android.graphics.Path shine=new android.graphics.Path();
            shine.moveTo(rect.left+radius*.8f,rect.top+2f*density);
            shine.cubicTo(rect.left+rect.width()*.28f,rect.top-1f*density,
                    rect.right-rect.width()*.25f,rect.top+rect.height()*.12f,
                    rect.right-radius*.65f,rect.top+rect.height()*.27f);
            paint.setStyle(android.graphics.Paint.Style.STROKE);
            paint.setStrokeWidth(1.15f*density);
            paint.setShader(new android.graphics.LinearGradient(rect.left,rect.top,rect.right,rect.top,
                    new int[]{0x00FFFFFF,0xD9FFFFFF,0x48DDF5FF,0x00FFFFFF},
                    null,android.graphics.Shader.TileMode.CLAMP));
            canvas.drawPath(shine,paint);paint.setShader(null);
            // Small cool glints on opposing corners complete the premium glass finish.
            paint.setStyle(android.graphics.Paint.Style.FILL);
            paint.setColor(0x88DDF7FF);
            canvas.drawCircle(rect.left+radius*.7f,rect.top+radius*.55f,Math.max(1f,density*.65f),paint);
            paint.setColor(0x5598BFFF);
            canvas.drawCircle(rect.right-radius*.65f,rect.bottom-radius*.7f,Math.max(1f,density*.55f),paint);
            canvas.restore();
            // Outer lower edge makes the keycap read as a raised glass object.
            paint.setShader(null);paint.setStyle(android.graphics.Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f,density));
            paint.setColor(0x884C638B);
            android.graphics.RectF outer=new android.graphics.RectF(rect);
            outer.offset(0,pressed?0:1.5f*density);
            canvas.drawRoundRect(outer,radius,radius,paint);
            canvas.restoreToCount(save);
        }
        @Override public void setAlpha(int alpha){paint.setAlpha(alpha);invalidateSelf();}
        @Override public void setColorFilter(android.graphics.ColorFilter filter){paint.setColorFilter(filter);invalidateSelf();}
        @Override public int getOpacity(){return android.graphics.PixelFormat.TRANSLUCENT;}
    }
    private android.graphics.drawable.Drawable create3DKeyBackground(
            int baseColor,int lipColor,int topHighlightColor,boolean pressed){
        if(liquidGlassTheme)return new PremiumLiquidGlassKeyDrawable(baseColor==functionBg,pressed);
        final int radius=dp(8);
        final boolean lightMode=ink!=Color.WHITE&&!liquidGlassTheme;
        final boolean actionKey=baseColor==functionBg;
        final int base=lightMode?0xFFA3A8B5:0xFF0D0F14;
        final int faceTop=lightMode?0xFFFFFFFF:(actionKey?0xFF35445F:0xFF34363E);
        final int faceBottom=lightMode?0xFFF2F4F8:(actionKey?0xFF26344B:0xFF252830);
        GradientDrawable depth=new GradientDrawable();
        depth.setColor(base);
        depth.setCornerRadius(radius);
        GradientDrawable face=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{faceTop,faceBottom});
        face.setCornerRadius(radius);
        final int borderWidth=Math.max(2,Math.round(1.2f*getResources().getDisplayMetrics().density));
        final int borderColor=lightMode?0xFF64748B:0xFF5B677D;
        face.setStroke(borderWidth,borderColor);
        LayerDrawable layers=new LayerDrawable(new android.graphics.drawable.Drawable[]{depth,face});
        if(pressed){
            layers.setLayerInset(0,0,dp(2.5f),0,dp(1));
            layers.setLayerInset(1,0,dp(2.5f),0,dp(1));
        }else{
            layers.setLayerInset(0,0,0,0,0);
            layers.setLayerInset(1,0,0,0,dp(3.5f));
        }
        return layers;
    }
    // Clickable controls use Android's native pressed-state dispatch. Avoid installing
    // a second touch listener here because custom key listeners own ACTION_DOWN/UP.
    private int darkenColor(int color,float amount){
        int a=Color.alpha(color);
        int r=Math.max(0,Math.round(Color.red(color)*(1f-amount)));
        int g=Math.max(0,Math.round(Color.green(color)*(1f-amount)));
        int b=Math.max(0,Math.round(Color.blue(color)*(1f-amount)));
        return Color.argb(a,r,g,b);
    }
    private android.graphics.drawable.Drawable createKeyBackground(boolean function){
        int base,lip,highlight;
        if(liquidGlassTheme){
            base=function?0x3D60A5FA:0x3DFFFFFF;
            lip=0x660B101D;
            highlight=0x8CFFFFFF;
        }else if(ink==Color.WHITE){
            base=function?functionBg:0xFF34353A;
            lip=0xFF111216;
            highlight=0x33FFFFFF;
        }else{
            base=function?functionBg:Color.WHITE;
            lip=0xFF9EA3B0;
            highlight=Color.WHITE;
        }
        StateListDrawable states=new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed},
                create3DKeyBackground(base,lip,highlight,true));
        states.addState(new int[]{},create3DKeyBackground(base,lip,highlight,false));
        return states;
    }
    private GradientDrawable liquidPanelBackground(){
        GradientDrawable glass=new GradientDrawable();
        // Opaque-enough smoked tint prevents chat text beneath the IME from
        // competing with key legends while retaining a translucent glass look.
        glass.setColor(0xCC121724);
        glass.setCornerRadius(dp(16));
        glass.setStroke(Math.max(2,Math.round(1.5f*getResources().getDisplayMetrics().density)),0x80FFFFFF);
        return glass;
    }
    /** Rounded keyboard shell with a single crisp outer frame for every theme. */
    private void applyPanelFrame(){
        if(panel==null)return;
        final boolean lightMode=ink!=Color.WHITE&&!liquidGlassTheme;
        final int fill=liquidGlassTheme?0xCC121724:(lightMode?0xFFE2E8F0:0xFF111622);
        final int stroke=liquidGlassTheme?0x80FFFFFF:(lightMode?0xFF94A3B8:0xFF475569);
        GradientDrawable frame=new GradientDrawable();
        frame.setColor(fill);
        float r=dp(16);
        frame.setCornerRadii(new float[]{r,r,r,r,r,r,r,r});
        frame.setStroke(Math.max(2,Math.round(1.5f*getResources().getDisplayMetrics().density)),stroke);
        panel.setBackground(frame);
        panel.setClipToOutline(true);
    }
    private GradientDrawable round(int color,int radius){
        if(liquidGlassTheme&&(color==functionBg||color==Color.rgb(75,101,160)
                ||color==Color.rgb(65,69,91))){
            GradientDrawable glass=new GradientDrawable();
            glass.setColor(0x2660A5FA);
            glass.setCornerRadius(radius);
            glass.setStroke(dp(1),0x4D93C5FD);
            return glass;
        }
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(radius);
        d.setStroke(dp(1),Color.rgb(82,91,108));return d;
    }
    private float safeDisplayDensity(){
        try{
            android.content.res.Resources resources=getResources();
            float density=resources!=null&&resources.getDisplayMetrics()!=null
                    ?resources.getDisplayMetrics().density:2.75f;
            return density>0f&&Float.isFinite(density)?density:2.75f;
        }catch(Throwable ignored){return 2.75f;}
    }
    private int dp(float n){return Math.round(n*safeDisplayDensity());}
    // Keep the 44dp toolbar fully tappable; scale the remaining 289dp stack to fit the screen-height cap.
    private float keyboardHeightScale(){
        android.content.res.Configuration c=getResources().getConfiguration();
        float screenHeightDp=c.screenHeightDp>0?c.screenHeightDp:
                getResources().getDisplayMetrics().heightPixels/getResources().getDisplayMetrics().density;
        boolean landscape=c.orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        float cap=screenHeightDp*(landscape?0.48f:0.36f);
        return Math.min(1f,Math.max(0.45f,(cap-44f)/289f));
    }
    private int fixedBodyHeightPx;
    private float landscapeLayoutScale(){
        if(!isLandscape())return 1f;
        android.content.res.Configuration c=getResources().getConfiguration();
        int h=c.screenHeightDp>0?c.screenHeightDp:Math.round(getResources().getDisplayMetrics().heightPixels/safeDisplayDensity());
        // Preserve 36dp character targets on normal landscape screens; gently compact only on short displays.
        return Math.max(0.82f,Math.min(1f,(h-24f)/376f));
    }
    private int landscapeDp(float value){return Math.max(1,Math.round(value*landscapeLayoutScale()));}
    private int landscapeCharacterHeightDp(){return landscapeDp(36);}
    private int landscapeNumberHeightDp(){return landscapeDp(40);}
    private int landscapeBottomHeightDp(){return landscapeDp(33);}
    private int landscapeGapDp(){return landscapeDp(3);}
    private int keyboardBodyHeightPx(){
        int standardRow=isLandscape()?dp(landscapeCharacterHeightDp()):dp(56);
        int numberRow=isLandscape()?dp(landscapeNumberHeightDp()):standardRow;
        int gap=dp(isLandscape()?landscapeGapDp():4);
        int bottom=dp(isLandscape()?landscapeBottomHeightDp():48);
        return numberRow+standardRow*3+gap*3+bottom;
    }
    private boolean isLandscape(){return getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;}
    private int keyDp(int portraitDp){
        float density=safeDisplayDensity();
        boolean landscape=false;
        try{
            android.content.res.Resources resources=getResources();
            android.content.res.Configuration configuration=resources==null?null:resources.getConfiguration();
            landscape=configuration!=null&&configuration.orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        }catch(Throwable ignored){}
        float scaled=landscape?portraitDp:portraitDp*keyboardHeightScale();
        return Math.max(1,Math.round(scaled*density));
    }
    private int keyDp(float portraitDp){return keyDp(Math.round(portraitDp));}
    private void dismissKeyPopups(){
        if(previewPopup!=null){try{previewPopup.dismiss();}catch(Exception ignored){}}
    }
    private void initializePreviewPopup(){
        if(previewPopup!=null)return;
        TextView bubble=new TextView(this);previewBubble=bubble;applyKeyboardFont(bubble);bubble.setTextSize(27);bubble.setTextColor(liquidGlassTheme?Color.WHITE:Color.rgb(30,31,36));bubble.setGravity(Gravity.CENTER);
        if(liquidGlassTheme){
            GradientDrawable glass=new GradientDrawable();
            glass.setColor(0xB3FFFFFF);
            glass.setCornerRadius(dp(12));glass.setStroke(dp(1),0xCCFFFFFF);bubble.setBackground(glass);
            bubble.setTextColor(Color.WHITE);bubble.setShadowLayer(dp(3),0,dp(1),0xCC000000);
        }else bubble.setBackground(round(keyBg,dp(12)));
        previewPopup=new PopupWindow(bubble,dp(58),dp(62),false);
        previewPopup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));previewPopup.setElevation(dp(8));
        previewPopup.setOnDismissListener(()->{
            if(previewBubble!=null&&previewPopup!=null&&previewPopup.getContentView()!=previewBubble){
                previewPopup.setContentView(previewBubble);
                previewPopup.setFocusable(false);
                previewPopup.setWidth(dp(58));previewPopup.setHeight(dp(62));
            }
        });
    }
    private void showPreview(View anchor,String value){
        if(!popupEnabled||!(anchor instanceof TextView)||!anchor.isAttachedToWindow())return;
        TextView bubble;
        if(previewPopup==null)initializePreviewPopup();
        View popupContent=previewPopup.getContentView();
        if(!(popupContent instanceof TextView))return;
        bubble=(TextView)popupContent;
        bubble.setText(value);
        int popupWidth=dp(58), popupHeight=dp(62);
        previewPopup.setWidth(popupWidth);previewPopup.setHeight(popupHeight);
        // Anchor the preview to the exact key being pressed. Center it over that
        // key and place it immediately above the key, not at a fixed keyboard position.
        try{
            int offsetX=(anchor.getWidth()-popupWidth)/2,offsetY=-anchor.getHeight()-popupHeight;
            if(previewPopup.isShowing())previewPopup.update(anchor,offsetX,offsetY,popupWidth,popupHeight);
            else if(anchor.getWindowToken()!=null)previewPopup.showAsDropDown(anchor,offsetX,offsetY);
        }catch(Exception ignored){}
    }
    private void hidePreview(){if(previewPopup!=null){try{previewPopup.dismiss();}catch(Exception ignored){}}}
    private void showAlternates(View anchor,String base){
        hidePreview();initializePreviewPopup();
        String[] options=alternates(base);
        LinearLayout choices=new LinearLayout(this);choices.setPadding(dp(5),dp(5),dp(5),dp(5));
        choices.setBackground(liquidGlassTheme?round(Color.WHITE,dp(12)):round(keyBg,dp(12)));
        for(String option:options){
            TextView t=new TextView(this);applyKeyboardFont(t);t.setText(option);t.setTextSize(19);t.setTextColor(ink);
            if(liquidGlassTheme)t.setShadowLayer(dp(3),0,dp(1),0xCC000000);
            t.setGravity(Gravity.CENTER);t.setPadding(dp(9),dp(7),dp(9),dp(7));
            choices.addView(t);bindActionKey(t,()->{typeText(option);if(previewPopup!=null&&previewPopup.isShowing())previewPopup.dismiss();});
        }
        previewPopup.setContentView(choices);previewPopup.setFocusable(true);
        previewPopup.setWidth(-2);previewPopup.setHeight(-2);previewPopup.setElevation(dp(9));
        int[] pos=new int[2];anchor.getLocationOnScreen(pos);
        try{if(anchor.isAttachedToWindow()&&anchor.getWindowToken()!=null)previewPopup.showAtLocation(panel,Gravity.NO_GRAVITY,Math.max(0,pos[0]-dp(35)),Math.max(dp(2),pos[1]-dp(62)));}
        catch(Exception ignored){}
    }
    private String[] alternates(String key){
        if(key.equals("၊"))return new String[]{"၊","။"};
        if(key.equals("ေ"))return new String[]{"ေ","ဲ","ံ","ိ","ီ","ု","ူ"};
        if(key.equals("်"))return new String[]{"်","့","း","္"};
        if(key.equals("ိ"))return new String[]{"ိ","ီ","ဲ"};
        if(key.equals("ု"))return new String[]{"ု","ူ","ို"};
        if(key.equals("္"))return PALI;
        if(key.equals("ျ"))return new String[]{"ျ","ြ","ွ","ှ"};
        if(key.equals("က"))return new String[]{"က","ခ","ဂ","ဃ","င"};
        if(key.equals("ဆ"))return new String[]{"ဆ","စ","ဇ","ဈ"};
        if(key.equals("စ"))return new String[]{"စ","ဆ","ဇ","ဈ"};
        if(key.equals("တ"))return new String[]{"တ","ထ","ဒ","ဓ","ဋ","ဌ","ဍ","ဎ","ဏ"};
        if(key.equals("န"))return new String[]{"န","ဏ","ဉ","ည"};
        if(key.equals("မ"))return new String[]{"မ","ပ","ဖ","ဗ","ဘ"};
        if(key.equals("အ"))return new String[]{"အ","ဣ","ဤ","ဥ","ဦ","ဧ","ဩ","ဪ"};
        if(key.equals("၌"))return new String[]{"၌","၍","၎","၏"};
        if(key.equals("သ"))return new String[]{"သ","ဟ","ဠ","ဿ"};
        if(key.equals("လ"))return new String[]{"လ","ဠ"};
        if(key.equals("ရ"))return new String[]{"ရ","ယ","ဝ"};
        if(key.equals("တ"))return new String[]{"တ","ထ","ဒ","ဓ","န"};
        if(key.equals("န"))return new String[]{"န","ဏ","ဉ","ည"};
        if(key.equals("မ"))return new String[]{"မ","ပ","ဖ","ဗ","ဘ"};
        return new String[]{key};
    }
    private void showPaliPanel(){
        
        exitHandwritingMode();
        clearLanguageComposingState();
        paliMode=!paliMode;
        rebuild();
        refreshCandidates();
    }

    private void buildPaliPanel(){
        // Keep the stacked-consonant picker within the same compact IME footprint.
        int targetHeight=dp(352);
        if(keyboardRoot!=null){
            FrameLayout.LayoutParams rootParams=(FrameLayout.LayoutParams)panel.getLayoutParams();
            if(rootParams!=null){
                rootParams.height=targetHeight;
                rootParams.gravity=Gravity.CENTER;
                panel.setLayoutParams(rootParams);
            }
        }
        panel.setPadding(dp(4),0,dp(4),0);
        applyPanelFrame();

        LinearLayout header=new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(4),0,dp(3),0);
        TextView title=new TextView(this);
        title.setText(isEnUi?"Stacked Conjuncts":"ပါဠ်ဆင့် စာလုံးများ");
        title.setTextColor(accent);
        if(liquidGlassTheme)title.setShadowLayer(dp(3),0,dp(1),0xCC000000);
        title.setTextSize(15);
        applyKeyboardFont(title);
        title.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(title,new LinearLayout.LayoutParams(0,-1,1f));

        ImageView keyboard=new ImageView(this);
        keyboard.setImageResource(R.drawable.ic_keyboard_24);
        keyboard.setColorFilter(ink);
        keyboard.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        keyboard.setBackground(createKeyBackground(true));
        keyboard.setContentDescription(isEnUi?"Return to keyboard":"စာရိုက်ရန် ကီးဘုတ်သို့ ပြန်သွားရန်");
        LinearLayout.LayoutParams keyboardParams=new LinearLayout.LayoutParams(dp(38),dp(32));
        header.addView(keyboard,keyboardParams);
        bindActionKey(keyboard,this::closePaliPanel);
        panel.addView(header,new LinearLayout.LayoutParams(-1,dp(38)));

        // Keep the active Pali typing context visible while the conjunct picker is open.
        // Reuse the regular candidate renderer so typed text and Pali suggestions stay in sync.
        candidates=new LinearLayout(this);
        candidates.setGravity(Gravity.CENTER_VERTICAL);
        candidates.setPadding(dp(2),dp(2),dp(2),dp(2));
        candidates.setClipToPadding(false);
        candidates.setClipChildren(false);
        candidates.setBackgroundColor(Color.TRANSPARENT);
        createCandidateSlots();
        panel.addView(candidates,new LinearLayout.LayoutParams(-1,dp(34)));

        RecyclerView grid=new RecyclerView(this);
        grid.setLayoutManager(new GridLayoutManager(this,5));
        grid.setHasFixedSize(true);
        grid.setItemAnimator(null);
        grid.setOverScrollMode(View.OVER_SCROLL_NEVER);
        grid.setClipToPadding(false);
        grid.setPadding(dp(1),dp(3),dp(1),dp(3));
        grid.setAdapter(new PaliConjunctAdapter());
        panel.addView(grid,new LinearLayout.LayoutParams(-1,0,1f));

        LinearLayout bottom=new LinearLayout(this);
        bottom.setGravity(Gravity.CENTER);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setPadding(dp(1),dp(1),dp(1),dp(1));

        TextView symbolsKey=key("?၁၂၃",true,13);
        symbolsKey.setGravity(Gravity.CENTER);
        symbolsKey.setIncludeFontPadding(false);
        applyKeyboardFont(symbolsKey);
        symbolsKey.setContentDescription(isEnUi?"Open symbols":"သင်္ကေတများ ဖွင့်ရန်");
        addPaliBottomView(bottom,symbolsKey,1.65f);
        bindActionKey(symbolsKey,()->{paliMode=false;symbols=true;shift=false;rebuild();});
        addPaliBottomIcon(bottom,R.drawable.ic_keyboard_emoji,isEnUi?"Emoji":"အီမိုဂျီ",1.0f,this::showEmojiPicker);
        addPaliBottomIcon(bottom,R.drawable.ic_keyboard_globe,isEnUi?"Switch language":"ဘာသာစကားပြောင်းရန်",1.0f,this::cycleInputMode);
        TextView space=key("ပါဠိ",true,15);
        applyKeyboardFont(space);
        space.setContentDescription(isEnUi?"Insert space between Pali words":"ပါဠိ စကားလုံးကြား အကွာအဝေး ထည့်ရန်");
        addPaliBottomView(bottom,space,3.2f);
        bindActionKey(space,()->finishWith(" "));
        addPaliPunctuationBottom(bottom,"၊",1.0f);
        addPaliBottomView(bottom,key("။",true,15),1.0f);
        bindActionKey(bottom.getChildAt(bottom.getChildCount()-1),()->finishWith("။"));
        addPaliBottomIcon(bottom,R.drawable.ic_keyboard_backspace,isEnUi?"Backspace":"ဖျက်ရန်",1.4f,this::backspace);
        addPaliBottomIcon(bottom,R.drawable.ic_return_24,isEnUi?"Enter":"ရိုက်သွင်းရန်",1.5f,this::enterAction);
        panel.addView(bottom,new LinearLayout.LayoutParams(-1,dp(48)));
    }

    private void closePaliPanel(){
        clearLanguageComposingState();
        paliMode=false;
        if(keyboardRoot!=null&&panel!=null){
            FrameLayout.LayoutParams params=(FrameLayout.LayoutParams)panel.getLayoutParams();
            if(params!=null){
                params.height=FrameLayout.LayoutParams.WRAP_CONTENT;
                panel.setLayoutParams(params);
            }
        }
        rebuild();
        refreshCandidates();
    }

    private void closePaliPanelToMyanmar(){
        english=false;
        
        symbols=false;
        shift=false;
        englishCapsLock=false;
        closePaliPanel();
    }

    private void addPaliBottomView(LinearLayout row,View view,float weight){
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,dp(isLandscape()?landscapeBottomHeightDp():48),weight);
        params.setMargins(dp(1.5f),0,dp(1.5f),0);
        row.addView(view,params);
    }

    private void addPaliPunctuationBottom(LinearLayout row,String value,float weight){
        TextView punctuation=key(value,true,15);
        addPaliBottomView(row,punctuation,weight);
        bindActionKey(punctuation,()->finishWith(value));
        punctuation.setOnLongClickListener(v->{showAlternates(v,value);return true;});
    }

    private void addPaliBottomIcon(LinearLayout row,int drawable,String description,float weight,Runnable action){
        ImageView icon=new ImageView(this);
        icon.setImageResource(drawable);
        icon.setColorFilter(ink);
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        icon.setPadding(dp(9),dp(8),dp(9),dp(8));
        icon.setBackground(createKeyBackground(true));
        icon.setContentDescription(description);
        addPaliBottomView(row,icon,weight);
        bindActionKey(icon,action);
    }

    private final class PaliConjunctAdapter extends RecyclerView.Adapter<PaliConjunctAdapter.Holder>{
        final class Holder extends RecyclerView.ViewHolder{
            final TextView label;
            Holder(TextView view){super(view);label=view;}
        }
        @Override public Holder onCreateViewHolder(ViewGroup parent,int viewType){
            TextView item=new TextView(MayMiImeService.this);
            item.setTextColor(ink);
            // Keep Pali conjuncts crisp: heavy bold strokes can visually merge
            // virama/medial marks in stacked Myanmar glyphs on some Android fonts.
            applyKeyboardFont(item);
            item.setGravity(Gravity.CENTER);
            item.setSingleLine(true);
            item.setMaxLines(1);
            item.setIncludeFontPadding(true);
            item.setLetterSpacing(0f);
            item.setPadding(dp(2),0,dp(2),0);
            item.setBackground(createKeyBackground(false));
            RecyclerView.LayoutParams params=new RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,dp(50));
            params.setMargins(dp(2),dp(2),dp(2),dp(2));
            item.setLayoutParams(params);
            return new Holder(item);
        }
        @Override public void onBindViewHolder(Holder holder,int position){
            String conjunct=PALI[position];
            // Three-code-point conjuncts need a touch more breathing room.
            int codePoints=conjunct.codePointCount(0,conjunct.length());
            holder.label.setTextSize(codePoints>=3?15.0f:16.0f);
            holder.label.setText(conjunct);
            holder.label.setContentDescription(conjunct);
            bindCharacterKey(holder.label,()->typeText(conjunct),conjunct);
        }
        @Override public int getItemCount(){return PALI.length;}
    }

    private String handwritingModelLanguage(){return "en-US".equals(handwritingLanguage)?"en-US":"my";}
    private void setHandwritingLanguage(String language){
        finishHandwritingInput();handwritingLanguage=language;handwritingModelDownloaded=false;
        closeHandwritingRecognizer();handwritingDownloadTag="";rebuild();
    }
    private String handwritingReadyText(){
        return isEnUi?"Ready for handwriting":"လက်ရေးဖတ်ရန် အသင့်ဖြစ်ပါပြီ";
    }
    private String handwritingClearText(){return isEnUi?"Clear":"ဖျက်ရန်";}
    private void exitHandwritingMode(){
        boolean wasActive=handwriting||isHandwritingMode;
        isHandwritingMode=false;
        handwriting=false;
        if(!wasActive)return;
        recognitionGenerationId++;
        handwritingRequestGate.invalidate();
        handwritingHandler.removeCallbacksAndMessages(null);
        autoCommitRunnable=null;
        handwritingRecognitionPending=false;
        handwritingHasCurrentResult=false;
        InputConnection ic=getCurrentInputConnection();
        try{if(ic!=null)ic.finishComposingText();}catch(Exception ignored){}
        handwritingComposingText="";
        if(handwritingCanvas!=null){handwritingCanvas.clear();handwritingCanvas.setEnabled(false);}
        if(handwritingContainer!=null)handwritingContainer.setVisibility(View.GONE);
        if(panel!=null){
            panel.setVisibility(View.VISIBLE);
            panel.setEnabled(true);
            ViewGroup.LayoutParams lp=panel.getLayoutParams();
            if(lp!=null){lp.height=ViewGroup.LayoutParams.WRAP_CONTENT;panel.setLayoutParams(lp);}
        }
        closeHandwritingRecognizer();
        if(panel!=null)rebuild();
    }

    private TextView handwritingModeButton(String label,boolean selected,Runnable action){
        TextView button=key(label,true,13);
        if(liquidGlassTheme){
            // Match the handwriting language tabs to the Premium Liquid Glass toolbar.
            button.setBackground(toolbarGlassBackground(selected,true));
            button.setElevation(dp(selected?5:2));
            button.setClipToOutline(true);
            button.setPadding(dp(5),0,dp(5),0);
            button.setTextColor(Color.WHITE);
            button.setShadowLayer(dp(2),0,dp(1),0xAA000000);
        }else{
            button.setBackground(round(selected?functionBg:keyBg,dp(8)));
            button.setTextColor(ink);
        }
        bindActionKey(button,action);
        return button;
    }
    private void buildHandwritingPanel(){
        handwritingContainer=new LinearLayout(this);handwritingContainer.setOrientation(LinearLayout.VERTICAL);
        panel.addView(handwritingContainer,new LinearLayout.LayoutParams(-1,dp(352)));
        LinearLayout modes=new LinearLayout(this);
        modes.setGravity(Gravity.CENTER);
        modes.setOrientation(LinearLayout.HORIZONTAL);
        String current=handwritingLanguage;
        TextView mm=handwritingModeButton(isEnUi?"Burmese":"မြန်မာ","my".equals(current),()->setHandwritingLanguage("my"));
        TextView en=handwritingModeButton("English","en-US".equals(current),()->setHandwritingLanguage("en-US"));
        TextView pali=handwritingModeButton(isEnUi?"Pali":"ပါဠိ","pali".equals(current),()->setHandwritingLanguage("pali"));
        for(TextView v:new TextView[]{mm,en,pali}){
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(37),1f);
            p.setMargins(dp(2),keyDp(2),dp(2),keyDp(2));modes.addView(v,p);
        }
        ImageView back=new ImageView(this);
        back.setImageResource(R.drawable.ic_keyboard_24);
        back.setColorFilter(ink);
        back.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        back.setBackground(createKeyBackground(true));
        back.setContentDescription(isEnUi?"Return to keyboard":"မြန်မာကီးဘုတ်သို့ ပြန်ရန်");
        LinearLayout.LayoutParams backParams=new LinearLayout.LayoutParams(dp(38),dp(36));
        backParams.setMargins(dp(2),keyDp(2),dp(2),keyDp(2));
        modes.addView(back,backParams);
        bindActionKey(back,()->{
            exitHandwritingMode();
            english=false;paliMode=false;handwriting=false;
            symbols=false;shift=false;englishCapsLock=false;lastEnglishShiftTap=0;
            rebuild();
        });
        handwritingContainer.addView(modes,new LinearLayout.LayoutParams(-1,dp(42)));

        LinearLayout statusRow=new LinearLayout(this);
        statusRow.setGravity(Gravity.CENTER);
        handwritingProgress=new android.widget.ProgressBar(this,null,android.R.attr.progressBarStyleSmall);
        handwritingProgress.setIndeterminate(true);
        handwritingProgress.setVisibility(View.GONE);
        LinearLayout.LayoutParams progressParams=new LinearLayout.LayoutParams(dp(17),dp(17));
        progressParams.setMargins(0,0,dp(6),0);
        statusRow.addView(handwritingProgress,progressParams);
        handwritingStatus=new TextView(this);applyKeyboardFont(handwritingStatus);
        handwritingStatus.setTextColor(muted);handwritingStatus.setTextSize(12);
        handwritingStatus.setGravity(Gravity.CENTER);handwritingStatus.setSingleLine(true);
        handwritingStatus.setEllipsize(android.text.TextUtils.TruncateAt.END);
        handwritingStatus.setText(handwritingReadyText());
        statusRow.addView(handwritingStatus,new LinearLayout.LayoutParams(0,dp(27),1f));
        handwritingContainer.addView(statusRow,new LinearLayout.LayoutParams(-1,dp(27)));

        handwritingCandidateRow=new LinearLayout(this);
        handwritingCandidateRow.setGravity(Gravity.CENTER);
        handwritingContainer.addView(handwritingCandidateRow,new LinearLayout.LayoutParams(-1,dp(39)));

        handwritingCanvas=new HandwritingCanvasView(this);handwritingCanvas.setEnabled(true);handwritingCanvas.setThemeColors(ink,liquidGlassTheme?0x1FFFFFFF:bg);
        handwritingCanvas.setOnStrokeStartedListener(()->{
            // Keep the current composing text while a multi-stroke character is being drawn.
            cancelHandwritingAutoCommit();
            handwritingRequestGate.invalidate();
            handwritingRecognitionPending=false;
            handwritingHasCurrentResult=false;
            if(handwritingCandidateRow!=null)handwritingCandidateRow.removeAllViews();
            setHandwritingStatus("ရေးနေပါတယ်…");
        });
        handwritingCanvas.setOnStrokeEndedListener(()->{
            // Recognize the complete accumulated ink after every finger lift.
            recognizeHandwriting();
            scheduleHandwritingAutoCommit();
        });
        LinearLayout.LayoutParams canvasParams=new LinearLayout.LayoutParams(-1,0,1);
        canvasParams.setMargins(dp(2),keyDp(3),dp(2),keyDp(3));
        handwritingContainer.addView(handwritingCanvas,canvasParams);

        LinearLayout actions=new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER);
        actions.setClipChildren(false);
        actions.setClipToPadding(false);
        addHandwritingTextAction(actions,handwritingClearText(),1.35f,this::clearHandwritingInput);
        addHandwritingIconAction(actions,R.drawable.ic_undo_24,0.95f,isEnUi?"Undo":"နောက်ပြန်",this::undoHandwritingStroke);
        addHandwritingIconAction(actions,R.drawable.ic_redo_24,0.95f,isEnUi?"Redo":"ရှေ့ပြန်",this::redoHandwritingStroke);
        addHandwritingTextAction(actions,isEnUi?"Space":"အကွာအဝေး",1.85f,this::finishHandwritingAndTypeSpace);
        addHandwritingIconAction(actions,R.drawable.ic_backspace_24,0.95f,isEnUi?"Backspace":"ဖျက်ရန်",this::backspaceHandwriting);
        addHandwritingIconAction(actions,R.drawable.ic_return_24,0.95f,isEnUi?"Enter":"ရိုက်သွင်းရန်",()->{finishHandwritingInput();enterAction();});
        handwritingContainer.addView(actions,new LinearLayout.LayoutParams(-1,dp(isLandscape()?34:44)));
        ensureHandwritingRecognizer();
    }
    private int handwritingActionButtonHeight(){
        return dp(isLandscape()?34:44);
    }
    private void addHandwritingTextAction(LinearLayout row,String label,float weight,Runnable action){
        TextView button=new TextView(this);
        button.setText(label);
        button.setTextColor(ink);
        applyKeyboardFont(button);
        button.setTextSize(13f);
        button.setMaxLines(1);
        button.setSingleLine(true);
        button.setIncludeFontPadding(false);
        button.setEllipsize(null);
        button.setPadding(dp(4),0,dp(4),0);
        button.setGravity(Gravity.CENTER);
        button.setBackground(createKeyBackground(true));
        button.setContentDescription(label);
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,handwritingActionButtonHeight(),weight);
        params.setMargins(dp(2),0,dp(2),0);
        row.addView(button,params);
        bindActionKey(button,action);
    }
    private void addHandwritingIconAction(LinearLayout row,int drawable,float weight,String description,Runnable action){
        FrameLayout key=new FrameLayout(this);
        key.setBackground(createKeyBackground(true));
        key.setContentDescription(description);
        ImageView icon=new ImageView(this);
        icon.setImageResource(drawable);
        icon.setColorFilter(ink);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        FrameLayout.LayoutParams iconParams=new FrameLayout.LayoutParams(dp(20),dp(20),Gravity.CENTER);
        key.addView(icon,iconParams);
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,handwritingActionButtonHeight(),weight);
        params.setMargins(dp(2),0,dp(2),0);
        row.addView(key,params);
        bindActionKey(key,action);
    }
    private void setHandwritingStatus(String message){
        if(message!=null&&isEnUi){
            if(message.contains("ရေးနေပါတယ်"))message="Writing...";
            else if(message.contains("ဖတ်နေပါတယ်"))message="Recognizing handwriting...";
            else if(message.contains("စာလုံးမတွေ့"))message="No text found. Try another stroke.";
            else if(message.contains("ထည့်ပြီးပါပြီ"))message="Added. Keep writing.";
            else if(message.contains("နောက်စာလုံး"))message="Ready for the next word.";
            else if(message.contains("စာရေးရန် အသင့်"))message="Ready to write.";
            else if(message.contains("မဖတ်နိုင်")||message.contains("ဖတ်မရပါ"))message="Could not recognize. Try again.";
        }
        if(handwritingStatus!=null)handwritingStatus.setText(message);
        if(handwritingProgress!=null){
            boolean loading=message!=null && (
                    message.startsWith("Downloading handwriting model")
                    || message.contains("စစ်ဆေးနေပါတယ်")
                    || message.contains("ဒေါင်းလုဒ်လုပ်နေပါတယ်"));
            handwritingProgress.setVisibility(loading?View.VISIBLE:View.GONE);
        }
    }
    private boolean hasValidatedInternetConnection(){
        try{
            ConnectivityManager manager=(ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
            if(manager==null)return false;
            Network network=manager.getActiveNetwork();
            if(network==null)return false;
            NetworkCapabilities capabilities=manager.getNetworkCapabilities(network);
            return capabilities!=null
                    && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
        }catch(SecurityException ignored){
            return false;
        }
    }
    private void activateHandwritingRecognizer(DigitalInkRecognitionModel model,String tag){
        if(serviceDestroyed||!handwriting||!tag.equals(handwritingModelLanguage()))return;
        if(handwritingRecognizer!=null&&handwritingRecognizerClosed)handwritingRecognizer=null;
        try{
            DigitalInkRecognizer next=DigitalInkRecognition.getClient(
                    DigitalInkRecognizerOptions.builder(model).build());
            DigitalInkRecognizer previous=handwritingRecognizer;
            handwritingRecognizer=next;handwritingRecognizerClosed=false;
            handwritingRecognizerTag=tag;
            if(previous!=null && previous!=next)previous.close();
            setHandwritingStatus(handwritingReadyText());
            if(handwritingCanvas!=null&&handwritingCanvas.getStrokeCount()>0){
                recognizeHandwriting();
                scheduleHandwritingAutoCommit();
            }
        }catch(Exception error){
            if(handwritingRecognizer!=null && tag.equals(handwritingRecognizerTag)){
                setHandwritingStatus("Model အသစ် မဖွင့်နိုင်ပါ။ ရှိပြီးသား Model နဲ့ ဆက်သုံးနေပါတယ်။");
            }else{
                setHandwritingStatus("လက်ရေးဖတ်စနစ် စတင်မရပါ။");
            }
        }
    }
    private void ensureHandwritingRecognizer(){
        if(!handwriting || panel==null || serviceDestroyed)return;
        final String tag=handwritingModelLanguage();
        if(tag.equals(handwritingDownloadTag)){
            setHandwritingStatus("လက်ရေးမော်ဒယ် အခြေအနေ စစ်ဆေးနေပါတယ်…");
            return;
        }
        final DigitalInkRecognitionModel model;
        try{
            DigitalInkRecognitionModelIdentifier identifier=
                    DigitalInkRecognitionModelIdentifier.fromLanguageTag(tag);
            if(identifier==null){
                setHandwritingStatus("ဒီဘာသာစကားအတွက် လက်ရေးမော်ဒယ် မတွေ့ပါ။");
                return;
            }
            model=DigitalInkRecognitionModel.builder(identifier).build();
        }catch(MlKitException error){
            setHandwritingStatus("လက်ရေးမော်ဒယ် ရွေးချယ်လို့ မရပါ။");
            return;
        }

        handwritingModel=model;
        handwritingModelTag=tag;
        handwritingDownloadTag=tag;
        final RemoteModelManager manager=RemoteModelManager.getInstance();
        setHandwritingStatus("လက်ရေးမော်ဒယ် ရှိ/မရှိ စစ်ဆေးနေပါတယ်…");

        // Check the local model first so an already-installed model remains usable offline.
        manager.isModelDownloaded(model)
            .addOnSuccessListener(downloaded->{
                if(serviceDestroyed || !handwriting || !tag.equals(handwritingDownloadTag)
                        || !tag.equals(handwritingModelLanguage()))return;
                if(Boolean.TRUE.equals(downloaded)){
                    handwritingModelDownloaded=true;
                    activateHandwritingRecognizer(model,tag);
                    if(!hasValidatedInternetConnection()){
                        handwritingDownloadTag="";
                        setHandwritingStatus("လက်ရေးမော်ဒယ် အသင့်ရှိပါတယ်။ အင်တာနက်မရှိလည်း ဆက်သုံးနိုင်ပါတယ်။");
                        return;
                    }
                    // Keep the working local recognizer active while checking for a model update.
                    setHandwritingStatus("လက်ရေးဖတ်နိုင်ပါပြီ။ မော်ဒယ်အသစ် ရှိ/မရှိ စစ်ဆေးနေပါတယ်…");
                    manager.download(model,new DownloadConditions.Builder().build())
                        .addOnSuccessListener(done->{
                            if(serviceDestroyed || !handwriting || !tag.equals(handwritingDownloadTag)
                                    || !tag.equals(handwritingModelLanguage()))return;
                            handwritingDownloadTag="";
                            handwritingModelDownloaded=true;
                            activateHandwritingRecognizer(model,tag);
                        })
                        .addOnFailureListener(error->{
                            if(serviceDestroyed || !tag.equals(handwritingDownloadTag))return;
                            handwritingDownloadTag="";
                            if(tag.equals(handwritingRecognizerTag) && handwritingRecognizer!=null)
                                setHandwritingStatus("Update မရသေးပါ။ ရှိပြီးသား Model နဲ့ ဆက်သုံးနိုင်ပါတယ်။");
                            else
                                setHandwritingStatus("Model update မရပါ။ အင်တာနက်ပြန်စစ်ပေးပါ။");
                        });
                    return;
                }
                handwritingModelDownloaded=false;
                if(!hasValidatedInternetConnection()){
                    handwritingDownloadTag="";
                    setHandwritingStatus("Offline model not downloaded yet—connect to internet once to download");
                    return;
                }
                setHandwritingStatus("Downloading handwriting model...");
                manager.download(model,new DownloadConditions.Builder().build())
                    .addOnSuccessListener(done->{
                        if(serviceDestroyed || !handwriting || !tag.equals(handwritingDownloadTag)
                                || !tag.equals(handwritingModelLanguage()))return;
                        handwritingDownloadTag="";
                        activateHandwritingRecognizer(model,tag);
                    })
                    .addOnFailureListener(error->{
                        if(serviceDestroyed || !tag.equals(handwritingDownloadTag))return;
                        handwritingDownloadTag="";
                        handwritingModelDownloaded=false;
                        if(!hasValidatedInternetConnection())
                            setHandwritingStatus("Offline model not downloaded yet—connect to internet once to download");
                        else
                            setHandwritingStatus("လက်ရေးမော်ဒယ် ဒေါင်းလုဒ် မအောင်မြင်ပါ။ ထပ်စမ်းကြည့်ပါ။");
                    });
            })
            .addOnFailureListener(error->{
                if(serviceDestroyed || !tag.equals(handwritingDownloadTag))return;
                handwritingDownloadTag="";
                if(tag.equals(handwritingRecognizerTag) && handwritingRecognizer!=null)
                    setHandwritingStatus("လက်ရှိ Model နဲ့ ဆက်သုံးနိုင်ပါတယ်။ Update စစ်ဆေးမှု မအောင်မြင်ပါ။");
                else if(!hasValidatedInternetConnection()){
                    handwritingModelDownloaded=false;
                    setHandwritingStatus("Offline model not downloaded yet—connect to internet once to download");
                }
                else
                    setHandwritingStatus("လက်ရေးမော်ဒယ် အခြေအနေ စစ်ဆေးမရပါ။ အင်တာနက်ပြန်စစ်ပါ။");
            });
    }
    private int paliCandidateScore(String candidate){
        return PaliCandidateRanker.score(candidate,paliWords,paliLoaded);
    }
    private boolean handwritingLanguageModelMatches(){
        return handwritingRecognizer!=null
                && handwritingRecognizerTag.equals(handwritingModelLanguage());
    }
    private void cancelHandwritingAutoCommit(){
        if(autoCommitRunnable!=null){handwritingHandler.removeCallbacks(autoCommitRunnable);autoCommitRunnable=null;}
    }
    private void cancelPendingHandwritingRecognition(){
        handwritingRequestGate.invalidate();handwritingRecognitionPending=false;
    }
    private void closeHandwritingRecognizer(){
        if(handwritingRecognizer!=null){try{handwritingRecognizer.close();}catch(Exception ignored){}handwritingRecognizer=null;}
        handwritingRecognizerClosed=true;handwritingRecognizerTag="";
    }
    private void scheduleHandwritingAutoCommit(){
        cancelHandwritingAutoCommit();
        autoCommitRunnable=this::checkHandwritingAutoCommit;
        handwritingHandler.postDelayed(autoCommitRunnable,1200);
    }
    private void checkHandwritingAutoCommit(){
        if(!handwriting || handwritingCanvas==null || handwritingCanvas.getStrokeCount()==0){
            autoCommitRunnable=null;
            return;
        }
        // Recognition can take longer than the debounce window on first use.
        // Never commit until the latest ink has a corresponding result.
        if(handwritingRecognitionPending){
            handwritingHandler.postDelayed(autoCommitRunnable,150);
            return;
        }
        autoCommitRunnable=null;
        if(handwritingHasCurrentResult)finishHandwritingInput();
    }
    private void finishHandwritingInput(){
        cancelHandwritingAutoCommit();
        handwritingRequestGate.invalidate();
        handwritingRecognitionPending=false;
        InputConnection ic=getCurrentInputConnection();
        if(ic!=null && !handwritingComposingText.isEmpty())ic.finishComposingText();
        handwritingComposingText="";
        handwritingHasCurrentResult=false;
        if(handwritingCanvas!=null)handwritingCanvas.clear();
        if(handwritingCandidateRow!=null)handwritingCandidateRow.removeAllViews();
        setHandwritingStatus("နောက်စာလုံး ဆက်ရေးနိုင်ပါပြီ။");
    }
    private void clearHandwritingInput(){
        cancelHandwritingAutoCommit();
        handwritingRequestGate.invalidate();
        handwritingRecognitionPending=false;
        InputConnection ic=getCurrentInputConnection();
        if(ic!=null && !handwritingComposingText.isEmpty()){
            ic.setComposingText("",1);
            ic.finishComposingText();
        }
        handwritingComposingText="";
        handwritingHasCurrentResult=false;
        if(handwritingCanvas!=null)handwritingCanvas.clear();
        if(handwritingCandidateRow!=null)handwritingCandidateRow.removeAllViews();
        setHandwritingStatus("စာရေးရန် အသင့်ဖြစ်ပါပြီ။");
    }
    private void undoHandwritingStroke(){
        if(handwritingCanvas==null)return;
        cancelHandwritingAutoCommit();
        handwritingRequestGate.invalidate();
        handwritingRecognitionPending=false;
        handwritingHasCurrentResult=false;
        handwritingCanvas.undo();
        if(handwritingCanvas.getStrokeCount()>0){
            setHandwritingStatus("နောက်ဆုံးမျဉ်းကြောင်းကို ပြန်ဖျက်ပြီးပါပြီ။ ပြန်ဖတ်နေပါတယ်…");
            recognizeHandwriting();
            scheduleHandwritingAutoCommit();
        }else{
            InputConnection ic=getCurrentInputConnection();
            if(ic!=null&&!handwritingComposingText.isEmpty()){
                ic.setComposingText("",1);
                ic.finishComposingText();
            }
            handwritingComposingText="";
            if(handwritingCandidateRow!=null)handwritingCandidateRow.removeAllViews();
            setHandwritingStatus("နောက်ဆုံးမျဉ်းကြောင်းကို ဖျက်ပြီးပါပြီ။");
        }
    }
    private void redoHandwritingStroke(){
        if(handwritingCanvas==null)return;
        cancelHandwritingAutoCommit();handwritingRequestGate.invalidate();
        handwritingRecognitionPending=false;handwritingHasCurrentResult=false;
        handwritingCanvas.redo();
        if(handwritingCanvas.getStrokeCount()>0){
            recognizeHandwriting();scheduleHandwritingAutoCommit();
        }else setHandwritingStatus(handwritingReadyText());
    }
    private void finishHandwritingAndTypeSpace(){
        finishHandwritingInput();
        typeText(" ");
    }
    private void backspaceHandwriting(){
        if(!handwritingComposingText.isEmpty() || (handwritingCanvas!=null&&handwritingCanvas.getStrokeCount()>0)){
            clearHandwritingInput();
            return;
        }
        backspace();
    }
    private void recognizeHandwriting(){
        if(handwritingCanvas==null || handwritingCanvas.getStrokeCount()==0)return;
        if(!handwritingModelDownloaded || handwritingRecognizer==null || handwritingRecognizerClosed || !handwritingLanguageModelMatches()){
            handwritingHasCurrentResult=false;handwritingRecognitionPending=false;
            ensureHandwritingRecognizer();
            if(!hasValidatedInternetConnection()&&!handwritingModelDownloaded)
                setHandwritingStatus("Offline model not downloaded yet—connect to internet once to download");
            else setHandwritingStatus("လက်ရေးမော်ဒယ် အသင့်ဖြစ်လာတာနဲ့ အလိုအလျောက် ဖတ်ပေးပါမယ်။");
            return;
        }
        setHandwritingStatus("လက်ရေးကို ဖတ်နေပါတယ်…");
        final int requestId=handwritingRequestGate.begin();
        final int generation=++recognitionGenerationId;
        final DigitalInkRecognizer requestRecognizer=handwritingRecognizer;
        final String requestLanguage=handwritingModelLanguage();
        final HandwritingCanvasView requestCanvas=handwritingCanvas;
        final LinearLayout requestCandidateRow=handwritingCandidateRow;
        final Ink ink=requestCanvas.getInk();
        handwritingRecognitionPending=true;
        handwritingHasCurrentResult=false;
        try{requestRecognizer.recognize(ink)
            .addOnSuccessListener(result->{
                if(generation!=recognitionGenerationId || !handwritingRequestGate.isCurrent(requestId) || !handwriting
                        || !requestLanguage.equals(handwritingModelLanguage())
                        || requestCanvas!=handwritingCanvas
                        || requestCandidateRow!=handwritingCandidateRow)return;
                handwritingRecognitionPending=false;
                List<String> rawCandidates=new ArrayList<>();
                for(int candidateIndex=0;candidateIndex<result.getCandidates().size();candidateIndex++){
                    rawCandidates.add(result.getCandidates().get(candidateIndex).getText());
                }
                List<String> words=HandwritingCandidates.normalize(rawCandidates,5);
                if("pali".equals(handwritingLanguage) && words.size()>1){
                    Collections.sort(words,(a,b)->Integer.compare(paliCandidateScore(b),paliCandidateScore(a)));
                }
                if(words.isEmpty()){
                    handwritingHasCurrentResult=false;
                    setHandwritingStatus("စာလုံးမတွေ့ပါ။ နောက်ထပ်မျဉ်းကြောင်း ဆွဲကြည့်ပါ။");
                    return;
                }
                // Live composing preview replaces the previous prediction instead of appending.
                handwritingComposingText=words.get(0);
                InputConnection ic=getCurrentInputConnection();
                try{if(ic!=null)ic.setComposingText(handwritingComposingText,1);}catch(Exception ignored){}
                handwritingHasCurrentResult=true;
                showHandwritingCandidates(words);
            })
            .addOnFailureListener(error->{
                if(generation==recognitionGenerationId && handwritingRequestGate.isCurrent(requestId) && handwriting
                        && requestLanguage.equals(handwritingModelLanguage())
                        && requestCanvas==handwritingCanvas
                        && requestCandidateRow==handwritingCandidateRow){
                    handwritingRecognitionPending=false;
                    handwritingHasCurrentResult=false;
                    setHandwritingStatus("မဖတ်နိုင်သေးပါ။ ဆက်ရေးကြည့်ပါ။");
                }
            });
        }catch(Exception error){if(generation==recognitionGenerationId){handwritingRecognitionPending=false;setHandwritingStatus("လက်ရေးဖတ်မရပါ။ ပြန်ရေးကြည့်ပါ။");}}
    }
    private void showHandwritingCandidates(List<String> words){
        if(handwritingCandidateRow==null)return;
        handwritingCandidateRow.removeAllViews();
        int count=Math.min(5,words.size());
        if(count==0){setHandwritingStatus("စာလုံးမတွေ့ပါ။ ထပ်ရေးကြည့်ပါ။");return;}
        setHandwritingStatus("အလိုအလျောက် ဖတ်ပြီးပါပြီ။ မှန်တဲ့စာလုံးကို ရွေးနိုင်ပါတယ်။");
        for(int i=0;i<count;i++){
            final String value=words.get(i);
            TextView option=key(value,false,17);
            boolean darkCandidates=ink==Color.WHITE;
            option.setTextColor(ink);
            applyKeyboardFont(option);
            if(liquidGlassTheme)option.setShadowLayer(dp(3),0,dp(1),0xCC000000);
            option.setGravity(Gravity.CENTER);
            option.setSingleLine(true);
            GradientDrawable candidateSurface=new GradientDrawable();
            candidateSurface.setColor(liquidGlassTheme?0x26FFFFFF:keyBg);
            candidateSurface.setCornerRadius(dp(10));
            candidateSurface.setStroke(dp(1),liquidGlassTheme?0x73FFFFFF:(darkCandidates?0xFF596579:0xFFADB7C7));
            option.setBackground(candidateSurface);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(36),1);
            p.setMargins(dp(2),dp(1),dp(2),dp(1));
            handwritingCandidateRow.addView(option,p);
            bindActionKey(option,()->{
                cancelHandwritingAutoCommit();
                handwritingRequestGate.invalidate();
                handwritingRecognitionPending=false;
                InputConnection ic=getCurrentInputConnection();
                if(ic!=null){
                    ic.setComposingText(value,1);
                    ic.finishComposingText();
                }
                handwritingComposingText="";
                handwritingHasCurrentResult=false;
                if(handwritingCanvas!=null)handwritingCanvas.clear();
                if(handwritingCandidateRow!=null)handwritingCandidateRow.removeAllViews();
                setHandwritingStatus("ထည့်ပြီးပါပြီ။ ဆက်ရေးနိုင်ပါတယ်။");
            });
        }
    }
    private boolean hasInternetConnection(){
        ConnectivityManager manager=(ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
        if(manager==null)return false;
        Network network=manager.getActiveNetwork();
        if(network==null)return false;
        NetworkCapabilities capabilities=manager.getNetworkCapabilities(network);
        return capabilities!=null&&capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                &&capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }
    @Override public void onDestroy(){
        recognitionGenerationId++;
        handwritingHandler.removeCallbacksAndMessages(null);
        handler.removeCallbacksAndMessages(null);
        autoCommitRunnable=null;
        cancelPendingHandwritingRecognition();
        handwritingDownloadTag="";
        serviceDestroyed=true;
        
        if(activeInstance!=null&&activeInstance.get()==this)activeInstance.clear();
        activeInstance=null;
        if(keyboardPrefs!=null&&preferenceListener!=null)keyboardPrefs.unregisterOnSharedPreferenceChangeListener(preferenceListener);
        clearClipboardOtp();if(smsOtpExpiryRunnable!=null)handler.removeCallbacks(smsOtpExpiryRunnable);pendingInlineSuggestions.clear();inlineSuggestionsGeneration++;
        if(clipboardManager!=null&&clipboardListener!=null)clipboardManager.removePrimaryClipChangedListener(clipboardListener);
        clipboardHistory.clear();
        handwritingRequestGate.invalidate();
        stopDeleteRepeat();
        emojiPicker=false;emojiRecyclerView=null;emojiGridAdapter=null;
        
        dismissKeyPopups();
        closeHandwritingRecognizer();
        dictionaryRequestSequence.incrementAndGet();
        latestQueryId.incrementAndGet();
        suggestionHandler.removeCallbacksAndMessages(null);
        suggestionExecutor.shutdownNow();
        dictionaryExecutor.shutdownNow();
        smartQuickExecutor.shutdownNow();
        if(assetDictionaryDb!=null){assetDictionaryDb=null;}
        super.onDestroy();
    }

    // API 24 added deleteSurroundingTextInCodePoints. Keep API 23 support
    // by converting the requested code-point count to UTF-16 code units.
    @android.annotation.TargetApi(24)
    private void deleteBeforeCodePointsApi24(InputConnection ic,int codePointCount){
        ic.deleteSurroundingTextInCodePoints(codePointCount,0);
    }
    private void deleteBeforeCodePoints(InputConnection ic,int codePointCount){
        if(codePointCount<=0)return;
        if(android.os.Build.VERSION.SDK_INT>=24){
            deleteBeforeCodePointsApi24(ic,codePointCount);
            return;
        }
        CharSequence before=ic.getTextBeforeCursor(codePointCount*2,0);
        int utf16Length=codePointCount;
        if(before!=null){
            int available=Character.codePointCount(before,0,before.length());
            int take=Math.min(codePointCount,available);
            utf16Length=0;
            int index=before.length();
            for(int i=0;i<take;i++){
                int cp=Character.codePointBefore(before,index);
                index-=Character.charCount(cp);
            }
            utf16Length=before.length()-index;
        }
        ic.deleteSurroundingText(utf16Length,0);
    }
    private static boolean isMyanmarBaseChar(char c){
        return (c>='\u1000'&&c<='\u102A')||c=='\u103F';
    }
    private static boolean isMyanmarBaseKey(String value){
        return value!=null&&value.length()==1&&isMyanmarBaseChar(value.charAt(0));
    }
    private void appendMyanmarComposingText(String value,InputConnection ic){
        if(value==null||value.isEmpty())return;
        int cp=value.codePointAt(0);
        boolean startsNewSyllable=MyanmarDirectCommitPolicy.startsNewSyllable(
                activeSyllableBuilder,value,hasPendingThawetho);
        if(startsNewSyllable){
            // The previous syllable is already committed. Never keep it in the
            // replacement window for the next syllable.
            activeSyllableBuilder.setLength(0);
            typedBuffer="";
            activeWordBuffer.setLength(0);
        }
        int prevLen=activeSyllableBuilder.length();
        String preservedPrefix=null;
        if(MyanmarDirectCommitPolicy.shouldPromoteTrailingBase(activeSyllableBuilder,cp)){
            int split=MyanmarDirectCommitPolicy.lastBaseStart(activeSyllableBuilder);
            preservedPrefix=activeSyllableBuilder.substring(0,split);
            String trailingBase=activeSyllableBuilder.substring(split);
            activeSyllableBuilder.setLength(0);
            activeSyllableBuilder.append(trailingBase);
        }
        int replaceLength=preservedPrefix==null?activeSyllableBuilder.length():prevLen;
        hasPendingThawetho=MyanmarComposingBuffer.append(activeSyllableBuilder,value,hasPendingThawetho);
        String updated=activeSyllableBuilder.toString();
        typedBuffer=updated;
        activeWordBuffer.setLength(0);activeWordBuffer.append(updated);
        ic.beginBatchEdit();
        try{
            if(replaceLength>0)ic.deleteSurroundingText(replaceLength,0);
            if(preservedPrefix!=null)ic.commitText(preservedPrefix,1);
            ic.commitText(updated,1);
            lastDirectMyanmarCommitAt=android.os.SystemClock.uptimeMillis();
        }finally{ic.endBatchEdit();}
    }
    private void finishMyanmarComposing(InputConnection ic,String terminator){
        if(ic==null)return;
        if(activeSyllableBuilder.length()>0){
            typedBuffer=activeSyllableBuilder.toString();
            if(autoCorrectEnabled)applyMyanmarAutoCorrection(ic,terminator);
        }
        activeSyllableBuilder.setLength(0);
        hasPendingThawetho=false;
        typedBuffer="";activeWordBuffer.setLength(0);
        if(terminator!=null&&!terminator.isEmpty())safeCommitText(ic,terminator,1);
    }
    private void clearPendingPreposed(InputConnection ic){
        boolean hadPreview=preposedInputState.hasPending();
        preposedInputState.cancel();
        if(hadPreview&&ic!=null){
            ic.setComposingText("",1);
            ic.finishComposingText();
        }
    }
    private void typeText(String value){
        try{typeTextInternal(value);}catch(Throwable t){logImeFailure("typeText",t);safeRebuildAfterFailure();}
    }
    private void typeTextInternal(String value){
        if(value==null)return;
        InputConnection ic=getCurrentInputConnection();if(ic==null)return;
        lastTextKeyProcessAt=android.os.SystemClock.uptimeMillis();
        if(currentLanguageMode()==LanguageMode.PALI&&preposedInputState.hasPending()){
            clearPendingPreposed(ic);
        }
        if(!english&&typedBuffer.endsWith("္")
                &&(" ".equals(value)||"၊".equals(value)||"။".equals(value)))return;
        if(" ".equals(value)||"\n".equals(value)||"၊".equals(value)||"။".equals(value)||".".equals(value))
            learnWordOrPhrase();
        if(currentLanguageMode()==LanguageMode.ENGLISH){
            // Standard English stays verbatim and tracks only the active word locally.
            if(" ".equals(value)&&!privateInputField){
                long now=android.os.SystemClock.uptimeMillis();
                if(lastSpaceTapTime>0&&now-lastSpaceTapTime<=300){
                    CharSequence before=ic.getTextBeforeCursor(1,0);
                    if(before!=null&&before.length()==1&&before.charAt(0)==' '){
                        ic.deleteSurroundingText(1,0);safeCommitText(ic,". ",1);
                        lastSpaceTapTime=0;typedBuffer="";activeWordBuffer.setLength(0);shift=true;rebuild();refreshCandidates();return;
                    }
                }
                lastSpaceTapTime=now;
            }else if(!value.isEmpty())lastSpaceTapTime=0;
            if(!privateInputField&&autoCorrectEnabled
                    &&(" ".equals(value)||"\n".equals(value)||".".equals(value)||",".equals(value)
                    ||"!".equals(value)||"?".equals(value)||";".equals(value)||":".equals(value))){
                applyEnglishAutoCorrection(ic,value);
            }
            safeCommitText(ic,value,1);
            if(value.matches("[A-Za-z]+")){
                typedBuffer+=value;activeWordBuffer.setLength(0);activeWordBuffer.append(typedBuffer);
            }else{typedBuffer="";activeWordBuffer.setLength(0);}
            if(" ".equals(value)||"\n".equals(value)||".".equals(value)||"!".equals(value)||"?".equals(value))updateEnglishAutoCaps();
            refreshCandidates();
            return;
        }
        if(currentLanguageMode()==LanguageMode.MYANMAR){
            if(" ".equals(value)||"\n".equals(value)||"၊".equals(value)||"။".equals(value)){
                finishMyanmarComposing(ic,value);
            }else if(!value.isEmpty()){
                appendMyanmarComposingText(value,ic);
            }
            refreshCandidates();
            return;
        }
        if(!english&&!value.trim().isEmpty()){
            String combined=MyanmarSpellChecker.normalizeAndValidate(activeWordBuffer.toString()+value);
            if(combined.isEmpty())return;
            if(!typedBuffer.isEmpty()){
                deleteBeforeCodePoints(ic,typedBuffer.codePointCount(0,typedBuffer.length()));
                safeCommitText(ic,combined,1);
                typedBuffer=combined;
            }else{
                String safe=MyanmarSpellChecker.normalizeAndValidate(value);
                if(safe.isEmpty())return;
                safeCommitText(ic,safe,1);
                typedBuffer=safe;
            }
        }else{
            safeCommitText(ic,value,1);
            if(value.equals(" ")||value.equals("\n")||value.equals("၊")||value.equals("။"))typedBuffer="";
            else typedBuffer+=value;
        }
        typedBuffer=MyanmarTextBuffer.keepLastCodePoints(typedBuffer,40);
        refreshCandidates();
    }
    private void applyEnglishAutoCorrection(InputConnection ic,String terminator){
        // Keep English correction isolated from Myanmar input.
        if(currentLanguageMode()!=LanguageMode.ENGLISH)return;
        if(ic==null||typedBuffer.length()<3||privateInputField)return;
        String original=typedBuffer;
        java.util.Map<String,Integer> words=englishWordFrequencies;
        if(words.isEmpty())return;
        String corrected=EnglishAutoCorrector.correct(original,words);
        if(corrected==null||corrected.equalsIgnoreCase(original))return;
        deleteBeforeCodePoints(ic,original.codePointCount(0,original.length()));
        safeCommitText(ic,corrected,1);
        typedBuffer=corrected;
        activeWordBuffer.setLength(0);activeWordBuffer.append(corrected);
        lastAutoCorrectOriginal=original;
        lastAutoCorrectCorrected=corrected;
        lastAutoCorrectTerminator=terminator;
    }

    private void applyMyanmarAutoCorrection(InputConnection ic,String terminator){
        if(myanmarSpellChecker==null||typedBuffer.isEmpty())return;
        String original=MyanmarSpellChecker.normalizeWord(typedBuffer);
        String corrected=myanmarSpellChecker.correct(original);
        if(corrected==null||corrected.equals(original))return;
        corrected=MyanmarSpellChecker.normalizeAndValidate(corrected);
        if(corrected.isEmpty())return;
        if(typedBuffer.isEmpty())return;
        deleteBeforeCodePoints(ic,typedBuffer.codePointCount(0,typedBuffer.length()));
        safeCommitText(ic,corrected,1);
        typedBuffer=corrected;
        lastAutoCorrectOriginal=original;
        lastAutoCorrectCorrected=corrected;
        lastAutoCorrectTerminator=terminator;
    }

    private void learnWordOrPhrase() {
        LanguageMode mode=currentLanguageMode();
        if(privateInputField||(mode!=LanguageMode.MYANMAR&&mode!=LanguageMode.ENGLISH))return;
        if(mode==LanguageMode.MYANMAR&&typedBuffer!=null&&typedBuffer.endsWith("္"))return;
        DictionaryDatabaseHelper database=assetDictionaryDb;
        if(database==null){
            try{
                database=DictionaryDatabaseHelper.getInstance(this);
                assetDictionaryDb=database;
                database.importAssetsAsync(dictionaryExecutor,null);
            }catch(Throwable error){
                android.util.Log.w("MayMiImeService","Could not initialize personal dictionary",error);
                return;
            }
        }
        final DictionaryDatabaseHelper learningDatabase=database;
        InputConnection connection=getCurrentInputConnection();
        if(connection==null)return;
        final boolean englishMode=mode==LanguageMode.ENGLISH;
        try {
            CharSequence before=connection.getTextBeforeCursor(128,0);
            String context=before==null?"":before.toString();
            String composing=typedBuffer==null?"":typedBuffer;
            if(!composing.isEmpty()&&!context.endsWith(composing))context+=composing;
            context=context.replaceAll("[၊။,.!?;:]+"," ").trim();
            if(context.isEmpty())return;
            String[] tokens=context.split("\\s+");
            String last=tokens[tokens.length-1];
            List<String> entries=new ArrayList<>();
            if(DictionaryDatabaseHelper.isValidPersonalEntry(
                    DictionaryDatabaseHelper.normalizePersonalEntry(last,englishMode),englishMode))
                entries.add(last);
            if(tokens.length>=2){
                String phrase=tokens[tokens.length-2]+" "+last;
                if(phrase.length()<=32&&DictionaryDatabaseHelper.isValidPersonalEntry(
                        DictionaryDatabaseHelper.normalizePersonalEntry(phrase,englishMode),englishMode))
                    entries.add(phrase);
            }
            if(entries.isEmpty())return;
            final List<String> learned=new ArrayList<>(entries);
            dictionaryExecutor.execute(()->{
                for(String entry:learned){
                    try{
                        if(learningDatabase.learnWordOrPhrase(entry,englishMode))
                            handler.post(()->invalidatePersonalSuggestionCache(entry,englishMode));
                    }catch(Throwable error){
                        android.util.Log.w("MayMiImeService","Personal dictionary learning failed",error);
                    }
                }
            });
        }catch(Throwable error){
            android.util.Log.w("MayMiImeService","Could not extract personal dictionary entry",error);
        }
    }

    private void invalidatePersonalSuggestionCache(String word,boolean englishMode) {
        String namespace=englishMode?"ENGLISH:":"MYANMAR:";
        String learned=englishMode?word.toLowerCase(Locale.ROOT):word;
        java.util.Map<String,List<String>> cached=suggestionL1Cache.snapshot();
        for(String key:cached.keySet()){
            if(!key.startsWith(namespace))continue;
            String cachedPrefix=key.substring(namespace.length());
            if(englishMode)cachedPrefix=cachedPrefix.toLowerCase(Locale.ROOT);
            if(learned.startsWith(cachedPrefix))suggestionL1Cache.remove(key);
        }
    }

    private void forgetPersonalSuggestion(String word) {
        DictionaryDatabaseHelper database=assetDictionaryDb;
        if(database==null||word==null)return;
        final boolean englishMode=currentLanguageMode()==LanguageMode.ENGLISH;
        try{
            dictionaryExecutor.execute(()->{
                int removed;
                try{removed=database.deletePersonalEntry(word);}
                catch(Throwable error){android.util.Log.w("MayMiImeService","Could not forget personal word",error);return;}
                handler.post(()->{
                    invalidatePersonalSuggestionCache(word,englishMode);
                    android.widget.Toast.makeText(this,removed>0?(isEnUi?"Removed":"ဖျက်ပြီးပါပြီ")
                            :(isEnUi?"Not a personal entry":"ကိုယ်ပိုင်စကားစု မဟုတ်ပါ"),android.widget.Toast.LENGTH_SHORT).show();
                    lastRenderedSuggestionKey="";
                    refreshCandidates();
                });
            });
        }catch(java.util.concurrent.RejectedExecutionException ignored){}
    }

    private void bindSuggestionChip(TextView view,String word) {
        if(view==null)return;
        final boolean[] longPressed={false};
        final float[] downX={0f},downY={0f};
        final Runnable longPress=()->{
            longPressed[0]=true;
            view.setPressed(false);
            forgetPersonalSuggestion(word);
        };
        view.setOnTouchListener((target,event)->{
            switch(event.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    longPressed[0]=false;downX[0]=event.getX();downY[0]=event.getY();
                    target.setPressed(true);
                    handler.postDelayed(longPress,android.view.ViewConfiguration.getLongPressTimeout());
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if(Math.abs(event.getX()-downX[0])>dp(12)||Math.abs(event.getY()-downY[0])>dp(12))
                        handler.removeCallbacks(longPress);
                    return true;
                case MotionEvent.ACTION_UP:
                    handler.removeCallbacks(longPress);target.setPressed(false);
                    if(!longPressed[0]){playKeySound(AudioManager.FX_KEYPRESS_STANDARD);chooseCandidate(word);}
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    handler.removeCallbacks(longPress);target.setPressed(false);return true;
                default:return true;
            }
        });
    }

    private void finishWith(String value){typeText(value);}
    private boolean hasSelectedText(InputConnection ic){
        if(ic==null)return false;
        try{CharSequence selected=ic.getSelectedText(0);if(selected!=null&&selected.length()>0)return true;}
        catch(RuntimeException ignored){}
        return currentSelStart>=0&&currentSelEnd>=0&&currentSelStart!=currentSelEnd;
    }
    private void clearEditingBuffers(){
        activeSyllableBuilder.setLength(0);hasPendingThawetho=false;
        typedBuffer="";activeWordBuffer.setLength(0);
        currentSelStart=-1;currentSelEnd=-1;
        lastAutoCorrectOriginal="";lastAutoCorrectCorrected="";lastAutoCorrectTerminator="";
    }
    private boolean selectAllText(){
        InputConnection ic=getCurrentInputConnection();if(ic==null)return false;
        try{if(ic.performContextMenuAction(android.R.id.selectAll))return true;}catch(RuntimeException ignored){}
        try{
            ExtractedText extracted=ic.getExtractedText(new ExtractedTextRequest(),0);
            if(extracted!=null&&extracted.text!=null&&extracted.text.length()>0)
                return ic.setSelection(0,extracted.text.length());
        }catch(RuntimeException ignored){}
        return false;
    }
    private boolean editorHasText(InputConnection ic){
        if(ic==null)return false;
        try{
            ExtractedText extracted=ic.getExtractedText(new ExtractedTextRequest(),0);
            if(extracted!=null&&extracted.text!=null&&extracted.text.length()>0)return true;
        }catch(RuntimeException ignored){}
        CharSequence before=ic.getTextBeforeCursor(1,0),after=ic.getTextAfterCursor(1,0);
        return (before!=null&&before.length()>0)||(after!=null&&after.length()>0);
    }
    static int cursorDeleteCodePointCount(CharSequence before){
        if(before==null||before.length()==0)return 0;
        String text=before.toString(); int end=text.length();
        int last=Character.codePointBefore(text,end);
        if(end>=3&&text.substring(end-3).equals("\u1004\u103A\u1039"))return 3;
        int stackStart=end-Character.charCount(last);
        if(stackStart>0&&Character.codePointBefore(text,stackStart)==0x1039)return 2;
        int cursor=end;
        if(last>=0x1F1E6&&last<=0x1F1FF){
            cursor-=Character.charCount(last);
            if(cursor>0){int previous=Character.codePointBefore(text,cursor);
                if(previous>=0x1F1E6&&previous<=0x1F1FF)cursor-=Character.charCount(previous);}
            return Character.codePointCount(text,cursor,end);
        }
        cursor=consumeGraphemeExtensions(text,cursor);
        if(cursor>0){
            int cp=Character.codePointBefore(text,cursor); cursor-=Character.charCount(cp);
            while(cursor>0&&Character.codePointBefore(text,cursor)==0x200D){
                cursor-=Character.charCount(0x200D); if(cursor<=0)break;
                cp=Character.codePointBefore(text,cursor); cursor-=Character.charCount(cp);
                cursor=consumeGraphemeExtensions(text,cursor);
            }
            if(isGraphemeExtension(cp))cursor=consumeGraphemeExtensions(text,cursor);
        }
        if(cursor<end&&last>=0x1F000)return Character.codePointCount(text,cursor,end);
        BreakIterator iterator=BreakIterator.getCharacterInstance(Locale.ROOT);
        iterator.setText(text); int boundary=iterator.preceding(end);
        if(boundary==BreakIterator.DONE)boundary=0;
        return Math.max(1,Character.codePointCount(text,boundary,end));
    }
    private static int consumeGraphemeExtensions(String text,int cursor){
        while(cursor>0){int cp=Character.codePointBefore(text,cursor);
            if(!isGraphemeExtension(cp))break; cursor-=Character.charCount(cp);}
        return cursor;
    }
    private static boolean isGraphemeExtension(int cp){
        int type=Character.getType(cp);
        return cp==0xFE0E||cp==0xFE0F||(cp>=0x1F3FB&&cp<=0x1F3FF)
                ||type==Character.NON_SPACING_MARK||type==Character.COMBINING_SPACING_MARK
                ||type==Character.ENCLOSING_MARK;
    }
    private void backspace(){
        try{backspaceInternal();}catch(Throwable t){logImeFailure("backspace",t);safeRebuildAfterFailure();}
    }
    private void backspaceInternal(){
        lastTextKeyProcessAt=android.os.SystemClock.uptimeMillis();
        InputConnection ic=getCurrentInputConnection();if(ic==null)return;
        if(hasSelectedText(ic)){
            ic.beginBatchEdit();try{ic.commitText("",1);}finally{ic.endBatchEdit();}
            clearEditingBuffers();playKeySound(AudioManager.FX_KEYPRESS_DELETE);refreshCandidates();return;
        }
        if(currentLanguageMode()==LanguageMode.MYANMAR&&activeSyllableBuilder.length()>0){
            CharSequence cursorBefore=ic.getTextBeforeCursor(24,0);
            if(cursorBefore==null||!cursorBefore.toString().endsWith(activeSyllableBuilder.toString()))clearEditingBuffers();
        }
        if(currentLanguageMode()==LanguageMode.MYANMAR&&activeSyllableBuilder.length()>0){
            int prevLen=activeSyllableBuilder.length();
            CharSequence before=ic.getTextBeforeCursor(24,0);
            int deleteCount=cursorDeleteCodePointCount(before);
            int available=activeSyllableBuilder.codePointCount(0,activeSyllableBuilder.length());
            deleteCount=Math.max(1,Math.min(deleteCount,available));
            int cut=activeSyllableBuilder.length();
            for(int i=0;i<deleteCount;i++){
                int cp=Character.codePointBefore(activeSyllableBuilder,cut);
                cut-=Character.charCount(cp);
            }
            activeSyllableBuilder.delete(cut,activeSyllableBuilder.length());
            String remaining=activeSyllableBuilder.toString();
            hasPendingThawetho=remaining.endsWith("\u1031");
            typedBuffer=remaining;activeWordBuffer.setLength(0);activeWordBuffer.append(remaining);
            ic.beginBatchEdit();
            try{
                ic.deleteSurroundingText(prevLen,0);
                if(!remaining.isEmpty())ic.commitText(remaining,1);
                lastDirectMyanmarCommitAt=android.os.SystemClock.uptimeMillis();
            }finally{ic.endBatchEdit();}
            refreshCandidates();return;
        }
        if(preposedInputState.hasPending()){
            clearPendingPreposed(ic);
            refreshCandidates();return;
        }
        playKeySound(AudioManager.FX_KEYPRESS_DELETE);
        if(!lastAutoCorrectCorrected.isEmpty()){
            String suffix=lastAutoCorrectCorrected+lastAutoCorrectTerminator;
            CharSequence beforeCorrection=ic.getTextBeforeCursor(24,0);
            if(MyanmarCandidateReplacement.matchesTypedSuffix(beforeCorrection,suffix)){
                deleteBeforeCodePoints(ic,suffix.codePointCount(0,suffix.length()));
                safeCommitText(ic,lastAutoCorrectOriginal+lastAutoCorrectTerminator,1);
                typedBuffer=lastAutoCorrectOriginal;
                lastAutoCorrectOriginal="";lastAutoCorrectCorrected="";lastAutoCorrectTerminator="";
                refreshCandidates();return;
            }
            lastAutoCorrectOriginal="";lastAutoCorrectCorrected="";lastAutoCorrectTerminator="";
        }
        // Read the editor's actual text at the cursor and derive the exact suffix
        // being deleted. Keep suggestions only when typedBuffer matches that suffix.
        CharSequence before=ic.getTextBeforeCursor(24,0);
        int deleteCount=before==null?1:cursorDeleteCodePointCount(before);
        if(deleteCount<1)deleteCount=1;
        String removed=null;
        if(before!=null){
            int available=Character.codePointCount(before,0,before.length());
            if(available>=deleteCount){
                int start=before.length();
                for(int i=0;i<deleteCount;i++){
                    int cp=Character.codePointBefore(before,start);
                    start-=Character.charCount(cp);
                }
                removed=before.subSequence(start,before.length()).toString();
            }
        }
        ic.beginBatchEdit();try{deleteBeforeCodePoints(ic,deleteCount);}finally{ic.endBatchEdit();}
        activeSyllableBuilder.setLength(0);hasPendingThawetho=false;
        if(removed!=null&&!typedBuffer.isEmpty()&&typedBuffer.endsWith(removed)){
            typedBuffer=typedBuffer.substring(0,typedBuffer.length()-removed.length());
        }else{
            typedBuffer="";
        }
        refreshCandidates();
    }
    private void enterAction(){
        try{enterActionInternal();}catch(Throwable t){logImeFailure("enterAction",t);safeRebuildAfterFailure();}
    }
    private void enterActionInternal(){
        lastTextKeyProcessAt=android.os.SystemClock.uptimeMillis();
        InputConnection ic=getCurrentInputConnection();if(ic==null)return;
        learnWordOrPhrase();

        // End the current Myanmar syllable before dispatching Enter.
        activeSyllableBuilder.setLength(0);
        hasPendingThawetho=false;
        typedBuffer="";
        activeWordBuffer.setLength(0);

        android.view.inputmethod.EditorInfo info=getCurrentInputEditorInfo();
        int imeAction=info!=null
                ?(info.imeOptions&android.view.inputmethod.EditorInfo.IME_MASK_ACTION)
                :android.view.inputmethod.EditorInfo.IME_ACTION_NONE;
        boolean noEnterAction=info!=null
                &&(info.imeOptions&android.view.inputmethod.EditorInfo.IME_FLAG_NO_ENTER_ACTION)!=0;
        boolean shouldPerformAction=info!=null&&!noEnterAction
                &&(imeAction==android.view.inputmethod.EditorInfo.IME_ACTION_SEND
                ||imeAction==android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
                ||imeAction==android.view.inputmethod.EditorInfo.IME_ACTION_GO
                ||imeAction==android.view.inputmethod.EditorInfo.IME_ACTION_DONE
                ||imeAction==android.view.inputmethod.EditorInfo.IME_ACTION_NEXT);

        playKeySound(AudioManager.FX_KEYPRESS_RETURN);
        if(shouldPerformAction){
            ic.performEditorAction(imeAction);
            handler.postDelayed(()->{
                try{
                    if(getCurrentInputConnection()!=null&&!isInputViewShown()){
                        showWindow(true);
                    }
                }catch(Throwable t){logImeFailure("restore keyboard after editor action",t);}
            },220);
        }else if(isLandscape()){
            ic.performEditorAction(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        }else{
            ic.commitText("\n",1);
        }
    }
    private void chooseCandidate(String word){
        lastTextKeyProcessAt=android.os.SystemClock.uptimeMillis();
        InputConnection ic=getCurrentInputConnection();if(ic==null)return;
        if(!english){
            word=MyanmarSpellChecker.normalizeAndValidate(word);
            if(word.isEmpty())return;
        }
        
        if(currentLanguageMode()==LanguageMode.ENGLISH){
            int count=typedBuffer.codePointCount(0,typedBuffer.length());
            if(count>0)deleteBeforeCodePoints(ic,count);
            safeCommitText(ic,word+" ",1);
            typedBuffer="";activeWordBuffer.setLength(0);refreshCandidates();return;
        }
        if(!typedBuffer.isEmpty()){
            CharSequence before=ic.getTextBeforeCursor(24,0);
            if(!MyanmarCandidateReplacement.matchesTypedSuffix(before,typedBuffer)){
                // The cursor moved or editor text changed; do not replace unrelated text.
                typedBuffer="";
                refreshCandidates();
                return;
            }
            int count=typedBuffer.codePointCount(0,typedBuffer.length());
            deleteBeforeCodePoints(ic,count);
        }
        safeCommitText(ic,word,1);typedBuffer="";refreshCandidates();
    }
    private void loadPaliDictionaryAsync(){
        synchronized(this){
            if(lexiconLoadStarted||serviceDestroyed)return;
            lexiconLoadStarted=true;
        }
        try{dictionaryExecutor.execute(()->{
            try{
            List<String> loadedPali=new ArrayList<>();
            List<String> loadedMyanmar=new ArrayList<>();

            // Load Pali independently: a missing or malformed Pali asset must
            // never prevent the Myanmar lexicon from loading (or vice versa).
            try(BufferedReader reader=new BufferedReader(new InputStreamReader(
                    getAssets().open("pali_words.jsonl"), StandardCharsets.UTF_8), 65536)){
                String line;
                while((line=reader.readLine())!=null){
                    try{
                        String word=new JSONObject(line).optString("pali_word","").trim();
                        if(!word.isEmpty())loadedPali.add(word);
                    }catch(Exception ignored){
                        // Ignore an invalid record, not the other lexicon sources.
                    }
                }
            }catch(Exception ignored){
                // Keep the built-in Pali terms available when this optional asset is unavailable.
            }

            // Each supplemental Myanmar source is isolated so one unavailable
            // file cannot discard valid words loaded from the other sources.
            String[] files={"adjectives.json","adverbs.json","conjunctions.json","nouns.json",
                    "particles.json","postpositions.json","pronouns.json","verbs.json"};
            for(String file:files){
                try(BufferedReader wordReader=new BufferedReader(new InputStreamReader(
                        getAssets().open("myanmar_words/"+file), StandardCharsets.UTF_8))){
                    StringBuilder json=new StringBuilder(); String part;
                    while((part=wordReader.readLine())!=null)json.append(part);
                    org.json.JSONArray words=new org.json.JSONArray(json.toString());
                    for(int i=0;i<words.length();i++){
                        String word=words.optString(i,"");
                        if(!word.isEmpty())loadedMyanmar.add(word);
                    }
                }catch(Exception ignored){
                    // Continue loading the remaining word-list files.
                }
            }

            // Kanaung is a supplementary legacy list, not an official current
            // spelling authority; it remains optional and separately loaded.
            try(BufferedReader wordReader=new BufferedReader(new InputStreamReader(
                    getAssets().open("kanaung_wordlists.list"), StandardCharsets.UTF_8), 65536)){
                String word;
                while((word=wordReader.readLine())!=null){
                    word=word.replace("\uFEFF","").trim();
                    if(!word.isEmpty())loadedMyanmar.add(word);
                }
            }catch(Exception ignored){
                // Continue with the MIT word lists already loaded.
            }

            java.util.Set<String> uniquePali=new java.util.TreeSet<>();
            for(String word:loadedPali){
                String normalized=MyanmarLookupNormalizer.normalize(word);
                if(!normalized.isEmpty())uniquePali.add(normalized);
            }
            if(myanmarSpellChecker!=null&&myanmarSpellChecker.isLoaded())
                loadedMyanmar.addAll(myanmarSpellChecker.getOfficialWords());
            List<String> uniqueMyanmar=MyanmarLexiconNormalizer.normalizeAndSort(loadedMyanmar);
            synchronized(paliWords){paliWords.clear();paliWords.addAll(uniquePali);}
            synchronized(myanmarWords){myanmarWords.clear();myanmarWords.addAll(uniqueMyanmar);}
            paliLoaded=!uniquePali.isEmpty();
            myanmarLoaded=!uniqueMyanmar.isEmpty();

            if(!serviceDestroyed)handler.post(()->{
                if(!serviceDestroyed)refreshCandidates();
            });
            }catch(Throwable t){
                lexiconLoadStarted=false;
                android.util.Log.e("MayMiImeService","Background lexicon loading failed",t);
            }
        });}catch(Throwable t){lexiconLoadStarted=false;android.util.Log.e("MayMiImeService","Lexicon loading could not be scheduled",t);}
    }

    private void addPrefixMatches(List<String> lexicon,boolean loaded,String prefix,List<String> output,int limit){
        if(!loaded||prefix==null||prefix.isEmpty())return;
        synchronized(lexicon){
            int index=Collections.binarySearch(lexicon,prefix);
            if(index<0)index=-index-1;
            while(index<lexicon.size()&&output.size()<limit){
                String word=lexicon.get(index++);
                if(!word.startsWith(prefix))break;
                if(!word.equals(prefix)&&!output.contains(word))output.add(word);
            }
        }
    }

    private Runnable candidateRefreshRunnable;
    private void updateSuggestions(){refreshCandidates();}
    private void refreshCandidates(){
        if(candidates==null)return;
        if(enforceOtpSuggestionLock())return;
        final int requestId=latestQueryId.incrementAndGet();
        dictionaryRequestSequence.incrementAndGet();
        activeWordBuffer.setLength(0);activeWordBuffer.append(typedBuffer);
        if(candidateRefreshRunnable!=null)suggestionHandler.removeCallbacks(candidateRefreshRunnable);
        if(pendingSuggestionRunnable!=null)suggestionHandler.removeCallbacks(pendingSuggestionRunnable);
        pendingSuggestionRunnable=()->{
            pendingSuggestionRunnable=null;candidateRefreshRunnable=null;
            if(requestId==latestQueryId.get())refreshCandidatesNow(requestId);
        };
        candidateRefreshRunnable=pendingSuggestionRunnable;
        suggestionHandler.postDelayed(pendingSuggestionRunnable,60);
    }
    private void refreshCandidatesNow(int requestId){
        if(candidates==null||requestId!=latestQueryId.get())return;
        if(enforceOtpSuggestionLock())return;
        dictionaryRequestSequence.set(requestId);
        if(!pendingInlineSuggestions.isEmpty()){renderInlineSuggestions();return;}
        if(isClipboardOtpActive()){renderClipboardOtpChip();return;}
        final LanguageMode mode=currentLanguageMode();
        final String prefix=typedBuffer;
        if(!suggestionsEnabled||privateInputField){
            hideCandidateSlots();lastRenderedSuggestionKey="";
            return;
        }
        if(prefix.isEmpty()){
            hideCandidateSlots();lastRenderedSuggestionKey="";
            if(isLandscape()){
                setCandidatesStripVisible(false);
                return;
            }
            if((mode==LanguageMode.MYANMAR||mode==LanguageMode.ENGLISH)&&!symbols){
                setCandidatesStripVisible(true);
                renderQuickPhraseChips();
                return;
            }
            if(symbols){
                if(editorHasText(getCurrentInputConnection())){
                    setCandidatesStripVisible(true);
                    renderSelectAllChip();
                }else setCandidatesStripVisible(false);
                return;
            }
            setCandidatesStripVisible(true);
            if(editorHasText(getCurrentInputConnection()))renderSelectAllChip();
            if(mode==LanguageMode.PALI){
                InputConnection ic=getCurrentInputConnection();
                CharSequence before=ic==null?null:ic.getTextBeforeCursor(24,0);
                if(assetDictionaryDb!=null){
                    suggestionExecutor.execute(()->{
                        if(requestId!=latestQueryId.get()||serviceDestroyed)return;
                        List<String> next;
                        try{next=assetDictionaryDb.nextPaliWords(before,3);}
                        catch(Exception ignored){next=new ArrayList<>();}
                        if(requestId!=latestQueryId.get()||serviceDestroyed)return;
                        final List<String> result=next;
                        handler.post(()->{
                            if(requestId!=latestQueryId.get()||currentLanguageMode()!=mode
                                    ||candidates==null||!typedBuffer.isEmpty())return;
                            if(!result.isEmpty())renderCandidateWords(result);
                        });
                    });
                }
            }
            return;
        }
        setCandidatesStripVisible(true);
        if(mode==LanguageMode.ENGLISH){requestEnglishSuggestions(prefix,requestId);return;}
        DictionarySuggestionRouter.Sources sources=new DictionarySuggestionRouter.Sources(){
            public List<String> myanmarWords(String value){
                List<String> out=new ArrayList<>();
                if("အ".equals(value)){out.add("အဆင်ပြေလား");out.add("အခုပဲ");out.add("အရမ်းကောင်းတယ်");}
                addPrefixMatches(myanmarWords,myanmarLoaded,value,out,3);
                filterPaliCandidates(out);return out;
            }
            public List<String> myanmarSpellcheck(String value){
                List<String> out=new ArrayList<>();
                if(myanmarSpellChecker!=null){String exact=myanmarSpellChecker.correct(value);if(exact!=null)out.add(exact);}
                return out;
            }
            public List<String> englishWords(String value){return new ArrayList<>();}
            public List<String> paliWordsAndPhrases(String value){
                List<String> out=new ArrayList<>();addPrefixMatches(paliWords,paliLoaded,value,out,3);return out;
            }
        };
        final String cacheKey=mode.name()+":"+prefix;
        try{
            suggestionExecutor.execute(()->{
                final int myId=requestId;
                if(myId!=latestQueryId.get()||serviceDestroyed)return;
                List<String> cached=suggestionL1Cache.get(cacheKey);
                List<String> result=cached==null?DictionarySuggestionRouter.query(mode,prefix,sources,3):new ArrayList<>(cached);
                if(myId!=latestQueryId.get()||serviceDestroyed)return;
                if(cached==null)suggestionL1Cache.put(cacheKey,new ArrayList<>(result));
                handler.post(()->{
                    if(requestId!=dictionaryRequestSequence.get()||currentLanguageMode()!=mode
                            ||candidates==null||!prefix.equals(typedBuffer))return;
                    List<String> found=new ArrayList<>(result);
                    if(mode==LanguageMode.MYANMAR){
                        for(String word:WORDS){if(found.size()>=3)break;
                            if(!word.equals(prefix)&&word.startsWith(prefix)&&!found.contains(word))found.add(word);}
                        filterPaliCandidates(found);
                        if("အ".equals(prefix)){
                            found.remove("အဆင်ပြေလား");found.remove("အခုပဲ");found.remove("အရမ်းကောင်းတယ်");
                            found.add(0,"အဆင်ပြေလား");found.add(1,"အခုပဲ");found.add(2,"အရမ်းကောင်းတယ်");
                            while(found.size()>3)found.remove(found.size()-1);
                        }
                        requestMyanmarDictionarySuggestions(prefix,found,requestId);
                    }else if(mode==LanguageMode.PALI)requestPaliPrefixSuggestions(prefix,found,requestId);
                    if(found.isEmpty()&&mode!=LanguageMode.ENGLISH)found.add(prefix);
                    if(!found.isEmpty())renderCandidateWords(found);
                });
            });
        }catch(java.util.concurrent.RejectedExecutionException ignored){}
    }

    private void requestEnglishSuggestions(String prefix,int requestId){
        if(currentLanguageMode()!=LanguageMode.ENGLISH||prefix==null||prefix.isEmpty())return;
        if(assetDictionaryDb==null){
            if(editorHasText(getCurrentInputConnection()))renderSelectAllChip();
            return;
        }
        final String cacheKey="ENGLISH:"+prefix;
        try{
            suggestionExecutor.execute(()->{
                if(requestId!=latestQueryId.get()||serviceDestroyed)return;
                List<String> cached=suggestionL1Cache.get(cacheKey);
                List<String> found=cached==null?assetDictionaryDb.englishPrefix(prefix,3):new ArrayList<>(cached);
                if(requestId!=latestQueryId.get()||serviceDestroyed)return;
                List<String> cased=new ArrayList<>();
                for(String word:found)cased.add(applyEnglishSuggestionCase(prefix,word));
                if(cached==null)suggestionL1Cache.put(cacheKey,new ArrayList<>(cased));
                if(requestId!=latestQueryId.get()||serviceDestroyed)return;
                final List<String> results=cased;
                handler.post(()->{
                    if(requestId!=latestQueryId.get()||requestId!=dictionaryRequestSequence.get()
                            ||currentLanguageMode()!=LanguageMode.ENGLISH||candidates==null
                            ||!prefix.equals(typedBuffer))return;
                    renderCandidateWords(results);
                });
            });
        }catch(java.util.concurrent.RejectedExecutionException ignored){}
    }

    static String applyEnglishSuggestionCase(String prefix,String word){
        if(prefix==null||prefix.isEmpty()||word==null)return word;
        boolean hasLetter=false;
        for(int i=0;i<prefix.length();i++)if(Character.isLetter(prefix.charAt(i))){hasLetter=true;break;}
        if(hasLetter&&prefix.equals(prefix.toUpperCase(java.util.Locale.ROOT)))
            return word.toUpperCase(java.util.Locale.ROOT);
        if(Character.isUpperCase(prefix.charAt(0))
                &&prefix.substring(1).equals(prefix.substring(1).toLowerCase(java.util.Locale.ROOT))){
            return word.substring(0,1).toUpperCase(java.util.Locale.ROOT)
                    +word.substring(1).toLowerCase(java.util.Locale.ROOT);
        }
        return word.toLowerCase(java.util.Locale.ROOT);
    }

    private void foundAddIfAbsent(List<String> values,String value){if(value!=null&&!values.contains(value))values.add(value);}


    private boolean isPaliSuggestion(String candidate){
        if(candidate==null||candidate.isEmpty())return false;
        String key=MyanmarLookupNormalizer.normalize(candidate);
        if(key.contains("ပစ္စယော"))return true;
        synchronized(paliWords){
            for(String pali:paliWords){
                if(key.equals(MyanmarLookupNormalizer.normalize(pali)))return true;
            }
        }
        return false;
    }

    private void filterPaliCandidates(List<String> values){
        if(values==null)return;
        for(int i=values.size()-1;i>=0;i--){
            if(isPaliSuggestion(values.get(i)))values.remove(i);
        }
    }


    private void requestMyanmarDictionarySuggestions(String prefix,List<String> fallback,int requestId){
        if(currentLanguageMode()!=LanguageMode.MYANMAR||prefix==null||prefix.isEmpty()
                ||assetDictionaryDb==null)return;
        final List<String> fallbackCopy=new ArrayList<>(fallback);
        try{
            suggestionExecutor.execute(()->{
                if(requestId!=latestQueryId.get()||serviceDestroyed)return;
                DictionaryDatabaseHelper assets=assetDictionaryDb;
                String assetCorrection=null;
                List<String> assetSpellings=new ArrayList<>();
                if(assets!=null){
                    assetCorrection=assets.findCorrection(prefix);
                    if(requestId!=latestQueryId.get()||serviceDestroyed)return;
                    assetSpellings=assets.myanmarDictionaryPrefix(prefix,3);
                    for(String spelling:assets.spellcheckPrefix(prefix,3))
                        if(!assetSpellings.contains(spelling))assetSpellings.add(spelling);
                }
                final String correctionResult=assetCorrection;
                final List<String> spellingResults=assetSpellings;
                if(requestId!=latestQueryId.get()||serviceDestroyed)return;
                handler.post(()->{
                    if(requestId!=latestQueryId.get()||requestId!=dictionaryRequestSequence.get()
                            ||currentLanguageMode()!=LanguageMode.MYANMAR||candidates==null
                            ||!prefix.equals(typedBuffer))return;
                    List<String> dictionaryWords=new ArrayList<>();
                    if(correctionResult!=null&&!dictionaryWords.contains(correctionResult))
                        dictionaryWords.add(correctionResult);
                    for(String value:spellingResults)
                        if(!dictionaryWords.contains(value))dictionaryWords.add(value);
                    filterPaliCandidates(dictionaryWords);
                    List<String> excludedPali;
                    synchronized(paliWords){excludedPali=new ArrayList<>(paliWords);}
                    if("အ".equals(prefix)){
                        dictionaryWords.remove("အဆင်ပြေလား");
                        dictionaryWords.remove("အခုပဲ");
                        dictionaryWords.remove("အရမ်းကောင်းတယ်");
                        dictionaryWords.add(0,"အဆင်ပြေလား");
                        dictionaryWords.add(1,"အခုပဲ");
                        dictionaryWords.add(2,"အရမ်းကောင်းတယ်");
                    }
                    List<String> merged=MyanmarSuggestionMerger.merge(
                            prefix,dictionaryWords,fallbackCopy,excludedPali,3);
                    if(!merged.isEmpty())renderCandidateWords(merged);
                });
            });
        }catch(java.util.concurrent.RejectedExecutionException ignored){
            // The IME may be shutting down; keep the already-rendered local suggestions.
        }
    }

    private void requestPaliPrefixSuggestions(String prefix,List<String> fallback,int requestId){
        if(currentLanguageMode()!=LanguageMode.PALI||prefix==null||prefix.isEmpty()||assetDictionaryDb==null)return;
        final List<String> fallbackCopy=new ArrayList<>(fallback);
        suggestionExecutor.execute(()->{
            if(requestId!=latestQueryId.get()||serviceDestroyed)return;
            List<String> results;
            try{results=assetDictionaryDb.paliPrefix(prefix,3);}
            catch(Exception ignored){results=new ArrayList<>();}
            if(requestId!=latestQueryId.get()||serviceDestroyed)return;
            final List<String> found=results;
            handler.post(()->{
                if(requestId!=latestQueryId.get()||requestId!=dictionaryRequestSequence.get()
                        ||currentLanguageMode()!=LanguageMode.PALI||candidates==null||!prefix.equals(typedBuffer))return;
                List<String> merged=new ArrayList<>();
                for(String value:found)if(!merged.contains(value))merged.add(value);
                for(String value:fallbackCopy)if(!merged.contains(value))merged.add(value);
                if(!merged.isEmpty())renderCandidateWords(merged.subList(0,Math.min(3,merged.size())));
            });
        });
    }

    private void requestPaliContinuations(CharSequence before,List<String> fallback,int requestId){
        if(currentLanguageMode()!=LanguageMode.PALI||assetDictionaryDb==null||before==null)return;
        final String context=before.toString();
        final List<String> fallbackCopy=new ArrayList<>(fallback);
        try{
            suggestionExecutor.execute(()->{
                final int myId=requestId;
                if(myId!=latestQueryId.get()||serviceDestroyed)return;
                List<String> indexed;
                try{indexed=assetDictionaryDb.nextPaliWords(context,3);}
                catch(Exception ignored){indexed=new ArrayList<>();}
                if(myId!=latestQueryId.get()||serviceDestroyed)return;
                final List<String> results=indexed;
                handler.post(()->{
                    if(requestId!=dictionaryRequestSequence.get()||currentLanguageMode()!=LanguageMode.PALI||candidates==null
                            ||!typedBuffer.isEmpty())return;
                    List<String> merged=new ArrayList<>();
                    for(String value:results)if(!merged.contains(value))merged.add(value);
                    for(String value:fallbackCopy)if(!merged.contains(value))merged.add(value);
                    if(!merged.isEmpty())renderCandidateWords(merged.subList(0,Math.min(3,merged.size())));
                });
            });
        }catch(java.util.concurrent.RejectedExecutionException ignored){}
    }






    private void createCandidateSlots(){
        if(candidates==null)return;
        for(int i=0;i<candidateSlots.length;i++){
            final TextView slot=new TextView(this);
            slot.setTextSize(13);
            slot.setTextColor(liquidGlassTheme?Color.WHITE:ink);
            slot.setGravity(Gravity.CENTER);
            slot.setSingleLine(true);
            slot.setIncludeFontPadding(false);
            slot.setEllipsize(android.text.TextUtils.TruncateAt.END);
            slot.setPadding(dp(6),0,dp(6),0);
            slot.setBackground(createKeyBackground(true));
            slot.setVisibility(View.VISIBLE);
            slot.setAlpha(0f);
            slot.setTag(null);
            slot.setOnClickListener(v->{
                Object value=v.getTag();
                if(value==null)return;
                if("__MAYMI_SELECT_ALL__".equals(value)){selectAllText();return;}
                if(String.valueOf(value).startsWith("__MAYMI_OTP__:")){
                    String code=String.valueOf(value).substring("__MAYMI_OTP__:".length());
                    InputConnection ic=getCurrentInputConnection();
                    if(ic!=null)safeCommitText(ic,code,1);
                    typedBuffer="";activeWordBuffer.setLength(0);activeSyllableBuilder.setLength(0);
                    if(code.equals(smsOtpCode))clearSmsOtp();
                    if(code.equals(clipboardOtpCode))clearClipboardOtp();
                    lastRenderedSuggestionKey="";refreshCandidates();return;
                }
                chooseCandidate(String.valueOf(value));
            });
            slot.setOnLongClickListener(v->{
                Object value=v.getTag();
                if(value==null||String.valueOf(value).startsWith("__MAYMI_"))return true;
                forgetPersonalSuggestion(String.valueOf(value));
                return true;
            });
            LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,dp(31),1f);
            params.setMargins(dp(2),dp(2),dp(2),dp(2));
            candidates.addView(slot,params);
            candidateSlots[i]=slot;
        }
    }
    private void ensureCandidateSlotsAttached(){
        if(candidates==null)return;
        if(candidateSlots[0]==null||candidateSlots[0].getParent()!=candidates){
            // Inline autofill temporarily owns this row; restore the fixed slots
            // only when returning to the regular suggestion renderer.
            candidates.removeAllViews();
            createCandidateSlots();
        }
    }
    private void setCandidateSlot(int index,String text,Object actionTag,boolean visible){
        if(index<0||index>=candidateSlots.length)return;
        ensureCandidateSlotsAttached();
        TextView slot=candidateSlots[index];
        if(slot==null)return;
        String nextText=text==null?"":text;
        if(!android.text.TextUtils.equals(slot.getText(),nextText))slot.setText(nextText);
        slot.setTag(visible?actionTag:null);
        slot.setVisibility(View.VISIBLE);
        slot.setAlpha(nextText.isEmpty()?0f:1f);
    }
    private void hideCandidateSlots(){
        for(int i=0;i<candidateSlots.length;i++)setCandidateSlot(i,"",null,false);
    }
    private void updateEnglishLetterCase(){
        final boolean upper=shift||englishCapsLock;
        for(int i=0;i<englishLetterViews.size();i++){
            TextView tv=englishLetterViews.get(i);
            if(tv!=null)tv.setText(upper?englishUpperLabels[i]:englishLowerLabels[i]);
        }
    }
    private void setCandidatesStripVisible(boolean visible){
        if(candidates==null)return;
        candidates.setVisibility(View.VISIBLE);
        candidates.setAlpha(visible?1f:0f);
    }

    private void renderSelectAllChip(){
        if(enforceOtpSuggestionLock()||candidates==null)return;
        lastRenderedSuggestionKey="SELECT_ALL:"+currentLanguageMode().name()+":"+isEnUi;
        setCandidateSlot(0,isEnUi?"Select All":"အားလုံးရွေး","__MAYMI_SELECT_ALL__",true);
        setCandidateSlot(1,"",null,false);setCandidateSlot(2,"",null,false);
    }

    private void renderQuickPhraseChips(){
        if(enforceOtpSuggestionLock()||candidates==null)return;
        boolean showSelectAll=editorHasText(getCurrentInputConnection());
        String[] base=isEnUi?new String[]{"Hello","Thank you","Okay"}:new String[]{"မင်္ဂလာပါ","ကျေးဇူးပါ","ဟုတ်ကဲ့"};
        int slot=0;
        if(showSelectAll){
            setCandidateSlot(slot++,isEnUi?"Select All":"အားလုံးရွေး","__MAYMI_SELECT_ALL__",true);
        }
        for(int i=0;i<base.length&&slot<3;i++){
            setCandidateSlot(slot,base[i],base[i],true);slot++;
        }
        while(slot<3)setCandidateSlot(slot++,"",null,false);
        lastRenderedSuggestionKey="QUICK_PHRASES:"+currentLanguageMode().name()+":"+showSelectAll+":"+isEnUi;
    }

    private void renderCandidateWords(List<String> words){
        if(enforceOtpSuggestionLock()||candidates==null)return;
        String corrected=null;
        if(currentLanguageMode()==LanguageMode.MYANMAR&&myanmarSpellChecker!=null)
            corrected=myanmarSpellChecker.correct(typedBuffer);
        boolean includeSelectAll=editorHasText(getCurrentInputConnection());
        int slot=0;
        if(includeSelectAll){
            setCandidateSlot(slot++,isEnUi?"Select All":"အားလုံးရွေး","__MAYMI_SELECT_ALL__",true);
        }
        boolean correctedAdded=false;
        for(int i=0;i<words.size()&&slot<3;i++){
            String word=words.get(i);
            if(corrected!=null&&corrected.equals(word)){
                if(!correctedAdded){
                    setCandidateSlot(slot++,"✓ "+word,word,true);correctedAdded=true;
                }
                continue;
            }
            setCandidateSlot(slot++,word,word,true);
        }
        if(corrected!=null&&!correctedAdded&&slot<3){
            setCandidateSlot(slot,"✓ "+corrected,corrected,true);slot++;
        }
        while(slot<3)setCandidateSlot(slot++,"",null,false);
        lastRenderedSuggestionKey="SLOTS";
    }
}