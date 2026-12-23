package com.maymi.keyboard;

// CI compile verification trigger.

import android.inputmethodservice.InputMethodService;
import android.view.Gravity;
import android.view.View;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.KeyEvent;
import android.view.inputmethod.InputConnection;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.ImageView;
import android.widget.PopupWindow;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.graphics.Color;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.ColorDrawable;
import android.os.Handler;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Looper;
import android.os.Bundle;
import android.content.pm.PackageManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.os.Vibrator;
import android.view.inputmethod.InputMethodManager;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import androidx.lifecycle.Observer;
import androidx.emoji2.text.EmojiCompat;
import androidx.emoji2.bundled.BundledEmojiCompatConfig;
import androidx.emoji2.widget.EmojiTextView;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.GridLayoutManager;
import android.util.LruCache;
import android.view.ViewGroup;
import androidx.work.WorkInfo;
import androidx.work.WorkManager;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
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
        try{return connection!=null&&connection.commitText(text,cursor);}catch(RuntimeException ignored){return false;}
    }
    public static boolean insertTextIntoCurrentEditor(String text){
        MayMiImeService service=activeInstance==null?null:activeInstance.get();
        if(service==null||text==null)return false;
        InputConnection connection=service.getCurrentInputConnection();
        if(connection==null)return false;
        if(!service.english&&!service.myanglishMode){
            text=MyanmarSpellChecker.normalizeAndValidate(text);
            if(text.isEmpty())return false;
        }
        safeCommitText(connection,text,1);
        return true;
    }
    private boolean english=false, symbols=false, shift=false, paliMode=false, myanglishMode=false;
    private boolean englishCapsLock=false;
    private long lastEnglishShiftTap=0;
    private volatile MyanglishDictionary myanglishDictionary;
    private volatile MyanmarSpellChecker myanmarSpellChecker;
    private boolean autoCorrectEnabled=true;
    private String lastAutoCorrectOriginal="",lastAutoCorrectCorrected="",lastAutoCorrectTerminator="";
    private volatile PaliPhrasePredictor paliPhrasePredictor;
    private SharedPreferences keyboardPrefs;
    private SharedPreferences.OnSharedPreferenceChangeListener preferenceListener;
    private boolean soundEnabled=true, vibrationEnabled=true, popupEnabled=true, suggestionsEnabled=true, liquidGlassTheme=false;
    private LinearLayout panel, candidates;
    private boolean emojiPicker=false;
    private int selectedEmojiCategory=1;
    private RecyclerView emojiRecyclerView;
    private EmojiGridAdapter emojiGridAdapter;
    private FrameLayout keyboardRoot;
    private String typedBuffer="";
    private String myanglishPhraseBuffer="";
    private final MyanmarPreposedInputState preposedInputState=new MyanmarPreposedInputState();
    private final StringBuilder activeSyllableBuilder=new StringBuilder(48);
    private boolean hasPendingThawetho=false;
    private final CharacterKeyUpGate characterKeyUpGate=new CharacterKeyUpGate();
    private PopupWindow previewPopup;
    private TextView previewBubble;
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
    private volatile OfflineDictionaryDb dictionaryDb;
    private volatile DictionaryDatabaseHelper assetDictionaryDb;
    private volatile java.util.Map<String,Integer> englishWordFrequencies=Collections.emptyMap();
    private SpeechRecognizer speechRecognizer;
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
    private boolean voiceListening=false;
    private boolean voiceSessionActive=false;
    private boolean voiceCaptureFeedbackActive=false;
    private int voiceSessionId=0;
    private ImageView voiceToolbarMic;
    private TextView voiceRecordingDot;
    private FrameLayout voiceMicFrame;
    private View voicePulseRing;
    private ValueAnimator voicePulseAnimator;
    private float voiceRmsStrength=0f;
    private ObjectAnimator voicePulseYAnimator;
    private ObjectAnimator voiceDotAnimator;
    private long voiceRecordingStartedAt=0L;
    private String voiceLiveTranscript="";
    private final Handler voiceUiHandler=new Handler(Looper.getMainLooper());
    private Runnable voiceTimerRunnable;
    private Runnable voiceMaxTimeoutRunnable;
    private boolean voiceSessionCommitted=false;
    private boolean hasActiveVoiceComposing=false;
    private long voiceRecognitionStartedAt=0L;
    private long lastDirectMyanmarCommitAt=0L;
    private boolean browserOrAutocompleteField=false;
    private Observer<List<WorkInfo>> voiceDownloadObserver;
    private int bg=Color.rgb(22,22,24), keyBg=Color.rgb(44,44,46),
        functionBg=Color.rgb(58,58,62), ink=Color.WHITE, muted=Color.rgb(198,205,218),
        accent=Color.rgb(171,181,255);

    // Frozen/Zawgyi-Old inspired QWERTY map. Values are Unicode, not Zawgyi bytes.
    // All 33 Myanmar basic consonants are directly accessible on the main page.
    // The shift page contains vowels, medials, signs and common punctuation.
    private static final String[][] MM = {
        {"ဆ","တ","န","မ","အ","ပ","က","င","သ","စ"},
        {"ေ","ျ","ိ","်","ါ","့","ြ","ု","ူ","း"},
        {"ဖ","ထ","ခ","လ","ဘ","ည","ာ","ယ","ဥ"},
        {"ဇ","ဌ","ဃ","ဠ","ဟ","ရ","ဝ"}
    };
    private static final String[][] MM_SHIFT = {
        {"၁","၂","၃","၄","၅","၆","၇","၈","၉","၀"},
        {"ဗ","ှ","ီ","္","ွ","ံ","ဲ","ဒ","ဓ","ဣ"},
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

    @Override public void onCreate(){
        super.onCreate();
        activeInstance=new WeakReference<>(this);
        cachedAudioManager=(AudioManager)getSystemService(AUDIO_SERVICE);
        cachedVibrator=(Vibrator)getSystemService(VIBRATOR_SERVICE);
        cachedInputMethodManager=(InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);
        keyboardPrefs=getSharedPreferences("maymi_keyboard_settings",MODE_PRIVATE);
        applyKeyboardPreferences();
        preferenceListener=(prefs,key)->{
            // Every preference change re-reads the premium gate and active theme.
            applyKeyboardPreferences();
            if("input_language_mode".equals(key))applyInputLanguagePreference();
            if(panel!=null)rebuild();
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
                try{dictionaryDb=new OfflineDictionaryDb(this);}
                catch(Throwable t){android.util.Log.e("MayMiImeService","Offline dictionary initialization failed",t);}
                try{
                    assetDictionaryDb=DictionaryDatabaseHelper.getInstance(this);
                    assetDictionaryDb.importAssetsAsync(dictionaryExecutor,()->{
                        try{englishWordFrequencies=assetDictionaryDb.loadEnglishWordFrequencies();}
                        catch(Throwable t){android.util.Log.w("MayMiImeService","English autocorrect dictionary unavailable",t);}
                        handler.post(()->{if(!serviceDestroyed)refreshCandidates();});
                    });
                }catch(Throwable t){android.util.Log.e("MayMiImeService","Asset dictionary initialization failed",t);}
                try{
                    myanglishDictionary=new MyanglishDictionary(this,()->handler.post(()->{
                        if(!serviceDestroyed)refreshCandidates();
                    }));
                }catch(Throwable t){android.util.Log.e("MayMiImeService","Myanglish dictionary initialization failed",t);}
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
        applyKeyboardPreferences();
        if(panel!=null)rebuild();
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
            bg=Color.rgb(22,22,24);keyBg=Color.rgb(44,44,46);functionBg=Color.rgb(58,58,62);
            ink=Color.WHITE;muted=Color.rgb(198,205,218);accent=Color.rgb(171,181,255);
        }else{
            bg=Color.rgb(209,211,217);keyBg=Color.WHITE;functionBg=Color.rgb(245,246,249);
            ink=Color.rgb(35,36,42);muted=Color.rgb(78,81,92);accent=Color.rgb(88,101,164);
        }
        if(panel!=null)panel.setBackground(liquidGlassTheme?liquidPanelBackground():new ColorDrawable(bg));
        if(keyboardRoot!=null)keyboardRoot.setBackground(liquidGlassTheme?liquidPanelBackground():new ColorDrawable(bg));
        if(handwritingCanvas!=null)handwritingCanvas.setThemeColors(ink,liquidGlassTheme?0x1FFFFFFF:bg);
        if(previewPopup!=null){try{previewPopup.dismiss();}catch(Exception ignored){}previewPopup=null;initializePreviewPopup();}
    }

    private LanguageMode currentLanguageMode(){
        if(paliMode)return LanguageMode.PALI;
        if(myanglishMode)return LanguageMode.MYANGLISH;
        return english?LanguageMode.ENGLISH:LanguageMode.MYANMAR;
    }
    private String currentLanguageModeKey(){return currentLanguageMode().name().toLowerCase(java.util.Locale.ROOT);}
    private void clearLanguageComposingState(){
        InputConnection ic=getCurrentInputConnection();
        clearPendingPreposed(ic);
        if(ic!=null)ic.finishComposingText();
        typedBuffer="";activeWordBuffer.setLength(0);activeSyllableBuilder.setLength(0);hasPendingThawetho=false;characterKeyUpGate.reset();lastRenderedSuggestionKey="";myanglishPhraseBuffer="";
        latestQueryId.incrementAndGet();
        dictionaryRequestSequence.incrementAndGet();
        lastAutoCorrectOriginal="";lastAutoCorrectCorrected="";lastAutoCorrectTerminator="";
    }
    private void applyInputLanguagePreference(){
        if(keyboardPrefs==null)return;
        String previousMode=currentLanguageModeKey();
        String mode=keyboardPrefs.getString("input_language_mode","");
        if("myanmar".equals(mode)){
            english=false;myanglishMode=false;paliMode=false;
        }else if("myanglish".equals(mode)){
            english=true;myanglishMode=true;paliMode=false;
        }else if("english".equals(mode)){
            english=true;myanglishMode=false;paliMode=false;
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
        panel=new LinearLayout(this); panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(4),keyDp(4),dp(4),keyDp(5)); panel.setBackground(liquidGlassTheme?liquidPanelBackground():new ColorDrawable(bg));
        rebuild();
        initializePreviewPopup();
        keyboardRoot=new FrameLayout(this);
        keyboardRoot.setBackground(liquidGlassTheme?liquidPanelBackground():new ColorDrawable(bg));
        int screenWidthDp=getResources().getConfiguration().screenWidthDp;
        if(screenWidthDp<=0)screenWidthDp=Math.round(getResources().getDisplayMetrics().widthPixels/getResources().getDisplayMetrics().density);
        int contentWidth=dp(Math.min(screenWidthDp,520));
        FrameLayout.LayoutParams contentParams=new FrameLayout.LayoutParams(
                contentWidth,FrameLayout.LayoutParams.WRAP_CONTENT,Gravity.CENTER);
        keyboardRoot.addView(panel,contentParams);
        return keyboardRoot;
    }
    @Override public void onStartInputView(android.view.inputmethod.EditorInfo info,boolean restarting){
        super.onStartInputView(info,restarting);
        // Re-read Premium and theme preferences before any keyboard panel is rebuilt.
        applyKeyboardPreferences();
        exitHandwritingMode();
        // Reset all composing/input state synchronously on the IME main thread.
        // Dictionary initialization is asynchronous and must never gate first input.
        InputConnection inputConnection=getCurrentInputConnection();
        if(inputConnection!=null){
            clearPendingPreposed(inputConnection);
            inputConnection.finishComposingText();
        }else{
            preposedInputState.cancel();
        }
        typedBuffer="";
        activeWordBuffer.setLength(0);activeSyllableBuilder.setLength(0);hasPendingThawetho=false;characterKeyUpGate.reset();lastRenderedSuggestionKey="";
        myanglishPhraseBuffer="";
        lastAutoCorrectOriginal="";lastAutoCorrectCorrected="";lastAutoCorrectTerminator="";
        lastTextKeyProcessAt=0;
        privateInputField=isPasswordInput(info);
        browserOrAutocompleteField=isBrowserOrAutocompleteField(info);
        shift=english&&!myanglishMode&&!privateInputField&&isEnglishSentenceStart();
        englishCapsLock=false;lastEnglishShiftTap=0;
        lastSpaceTapTime=0;
        rebuild();
        if(privateInputField&&candidates!=null)candidates.removeAllViews();
        refreshCandidates(); attachVoiceDownloadObserver();
    }
    @Override public void onUpdateSelection(int oldSelStart,int oldSelEnd,int newSelStart,int newSelEnd,
            int candidatesStart,int candidatesEnd){
        super.onUpdateSelection(oldSelStart,oldSelEnd,newSelStart,newSelEnd,candidatesStart,candidatesEnd);
        long now=android.os.SystemClock.uptimeMillis();
        boolean moved=oldSelStart!=newSelStart||oldSelEnd!=newSelEnd;
        long directCommitGrace=browserOrAutocompleteField?700L:450L;
        boolean directCommitCallback=android.os.SystemClock.uptimeMillis()-lastDirectMyanmarCommitAt<directCommitGrace;
        boolean manualCursorMove=moved&&Math.abs(newSelStart-oldSelStart)>1&&!directCommitCallback;
        if(manualCursorMove){
            typedBuffer="";activeWordBuffer.setLength(0);activeSyllableBuilder.setLength(0);hasPendingThawetho=false;myanglishPhraseBuffer="";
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
        if(!english||myanglishMode||privateInputField)return false;
        InputConnection ic=getCurrentInputConnection();
        if(ic==null)return true;
        CharSequence before=ic.getTextBeforeCursor(4,0);
        if(before==null||before.length()==0)return true;
        String text=before.toString();
        return text.endsWith(". ")||text.endsWith("! ")||text.endsWith("? ");
    }
    private void updateEnglishAutoCaps(){
        if(!english||myanglishMode||privateInputField)return;
        boolean shouldShift=isEnglishSentenceStart();
        if(shouldShift!=shift&&!englishCapsLock){shift=shouldShift;rebuild();}
    }
    @Override public void onFinishInputView(boolean finishingInput){
        latestQueryId.incrementAndGet();dictionaryRequestSequence.incrementAndGet();
        suggestionHandler.removeCallbacksAndMessages(null);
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
        stopDeleteRepeat();stopVoiceTyping();detachVoiceDownloadObserver();
        super.onFinishInputView(finishingInput);
    }
    private void attachVoiceDownloadObserver(){
        if(voiceDownloadObserver!=null)return;
        voiceDownloadObserver=workInfos->{
            if(candidates==null||workInfos==null||workInfos.isEmpty())return;
            WorkInfo info=workInfos.get(0);
            if(info.getState()==WorkInfo.State.ENQUEUED){
                String reason=info.getProgress().getString(VoiceModelDownloadWorker.STATUS_KEY);
                if(!hasInternetConnection()){
                    showVoiceStatus("အင်တာနက်လိုင်း မရှိပါ (ပြန်စမ်းရန် နှိပ်ပါ)");
                }else if(reason!=null&&!reason.isEmpty()){
                    showVoiceStatus(reason);
                }else{
                    showVoiceStatus("အသံမော်ဒယ် စတင်ရန် စောင့်နေသည်...");
                }
            }else if(info.getState()==WorkInfo.State.RUNNING){
                int percent=info.getProgress().getInt(VoiceModelDownloadWorker.PROGRESS_KEY,0);
                showVoiceStatus("အသံမော်ဒယ် ဒေါင်းလုဒ်ဆွဲနေသည်... "+percent+"%");
            }else if(info.getState()==WorkInfo.State.SUCCEEDED){
                showVoiceStatus("အသံမော်ဒယ် ဒေါင်းလုဒ်ပြီးပါပြီ။ အသံခလုတ်ကို ထပ်နှိပ်ပါ။");
            }else if(info.getState()==WorkInfo.State.FAILED){
                String reason=info.getOutputData().getString(VoiceModelDownloadWorker.ERROR_KEY);
                showVoiceStatus(reason==null||reason.isEmpty()
                        ?"ဒေါင်းလုဒ် မအောင်မြင်ပါ - ပြန်စမ်းရန် နှိပ်ပါ":reason);
            }
        };
        WorkManager.getInstance(getApplicationContext())
                .getWorkInfosForUniqueWorkLiveData(VoiceModelDownloadWorker.UNIQUE_WORK_NAME)
                .observeForever(voiceDownloadObserver);
    }
    private void detachVoiceDownloadObserver(){
        if(voiceDownloadObserver==null)return;
        WorkManager.getInstance(getApplicationContext())
                .getWorkInfosForUniqueWorkLiveData(VoiceModelDownloadWorker.UNIQUE_WORK_NAME)
                .removeObserver(voiceDownloadObserver);
        voiceDownloadObserver=null;
    }
    private void rebuild(){
        if(panel==null)return; panel.removeAllViews(); panel.setBackground(liquidGlassTheme?liquidPanelBackground():new ColorDrawable(bg));
        if(keyboardRoot!=null)keyboardRoot.setBackground(liquidGlassTheme?liquidPanelBackground():new ColorDrawable(bg));
        if(handwriting){buildHandwritingPanel();return;}
        if(paliMode){buildPaliPanel();return;}
        if(emojiPicker){buildEmojiPanel();return;}

        // Four evenly weighted feature tabs, with a compact settings shortcut pinned right.
        LinearLayout top=new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL);
        addPaliFunction(top);
        addHandwritingFunction(top);
        addSettingsShortcut(top);
        panel.addView(top,new LinearLayout.LayoutParams(-1,dp(44)));

        candidates=new LinearLayout(this);
        candidates.setGravity(Gravity.CENTER_VERTICAL);
        candidates.setPadding(0,dp(3),0,dp(3));
        candidates.setClipToPadding(false);
        candidates.setClipChildren(false);
        panel.addView(candidates,new LinearLayout.LayoutParams(-1,keyDp(41)));
        refreshCandidates();

        if(symbols){
            addSymbolNumberRow();
            addKeyRow(SYM[1],1,SYM.length);
            addSymbolsActionRow(SYM[2]);
        }else if(english){
            addKeyRow(EN[0],0,EN.length);
            addKeyRow(EN[1],1,EN.length);
            addEnglishActionRow(EN[2]);
        }else if(shift){
            addMyanmarShiftNumberRow();
            addMyanmarFullRow(MM_SHIFT[1]);
            addCenteredMyanmarRow(MM_SHIFT[2],2);
            addMyanmarShiftActionRow();
        }else{
            addMyanmarNumberRow();
            addMyanmarFullRow(MM[1]);
            addCenteredMyanmarRow(MM[2],2);
            addMyanmarActionRow();
        }

        // Bottom navigation: Myanmar modes expose both Burmese punctuation marks.
        LinearLayout bottom=new LinearLayout(this); bottom.setGravity(Gravity.CENTER);
        String symbolLabel=symbols?(english?"ABC":"ကခဂ"):(english?"123":"?၁၂၃");
        String spaceLabel=myanglishMode?"Myanglish":(english?"English":"မြန်မာ");
        addBottom(bottom,symbolLabel,1.3f,()->{symbols=!symbols;shift=false;rebuild();});
        addBottomIcon(bottom,R.drawable.ic_keyboard_emoji,"Emoji",1.0f,this::showEmojiPicker);
        addBottomIcon(bottom,R.drawable.ic_keyboard_globe,"ဘာသာစကားပြောင်းရန်",1.0f,this::cycleInputMode);
        addSpacebarKey(bottom,spaceLabel,3.2f,()->{
            if(myanglishMode)finishMyanglishWord();else finishWith(" ");
        });
        if(!english){
            addPunctuationBottom(bottom,"၊",1.0f);
            addBottom(bottom,"။",1.0f,()->finishWith("။"));
        }else{
            addBottom(bottom,".",1.0f,()->finishWith("."));
        }
        addBottomIcon(bottom,R.drawable.ic_keyboard_enter,"Enter",1.5f,this::enterAction);
        panel.addView(bottom,new LinearLayout.LayoutParams(-1,keyDp(43)));
    }
    private void showEmojiPicker(){
        stopVoiceTyping();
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
            if(fixed!=null){fixed.height=dp(278);fixed.width=dp(Math.min(
                    getResources().getConfiguration().screenWidthDp>0
                            ?getResources().getConfiguration().screenWidthDp:520,520));
                fixed.gravity=Gravity.CENTER;panel.setLayoutParams(fixed);}
        }
        panel.setBackground(liquidGlassTheme?liquidPanelBackground():new ColorDrawable(bg));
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
        language.setSingleLine(true);language.setBackground(round(functionBg,dp(14)));
        language.setContentDescription("Return to keyboard");
        bottom.addView(language,new LinearLayout.LayoutParams(dp(42),dp(36)));
        language.setOnClickListener(v->closeEmojiPicker());

        LinearLayout icons=new LinearLayout(this);
        icons.setGravity(Gravity.CENTER);
        icons.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams iconsParams=new LinearLayout.LayoutParams(0,dp(40),1f);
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
            LinearLayout.LayoutParams tabParams=new LinearLayout.LayoutParams(0,dp(36),1f);
            tabParams.setMargins(dp(1),0,dp(1),0);
            icons.addView(tab,tabParams);
            tab.setOnClickListener(v->{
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
        bottom.addView(delete,new LinearLayout.LayoutParams(dp(42),dp(36)));
        delete.setOnTouchListener((view,event)->{
            if(event.getActionMasked()==MotionEvent.ACTION_DOWN){
                stopDeleteRepeat();deletePressed=true;
                deleteDownTime=android.os.SystemClock.uptimeMillis();backspace();
                deleteRepeatTask=new Runnable(){public void run(){
                    if(!deletePressed)return;
                    long held=android.os.SystemClock.uptimeMillis()-deleteDownTime;
                    if(held>=600)deleteWordBeforeCursor();else backspace();
                    handler.postDelayed(this,held>=600?90:65);
                }};
                handler.postDelayed(deleteRepeatTask,65);return true;
            }
            if(event.getActionMasked()==MotionEvent.ACTION_UP||event.getActionMasked()==MotionEvent.ACTION_CANCEL){
                stopDeleteRepeat();return true;
            }
            return true;
        });
        panel.addView(bottom,new LinearLayout.LayoutParams(-1,keyDp(43)));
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
            item.setBackground(liquidGlassTheme?createKeyBackground(false):borderlessSelectableBackground());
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
            holder.emoji.setOnClickListener(v->{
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
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,keyDp(45),1f);
            p.setMargins(dp(1),keyDp(2),dp(1),keyDp(2));row.addView(v,p);
            bindCharacterKey(v,()->typeText(value),value);
        }
        panel.addView(row,new LinearLayout.LayoutParams(-1,keyDp(49)));
    }
    private void addMyanmarShiftNumberRow(){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER);
        for(String value:MM_SHIFT[0]){
            TextView v=key(value,false,18);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,keyDp(45),1f);
            p.setMargins(dp(1),keyDp(2),dp(1),keyDp(2));row.addView(v,p);
            bindCharacterKey(v,()->typeText(value),value);
            v.setOnLongClickListener(w->{showAlternates(v,value);return true;});
        }
        panel.addView(row,new LinearLayout.LayoutParams(-1,keyDp(49)));
    }
    private void addMyanmarFullRow(String[] values){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER);
        for(String value:values){
            TextView v=key(value,false,19);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,keyDp(45),1f);
            p.setMargins(dp(1),keyDp(2),dp(1),keyDp(2));row.addView(v,p);
            bindCharacterKey(v,()->typeText(value),value);
            v.setOnLongClickListener(w->{showAlternates(v,value);return true;});
        }
        panel.addView(row,new LinearLayout.LayoutParams(-1,keyDp(49)));
    }
    private void addCenteredMyanmarRow(String[] values,int rowIndex){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER);
        int inset=dp(8);row.setPadding(inset,0,inset,0);
        boolean shiftedThirdRow=shift&&!english&&!symbols&&rowIndex==2;
        if(shiftedThirdRow)row.setWeightSum(9.0f);
        float[] shiftedWeights={1.0f,1.15f,0.92f,0.92f,1.0f,1.25f,0.92f,0.92f,0.92f};
        for(int i=0;i<values.length;i++){
            String value=values[i];
            TextView v=key(value,false,value.length()>2?16:19);
            float weight=shiftedThirdRow&&i<shiftedWeights.length?shiftedWeights[i]:1.0f;
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,keyDp(45),weight);
            p.setMargins(dp(2),keyDp(2),dp(2),keyDp(2));row.addView(v,p);
            bindCharacterKey(v,()->typeText(value),value);
            v.setOnLongClickListener(w->{showAlternates(v,value);return true;});
        }
        panel.addView(row,new LinearLayout.LayoutParams(-1,keyDp(49)));
    }
    private void addEnglishActionRow(String[] values){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER);
        addEnglishShiftKey(row);
        for(String value:values){
            boolean upper=shift||englishCapsLock;
            String display=upper?value.toUpperCase(java.util.Locale.ROOT):value.toLowerCase(java.util.Locale.ROOT);
            TextView v=key(display,false,17);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,keyDp(45),1f);
            p.setMargins(dp(1),keyDp(2),dp(1),keyDp(2));row.addView(v,p);
            bindCharacterKey(v,()->{
                String out=(shift||englishCapsLock)?value.toUpperCase(java.util.Locale.ROOT):value.toLowerCase(java.util.Locale.ROOT);
                typeText(out);
                if(shift&&!englishCapsLock){shift=false;lastEnglishShiftTap=0;rebuild();}
            },display);
            v.setOnLongClickListener(w->{showAlternates(v,value);return true;});
        }
        addActionIconKey(row,R.drawable.ic_keyboard_backspace,"Backspace",1.5f,this::backspace);
        panel.addView(row,new LinearLayout.LayoutParams(-1,keyDp(49)));
    }
    private void addEnglishShiftKey(LinearLayout row){
        ImageView v=new ImageView(this);v.setImageResource(R.drawable.ic_keyboard_shift);
        v.setColorFilter(englishCapsLock?accent:ink);v.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        v.setBackground(round(functionBg,dp(7)));v.setContentDescription("Shift / Caps Lock");
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,keyDp(45),1.5f);
        p.setMargins(dp(1),keyDp(2),dp(1),keyDp(2));row.addView(v,p);
        v.setOnClickListener(w->{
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
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,keyDp(45),1f);
            p.setMargins(dp(1),keyDp(2),dp(1),keyDp(2));row.addView(v,p);
            bindCharacterKey(v,()->typeText(value),value);
            if(!english){
                v.setOnLongClickListener(w->{typeText(alternate);return true;});
            }
        }
        panel.addView(row,new LinearLayout.LayoutParams(-1,keyDp(49)));
    }
    private void addSymbolsActionRow(String[] values){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER);
        int inset=dp(17);row.setPadding(inset,0,inset,0);
        for(String value:values){
            TextView v=key(value,false,17);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,keyDp(45),1f);
            p.setMargins(dp(1),keyDp(2),dp(1),keyDp(2));row.addView(v,p);
            bindCharacterKey(v,()->typeText(value),value);
            v.setOnLongClickListener(w->{showAlternates(v,value);return true;});
        }
        addActionIconKey(row,R.drawable.ic_keyboard_backspace,"Backspace",1.5f,this::backspace);
        panel.addView(row,new LinearLayout.LayoutParams(-1,keyDp(49)));
    }
    private void addMyanmarActionRow(){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER);
        addActionIconKey(row,R.drawable.ic_keyboard_shift,"Shift",1.4f,()->{shift=true;rebuild();});
        for(String value:MM[3]){
            TextView v=key(value,false,19);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,keyDp(45),1f);
            p.setMargins(dp(1),keyDp(2),dp(1),keyDp(2));row.addView(v,p);
            bindCharacterKey(v,()->typeText(value),value);
            v.setOnLongClickListener(w->{showAlternates(v,value);return true;});
        }
        addActionIconKey(row,R.drawable.ic_keyboard_backspace,"Backspace",1.4f,this::backspace);
        panel.addView(row,new LinearLayout.LayoutParams(-1,keyDp(49)));
    }
    private void addMyanmarShiftActionRow(){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER);
        addActionIconKey(row,R.drawable.ic_keyboard_shift,"Shift Active",1.4f,()->{shift=false;rebuild();});
        for(String value:MM_SHIFT[3]){
            TextView v=key(value,false,19);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,keyDp(45),1f);
            p.setMargins(dp(1),keyDp(2),dp(1),keyDp(2));row.addView(v,p);
            bindCharacterKey(v,()->typeText(value),value);
            v.setOnLongClickListener(w->{showAlternates(v,value);return true;});
        }
        addActionIconKey(row,R.drawable.ic_keyboard_backspace,"Backspace",1.4f,this::backspace);
        panel.addView(row,new LinearLayout.LayoutParams(-1,keyDp(49)));
    }
    private void addActionIconKey(LinearLayout row,int icon,String description,float weight,Runnable action){
        ImageView v=new ImageView(this);v.setImageResource(icon);v.setColorFilter(ink);
        v.setScaleType(ImageView.ScaleType.CENTER_INSIDE);v.setBackground(round(functionBg,dp(7)));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,keyDp(45),weight);
        p.setMargins(dp(1),keyDp(2),dp(1),keyDp(2));row.addView(v,p);v.setContentDescription(description);
        if("Backspace".equals(description)){
            v.setOnTouchListener((view,event)->{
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
                if(event.getActionMasked()==MotionEvent.ACTION_UP||event.getActionMasked()==MotionEvent.ACTION_CANCEL){stopDeleteRepeat();return true;}
                return true;
            });
        }else{
            v.setOnClickListener(w->action.run());
        }
    }
    private void sendDpadKeyEvents(InputConnection connection,int keyCode){
        if(connection==null)return;
        connection.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,keyCode));
        connection.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,keyCode));
    }

    private void addSpacebarKey(LinearLayout row,String label,float weight,Runnable tapAction){
        TextView v=key(label,true,label.length()>7?11:14);
        v.setContentDescription("လက်ရှိဘာသာစကား: "+label+"။ ဘယ်ညာပွတ်၍ ဘာသာစကားပြောင်းရန်");
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,keyDp(40),weight);
        p.setMargins(dp(2),keyDp(1),dp(2),keyDp(1));row.addView(v,p);
        final float[] downX={0f},downY={0f},lastCursorX={0f};
        final boolean[] trackpad={false};
        final float swipeThreshold=dp(42),cursorStep=dp(12);
        final long[] downAt={0};
        v.setOnTouchListener((view,event)->{
            switch(event.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    downX[0]=event.getX();downY[0]=event.getY();lastCursorX[0]=event.getX();
                    downAt[0]=android.os.SystemClock.uptimeMillis();trackpad[0]=false;
                    if(vibrationEnabled)view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    view.setScaleX(.98f);view.setScaleY(.98f);return true;
                case MotionEvent.ACTION_MOVE:
                    float dx=event.getX()-downX[0];
                    if(!trackpad[0]&&android.os.SystemClock.uptimeMillis()-downAt[0]>=150
                            &&Math.abs(dx)>dp(2)&&Math.abs(event.getY()-downY[0])<dp(24)){
                        trackpad[0]=true;lastCursorX[0]=downX[0];
                    }
                    if(trackpad[0]){
                        float movement=event.getX()-lastCursorX[0];
                        int steps=(int)(movement/cursorStep);
                        if(steps!=0){
                            InputConnection ic=getCurrentInputConnection();
                            if(ic!=null){int keyCode=steps<0?android.view.KeyEvent.KEYCODE_DPAD_LEFT:android.view.KeyEvent.KEYCODE_DPAD_RIGHT;
                                for(int i=0;i<Math.abs(steps);i++)sendDpadKeyEvents(ic,keyCode);}
                            lastCursorX[0]+=steps*cursorStep;
                        }
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    float delta=event.getX()-downX[0];
                    long held=android.os.SystemClock.uptimeMillis()-downAt[0];
                    view.setScaleX(1f);view.setScaleY(1f);
                    if(trackpad[0])return true;
                    if(held<150&&Math.abs(delta)>=swipeThreshold){switchInputMode(delta>0?1:-1);}
                    else if(held>=150&&Math.abs(delta)>=swipeThreshold){
                        InputConnection ic=getCurrentInputConnection();
                        if(ic!=null){int keyCode=delta<0?android.view.KeyEvent.KEYCODE_DPAD_LEFT:android.view.KeyEvent.KEYCODE_DPAD_RIGHT;
                            int steps=Math.max(1,(int)(Math.abs(delta)/cursorStep));for(int i=0;i<steps;i++)sendDpadKeyEvents(ic,keyCode);}
                    }else{
                        if(english&&!myanglishMode)typeText(" ");else tapAction.run();
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    view.setScaleX(1f);view.setScaleY(1f);return true;
                default:return true;
            }
        });
    }
    private void addBottomIcon(LinearLayout row,int icon,String description,float weight,Runnable action){
        ImageView v=new ImageView(this);v.setImageResource(icon);v.setColorFilter(ink);
        v.setScaleType(ImageView.ScaleType.CENTER_INSIDE);v.setBackground(round(functionBg,dp(8)));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,keyDp(39),weight);
        p.setMargins(dp(2),keyDp(1),dp(2),keyDp(1));row.addView(v,p);v.setContentDescription(description);
        v.setOnClickListener(w->action.run());
    }
    private void cycleInputMode(){
        switchInputMode(1);
    }
    private void switchInputMode(int direction){
        clearLanguageComposingState();
        stopVoiceTyping();
        int current=myanglishMode?1:(english?2:0);
        int next=(current+(direction>=0?1:2))%3;
        english=next!=0;
        myanglishMode=next==1;
        paliMode=false;
        symbols=false;shift=false;englishCapsLock=false;lastEnglishShiftTap=0;typedBuffer="";
        rebuild();
    }

    private void finishMyanglishWord(){
        if(!myanglishMode){
            if(english)typeText(" ");
            return;
        }
        InputConnection ic=getCurrentInputConnection();if(ic==null)return;
        playKeySound(AudioManager.FX_KEYPRESS_SPACEBAR);
        if(myanglishDictionary!=null&&myanglishDictionary.hasLongerAliasPrefix(typedBuffer)){
            if(!typedBuffer.endsWith(" ")){
                typedBuffer+=" ";
                ic.setComposingText(typedBuffer,1);
            }
            refreshCandidates();
            return;
        }
        String selected=myanglishDictionary==null?null:myanglishDictionary.exact(typedBuffer);
        // Never guess a Myanmar conversion on Space. A fuzzy prefix or phonetic
        // fallback may be shown as a candidate, but only an exact alias is committed
        // automatically. Unknown English words (software, download, OK, names, etc.)
        // remain exactly as typed until the user explicitly chooses a suggestion.
        if(selected==null||selected.isEmpty())selected=typedBuffer;
        // commitText replaces the active composing span; it does not append beside it.
        safeCommitText(ic,selected,1);
        safeCommitText(ic," ",1);
        typedBuffer="";refreshCandidates();
    }

    private void addPaliFunction(LinearLayout row){
        LinearLayout tab=new LinearLayout(this);
        tab.setGravity(Gravity.CENTER);
        tab.setOrientation(LinearLayout.HORIZONTAL);
        tab.setBackground(toolbarKeyBackground());
        TextView mark=new TextView(this);
        mark.setText("က္က");
        mark.setTextColor(ink);
        mark.setTextSize(17);
        mark.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));
        mark.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams markParams=new LinearLayout.LayoutParams(dp(22),dp(22));
        markParams.setMargins(0,0,dp(5),0);
        tab.addView(mark,markParams);
        TextView label=new TextView(this);
        label.setText("ပါဠ်ဆင့်");
        label.setTextColor(ink);
        label.setTextSize(12);
        label.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        styleToolbarLabel(label);
        tab.addView(label);
        row.addView(tab,mainToolbarTabParams());
        tab.setContentDescription("ပါဠ်ဆင့်စာလုံးများ ဖွင့်ရန်");
        tab.setOnClickListener(v->{
            if(vibrationEnabled)v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            playKeySound(AudioManager.FX_KEYPRESS_STANDARD);
            showPaliPanel();
        });
    }
    private void addHandwritingFunction(LinearLayout row){
        LinearLayout tab=new LinearLayout(this);
        tab.setGravity(Gravity.CENTER);
        tab.setOrientation(LinearLayout.HORIZONTAL);
        tab.setBackground(toolbarKeyBackground());
        ImageView pen=new ImageView(this);
        pen.setImageResource(R.drawable.ic_gboard_handwriting);
        pen.setColorFilter(ink);
        pen.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(dp(20),dp(20));
        ip.setMargins(0,0,dp(5),0);
        tab.addView(pen,ip);
        TextView label=new TextView(this);
        label.setText("လက်ရေး");
        label.setTextColor(ink);
        label.setTextSize(12);
        label.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        styleToolbarLabel(label);
        tab.addView(label);
        row.addView(tab,mainToolbarTabParams());
        tab.setContentDescription("လက်ရေးထည့်သွင်းမှု");
        tab.setOnClickListener(v->{exitHandwritingMode();handwriting=true;isHandwritingMode=true;
            handwritingLanguage=english?"en-US":"my";rebuild();});
    }
    private void addVoiceFunction(LinearLayout row){
        FrameLayout frame=new FrameLayout(this);
        frame.setBackground(toolbarKeyBackground());
        View ring=new View(this);
        ring.setBackground(voiceRingBackground());
        ring.setVisibility(View.GONE);
        FrameLayout.LayoutParams ringParams=new FrameLayout.LayoutParams(dp(28),dp(28),Gravity.CENTER);
        frame.addView(ring,ringParams);
        ImageView mic=new ImageView(this);
        mic.setImageResource(R.drawable.ic_gboard_mic);
        mic.setColorFilter(ink);
        mic.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        mic.setPadding(dp(4),0,dp(4),0);
        FrameLayout.LayoutParams iconParams=new FrameLayout.LayoutParams(-1,-1);
        frame.addView(mic,iconParams);
        TextView dot=new TextView(this);
        dot.setText("●");
        dot.setTextColor(Color.rgb(239,68,68));
        dot.setTextSize(9);
        dot.setVisibility(View.GONE);
        FrameLayout.LayoutParams dotParams=new FrameLayout.LayoutParams(dp(14),dp(14),Gravity.TOP|Gravity.END);
        dotParams.setMargins(0,dp(1),dp(2),0);
        frame.addView(dot,dotParams);
        frame.setContentDescription("အသံဖြင့် စာရိုက်ရန်");
        row.addView(frame,mainToolbarTabParams());
        voiceMicFrame=frame;
        voiceToolbarMic=mic;
        voiceRecordingDot=dot;
        voicePulseRing=ring;
        frame.setOnClickListener(v->toggleVoiceTyping());
        updateVoiceRecordingVisuals(false);
    }
    private void addSettingsShortcut(LinearLayout row){
        ImageView settings=new ImageView(this);
        settings.setImageResource(R.drawable.ic_settings_24);
        settings.setColorFilter(ink);
        settings.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        settings.setPadding(dp(8),dp(8),dp(8),dp(8));
        settings.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        GradientDrawable surface=toolbarKeyBackground();
        settings.setBackground(surface);
        settings.setContentDescription("ကီးဘုတ် ဆက်တင်များ ဖွင့်ရန်");
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(dp(38),dp(38),0f);
        params.setMargins(dp(2),0,dp(2),0);
        row.addView(settings,params);
        settings.setOnClickListener(v->{
            if(vibrationEnabled)v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            playKeySound(AudioManager.FX_KEYPRESS_STANDARD);
            try{
                Intent intent=new Intent(this,MainActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
                startActivity(intent);
            }catch(Exception ignored){}
        });
    }
    private void addTranslatorFunction(LinearLayout row){
        LinearLayout tab=new LinearLayout(this);
        tab.setGravity(Gravity.CENTER);
        tab.setOrientation(LinearLayout.HORIZONTAL);
        tab.setBackground(toolbarKeyBackground());
        ImageView icon=new ImageView(this);
        icon.setImageResource(android.R.drawable.ic_menu_search);
        icon.setColorFilter(ink);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(dp(16),dp(16));
        ip.setMargins(0,0,dp(4),0);
        tab.addView(icon,ip);
        TextView label=new TextView(this);
        label.setText("ဘာသာပြန်");
        label.setTextColor(ink);
        if(liquidGlassTheme)label.setShadowLayer(dp(3),0,dp(1),0xCC000000);
        label.setTextSize(11);
        label.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        styleToolbarLabel(label);
        tab.addView(label);
        row.addView(tab,mainToolbarTabParams());
        tab.setContentDescription("စာသားနှင့် Screenshot ဘာသာပြန်ရန်");
        tab.setOnClickListener(v->{
            stopVoiceTyping();
            try{
                String sourceText="";
                InputConnection connection=getCurrentInputConnection();
                if(connection!=null){
                    CharSequence selected=connection.getSelectedText(0);
                    if(selected==null||selected.toString().trim().isEmpty())
                        selected=connection.getTextBeforeCursor(500,0);
                    if(selected!=null)sourceText=selected.toString().trim();
                }
                startActivity(new Intent(this,TranslatorActivity.class)
                        .putExtra("source_text",sourceText)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            }catch(Exception ignored){}
        });
    }
    private void addIconFunction(LinearLayout row,int iconResource,String description,Runnable action,float weight){
        ImageView icon=new ImageView(this);
        icon.setImageResource(iconResource);
        icon.setColorFilter(ink);
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        icon.setPadding(dp(5),dp(3),dp(5),dp(3));
        icon.setBackground(round(functionBg,dp(9)));
        icon.setContentDescription(description);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(36),weight);
        p.setMargins(dp(2),0,dp(2),0);
        row.addView(icon,p);
        icon.setOnClickListener(v->action.run());
    }
    private GradientDrawable toolbarKeyBackground(){
        GradientDrawable d=new GradientDrawable();
        d.setColor(liquidGlassTheme?0x2660A5FA:functionBg);
        d.setCornerRadius(dp(8));
        int border=liquidGlassTheme?0x73FFFFFF:(ink==Color.WHITE?Color.rgb(71,85,105):Color.rgb(100,116,139));
        d.setStroke(dp(1),border);
        return d;
    }
    private LinearLayout.LayoutParams mainToolbarTabParams(){
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,dp(42),1f);
        params.setMargins(dp(3),dp(1),dp(3),dp(1));
        return params;
    }
    private void styleToolbarLabel(TextView label){
        label.setGravity(Gravity.CENTER);
        label.setPadding(dp(4),0,dp(4),0);
        label.setMaxLines(1);
        label.setSingleLine(true);
        androidx.core.widget.TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(
                label,10,13,1,android.util.TypedValue.COMPLEX_UNIT_SP);
    }
    private void addFunction(LinearLayout row,String label,Runnable action,float weight){
        TextView v=key(label,true,13);
        v.setGravity(Gravity.CENTER);
        v.setBackground(toolbarKeyBackground());
        styleToolbarLabel(v);
        row.addView(v,mainToolbarTabParams());
        v.setOnClickListener(w->action.run());
    }
    private void bindCharacterKey(View view,Runnable insertAction,String previewText){
        view.setOnTouchListener((key,event)->{
            int action=event.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN){
                characterKeyUpGate.onDown(previewText);
                if(vibrationEnabled)key.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                playKeySound(AudioManager.FX_KEYPRESS_STANDARD);
                key.setScaleX(.96f);key.setScaleY(.96f);
                if(popupEnabled)showPreview(key,previewText);
                return true;
            }
            if(action==MotionEvent.ACTION_UP){
                key.setScaleX(1f);key.setScaleY(1f);
                if(!characterKeyUpGate.accept(previewText)){
                    handler.postDelayed(this::hidePreview,80);
                    return true;
                }
                insertAction.run();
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
            boolean latin=english||myanglishMode;
            boolean upper=latin&&(shift||englishCapsLock)&&value.length()==1;
            String display=upper?value.toUpperCase(java.util.Locale.ROOT):value.toLowerCase(java.util.Locale.ROOT);
            TextView v=key(display,false,latin?17:19);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,keyDp(45),1);
            p.setMargins(dp(2),keyDp(3),dp(2),keyDp(3)); row.addView(v,p);
            bindCharacterKey(v,()->{
                String out=value;
                if(latin&&(shift||englishCapsLock)&&out.length()==1)out=out.toUpperCase(java.util.Locale.ROOT);
                typeText(out);
                if(latin&&shift&&!englishCapsLock){shift=false;lastEnglishShiftTap=0;rebuild();}
            },display);
            v.setOnLongClickListener(w->{showAlternates(v,value);return true;});
        }
        panel.addView(row,new LinearLayout.LayoutParams(-1,keyDp(51)));
    }
    private void addBottom(LinearLayout row,String label,float weight,Runnable action){
        TextView v=key(label,true,label.length()>4?12:15);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,keyDp(40),weight);
        p.setMargins(dp(2),keyDp(1),dp(2),keyDp(1));row.addView(v,p);
        if("⌫".equals(label)){
            v.setOnTouchListener((view,event)->{
                int actionType=event.getActionMasked();
                if(actionType==MotionEvent.ACTION_DOWN){
                    stopDeleteRepeat();
                    if(vibrationEnabled)view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    view.setScaleX(.96f);view.setScaleY(.96f);
                    deletePressed=true;backspace();
                    deleteRepeatTask=()->{
                        if(!deletePressed)return;
                        backspace();handler.postDelayed(deleteRepeatTask,65);
                    };
                    handler.postDelayed(deleteRepeatTask,420);
                    return true;
                }
                if(actionType==MotionEvent.ACTION_UP||actionType==MotionEvent.ACTION_CANCEL){
                    stopDeleteRepeat();view.setScaleX(1f);view.setScaleY(1f);
                    handler.postDelayed(MayMiImeService.this::hidePreview,80);
                    return true;
                }
                return true;
            });
        }else{
            v.setOnTouchListener((view,event)->{
                int actionType=event.getActionMasked();
                if(actionType==MotionEvent.ACTION_DOWN){
                    if(vibrationEnabled)view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    if("Space".equals(label))playKeySound(AudioManager.FX_KEYPRESS_SPACEBAR);
                    view.setScaleX(.96f);view.setScaleY(.96f);
                    return true;
                }
                if(actionType==MotionEvent.ACTION_UP){
                    view.setScaleX(1f);view.setScaleY(1f);
                    action.run();
                    return true;
                }
                if(actionType==MotionEvent.ACTION_CANCEL){view.setScaleX(1f);view.setScaleY(1f);}
                return true;
            });
        }
    }
    private void addPunctuationBottom(LinearLayout row,String value,float weight){
        addBottom(row,value,weight,()->finishWith(value));
        View keyView=row.getChildAt(row.getChildCount()-1);
        keyView.setOnLongClickListener(v->{showAlternates(v,value);return true;});
    }
    private void stopDeleteRepeat(){
        deletePressed=false;deleteDownTime=0;
        if(deleteRepeatTask!=null){
            handler.removeCallbacks(deleteRepeatTask);
            deleteRepeatTask=null;
        }
    }
    private void deleteWordBeforeCursor(){
        lastTextKeyProcessAt=android.os.SystemClock.uptimeMillis();
        InputConnection ic=getCurrentInputConnection();if(ic==null)return;
        if(myanglishMode&&!typedBuffer.isEmpty()){
            int end=typedBuffer.length();
            while(end>0&&Character.isWhitespace(typedBuffer.codePointBefore(end)))end-=Character.charCount(typedBuffer.codePointBefore(end));
            while(end>0&&!Character.isWhitespace(typedBuffer.codePointBefore(end)))end-=Character.charCount(typedBuffer.codePointBefore(end));
            typedBuffer=typedBuffer.substring(0,end);
            ic.setComposingText(typedBuffer,1);refreshCandidates();return;
        }
        if(!english&&!typedBuffer.isEmpty()){
            deleteBeforeCodePoints(ic,typedBuffer.codePointCount(0,typedBuffer.length()));
            typedBuffer="";activeWordBuffer.setLength(0);refreshCandidates();return;
        }
        CharSequence before=ic.getTextBeforeCursor(24,0);
        if(before==null||before.length()==0)return;
        int end=before.length();
        while(end>0&&Character.isWhitespace(Character.codePointBefore(before,end)))end-=Character.charCount(Character.codePointBefore(before,end));
        while(end>0&&!Character.isWhitespace(Character.codePointBefore(before,end)))end-=Character.charCount(Character.codePointBefore(before,end));
        int count=Character.codePointCount(before,end,before.length());
        if(count>0){deleteBeforeCodePoints(ic,count);typedBuffer="";refreshCandidates();}
    }
    private TextView key(String label,boolean function,int size){
        TextView v=new TextView(this); v.setText(label); v.setTextSize(size); v.setTextColor(ink);
        v.setGravity(Gravity.CENTER); v.setSingleLine(true); v.setMaxLines(1);
        v.setEllipsize(null); v.setTypeface(Typeface.DEFAULT);
        if(liquidGlassTheme){v.setTextColor(0xFFFFFFFF);v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);v.setShadowLayer(dp(1.5f),0,dp(1),0x99000000);}
        v.setPadding(dp(2),0,dp(2),0);
        androidx.core.widget.TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(
                v,14,18,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        v.setIncludeFontPadding(false); v.setBackground(createKeyBackground(function));
        // Flat surfaces avoid dozens of simultaneous hardware elevation layers.
        // Character keys use bindCharacterKey's single ACTION_UP listener.
        // Action/toolbar keys use their dedicated click or touch handler.
        return v;
    }
    private android.graphics.drawable.Drawable createKeyBackground(boolean function){
        if(liquidGlassTheme){
            GradientDrawable face=new GradientDrawable();
            face.setColor(function?0x2660A5FA:0x33FFFFFF);
            face.setCornerRadius(dp(9));
            face.setStroke(dp(1),function?0x4D93C5FD:0x59FFFFFF);
            GradientDrawable depth=new GradientDrawable();
            depth.setColor(0x66000000);
            depth.setCornerRadius(dp(9));
            android.graphics.drawable.LayerDrawable layers=
                    new android.graphics.drawable.LayerDrawable(
                            new android.graphics.drawable.Drawable[]{depth,face});
            layers.setLayerInset(0,0,dp(1),0,0);
            layers.setLayerInset(1,0,0,0,dp(2));
            return layers;
        }
        GradientDrawable face=round(function?functionBg:keyBg,dp(function?8:5));
        android.graphics.drawable.Drawable shadow=getDrawable(R.drawable.bg_key_shadow);
        android.graphics.drawable.LayerDrawable layers=new android.graphics.drawable.LayerDrawable(
                new android.graphics.drawable.Drawable[]{shadow,face});
        layers.setLayerInset(0,0,0,0,0);
        layers.setLayerInset(1,0,0,0,dp(2));
        return layers;
    }
    private GradientDrawable liquidPanelBackground(){
        GradientDrawable glass=new GradientDrawable();
        // Opaque-enough smoked tint prevents chat text beneath the IME from
        // competing with key legends while retaining a translucent glass look.
        glass.setColor(0xCC121622);
        glass.setCornerRadius(dp(12));
        glass.setStroke(dp(1),0x66FFFFFF);
        return glass;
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
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    // Scale the complete 329dp keyboard stack: 40dp toolbar + 41dp candidates + four 49dp rows + 43dp bottom row + 9dp vertical padding.
    private float keyboardHeightScale(){
        android.content.res.Configuration c=getResources().getConfiguration();
        float screenHeightDp=c.screenHeightDp>0?c.screenHeightDp:
                getResources().getDisplayMetrics().heightPixels/getResources().getDisplayMetrics().density;
        boolean landscape=c.orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        float cap=screenHeightDp*(landscape?0.48f:0.36f);
        return Math.min(1f,Math.max(0.45f,cap/329f));
    }
    private int keyDp(float value){return dp(value*keyboardHeightScale());}
    private void dismissKeyPopups(){
        if(previewPopup!=null){try{previewPopup.dismiss();}catch(Exception ignored){}}
    }
    private void initializePreviewPopup(){
        if(previewPopup!=null)return;
        TextView bubble=new TextView(this);previewBubble=bubble;bubble.setTextSize(27);bubble.setTextColor(liquidGlassTheme?Color.WHITE:Color.rgb(30,31,36));bubble.setGravity(Gravity.CENTER);
        if(liquidGlassTheme){
            GradientDrawable glass=new GradientDrawable();
            glass.setColor(0xB3FFFFFF);
            glass.setCornerRadius(dp(12));glass.setStroke(dp(1),0xCCFFFFFF);bubble.setBackground(glass);
            bubble.setTextColor(Color.WHITE);bubble.setShadowLayer(dp(3),0,dp(1),0xCC000000);
        }else bubble.setBackground(round(Color.WHITE,dp(12)));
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
        if(!popupEnabled)return;
        TextView bubble;
        if(previewPopup==null)initializePreviewPopup();
        bubble=(TextView)previewPopup.getContentView();
        bubble.setText(value);
        int popupWidth=dp(58), popupHeight=dp(62);
        previewPopup.setWidth(popupWidth);previewPopup.setHeight(popupHeight);
        // Anchor the preview to the exact key being pressed. Center it over that
        // key and place it immediately above the key, not at a fixed keyboard position.
        try{
            int offsetX=(anchor.getWidth()-popupWidth)/2,offsetY=-anchor.getHeight()-popupHeight;
            if(previewPopup.isShowing())previewPopup.update(anchor,offsetX,offsetY,popupWidth,popupHeight);
            else previewPopup.showAsDropDown(anchor,offsetX,offsetY);
        }catch(Exception ignored){}
    }
    private void hidePreview(){if(previewPopup!=null){try{previewPopup.dismiss();}catch(Exception ignored){}}}
    private void showAlternates(View anchor,String base){
        hidePreview();initializePreviewPopup();
        String[] options=alternates(base);
        LinearLayout choices=new LinearLayout(this);choices.setPadding(dp(5),dp(5),dp(5),dp(5));
        choices.setBackground(liquidGlassTheme?round(Color.WHITE,dp(12)):round(Color.rgb(48,50,58),dp(12)));
        for(String option:options){
            TextView t=new TextView(this);t.setText(option);t.setTextSize(19);t.setTextColor(Color.WHITE);
            if(liquidGlassTheme)t.setShadowLayer(dp(3),0,dp(1),0xCC000000);
            t.setGravity(Gravity.CENTER);t.setPadding(dp(9),dp(7),dp(9),dp(7));
            choices.addView(t);t.setOnClickListener(v->{typeText(option);if(previewPopup!=null&&previewPopup.isShowing())previewPopup.dismiss();});
        }
        previewPopup.setContentView(choices);previewPopup.setFocusable(true);
        previewPopup.setWidth(-2);previewPopup.setHeight(-2);previewPopup.setElevation(dp(9));
        int[] pos=new int[2];anchor.getLocationOnScreen(pos);
        try{previewPopup.showAtLocation(panel,Gravity.NO_GRAVITY,Math.max(0,pos[0]-dp(35)),Math.max(dp(2),pos[1]-dp(62)));}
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
        stopVoiceTyping();
        exitHandwritingMode();
        clearLanguageComposingState();
        paliMode=!paliMode;
        rebuild();
        refreshCandidates();
    }

    private void buildPaliPanel(){
        // Keep the stacked-consonant picker within the same compact IME footprint.
        int targetHeight=dp(Math.round(329f*keyboardHeightScale()));
        if(keyboardRoot!=null){
            FrameLayout.LayoutParams rootParams=(FrameLayout.LayoutParams)panel.getLayoutParams();
            if(rootParams!=null){
                rootParams.height=targetHeight;
                rootParams.gravity=Gravity.CENTER;
                panel.setLayoutParams(rootParams);
            }
        }
        panel.setPadding(dp(4),dp(4),dp(4),dp(5));
        panel.setBackground(liquidGlassTheme?liquidPanelBackground():new ColorDrawable(bg));

        LinearLayout header=new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(4),0,dp(3),0);
        TextView title=new TextView(this);
        title.setText("ပါဠ်ဆင့် စာလုံးများ");
        title.setTextColor(accent);
        if(liquidGlassTheme)title.setShadowLayer(dp(3),0,dp(1),0xCC000000);
        title.setTextSize(15);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(title,new LinearLayout.LayoutParams(0,-1,1f));

        ImageView keyboard=new ImageView(this);
        keyboard.setImageResource(R.drawable.ic_keyboard_24);
        keyboard.setColorFilter(ink);
        keyboard.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        keyboard.setBackground(round(functionBg,dp(9)));
        keyboard.setContentDescription("စာရိုက်ရန် ကီးဘုတ်သို့ ပြန်သွားရန်");
        LinearLayout.LayoutParams keyboardParams=new LinearLayout.LayoutParams(dp(38),dp(32));
        header.addView(keyboard,keyboardParams);
        keyboard.setOnClickListener(v->closePaliPanel());
        panel.addView(header,new LinearLayout.LayoutParams(-1,dp(38)));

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

        addPaliBottomView(bottom,key("?၁၂၃",true,12),1.3f);
        bottom.getChildAt(0).setContentDescription("သင်္ကေတများ ဖွင့်ရန်");
        bottom.getChildAt(0).setOnClickListener(v->{paliMode=false;symbols=true;shift=false;rebuild();});
        addPaliBottomIcon(bottom,R.drawable.ic_keyboard_emoji,"Emoji",1.0f,this::showEmojiPicker);
        addPaliBottomIcon(bottom,R.drawable.ic_keyboard_globe,"ဘာသာစကားပြောင်းရန်",1.0f,this::cycleInputMode);
        TextView space=key("ပါဠိ",true,15);
        space.setTypeface(Typeface.DEFAULT_BOLD);
        space.setContentDescription("ပါဠိ စကားလုံးကြား အကွာအဝေး ထည့်ရန်");
        addPaliBottomView(bottom,space,3.2f);
        space.setOnClickListener(v->finishWith(" "));
        addPaliPunctuationBottom(bottom,"၊",1.0f);
        addPaliBottomView(bottom,key("။",true,15),1.0f);
        bottom.getChildAt(bottom.getChildCount()-1).setOnClickListener(v->finishWith("။"));
        addPaliBottomIcon(bottom,R.drawable.ic_return_24,"Enter",1.5f,this::enterAction);
        panel.addView(bottom,new LinearLayout.LayoutParams(-1,dp(44)));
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
        myanglishMode=false;
        symbols=false;
        shift=false;
        englishCapsLock=false;
        closePaliPanel();
    }

    private void addPaliBottomView(LinearLayout row,View view,float weight){
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,dp(40),weight);
        params.setMargins(dp(2),dp(1),dp(2),dp(1));
        row.addView(view,params);
    }

    private void addPaliPunctuationBottom(LinearLayout row,String value,float weight){
        TextView punctuation=key(value,true,15);
        addPaliBottomView(row,punctuation,weight);
        punctuation.setOnClickListener(v->finishWith(value));
        punctuation.setOnLongClickListener(v->{showAlternates(v,value);return true;});
    }

    private void addPaliBottomIcon(LinearLayout row,int drawable,String description,float weight,Runnable action){
        ImageView icon=new ImageView(this);
        icon.setImageResource(drawable);
        icon.setColorFilter(ink);
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        icon.setPadding(dp(9),dp(8),dp(9),dp(8));
        icon.setBackground(round(functionBg,dp(8)));
        icon.setContentDescription(description);
        addPaliBottomView(row,icon,weight);
        icon.setOnClickListener(v->action.run());
    }

    private final class PaliConjunctAdapter extends RecyclerView.Adapter<PaliConjunctAdapter.Holder>{
        final class Holder extends RecyclerView.ViewHolder{
            final TextView label;
            Holder(TextView view){super(view);label=view;}
        }
        @Override public Holder onCreateViewHolder(ViewGroup parent,int viewType){
            TextView item=new TextView(MayMiImeService.this);
            item.setTextColor(ink);
            item.setTextSize(18);
            item.setTypeface(Typeface.DEFAULT_BOLD);
            item.setGravity(Gravity.CENTER);
            item.setSingleLine(true);
            item.setMaxLines(1);
            item.setIncludeFontPadding(false);
            item.setPadding(dp(2),0,dp(2),0);
            item.setBackground(createKeyBackground(false));
            RecyclerView.LayoutParams params=new RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,dp(44));
            params.setMargins(dp(2),dp(2),dp(2),dp(2));
            item.setLayoutParams(params);
            return new Holder(item);
        }
        @Override public void onBindViewHolder(Holder holder,int position){
            String conjunct=PALI[position];
            holder.label.setText(conjunct);
            holder.label.setContentDescription(conjunct);
            holder.label.setOnClickListener(v->typeText(conjunct));
        }
        @Override public int getItemCount(){return PALI.length;}
    }

    private String handwritingModelLanguage(){return ("en-US".equals(handwritingLanguage)||"myanglish".equals(handwritingLanguage))?"en-US":"my";}
    private void setHandwritingLanguage(String language){
        finishHandwritingInput();handwritingLanguage=language;handwritingModelDownloaded=false;
        closeHandwritingRecognizer();handwritingDownloadTag="";rebuild();
    }
    private String handwritingReadyText(){
        if("en-US".equals(handwritingLanguage))return "Ready for English handwriting";
        if("myanglish".equals(handwritingLanguage))return "Write Myanglish (e.g., mingalar)";
        return "လက်ရေးဖတ်ရန် အသင့်ဖြစ်ပါပြီ";
    }
    private String handwritingClearText(){return "my".equals(handwritingLanguage)||"pali".equals(handwritingLanguage)?"ရှင်းရန်":"Clear";}
    private void exitHandwritingMode(){
        isHandwritingMode=false;handwriting=false;recognitionGenerationId++;
        handwritingRequestGate.invalidate();handwritingHandler.removeCallbacksAndMessages(null);
        autoCommitRunnable=null;handwritingRecognitionPending=false;handwritingHasCurrentResult=false;
        InputConnection ic=getCurrentInputConnection();try{if(ic!=null)ic.finishComposingText();}catch(Exception ignored){}
        handwritingComposingText="";
        if(handwritingCanvas!=null){handwritingCanvas.clear();handwritingCanvas.setEnabled(false);}
        if(handwritingContainer!=null)handwritingContainer.setVisibility(View.GONE);
        if(panel!=null){panel.setVisibility(View.VISIBLE);panel.setEnabled(true);panel.requestFocus();
            ViewGroup.LayoutParams lp=panel.getLayoutParams();if(lp!=null){lp.height=ViewGroup.LayoutParams.WRAP_CONTENT;panel.setLayoutParams(lp);}}
        closeHandwritingRecognizer();
        if(panel!=null)rebuild();
    }

    private TextView handwritingModeButton(String label,boolean selected,Runnable action){
        TextView button=key(label,true,13);
        button.setBackground(round(selected?Color.rgb(75,101,160):functionBg,dp(8)));
        button.setTextColor(ink);
        button.setOnClickListener(v->action.run());
        return button;
    }
    private void buildHandwritingPanel(){
        handwritingContainer=new LinearLayout(this);handwritingContainer.setOrientation(LinearLayout.VERTICAL);
        panel.addView(handwritingContainer,new LinearLayout.LayoutParams(-1,dp(286)));
        LinearLayout modes=new LinearLayout(this);
        modes.setGravity(Gravity.CENTER);
        modes.setOrientation(LinearLayout.HORIZONTAL);
        String current=handwritingLanguage;
        TextView mm=handwritingModeButton("မြန်မာ","my".equals(current),()->setHandwritingLanguage("my"));
        TextView en=handwritingModeButton("English","en-US".equals(current),()->setHandwritingLanguage("en-US"));
        TextView mya=handwritingModeButton("Myanglish","myanglish".equals(current),()->setHandwritingLanguage("myanglish"));
        TextView pali=handwritingModeButton("ပါဠိ","pali".equals(current),()->setHandwritingLanguage("pali"));
        for(TextView v:new TextView[]{mm,en,mya,pali}){
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(37),1f);
            p.setMargins(dp(2),keyDp(2),dp(2),keyDp(2));modes.addView(v,p);
        }
        ImageView back=new ImageView(this);
        back.setImageResource(R.drawable.ic_keyboard_24);
        back.setColorFilter(ink);
        back.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        back.setBackground(toolbarKeyBackground());
        back.setContentDescription("မြန်မာကီးဘုတ်သို့ ပြန်ရန်");
        LinearLayout.LayoutParams backParams=new LinearLayout.LayoutParams(dp(38),dp(36));
        backParams.setMargins(dp(2),keyDp(2),dp(2),keyDp(2));
        modes.addView(back,backParams);
        back.setOnClickListener(v->{
            exitHandwritingMode();
            english=false;myanglishMode=false;paliMode=false;handwriting=false;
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
        handwritingStatus=new TextView(this);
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
        actions.setGravity(Gravity.CENTER);
        addBottom(actions,handwritingClearText(),1f,this::clearHandwritingInput);
        addHandwritingIconAction(actions,R.drawable.ic_undo_24,0.8f,this::undoHandwritingStroke);
        addHandwritingIconAction(actions,R.drawable.ic_redo_24,0.8f,this::redoHandwritingStroke);
        addBottom(actions,"Space",1.2f,this::finishHandwritingAndTypeSpace);
        addHandwritingIconAction(actions,R.drawable.ic_backspace_24,0.8f,this::backspaceHandwriting);
        addHandwritingIconAction(actions,R.drawable.ic_return_24,0.8f,()->{finishHandwritingInput();enterAction();});
        handwritingContainer.addView(actions,new LinearLayout.LayoutParams(-1,dp(43)));
        ensureHandwritingRecognizer();
    }
    private void addHandwritingIconAction(LinearLayout row,int drawable,float weight,Runnable action){
        ImageView icon=new ImageView(this);icon.setImageResource(drawable);icon.setColorFilter(ink);
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);icon.setPadding(dp(9),dp(7),dp(9),dp(7));
        icon.setBackground(round(functionBg,dp(8)));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(40),weight);p.setMargins(dp(2),dp(1),dp(2),dp(1));row.addView(icon,p);
        icon.setOnClickListener(v->action.run());
    }
    private void setHandwritingStatus(String message){
        if(message!=null&&("en-US".equals(handwritingLanguage)||"myanglish".equals(handwritingLanguage))){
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
                if("myanglish".equals(handwritingLanguage)){
                    List<String> phonetic=new ArrayList<>();
                    for(String latin:words)for(String candidate:MyanglishDictionary.transliterationCandidates(latin))
                        if(candidate!=null&&!candidate.isEmpty()&&!phonetic.contains(candidate))phonetic.add(candidate);
                    if(!phonetic.isEmpty())words=phonetic;
                }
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
            boolean darkCandidates=liquidGlassTheme||bg==Color.rgb(22,22,24);
            option.setTextColor(liquidGlassTheme||darkCandidates?Color.WHITE:Color.rgb(15,23,42));
            option.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
            if(liquidGlassTheme)option.setShadowLayer(dp(3),0,dp(1),0xCC000000);
            option.setGravity(Gravity.CENTER);
            option.setSingleLine(true);
            GradientDrawable candidateSurface=new GradientDrawable();
            candidateSurface.setColor(liquidGlassTheme?0x26FFFFFF:(darkCandidates?Color.rgb(44,53,72):Color.rgb(226,232,240)));
            candidateSurface.setCornerRadius(dp(10));
            candidateSurface.setStroke(dp(1),liquidGlassTheme?0x73FFFFFF:(darkCandidates?0x59FFFFFF:Color.rgb(203,213,225)));
            option.setBackground(candidateSurface);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(36),1);
            p.setMargins(dp(2),dp(1),dp(2),dp(1));
            handwritingCandidateRow.addView(option,p);
            option.setOnClickListener(v->{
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
    private void toggleVoiceTyping(){
        if(voiceSessionActive){
            requestStopVoiceTyping();
            return;
        }
        startVoiceTyping();
    }
    private void requestStopVoiceTyping(){
        if(!voiceSessionActive||voiceSessionCommitted)return;
        if(!voiceListening){
            showVoiceStatus("အသံကို စာသားပြောင်းနေပါတယ်…");
            return;
        }
        voiceListening=false;
        cancelVoiceMaxTimeout();
        finishVoiceCaptureFeedback();
        stopVoiceVisualFeedback();
        showVoiceStatus("အသံကို စာသားပြောင်းနေပါတယ်…");
        if(speechRecognizer!=null){
            try{
                speechRecognizer.stopListening();
                final int session=voiceSessionId;
                handler.postDelayed(()->{
                    if(session==voiceSessionId&&!voiceSessionCommitted){
                        destroySpeechRecognizer();
                        finishVoiceSession(session,"");
                    }
                },6000L);
            }catch(RuntimeException error){
                finishVoiceSession(voiceSessionId,"");
                destroySpeechRecognizer();
            }
        }else{
            MayMiOfflineVoice.stop();
        }
    }
    private void startVoiceTyping(){
        InputConnection input=getCurrentInputConnection();
        if(input!=null){try{input.finishComposingText();}catch(RuntimeException ignored){}}
        activeSyllableBuilder.setLength(0);
        typedBuffer="";
        activeWordBuffer.setLength(0);
        hasPendingThawetho=false;
        myanglishPhraseBuffer="";
        hasActiveVoiceComposing=false;
        if(android.os.Build.VERSION.SDK_INT>=23
                &&checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
            openVoiceSetup();return;
        }
        stopVoiceTyping();
        voiceSessionActive=true;
        playVoiceStartFeedback();
        final int session=voiceSessionId;
        voiceRecognitionStartedAt=android.os.SystemClock.elapsedRealtime();
        voiceSessionCommitted=false;
        voiceLiveTranscript="";
        final String nativeLanguage=(english||myanglishMode)?"en-US":"my-MM";
        if(!SpeechRecognizer.isRecognitionAvailable(this)){
            startOfflineVoiceTyping(session);
            return;
        }
        try{
            speechRecognizer=SpeechRecognizer.createSpeechRecognizer(this);
            speechRecognizer.setRecognitionListener(new RecognitionListener(){
                @Override public void onReadyForSpeech(Bundle params){
                    if(session!=voiceSessionId)return;
                    voiceListening=true;startVoiceVisualFeedback();showVoiceStatus("စကားပြောပါ...");
                }
                @Override public void onBeginningOfSpeech(){if(session==voiceSessionId)voiceListening=true;}
                @Override public void onRmsChanged(float rmsdB){
                    if(session==voiceSessionId)updateVoiceRms(rmsdB);
                }
                @Override public void onBufferReceived(byte[] buffer){}
                @Override public void onEndOfSpeech(){
                    if(session==voiceSessionId){
                        voiceListening=false;
                        finishVoiceCaptureFeedback();
                        stopVoiceVisualFeedback();
                        // Keep the session active until final results arrive.
                        showVoiceStatus("ပြောထားတဲ့အသံကို စာသားပြောင်းနေပါတယ်…");
                    }
                }
                @Override public void onError(int error){
                    if(session!=voiceSessionId)return;
                    voiceListening=false;
                    finishVoiceCaptureFeedback();
                    voiceListening=false;
                    stopVoiceVisualFeedback();
                    destroySpeechRecognizer();
                    long elapsed=android.os.SystemClock.elapsedRealtime()-voiceRecognitionStartedAt;
                    if(elapsed<800L || !hasInternetConnection()
                            || error==SpeechRecognizer.ERROR_CLIENT || error==SpeechRecognizer.ERROR_SERVER
                            || error==SpeechRecognizer.ERROR_NETWORK || error==SpeechRecognizer.ERROR_NETWORK_TIMEOUT){
                        voiceLiveTranscript="";
                        playVoiceStartFeedback();
                        startOfflineVoiceTyping(session);
                        return;
                    }
                    if(error==SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS){
                        finishVoiceSession(session,"");
                        showVoiceStatus("မိုက်ခွင့်ပြုချက် မရသေးပါ။");
                    }else{
                        finishVoiceSession(session,"");
                    }
                }
                @Override public void onResults(Bundle results){
                    if(session!=voiceSessionId)return;
                    voiceListening=false;
                    finishVoiceCaptureFeedback();
                    ArrayList<String> matches=results==null?null:
                            results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    String finalText=matches==null||matches.isEmpty()?"":matches.get(0);
                    finishVoiceSession(session,finalText);
                    destroySpeechRecognizer();
                }
                @Override public void onPartialResults(Bundle partialResults){
                    if(session!=voiceSessionId||partialResults==null)return;
                    ArrayList<String> matches=partialResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if(matches!=null&&!matches.isEmpty()){
                        String partialText=matches.get(0);
                        voiceLiveTranscript=partialText;
                        InputConnection ic=getCurrentInputConnection();
                        if(ic!=null){
                            try{ic.setComposingText(partialText,1);hasActiveVoiceComposing=true;}catch(RuntimeException ignored){}
                        }
                        showVoiceStatus("ကြားရသည်: "+partialText);
                    }
                }
                @Override public void onEvent(int eventType,Bundle params){}
            });
            Intent intent=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE,nativeLanguage);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE,nativeLanguage);
            intent.putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE,false);
            intent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,false);
            intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true);
            intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,1500L);
            intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,1500L);
            intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,4);
            speechRecognizer.startListening(intent);
            voiceListening=true;
            startVoiceMaxTimeout(session);
            startVoiceVisualFeedback();
            showVoiceStatus("စကားပြောပါ...");
        }catch(Exception error){
            if(session==voiceSessionId){
                destroySpeechRecognizer();
                finishVoiceSession(session,"");
                showVoiceStatus("Android အသံဝန်ဆောင်မှု မစတင်နိုင်ပါ။ ထပ်စမ်းကြည့်ပါ။");
            }
        }
    }
    private void startOfflineVoiceTyping(final int session){
        if(session!=voiceSessionId)return;
        destroySpeechRecognizer();
        voiceListening=true;
        startVoiceVisualFeedback();
        startVoiceMaxTimeout(session);
        showVoiceStatus("စကားပြောပါ...");
        final String whisperLanguage=(english||myanglishMode)?"en":"my";
        MayMiOfflineVoice.start(this,whisperLanguage,new MayMiOfflineVoice.Listener(){
            @Override public void onStatus(String message){
                if(session==voiceSessionId)showVoiceStatus(message);
            }
            @Override public void onRmsChanged(float rmsdB){
                if(session==voiceSessionId)updateVoiceRms(rmsdB);
            }
            @Override public void onPartialText(String text){
                if(session!=voiceSessionId||text==null||text.trim().isEmpty())return;
                voiceLiveTranscript=text.trim();
                InputConnection ic=getCurrentInputConnection();
                if(ic!=null){
                    try{ic.setComposingText(voiceLiveTranscript,1);hasActiveVoiceComposing=true;}catch(RuntimeException ignored){}
                }
                showVoiceStatus("ကြားရသည်: "+voiceLiveTranscript);
            }
            @Override public void onCandidates(List<String> values){
                if(session!=voiceSessionId)return;
                finishVoiceCaptureFeedback();
                String finalText=values==null||values.isEmpty()?"":values.get(0);
                handler.post(()->finishVoiceSession(session,finalText));
            }
            @Override public void onError(String message){
                if(session!=voiceSessionId)return;
                finishVoiceCaptureFeedback();
                voiceListening=false;
                stopVoiceVisualFeedback();
                cancelVoiceMaxTimeout();
                InputConnection ic=getCurrentInputConnection();
                if(ic!=null&&voiceLiveTranscript.isEmpty()){try{ic.finishComposingText();}catch(RuntimeException ignored){}}
                hasActiveVoiceComposing=false;
                String fallback=voiceLiveTranscript==null?"":voiceLiveTranscript;
                finishVoiceSession(session,fallback);
                if(message!=null&&!message.trim().isEmpty())showVoiceStatus(message);
            }
        });
    }
    private void openVoiceSetup(){
        try{
            startActivity(new Intent(this,MainActivity.class)
                    .putExtra("setup_voice",true)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            showVoiceStatus("အသံအသုံးပြုခွင့်နဲ့ ကိုယ်ရေးလုံခြုံမှုကို အရင်အတည်ပြုပေးပါ။");
        }catch(Exception ignored){
            showVoiceStatus("MayMi အက်ပ်ထဲကနေ အသံအသုံးပြုခွင့်ကို ဖွင့်ပေးပါ။");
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
    private void showVoiceStatus(String message){
        if(candidates==null)return;
        candidates.removeAllViews();
        TextView status=new TextView(this);
        status.setText(voiceListening?((english||myanglishMode)?"● Listening...":"● အသံဖမ်းနေသည်... (စကားပြောပါ)"):message);
        status.setTextColor(voiceListening?Color.rgb(239,68,68):muted);status.setTextSize(12);
        status.setGravity(Gravity.CENTER);status.setSingleLine(true);
        status.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        candidates.addView(status,new LinearLayout.LayoutParams(-1,dp(28)));
        if(voiceListening&&!voiceLiveTranscript.isEmpty()){
            TextView preview=new TextView(this);
            preview.setText("ကြားရသည်: "+voiceLiveTranscript);
            preview.setTextColor(ink);preview.setTextSize(12);
            preview.setGravity(Gravity.CENTER);preview.setSingleLine(true);
            preview.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            candidates.addView(preview,new LinearLayout.LayoutParams(-1,dp(22)));
        }
        if(voiceListening){
            TextView timer=new TextView(this);
            timer.setTextColor(Color.rgb(239,68,68));timer.setTextSize(11);
            timer.setGravity(Gravity.CENTER);
            candidates.addView(timer,new LinearLayout.LayoutParams(-1,dp(18)));
            if(voiceTimerRunnable!=null)voiceUiHandler.removeCallbacks(voiceTimerRunnable);
            voiceTimerRunnable=()->{
                if(!voiceListening||timer.getParent()==null)return;
                long seconds=Math.max(0,(android.os.SystemClock.elapsedRealtime()-voiceRecordingStartedAt)/1000L);
                timer.setText(String.format(java.util.Locale.ROOT,"%02d:%02d",seconds/60,seconds%60));
                voiceUiHandler.postDelayed(voiceTimerRunnable,250);
            };
            voiceTimerRunnable.run();
        }
    }
    private void startVoiceMaxTimeout(final int session){
        cancelVoiceMaxTimeout();
        voiceMaxTimeoutRunnable=()->{
            if(session!=voiceSessionId||voiceSessionCommitted)return;
            finishVoiceCaptureFeedback();
            if(speechRecognizer!=null){
                try{speechRecognizer.stopListening();}catch(RuntimeException ignored){}
                handler.postDelayed(()->{
                    if(session==voiceSessionId&&!voiceSessionCommitted){
                        destroySpeechRecognizer();
                        finishVoiceSession(session,"");
                    }
                },6000L);
            }else{
                // Stop capture at the hard cap, but allow Whisper to decode the
                // buffered ten-second clip before using the live-text safety net.
                MayMiOfflineVoice.stop();
                handler.postDelayed(()->finishVoiceSession(session,""),30000L);
            }
        };
        handler.postDelayed(voiceMaxTimeoutRunnable,10000L);
    }
    private void cancelVoiceMaxTimeout(){
        if(voiceMaxTimeoutRunnable!=null)handler.removeCallbacks(voiceMaxTimeoutRunnable);
        voiceMaxTimeoutRunnable=null;
    }
    private void finishVoiceSession(int session,String finalText){
        if(session!=voiceSessionId||voiceSessionCommitted)return;
        voiceSessionCommitted=true;
        voiceSessionActive=false;
        cancelVoiceMaxTimeout();
        finishVoiceCaptureFeedback();
        voiceListening=false;
        stopVoiceVisualFeedback();
        String text=finalText==null?"":finalText.trim();
        if(text.isEmpty())text=voiceLiveTranscript==null?"":voiceLiveTranscript.trim();
        if(!text.isEmpty())commitVoiceTranscript(text);
        else{
            InputConnection ic=getCurrentInputConnection();
            if(ic!=null){try{if(hasActiveVoiceComposing)ic.setComposingText("",1);ic.finishComposingText();}catch(RuntimeException ignored){}}
            hasActiveVoiceComposing=false;
            voiceLiveTranscript="";
            showVoiceStatus("အသံမကြားရပါ၊ ထပ်မံပြောဆိုပါ (No speech heard, tap mic to retry)");
        }
    }
    private void commitVoiceTranscript(String text){
        if(text==null||text.trim().isEmpty())return;
        String committed=text.trim();
        if(!english&&!myanglishMode){
            committed=MyanmarSpellChecker.normalizeAndValidate(committed);
            if(committed.isEmpty())return;
        }
        InputConnection ic=getCurrentInputConnection();
        if(ic!=null){
            try{
                ic.commitText(committed+" ",1);
                hasActiveVoiceComposing=false;
                typedBuffer+=committed;
                typedBuffer=MyanmarTextBuffer.keepLastCodePoints(typedBuffer,40);
            }catch(RuntimeException ignored){}
        }
        voiceLiveTranscript="";
        showVoiceStatus("ထည့်ပြီးပါပြီ။ ဆက်ပြောနိုင်ပါတယ်။");
        refreshCandidates();
    }
    private void startVoiceVisualFeedback(){
        voiceRecordingStartedAt=android.os.SystemClock.elapsedRealtime();
        voiceLiveTranscript="";
        updateVoiceRecordingVisuals(true);
        voiceRmsStrength=0f;
        if(voiceMicFrame!=null&&voicePulseRing!=null){
            // Breathing animation is modulated by the latest microphone RMS level.
            voicePulseAnimator=ValueAnimator.ofFloat(0f,1f);
            voicePulseAnimator.setDuration(850);
            voicePulseAnimator.setRepeatCount(ValueAnimator.INFINITE);
            voicePulseAnimator.setRepeatMode(ValueAnimator.REVERSE);
            voicePulseAnimator.addUpdateListener(animation->{
                if(voicePulseRing==null||!voiceListening)return;
                float breath=1f+(0.45f*(Float)animation.getAnimatedValue());
                float scale=Math.min(1.45f,breath*(1f+(0.12f*voiceRmsStrength)));
                voicePulseRing.setScaleX(scale);
                voicePulseRing.setScaleY(scale);
                voicePulseRing.setAlpha(0.20f+(0.80f*voiceRmsStrength));
            });
            voicePulseAnimator.start();
            voiceDotAnimator=ObjectAnimator.ofFloat(voiceRecordingDot,"alpha",1f,0.15f);
            voiceDotAnimator.setDuration(500);voiceDotAnimator.setRepeatCount(ValueAnimator.INFINITE);
            voiceDotAnimator.setRepeatMode(ValueAnimator.REVERSE);voiceDotAnimator.start();
        }
    }
    private void updateVoiceRms(float rmsdB){
        if(!voiceListening||voiceMicFrame==null)return;
        voiceRmsStrength=Math.max(0f,Math.min(1f,(rmsdB+55f)/55f));
        if(voicePulseRing!=null)voicePulseRing.setAlpha(0.20f+(0.80f*voiceRmsStrength));
    }
    private void updateVoiceRecordingVisuals(boolean recording){
        if(voiceToolbarMic==null||voiceMicFrame==null)return;
        if(recording){
            voiceToolbarMic.setColorFilter(Color.rgb(239,68,68));
            voiceMicFrame.setBackground(voiceRecordingSurface());
            if(voiceRecordingDot!=null)voiceRecordingDot.setVisibility(View.VISIBLE);
            if(voicePulseRing!=null)voicePulseRing.setVisibility(View.VISIBLE);
        }else{
            voiceToolbarMic.setColorFilter(ink);
            voiceMicFrame.setBackground(round(functionBg,dp(9)));
            if(voiceRecordingDot!=null){voiceRecordingDot.setVisibility(View.GONE);voiceRecordingDot.setAlpha(1f);}
            if(voicePulseRing!=null){voicePulseRing.setVisibility(View.GONE);voicePulseRing.setAlpha(0f);voicePulseRing.setScaleX(1f);voicePulseRing.setScaleY(1f);}
            voiceMicFrame.setScaleX(1f);voiceMicFrame.setScaleY(1f);voiceMicFrame.setAlpha(1f);
        }
    }
    private void stopVoiceVisualFeedback(){
        voiceUiHandler.removeCallbacksAndMessages(null);
        voiceTimerRunnable=null;
        voiceRmsStrength=0f;
        if(voicePulseAnimator!=null){voicePulseAnimator.cancel();voicePulseAnimator=null;}
        if(voicePulseYAnimator!=null){voicePulseYAnimator.cancel();voicePulseYAnimator=null;}
        if(voiceDotAnimator!=null){voiceDotAnimator.cancel();voiceDotAnimator=null;}
        updateVoiceRecordingVisuals(false);
    }
    private GradientDrawable voiceRecordingSurface(){
        GradientDrawable drawable=new GradientDrawable();
        drawable.setColor(0x33EF4444);
        drawable.setCornerRadius(dp(9));
        drawable.setStroke(dp(1),Color.rgb(239,68,68));
        return drawable;
    }
    private GradientDrawable voiceRingBackground(){
        GradientDrawable drawable=new GradientDrawable();
        drawable.setShape(GradientDrawable.OVAL);
        drawable.setColor(Color.TRANSPARENT);
        drawable.setStroke(dp(1),Color.rgb(239,68,68));
        return drawable;
    }
    private void showVoiceCandidates(List<String> values){
        if(candidates==null)return;
        List<String> unique=new ArrayList<>();
        if(values!=null)for(String value:values)
            if(value!=null&&!value.trim().isEmpty()&&!unique.contains(value.trim()))unique.add(value.trim());
        candidates.removeAllViews();
        if(unique.isEmpty()){showVoiceStatus("စာသားမတွေ့ပါ။ ထပ်ပြောကြည့်ပါ။");return;}
        int count=Math.min(4,unique.size());
        for(int i=0;i<count;i++){
            final String transcript=unique.get(i);
            TextView option=key(transcript,false,13);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(34),1);
            p.setMargins(dp(2),dp(1),dp(2),dp(1));candidates.addView(option,p);
            option.setOnClickListener(v->{
                InputConnection ic=getCurrentInputConnection();
                String committed=transcript;
                if(!english&&!myanglishMode){
                    committed=MyanmarSpellChecker.normalizeAndValidate(transcript);
                    if(committed.isEmpty())return;
                }
                if(ic!=null)safeCommitText(ic,committed,1);
                typedBuffer+=committed;
                typedBuffer=MyanmarTextBuffer.keepLastCodePoints(typedBuffer,40);
                stopVoiceTyping();
                refreshCandidates();
            });
        }
    }
    private void destroySpeechRecognizer(){
        if(speechRecognizer!=null){
            try{speechRecognizer.cancel();}catch(Exception ignored){}
            try{speechRecognizer.destroy();}catch(Exception ignored){}
            speechRecognizer=null;
        }
    }
    private void playVoiceStartFeedback(){
        voiceCaptureFeedbackActive=true;
        if(vibrationEnabled&&voiceMicFrame!=null){
            voiceMicFrame.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        }
        if(soundEnabled)VoiceFeedbackSound.playStart(this);
    }
    private void finishVoiceCaptureFeedback(){
        if(!voiceCaptureFeedbackActive)return;
        voiceCaptureFeedbackActive=false;
        if(soundEnabled)VoiceFeedbackSound.playStop(this);
    }
    private void stopVoiceTyping(){
        Runnable reset=()->{
            voiceSessionId++;
            voiceSessionActive=false;
            voiceListening=false;
            cancelVoiceMaxTimeout();
            finishVoiceCaptureFeedback();
            stopVoiceVisualFeedback();
            if(hasActiveVoiceComposing){
                InputConnection ic=getCurrentInputConnection();
                if(ic!=null){try{ic.finishComposingText();}catch(RuntimeException ignored){}}
                hasActiveVoiceComposing=false;
            }
            destroySpeechRecognizer();
            MayMiOfflineVoice.stop();
        };
        if(Looper.myLooper()==Looper.getMainLooper())reset.run();else handler.post(reset);
    }
    @Override public void onDestroy(){
        recognitionGenerationId++;
        handwritingHandler.removeCallbacksAndMessages(null);
        handler.removeCallbacksAndMessages(null);
        autoCommitRunnable=null;
        cancelPendingHandwritingRecognition();
        handwritingDownloadTag="";
        serviceDestroyed=true;
        detachVoiceDownloadObserver();
        if(activeInstance!=null&&activeInstance.get()==this)activeInstance.clear();
        activeInstance=null;
        if(keyboardPrefs!=null&&preferenceListener!=null)keyboardPrefs.unregisterOnSharedPreferenceChangeListener(preferenceListener);
        handwritingRequestGate.invalidate();
        stopDeleteRepeat();
        emojiPicker=false;emojiRecyclerView=null;emojiGridAdapter=null;
        stopVoiceTyping();
        dismissKeyPopups();
        closeHandwritingRecognizer();
        dictionaryRequestSequence.incrementAndGet();
        latestQueryId.incrementAndGet();
        suggestionHandler.removeCallbacksAndMessages(null);
        suggestionExecutor.shutdownNow();
        dictionaryExecutor.shutdownNow();
        if(dictionaryDb!=null){dictionaryDb.close();dictionaryDb=null;}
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
        if(value==null)return;
        InputConnection ic=getCurrentInputConnection();if(ic==null)return;
        lastTextKeyProcessAt=android.os.SystemClock.uptimeMillis();
        if(currentLanguageMode()==LanguageMode.PALI&&preposedInputState.hasPending()){
            clearPendingPreposed(ic);
        }
        if(!english&&!myanglishMode&&typedBuffer.endsWith("\u1039")
                &&(" ".equals(value)||"၊".equals(value)||"။".equals(value)))return;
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
        if(myanglishMode){
            if(value.matches("[A-Za-z]+")){
                typedBuffer+=value;
                myanglishPhraseBuffer+=value;
                ic.setComposingText(typedBuffer,1);
            }else if(" ".equals(value)){
                // Commit the literal separator, never a dictionary replacement.
                ic.finishComposingText();safeCommitText(ic," ",1);
                myanglishPhraseBuffer+=" ";typedBuffer="";
            }else{
                ic.finishComposingText();safeCommitText(ic,value,1);typedBuffer="";myanglishPhraseBuffer="";
            }
            refreshCandidates();return;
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
        // Hard mode boundary: English correction must never touch Myanglish or Myanmar input.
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

    private void finishWith(String value){typeText(value);}
    private void backspace(){
        lastTextKeyProcessAt=android.os.SystemClock.uptimeMillis();
        InputConnection ic=getCurrentInputConnection();if(ic==null)return;
        if(currentLanguageMode()==LanguageMode.MYANMAR&&activeSyllableBuilder.length()>0){
            int prevLen=activeSyllableBuilder.length();
            String remaining=MyanmarComposingBuffer.backspace(activeSyllableBuilder);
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
        if(myanglishMode&&!typedBuffer.isEmpty()){
            int end=typedBuffer.offsetByCodePoints(typedBuffer.length(),-1);
            typedBuffer=typedBuffer.substring(0,end);
            ic.setComposingText(typedBuffer,1);
            refreshCandidates();return;
        }
        // Read the editor's actual text at the cursor and derive the exact suffix
        // being deleted. Keep suggestions only when typedBuffer matches that suffix.
        CharSequence before=ic.getTextBeforeCursor(24,0);
        int deleteCount=before==null?1:MyanmarTextBoundary.codePointsInLastCluster(before);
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
        deleteBeforeCodePoints(ic,deleteCount);
        if(removed!=null&&!typedBuffer.isEmpty()&&typedBuffer.endsWith(removed)){
            typedBuffer=typedBuffer.substring(0,typedBuffer.length()-removed.length());
        }else{
            typedBuffer="";
        }
        refreshCandidates();
    }
    private void enterAction(){
        lastTextKeyProcessAt=android.os.SystemClock.uptimeMillis();
        InputConnection ic=getCurrentInputConnection();if(ic==null)return;
        int action=getCurrentInputEditorInfo()==null?0:getCurrentInputEditorInfo().imeOptions&0xff;
        if(action==android.view.inputmethod.EditorInfo.IME_ACTION_GO||action==android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH||
           action==android.view.inputmethod.EditorInfo.IME_ACTION_SEND||action==android.view.inputmethod.EditorInfo.IME_ACTION_NEXT||
           action==android.view.inputmethod.EditorInfo.IME_ACTION_DONE){if(myanglishMode)try{ic.finishComposingText();}catch(RuntimeException ignored){}
            playKeySound(AudioManager.FX_KEYPRESS_RETURN);ic.performEditorAction(action);}
        else typeText("\n");
        typedBuffer="";activeWordBuffer.setLength(0);
        if(myanglishMode)myanglishPhraseBuffer="";
    }
    private void chooseCandidate(String word){
        lastTextKeyProcessAt=android.os.SystemClock.uptimeMillis();
        InputConnection ic=getCurrentInputConnection();if(ic==null)return;
        if(!english&&!myanglishMode){
            word=MyanmarSpellChecker.normalizeAndValidate(word);
            if(word.isEmpty())return;
        }
        if(myanglishMode){chooseMyanglishEquivalent(word);return;}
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
                String normalized=OfflineDictionaryDb.normalizeMyanmarLookupKey(word);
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
    private void refreshCandidates(){
        if(candidates==null)return;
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
        dictionaryRequestSequence.set(requestId);
        final LanguageMode mode=currentLanguageMode();
        final String prefix=myanglishMode?myanglishPhraseBuffer:typedBuffer;
        if(!suggestionsEnabled||privateInputField){
            if(candidates.getChildCount()>0){candidates.removeAllViews();lastRenderedSuggestionKey="";}
            return;
        }
        if(prefix.isEmpty()){
            if(candidates.getChildCount()>0){candidates.removeAllViews();lastRenderedSuggestionKey="";}
            if(mode==LanguageMode.MYANGLISH)return;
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
        if(mode==LanguageMode.ENGLISH){requestEnglishSuggestions(prefix,requestId);return;}
        if(mode==LanguageMode.MYANGLISH){refreshMyanglishSlots(prefix,requestId);return;}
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
            public List<String> myanglishDictionary(String value){
                return myanglishDictionary==null?new ArrayList<>():myanglishDictionary.suggestions(value,3);
            }
            public List<String> myanglishPhonetic(String value){return MyanglishDictionary.transliterationCandidates(value);}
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
                    }else if(mode==LanguageMode.MYANGLISH)requestMyanglishAssetSuggestions(prefix,found,requestId);
                    else if(mode==LanguageMode.PALI)requestPaliPrefixSuggestions(prefix,found,requestId);
                    if(found.isEmpty()&&mode!=LanguageMode.ENGLISH)found.add(prefix);
                    if(!found.isEmpty())renderCandidateWords(found);
                });
            });
        }catch(java.util.concurrent.RejectedExecutionException ignored){}
    }

    private void requestEnglishSuggestions(String prefix,int requestId){
        if(currentLanguageMode()!=LanguageMode.ENGLISH||prefix==null||prefix.isEmpty()
                ||assetDictionaryDb==null)return;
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
        String key=OfflineDictionaryDb.normalizeMyanmarLookupKey(candidate);
        if(key.contains("ပစ္စယော"))return true;
        synchronized(paliWords){
            for(String pali:paliWords){
                if(key.equals(OfflineDictionaryDb.normalizeMyanmarLookupKey(pali)))return true;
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
        if(currentLanguageMode()!=LanguageMode.MYANMAR||prefix==null||prefix.isEmpty()||dictionaryDb==null)return;
        final List<String> fallbackCopy=new ArrayList<>(fallback);
        // This query serves the visible Myanmar keyboard only. Pali handwriting
        // candidates are ranked separately against the Pali lexicon.
        final String language=OfflineDictionaryDb.suggestionLanguageForMode("my");
        try{
            suggestionExecutor.execute(()->{
                final int myId=requestId;
                if(myId!=latestQueryId.get()||serviceDestroyed)return;
                List<OfflineDictionaryDb.Entry> entries;
                try{
                    entries=dictionaryDb.findMyanmarPrefix(prefix,language,3);
                }catch(Exception ignored){
                    entries=new ArrayList<>();
                }
                if(myId!=latestQueryId.get()||serviceDestroyed)return;
                final List<OfflineDictionaryDb.Entry> results=entries;
                DictionaryDatabaseHelper assets=assetDictionaryDb;
                String assetCorrection=null;
                List<String> assetSpellings=new ArrayList<>();
                if(assets!=null){
                    if(myId!=latestQueryId.get()||serviceDestroyed)return;
                    assetCorrection=assets.findCorrection(prefix);
                    if(myId!=latestQueryId.get()||serviceDestroyed)return;
                    assetSpellings=assets.spellcheckPrefix(prefix,3);
                }
                final String correctionResult=assetCorrection;
                final List<String> spellingResults=assetSpellings;
                if(myId!=latestQueryId.get()||serviceDestroyed)return;
                handler.post(()->{
                    if(requestId!=latestQueryId.get()||requestId!=dictionaryRequestSequence.get()||currentLanguageMode()!=LanguageMode.MYANMAR||candidates==null||!prefix.equals(typedBuffer))return;
                    List<String> dictionaryWords=new ArrayList<>();
                    for(OfflineDictionaryDb.Entry entry:results){
                        if(entry!=null&&entry.script!=null&&!dictionaryWords.contains(entry.script))dictionaryWords.add(entry.script);
                    }
                    if(correctionResult!=null&&!dictionaryWords.contains(correctionResult))dictionaryWords.add(0,correctionResult);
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

    private void requestMyanglishAssetSuggestions(String prefix,List<String> fallback,int requestId){
        if(currentLanguageMode()!=LanguageMode.MYANGLISH||prefix==null||prefix.isEmpty()||assetDictionaryDb==null)return;
        final List<String> fallbackCopy=new ArrayList<>(fallback);
        try{
            suggestionExecutor.execute(()->{
                final int myId=requestId;
                if(myId!=latestQueryId.get()||serviceDestroyed)return;
                List<String> indexed;
                try{indexed=assetDictionaryDb.myanglishPrefix(prefix,5);}
                catch(Exception ignored){indexed=new ArrayList<>();}
                final List<String> results=indexed;
                handler.post(()->{
                    if(requestId!=latestQueryId.get()||requestId!=dictionaryRequestSequence.get()||currentLanguageMode()!=LanguageMode.MYANGLISH||candidates==null
                            ||!prefix.equals(typedBuffer))return;
                    List<String> merged=new ArrayList<>();
                    for(String value:results)if(!merged.contains(value))merged.add(value);
                    for(String value:fallbackCopy)if(!merged.contains(value))merged.add(value);
                    if(!merged.isEmpty())renderCandidateWords(merged.subList(0,Math.min(3,merged.size())));
                });
            });
        }catch(java.util.concurrent.RejectedExecutionException ignored){}
    }

    private void refreshMyanglishSlots(String raw,int requestId){
        final String phrase=raw==null?"":raw.trim().replaceAll("\\s+"," ");
        if(phrase.isEmpty())return;
        try{
            suggestionExecutor.execute(()->{
                final int myId=requestId;
                if(myId!=latestQueryId.get()||serviceDestroyed)return;
                List<String> aliases=myanglishDictionary==null?new ArrayList<>():myanglishDictionary.prefixAliases(phrase);
                String romanized=aliases.isEmpty()
                        ?(myanglishDictionary==null?phrase:myanglishDictionary.romanizedCompletion(phrase))
                        :aliases.get(0);
                String myanmar=myanglishDictionary==null?null:myanglishDictionary.exact(romanized);
                if(myId!=latestQueryId.get()||serviceDestroyed)return;
                String englishMeaning=null;
                if(myId!=latestQueryId.get()||serviceDestroyed)return;
                OfflineDictionaryDb.Entry entry=dictionaryDb==null?null:dictionaryDb.findRoman(romanized,"my");
                if(myId!=latestQueryId.get()||serviceDestroyed)return;
                if(entry==null&&dictionaryDb!=null)entry=dictionaryDb.findRoman(phrase,"my");
                if(entry!=null){
                    if(myanmar==null||myanmar.isEmpty())myanmar=entry.script;
                    englishMeaning=entry.englishMeaning;
                }
                if(myanmar==null||myanmar.isEmpty()){
                    List<String> phonetic=MyanglishDictionary.transliterationCandidates(phrase);
                    if(!phonetic.isEmpty())myanmar=phonetic.get(0);
                }
                if(myanmar==null||myanmar.isEmpty())myanmar=phrase;
                if(englishMeaning==null||englishMeaning.trim().isEmpty()){
                    if(myId!=latestQueryId.get()||serviceDestroyed)return;
                    OfflineDictionaryDb.Entry translation=dictionaryDb==null?null:dictionaryDb.findMyanmarTranslation(myanmar);
                    if(translation!=null)englishMeaning=translation.englishMeaning;
                }
                if(englishMeaning==null||englishMeaning.trim().isEmpty())englishMeaning=myanglishEnglishFallback(romanized,myanmar);
                String left=aliases.size()>1?aliases.get(1):myanmar;
                String right=aliases.size()>2?aliases.get(2):englishMeaning;
                final String center=romanized,leftValue=left,rightValue=right;
                if(myId!=latestQueryId.get()||serviceDestroyed)return;
                handler.post(()->{
                    if(myId!=latestQueryId.get()||requestId!=dictionaryRequestSequence.get()||!myanglishMode||candidates==null
                            ||!phrase.equals(myanglishPhraseBuffer.trim().replaceAll("\\s+"," ")))return;
                    renderMyanglishSlots(leftValue,center,rightValue);
                });
            });
        }catch(java.util.concurrent.RejectedExecutionException ignored){}
    }

    private String myanglishEnglishFallback(String roman,String myanmar){
        String key=roman.toLowerCase(java.util.Locale.ROOT).trim().replaceAll("\\s+"," ");
        if("nay kaung lar".equals(key)||"nay kaung la".equals(key))return "How are you?";
        if("asinpyaylar".equals(key)||"a sin pyay lar".equals(key))return "Are you okay?";
        if("mingalarpar".equals(key)||"mingalar bar".equals(key)||"mingalabar".equals(key))return "Hello";
        if("kyay zu tin par tal".equals(key)||"kyay zu tin par de".equals(key))return "Thank you";
        if("ma shi bu".equals(key))return "No / Don't have";
        if("ဟုတ်ကဲ့".equals(myanmar))return "Yes";
        if("မင်္ဂလာပါ".equals(myanmar))return "Hello";
        if("နေကောင်းလား".equals(myanmar))return "How are you?";
        if("ကျေးဇူးတင်ပါတယ်".equals(myanmar))return "Thank you";
        return "Meaning not in phrasebook yet";
    }

    private void renderMyanglishSlots(String left,String center,String right){
        if(candidates==null)return;
        String renderKey="myanglish|"+left+"|"+center+"|"+right;
        if(renderKey.equals(lastRenderedSuggestionKey))return;
        lastRenderedSuggestionKey=renderKey;
        candidates.removeAllViews();
        String[] labels={left,center,right};
        for(int i=0;i<3;i++){
            final String replacement=labels[i];
            TextView slot=new TextView(this);
            boolean dark=bg==Color.rgb(22,22,24);
            slot.setText(replacement);slot.setTextSize(12);slot.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
            slot.setTextColor(liquidGlassTheme?Color.WHITE:(dark?Color.WHITE:Color.rgb(28,28,30)));slot.setGravity(Gravity.CENTER);slot.setSingleLine(true);
            slot.setEllipsize(android.text.TextUtils.TruncateAt.END);
            slot.setPadding(dp(5),0,dp(5),0);
            GradientDrawable surface=new GradientDrawable();
            if(liquidGlassTheme){
                surface.setColor(0x26FFFFFF);
                surface.setStroke(dp(1),0x73FFFFFF);
                slot.setShadowLayer(dp(3),0,dp(1),0xCC000000);
            }else{
                surface.setColor(dark?Color.rgb(44,44,46):Color.WHITE);
                surface.setStroke(dp(1),dark?Color.rgb(105,105,112):Color.rgb(166,168,176));
            }
            surface.setCornerRadius(dp(8));
            slot.setBackground(surface);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(34),1f);
            lp.setMargins(dp(2),dp(2),dp(2),dp(2));candidates.addView(slot,lp);
            slot.setOnClickListener(v->chooseMyanglishEquivalent(replacement));
        }
    }

    private void chooseMyanglishEquivalent(String replacement){
        InputConnection ic=getCurrentInputConnection();
        if(ic==null||replacement==null||myanglishPhraseBuffer.isEmpty())return;
        String phrase=myanglishPhraseBuffer;
        try{
            ic.finishComposingText();
            CharSequence before=ic.getTextBeforeCursor(Math.min(24,phrase.length()+8),0);
            if(before==null||before.length()<phrase.length()
                    ||!before.toString().endsWith(phrase)){
                typedBuffer="";myanglishPhraseBuffer="";refreshCandidates();return;
            }
            deleteBeforeCodePoints(ic,phrase.codePointCount(0,phrase.length()));
            safeCommitText(ic,replacement,1);
            typedBuffer="";myanglishPhraseBuffer="";
            refreshCandidates();
        }catch(RuntimeException ignored){}
    }

    private void renderCandidateWords(List<String> words){
        if(candidates==null)return;
        List<String> display=words;
        if(myanglishMode&&!words.isEmpty()){
            display=new ArrayList<>();
            if(words.size()>1)display.add(words.get(1));
            display.add(words.get(0));
            if(words.size()>2)display.add(words.get(2));
        }
        StringBuilder renderKeyBuilder=new StringBuilder(currentLanguageMode().name());
        for(String value:display)renderKeyBuilder.append('|').append(value);
        String renderKey=renderKeyBuilder.toString();
        if(renderKey.equals(lastRenderedSuggestionKey))return;
        lastRenderedSuggestionKey=renderKey;
        candidates.removeAllViews();
        if(currentLanguageMode()==LanguageMode.MYANMAR&&myanmarSpellChecker!=null){
            String corrected=myanmarSpellChecker.correct(typedBuffer);
            if(corrected!=null&&display.contains(corrected)){
                display=new ArrayList<>(display);
                display.remove(corrected);
                int slot=Math.min(1,display.size());
                display.add(slot,corrected);
            }
        }
        for(int i=0;i<display.size();i++){
            String word=display.get(i);
            boolean primary=myanglishMode?i==(display.size()==1?0:1):i==display.size()/2;
            TextView t=new TextView(this);
            boolean orthographyMatch=currentLanguageMode()==LanguageMode.MYANMAR&&myanmarSpellChecker!=null
                    &&word.equals(myanmarSpellChecker.correct(typedBuffer));
            t.setText((orthographyMatch?"✓ ":"")+word);t.setTextSize(13);
            t.setTextColor(liquidGlassTheme?Color.WHITE:(primary?Color.WHITE:ink));
            if(liquidGlassTheme){t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);t.setShadowLayer(dp(3),0,dp(1),0xCC000000);}
            if(orthographyMatch)t.setBackground(round(Color.rgb(65,91,76),dp(7)));
            t.setGravity(Gravity.CENTER);t.setSingleLine(true);t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            t.setPadding(dp(6),0,dp(6),0);
            if(liquidGlassTheme){
                t.setBackground(createKeyBackground(true));
            }else{
                t.setBackgroundResource(primary
                        ?R.drawable.bg_suggestion_key_primary
                        :R.drawable.bg_suggestion_key);
            }
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(31),1);
            p.setMargins(dp(2),dp(2),dp(2),dp(2));candidates.addView(t,p);
            t.setOnClickListener(v->chooseCandidate(word));
        }
    }
}