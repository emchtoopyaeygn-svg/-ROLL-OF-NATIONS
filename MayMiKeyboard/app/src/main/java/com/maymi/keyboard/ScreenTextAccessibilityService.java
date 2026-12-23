package com.maymi.keyboard;

import android.accessibilityservice.AccessibilityService;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.HardwareBuffer;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Display;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 * User-triggered universal screen translator. Accessibility text is preferred;
 * screenshots and on-device OCR are used only when the requested text is not exposed.
 */
public final class ScreenTextAccessibilityService extends AccessibilityService {
    private static final String PREFS = "maymi_screen_reader";
    private static final long RESULT_VISIBLE_MS = 12000L;
    private static final int MAX_RESULT_CHARS = 450;
    private static volatile ScreenTextAccessibilityService activeService;
    private static final ExecutorService SCREENSHOT_EXECUTOR = Executors.newSingleThreadExecutor();
    private static final OkHttpClient HTTP = new OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS).readTimeout(10, TimeUnit.SECONDS)
            .callTimeout(12, TimeUnit.SECONDS).build();

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService translationExecutor = Executors.newSingleThreadExecutor();
    private WindowManager windowManager;
    private OfflineDictionaryDb dictionaryDb;
    private TextView bubble;
    private WindowManager.LayoutParams bubbleParams;
    private LinearLayout resultCard;
    private LinearLayout resultContent;
    private TextView directionPill;
    private TextView originalValue;
    private TextView translatedValue;
    private WindowManager.LayoutParams resultParams;
    private float downX, downY;
    private int downWindowX, downWindowY;
    private boolean dragged;
    private boolean dockedRight = true;
    private boolean overlayShown;
    private boolean translatorEnabled;
    private boolean captureInFlight;
    private String currentOriginal = "";
    private String currentTranslation = "";
    private boolean currentMyanmarToEnglish;

    @Override public void onCreate() {
        super.onCreate();
        activeService = this;
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        dictionaryDb = new OfflineDictionaryDb(this);
    }

    public static boolean startScreenTranslator() {
        ScreenTextAccessibilityService service = activeService;
        return service != null && service.enableScreenTranslator();
    }

    /** Compatibility alias for older Settings and TranslatorActivity call sites. */
    public static boolean startGameOverlay() { return startScreenTranslator(); }

    public static void stopGameOverlay() {
        ScreenTextAccessibilityService service = activeService;
        if (service != null) service.disableScreenTranslator(true);
    }

    private boolean enableScreenTranslator() {
        if (!hasOverlayPermission(this)) return false;
        if (!showOverlay()) return false;
        translatorEnabled = true;
        return true;
    }

    private void disableScreenTranslator(boolean remove) {
        translatorEnabled = false;
        main.removeCallbacks(hideTranslation);
        if (remove) removeOverlay();
    }

    private static boolean hasOverlayPermission(Context context) {
        return Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(context);
    }

    private boolean showOverlay() {
        if (overlayShown) return true;
        if (windowManager == null || !hasOverlayPermission(this)) return false;

        TextView floating = new TextView(this);
        floating.setText("文");
        floating.setTextColor(Color.WHITE);
        floating.setTextSize(18);
        floating.setTypeface(null, Typeface.BOLD);
        floating.setGravity(Gravity.CENTER);
        floating.setElevation(dp(8));
        floating.setBackground(rounded(Color.argb(225, 67, 75, 112), dp(20), Color.argb(235, 205, 210, 255)));
        floating.setContentDescription("MayMi Floating Screen Translator");
        bubbleParams = new WindowManager.LayoutParams(
                dp(40), dp(40),
                Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                android.graphics.PixelFormat.TRANSLUCENT);
        bubbleParams.gravity = Gravity.TOP | Gravity.RIGHT;
        bubbleParams.x = dp(8);
        bubbleParams.y = dp(140);
        floating.setOnTouchListener((view, event) -> handleBubbleTouch(event));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(12), dp(10), dp(12), dp(10));
        card.setElevation(dp(14));
        card.setBackground(rounded(Color.argb(242, 24, 28, 38), dp(15), Color.argb(210, 160, 174, 196)));
        card.setVisibility(View.GONE);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView heading = label("MayMi • Screen Translator", 12, Color.rgb(190, 198, 255), true);
        header.addView(heading, new LinearLayout.LayoutParams(0, -2, 1));
        directionPill = label("Auto → မြန်မာ", 11, Color.WHITE, true);
        directionPill.setGravity(Gravity.CENTER);
        directionPill.setPadding(dp(9), dp(6), dp(9), dp(6));
        directionPill.setBackground(rounded(Color.rgb(65, 74, 100), dp(16), Color.rgb(128, 143, 180)));
        directionPill.setOnClickListener(v -> toggleDirection());
        header.addView(directionPill);
        card.addView(header);

        TextView originalTitle = label("Original Text", 10, Color.rgb(164, 174, 194), true);
        LinearLayout.LayoutParams titleParams = wrap();
        titleParams.topMargin = dp(8);
        card.addView(originalTitle, titleParams);
        originalValue = label("", 13, Color.WHITE, false);
        originalValue.setMaxLines(4);
        card.addView(originalValue, wrap());

        TextView translatedTitle = label("Translated Text", 10, Color.rgb(164, 174, 194), true);
        LinearLayout.LayoutParams translatedTitleParams = wrap();
        translatedTitleParams.topMargin = dp(7);
        card.addView(translatedTitle, translatedTitleParams);
        translatedValue = label("", 15, Color.WHITE, true);
        translatedValue.setMaxLines(5);
        card.addView(translatedValue, wrap());

        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        TextView copy = label("Copy", 12, Color.WHITE, true);
        copy.setGravity(Gravity.CENTER);
        copy.setPadding(dp(14), dp(8), dp(14), dp(8));
        copy.setBackground(rounded(Color.rgb(58, 72, 105), dp(10), Color.rgb(115, 132, 175)));
        copy.setOnClickListener(v -> copyTranslation());
        actions.addView(copy);
        TextView close = label("✕", 15, Color.WHITE, true);
        close.setGravity(Gravity.CENTER);
        close.setPadding(dp(14), dp(8), dp(8), dp(8));
        close.setOnClickListener(v -> hideTranslation.run());
        actions.addView(close);
        LinearLayout.LayoutParams actionsParams = wrap();
        actionsParams.topMargin = dp(8);
        card.addView(actions, actionsParams);

        int cardWidth = Math.min(dp(360), Math.max(dp(260), getResources().getDisplayMetrics().widthPixels - dp(24)));
        resultParams = new WindowManager.LayoutParams(
                cardWidth, WindowManager.LayoutParams.WRAP_CONTENT,
                Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                android.graphics.PixelFormat.TRANSLUCENT);
        resultParams.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        resultParams.x = dp(12);
        resultParams.y = dp(54);

        try {
            windowManager.addView(floating, bubbleParams);
            windowManager.addView(card, resultParams);
            bubble = floating;
            resultCard = card;
            overlayShown = true;
            return true;
        } catch (Exception error) {
            try { windowManager.removeView(floating); } catch (Exception ignored) {}
            try { windowManager.removeView(card); } catch (Exception ignored) {}
            bubble = null;
            resultCard = null;
            bubbleParams = null;
            resultParams = null;
            overlayShown = false;
            return false;
        }
    }

    private TextView label(String text, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(null, Typeface.BOLD);
        return view;
    }

    private LinearLayout.LayoutParams wrap() { return new LinearLayout.LayoutParams(-1, -2); }

    private boolean handleBubbleTouch(MotionEvent event) {
        if (bubbleParams == null || bubble == null) return false;
        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getRawX();
                downY = event.getRawY();
                downWindowX = Math.round(event.getRawX() - dp(20));
                downWindowY = Math.round(event.getRawY() - dp(20));
                dragged = false;
                return true;
            case MotionEvent.ACTION_MOVE:
                float dx = event.getRawX() - downX;
                float dy = event.getRawY() - downY;
                if (Math.abs(dx) > dp(7) || Math.abs(dy) > dp(7)) dragged = true;
                if (dragged) {
                    bubbleParams.gravity = Gravity.TOP | Gravity.LEFT;
                    bubbleParams.x = Math.max(0, downWindowX + Math.round(dx));
                    bubbleParams.y = Math.max(dp(30), downWindowY + Math.round(dy));
                    try { windowManager.updateViewLayout(bubble, bubbleParams); } catch (Exception ignored) {}
                }
                return true;
            case MotionEvent.ACTION_UP:
                float x = event.getRawX();
                float y = event.getRawY();
                if (dragged) {
                    dockBubble(x, y);
                    requestTargetedTranslation(x, y);
                } else {
                    requestFullScreenTranslation();
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                dockBubble(event.getRawX(), event.getRawY());
                return true;
            default:
                return true;
        }
    }

    private void dockBubble(float rawX, float rawY) {
        if (bubbleParams == null || bubble == null) return;
        int width = getResources().getDisplayMetrics().widthPixels;
        int height = getResources().getDisplayMetrics().heightPixels;
        boolean left = rawX < width / 2f;
        dockedRight = !left;
        bubbleParams.gravity = Gravity.TOP | (left ? Gravity.LEFT : Gravity.RIGHT);
        bubbleParams.x = dp(8);
        int maxY = Math.max(dp(40), height - dp(90));
        bubbleParams.y = Math.max(dp(48), Math.min(maxY, Math.round(rawY - dp(20))));
        try { windowManager.updateViewLayout(bubble, bubbleParams); } catch (Exception ignored) {}
    }

    private void hideBubbleForCapture() {
        if (bubble != null) bubble.setVisibility(View.INVISIBLE);
    }

    private void restoreBubble() {
        main.post(() -> { if (bubble != null) bubble.setVisibility(View.VISIBLE); });
    }

    private void requestTargetedTranslation(float x, float y) {
        if (!translatorEnabled || captureInFlight) return;
        hideBubbleForCapture();
        main.postDelayed(() -> {
            String nodeText = findTextAt(x, y);
            if (!nodeText.isEmpty()) {
                restoreBubble();
                translateAndShow(nodeText);
            } else {
                captureScreen(true, x, y);
            }
        }, 90L);
    }

    private void requestFullScreenTranslation() {
        if (!translatorEnabled || captureInFlight) return;
        hideBubbleForCapture();
        main.postDelayed(() -> {
            String visibleText = collectVisibleScreenText();
            if (!visibleText.isEmpty()) {
                restoreBubble();
                translateAndShow(firstMeaningfulSentences(visibleText));
            } else {
                captureScreen(false, 0f, 0f);
            }
        }, 90L);
    }

    private String findTextAt(float x, float y) {
        List<AccessibilityNodeInfo> roots = getApplicationRoots();
        try {
            for (AccessibilityNodeInfo root : roots) {
                String found = findNodeAt(root, x, y);
                if (!found.isEmpty()) return found;
            }
        } finally {
            for (AccessibilityNodeInfo root : roots) root.recycle();
        }
        return "";
    }

    private String findNodeAt(AccessibilityNodeInfo node, float x, float y) {
        if (node == null || !node.isVisibleToUser()) return "";
        Rect bounds = new Rect();
        node.getBoundsInScreen(bounds);
        if (!bounds.contains(Math.round(x), Math.round(y))) return "";
        String best = "";
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                String childText = findNodeAt(child, x, y);
                child.recycle();
                if (!childText.isEmpty()) best = childText;
            }
        }
        if (!best.isEmpty()) return best;
        CharSequence text = node.getText();
        if (isMeaningful(text)) return normalize(text.toString());
        CharSequence description = node.getContentDescription();
        return isMeaningful(description) ? normalize(description.toString()) : "";
    }

    private String collectVisibleScreenText() {
        List<AccessibilityNodeInfo> roots = getApplicationRoots();
        LinkedHashSet<String> lines = new LinkedHashSet<>();
        try {
            for (AccessibilityNodeInfo root : roots) collectNodeText(root, lines);
        } finally {
            for (AccessibilityNodeInfo root : roots) root.recycle();
        }
        StringBuilder all = new StringBuilder();
        for (String line : lines) {
            if (all.length() > 0) all.append('\n');
            all.append(line);
        }
        String captured = all.toString();
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("last_screen_text", captured).apply();
        return captured;
    }

    private void collectNodeText(AccessibilityNodeInfo node, Set<String> lines) {
        if (node == null || !node.isVisibleToUser()) return;
        Rect bounds = new Rect();
        node.getBoundsInScreen(bounds);
        // Skip status/navigation chrome and tiny clock, battery, and icon labels.
        if (bounds.bottom <= dp(28) || bounds.height() < dp(9) || bounds.width() < dp(12)) return;
        CharSequence text = node.getText();
        if (isMeaningful(text)) lines.add(normalize(text.toString()));
        else {
            CharSequence description = node.getContentDescription();
            if (isMeaningful(description)) lines.add(normalize(description.toString()));
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                collectNodeText(child, lines);
                child.recycle();
            }
        }
    }

    private List<AccessibilityNodeInfo> getApplicationRoots() {
        List<AccessibilityNodeInfo> roots = new ArrayList<>();
        try {
            AccessibilityNodeInfo active = getRootInActiveWindow();
            if (active != null) roots.add(active);
            for (AccessibilityWindowInfo window : getWindows()) {
                if (window.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
                AccessibilityNodeInfo root = window.getRoot();
                if (root != null) {
                    boolean duplicate = false;
                    for (AccessibilityNodeInfo existing : roots) {
                        if (existing.equals(root)) { duplicate = true; break; }
                    }
                    if (duplicate) root.recycle(); else roots.add(root);
                }
            }
        } catch (Exception ignored) {}
        return roots;
    }

    private boolean isMeaningful(CharSequence value) {
        if (value == null) return false;
        String clean = normalize(value.toString());
        if (clean.length() < 2 || clean.length() > 600) return false;
        return clean.matches("(?s).*\\p{L}.*");
    }

    private String normalize(String value) {
        return value == null ? "" : value.replace('\u00a0', ' ').replaceAll("\\s+", " ").trim();
    }

    private String firstMeaningfulSentences(String text) {
        String clean = text == null ? "" : text.replace('\u00a0', ' ').trim();
        String[] chunks = clean.split("(?<=[.!?။])\\s+|\\R+");
        StringBuilder result = new StringBuilder();
        int count = 0;
        for (String chunk : chunks) {
            String sentence = chunk.trim();
            if (sentence.length() < 3 || !sentence.matches("(?s).*\\p{L}.*")) continue;
            if (result.length() > 0) result.append(' ');
            result.append(sentence);
            if (++count >= 3 || result.length() >= MAX_RESULT_CHARS) break;
        }
        if (result.length() > MAX_RESULT_CHARS) return result.substring(0, MAX_RESULT_CHARS);
        return result.toString();
    }

    private void captureScreen(boolean targeted, float x, float y) {
        if (Build.VERSION.SDK_INT < 30) {
            restoreBubble();
            Toast.makeText(this, "Screenshot OCR အတွက် Android 11 နှင့်အထက် လိုအပ်ပါတယ်။", Toast.LENGTH_LONG).show();
            return;
        }
        if (captureInFlight) { restoreBubble(); return; }
        captureInFlight = true;
        try {
            takeScreenshot(Display.DEFAULT_DISPLAY, SCREENSHOT_EXECUTOR, new TakeScreenshotCallback() {
                @Override public void onSuccess(ScreenshotResult result) {
                    Bitmap software = null;
                    HardwareBuffer buffer = null;
                    try {
                        buffer = result.getHardwareBuffer();
                        Bitmap hardware = buffer == null ? null : Bitmap.wrapHardwareBuffer(buffer, result.getColorSpace());
                        if (hardware != null) {
                            software = hardware.copy(Bitmap.Config.ARGB_8888, false);
                            hardware.recycle();
                        }
                    } catch (Exception ignored) {
                    } finally {
                        if (buffer != null) buffer.close();
                    }
                    if (software == null) {
                        captureInFlight = false;
                        restoreBubble();
                        return;
                    }
                    Bitmap cropped = cropForRequest(software, targeted, x, y);
                    if (cropped != software) software.recycle();
                    restoreBubble();
                    runOcr(cropped, targeted);
                }

                @Override public void onFailure(int errorCode) {
                    captureInFlight = false;
                    restoreBubble();
                    main.post(() -> Toast.makeText(ScreenTextAccessibilityService.this,
                            "ဒီမျက်နှာပြင်ကို Screenshot မဖတ်နိုင်ပါ။ Secure screen ဖြစ်နိုင်ပါတယ်။",
                            Toast.LENGTH_LONG).show());
                }
            });
        } catch (Exception error) {
            captureInFlight = false;
            restoreBubble();
        }
    }

    private Bitmap cropForRequest(Bitmap source, boolean targeted, float x, float y) {
        if (!targeted) return source;
        float displayWidth = getResources().getDisplayMetrics().widthPixels;
        float displayHeight = getResources().getDisplayMetrics().heightPixels;
        float sx = source.getWidth() / Math.max(1f, displayWidth);
        float sy = source.getHeight() / Math.max(1f, displayHeight);
        float halfW = dp(190) * sx;
        float halfH = dp(105) * sy;
        float cx = x * sx;
        float cy = y * sy;
        int left = Math.max(0, Math.min(source.getWidth() - 1, Math.round(cx - halfW)));
        int top = Math.max(0, Math.min(source.getHeight() - 1, Math.round(cy - halfH)));
        int right = Math.max(left + 1, Math.min(source.getWidth(), Math.round(cx + halfW)));
        int bottom = Math.max(top + 1, Math.min(source.getHeight(), Math.round(cy + halfH)));
        return Bitmap.createBitmap(source, left, top, right - left, bottom - top);
    }

    private void runOcr(Bitmap bitmap, boolean targeted) {
        TextRecognizer recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        recognizer.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener(result -> {
                    StringBuilder found = new StringBuilder();
                    for (com.google.mlkit.vision.text.Text.TextBlock block : result.getTextBlocks()) {
                        for (com.google.mlkit.vision.text.Text.Line line : block.getLines()) {
                            String value = normalize(line.getText());
                            Rect bounds = line.getBoundingBox();
                            if (value.length() < 2 || bounds == null) continue;
                            if (!targeted && (bounds.bottom <= dp(28) || bounds.height() < dp(9))) continue;
                            if (!value.matches("(?s).*\\p{L}.*")) continue;
                            if (found.length() > 0) found.append(' ');
                            found.append(value);
                        }
                    }
                    String text = targeted ? normalize(found.toString()) : firstMeaningfulSentences(found.toString());
                    if (text.isEmpty()) {
                        showMessage("ဒီနေရာမှာ ဖတ်လို့ရတဲ့စာ မတွေ့ပါ။ စာသားကို ပိုနီးနီးချိန်ပြီး ထပ်စမ်းပါ။");
                    } else {
                        translateAndShow(text);
                    }
                })
                .addOnFailureListener(error -> showMessage("OCR ဖတ်မရပါ။ နောက်တစ်ကြိမ် ထပ်စမ်းပါ။"))
                .addOnCompleteListener(task -> {
                    recognizer.close();
                    bitmap.recycle();
                    captureInFlight = false;
                });
    }

    private void translateAndShow(String source) {
        String text = source == null ? "" : source.trim();
        if (text.isEmpty()) return;
        if (text.length() > MAX_RESULT_CHARS) text = text.substring(0, MAX_RESULT_CHARS);
        final String original = text;
        final boolean myToEn = containsMyanmar(original);
        currentOriginal = original;
        currentMyanmarToEnglish = myToEn;
        updateDirectionPill();
        showResult(original, "ဘာသာပြန်နေပါတယ်…");
        translationExecutor.execute(() -> {
            String from = myToEn ? "my" : "auto";
            String to = myToEn ? "en" : "my";
            String translated = null;
            try {
                if (dictionaryDb != null) translated = dictionaryDb.getCachedTranslation(original, from, to);
                if (translated == null && dictionaryDb != null) {
                    OfflineDictionaryDb.Entry entry = myToEn
                            ? dictionaryDb.findMyanmarTranslation(original)
                            : dictionaryDb.findEnglish(original);
                    if (entry != null) translated = myToEn ? entry.englishMeaning : entry.script;
                }
                if (translated == null || translated.trim().isEmpty()) {
                    translated = requestOnlineTranslation(original, from, to);
                    if (translated != null && dictionaryDb != null)
                        dictionaryDb.putCachedTranslation(original, from, to, translated);
                }
            } catch (Exception ignored) {}
            final String answer = translated == null || translated.trim().isEmpty()
                    ? "ဘာသာပြန်မရသေးပါ။ အင်တာနက်ချိတ်ဆက်မှုကို စစ်ဆေးပါ။" : translated;
            main.post(() -> {
                currentTranslation = answer;
                showResult(original, answer);
            });
        });
    }

    private boolean containsMyanmar(String text) {
        int myanmar = 0, latin = 0;
        for (int i = 0; i < text.length();) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            if ((cp >= 0x1000 && cp <= 0x109F) || (cp >= 0xAA60 && cp <= 0xAA7F)) myanmar++;
            else if (Character.isLetter(cp) && cp < 0x0250) latin++;
        }
        return myanmar > latin;
    }

    private void updateDirectionPill() {
        if (directionPill != null)
            directionPill.setText(currentMyanmarToEnglish ? "မြန်မာ → English" : "Auto → မြန်မာ");
    }

    private void toggleDirection() {
        if (currentOriginal.isEmpty()) return;
        currentMyanmarToEnglish = !currentMyanmarToEnglish;
        updateDirectionPill();
        final String source = currentOriginal;
        final boolean myToEn = currentMyanmarToEnglish;
        translationExecutor.execute(() -> {
            String translated = requestOnlineTranslation(source, myToEn ? "my" : "auto", myToEn ? "en" : "my");
            final String answer = translated == null || translated.trim().isEmpty()
                    ? "ဘာသာပြန်မရသေးပါ။ အင်တာနက်ချိတ်ဆက်မှုကို စစ်ဆေးပါ။" : translated;
            main.post(() -> {
                currentTranslation = answer;
                showResult(source, answer);
            });
        });
    }

    private String requestOnlineTranslation(String source, String from, String to) {
        try {
            String query = URLEncoder.encode(source, StandardCharsets.UTF_8.name());
            String url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl="
                    + from + "&tl=" + to + "&dt=t&q=" + query;
            Request request = new Request.Builder().url(url).get()
                    .header("Accept", "application/json").build();
            try (Response response = HTTP.newCall(request).execute()) {
                if (!response.isSuccessful() || response.body() == null) return null;
                org.json.JSONArray root = new org.json.JSONArray(response.body().string());
                org.json.JSONArray segments = root.optJSONArray(0);
                if (segments == null) return null;
                StringBuilder output = new StringBuilder();
                for (int i = 0; i < segments.length(); i++) {
                    org.json.JSONArray segment = segments.optJSONArray(i);
                    if (segment != null && segment.length() > 0) output.append(segment.optString(0, ""));
                }
                String result = output.toString().trim();
                return result.isEmpty() ? null : result;
            }
        } catch (Exception ignored) { return null; }
    }

    private void showResult(String original, String translated) {
        if (resultCard == null || originalValue == null || translatedValue == null) return;
        originalValue.setText(original);
        translatedValue.setText(translated);
        resultCard.setVisibility(View.VISIBLE);
        main.removeCallbacks(hideTranslation);
        main.postDelayed(hideTranslation, RESULT_VISIBLE_MS);
    }

    private void showMessage(String message) {
        main.post(() -> {
            if (resultCard == null) return;
            originalValue.setText(message);
            translatedValue.setText("");
            resultCard.setVisibility(View.VISIBLE);
            main.removeCallbacks(hideTranslation);
            main.postDelayed(hideTranslation, RESULT_VISIBLE_MS);
        });
    }

    private void copyTranslation() {
        if (currentTranslation == null || currentTranslation.trim().isEmpty()) return;
        ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("MayMi translation", currentTranslation));
            Toast.makeText(this, "ဘာသာပြန်စာ ကူးယူပြီးပါပြီ။", Toast.LENGTH_SHORT).show();
        }
    }

    private final Runnable hideTranslation = () -> {
        if (resultCard != null) resultCard.setVisibility(View.GONE);
    };

    private GradientDrawable rounded(int color, float radius, int stroke) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(radius);
        shape.setStroke(dp(1), stroke);
        return shape;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        // Content is read only after the user taps or drags the floating translator.
    }

    @Override public void onInterrupt() {}

    @Override public void onServiceConnected() {
        super.onServiceConnected();
        if (GameTranslatorSetup.isEnabled(this) && hasOverlayPermission(this)) enableScreenTranslator();
    }

    @Override public void onDestroy() {
        translatorEnabled = false;
        main.removeCallbacksAndMessages(null);
        removeOverlay();
        translationExecutor.shutdownNow();
        if (dictionaryDb != null) {
            dictionaryDb.close();
            dictionaryDb = null;
        }
        if (activeService == this) activeService = null;
        super.onDestroy();
    }

    private void removeOverlay() {
        if (windowManager != null) {
            if (bubble != null) try { windowManager.removeView(bubble); } catch (Exception ignored) {}
            if (resultCard != null) try { windowManager.removeView(resultCard); } catch (Exception ignored) {}
        }
        bubble = null;
        resultCard = null;
        bubbleParams = null;
        resultParams = null;
        directionPill = null;
        originalValue = null;
        translatedValue = null;
        overlayShown = false;
    }

    public static boolean isEnabled(Context context) {
        String enabled = Settings.Secure.getString(context.getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (TextUtils.isEmpty(enabled)) return false;
        ComponentName component = new ComponentName(context, ScreenTextAccessibilityService.class);
        TextUtils.SimpleStringSplitter splitter = new TextUtils.SimpleStringSplitter(':');
        splitter.setString(enabled);
        String expected = component.flattenToString();
        for (String item : splitter) if (expected.equalsIgnoreCase(item)) return true;
        return false;
    }
}