package com.maymi.keyboard;

import android.accessibilityservice.AccessibilityService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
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
import android.view.MotionEvent;
import android.widget.Toast;
import android.view.Gravity;
import android.graphics.PixelFormat;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityWindowInfo;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;
import android.widget.TextView;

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
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.lang.ref.WeakReference;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 * Opt-in, in-game MLBB chat translator. The overlay stays in the game;
 * OCR and translation run in the service without opening another Activity.
 */
public final class ScreenTextAccessibilityService extends AccessibilityService {
    private static final String PREFS = "maymi_screen_reader";
    private static final String MLBB_PACKAGE = "com.mobile.legends";
    private static final long SCAN_INTERVAL_MS = 2500L;
    private static final long RESULT_VISIBLE_MS = 8000L;
    private static final int MAX_SEEN_LINES = 32;
    private static volatile WeakReference<ScreenTextAccessibilityService> activeService = new WeakReference<>(null);
    private static final Executor SCREENSHOT_EXECUTOR = Executors.newSingleThreadExecutor();
    private static final OkHttpClient HTTP = new OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS).readTimeout(7, TimeUnit.SECONDS)
            .callTimeout(9, TimeUnit.SECONDS).build();

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService translationExecutor = Executors.newSingleThreadExecutor();
    private final Set<String> seenLines = new LinkedHashSet<>();
    private WindowManager windowManager;
    private OfflineDictionaryDb dictionaryDb;
    private TextView gameBubble;
    private WindowManager.LayoutParams bubbleParams;
    private LinearLayout resultCard;
    private LinearLayout translationBubble;
    private WindowManager.LayoutParams resultParams;
    private float touchDownRawX;
    private float touchDownRawY;
    private int touchDownWindowX;
    private int touchDownWindowY;
    private boolean bubbleDragged;
    private boolean bubbleDockedRight = true;
    private boolean overlayShown;
    private boolean autoTranslateEnabled;
    private boolean captureInFlight;
    private boolean recognizerBusy;
    private long lastCaptureAt;
    private Runnable pollRunnable;

    public interface CaptureCallback {
        void onCaptured(Bitmap bitmap);
        void onError(int errorCode);
    }

    @Override public void onCreate() {
        super.onCreate();
        activeService = new WeakReference<>(this);
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        dictionaryDb = new OfflineDictionaryDb(this);
    }

    public static boolean startGameOverlay() {
        ScreenTextAccessibilityService service = activeService.get();
        if (service == null) return false;
        return service.enableGameTranslator();
    }

    public static void stopGameOverlay() {
        ScreenTextAccessibilityService service = activeService.get();
        if (service != null) service.disableGameTranslator(true);
    }

    private boolean enableGameTranslator() {
        if (!GameTranslatorSetup.hasOverlayPermission(this)) return false;
        if (!showOverlay()) return false;
        autoTranslateEnabled = true;
        return true;
    }

    private void disableGameTranslator(boolean remove) {
        autoTranslateEnabled = false;
        main.removeCallbacks(hideTranslation);
        if (remove) removeOverlay();
    }

    private boolean showOverlay() {
        if (overlayShown) return true;
        if (windowManager == null || !GameTranslatorSetup.hasOverlayPermission(this)) return false;

        TextView bubble = new TextView(this);
        bubble.setText("文");
        bubble.setTextColor(Color.WHITE);
        bubble.setTextSize(18);
        bubble.setTypeface(null, Typeface.BOLD);
        bubble.setGravity(Gravity.CENTER);
        bubble.setAlpha(0.85f);
        bubble.setBackground(rounded(Color.rgb(67, 75, 112), dp(19), Color.argb(220, 205, 210, 255)));
        bubble.setContentDescription("MayMi Game Translator");
        bubbleParams = new WindowManager.LayoutParams(
                dp(38), dp(38),
                Build.VERSION.SDK_INT >= 26
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        bubbleParams.gravity = Gravity.TOP | Gravity.RIGHT;
        bubbleParams.x = dp(8);
        bubbleParams.y = dp(128);
        bubble.setOnTouchListener((view, event) -> handleBubbleTouch(event));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(10), dp(8), dp(5), dp(8));
        card.setBackground(rounded(Color.argb(238, 20, 24, 34), dp(13),
                Color.argb(205, 148, 163, 184)));
        card.setVisibility(View.GONE);

        LinearLayout resultList = new LinearLayout(this);
        resultList.setOrientation(LinearLayout.VERTICAL);
        resultList.setGravity(Gravity.CENTER_VERTICAL);
        resultList.setPadding(0, 0, dp(5), 0);
        card.addView(resultList, new LinearLayout.LayoutParams(dp(250), -2));

        TextView close = new TextView(this);
        close.setText("✕");
        close.setTextColor(Color.rgb(220, 224, 240));
        close.setTextSize(17);
        close.setGravity(Gravity.CENTER);
        card.addView(close, new LinearLayout.LayoutParams(dp(30), dp(34)));
        close.setOnClickListener(v -> hideTranslation.run());

        resultParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                Build.VERSION.SDK_INT >= 26
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        resultParams.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        resultParams.y = dp(64);

        try {
            windowManager.addView(bubble, bubbleParams);
            windowManager.addView(card, resultParams);
            gameBubble = bubble;
            resultCard = card;
            translationBubble = resultList;
            overlayShown = true;
            return true;
        } catch (Exception ignored) {
            try { windowManager.removeView(bubble); } catch (Exception ignoredAgain) {}
            try { windowManager.removeView(card); } catch (Exception ignoredAgain) {}
            gameBubble = null;
            resultCard = null;
            translationBubble = null;
            bubbleParams = null;
            resultParams = null;
            overlayShown = false;
            return false;
        }
    }

    private boolean handleBubbleTouch(MotionEvent event) {
        if (bubbleParams == null || gameBubble == null) return false;
        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                touchDownRawX = event.getRawX();
                touchDownRawY = event.getRawY();
                touchDownWindowX = Math.round(event.getRawX() - dp(19));
                touchDownWindowY = Math.round(event.getRawY() - dp(19));
                bubbleDragged = false;
                return true;
            case MotionEvent.ACTION_MOVE:
                float dx = event.getRawX() - touchDownRawX;
                float dy = event.getRawY() - touchDownRawY;
                if (Math.abs(dx) > dp(5) || Math.abs(dy) > dp(5)) bubbleDragged = true;
                if (bubbleDragged) {
                    bubbleParams.gravity = Gravity.TOP | Gravity.LEFT;
                    bubbleParams.x = Math.max(0, touchDownWindowX + Math.round(dx));
                    bubbleParams.y = Math.max(dp(64), touchDownWindowY + Math.round(dy));
                    try { windowManager.updateViewLayout(gameBubble, bubbleParams); } catch (Exception ignored) {}
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (!isMlbbForeground()) {
                    Toast.makeText(this, "MLBB ဂိမ်းထဲမှာ Bubble ကိုနှိပ်ပါ။", Toast.LENGTH_SHORT).show();
                } else if (bubbleDragged) {
                    float targetX = event.getRawX();
                    float targetY = event.getRawY();
                    int screenWidth = getResources().getDisplayMetrics().widthPixels;
                    if (targetX < dp(70) || targetX > screenWidth - dp(70)) {
                        snapBubbleToNearestEdge(targetX, targetY);
                    } else {
                        bubbleDockedRight = false;
                        bubbleParams.gravity = Gravity.TOP | Gravity.LEFT;
                        bubbleParams.x = Math.max(0, Math.round(targetX - dp(19)));
                        bubbleParams.y = Math.max(dp(64), Math.round(targetY - dp(19)));
                        try { windowManager.updateViewLayout(gameBubble, bubbleParams); } catch (Exception ignored) {}
                    }
                    requestCapture(true, targetX, targetY);
                } else {
                    float targetX = bubbleParams.x + dp(19);
                    float targetY = bubbleParams.y + dp(19);
                    requestCapture(!bubbleDockedRight, targetX, targetY);
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                snapBubbleToNearestEdge(event.getRawX(), event.getRawY());
                return true;
            default:
                return true;
        }
    }

    private void snapBubbleToNearestEdge(float rawX, float rawY) {
        if (bubbleParams == null || gameBubble == null) return;
        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int screenHeight = getResources().getDisplayMetrics().heightPixels;
        boolean left = rawX < screenWidth / 2f;
        bubbleDockedRight = !left;
        bubbleParams.gravity = Gravity.TOP | (left ? Gravity.LEFT : Gravity.RIGHT);
        bubbleParams.x = dp(8);
        int minY = dp(120);
        int maxY = screenHeight - dp(180) - dp(38);
        if (maxY < minY) maxY = Math.max(0, (screenHeight - dp(38)) / 2);
        bubbleParams.y = Math.max(minY, Math.min(maxY, Math.round(rawY - dp(19))));
        try { windowManager.updateViewLayout(gameBubble, bubbleParams); } catch (Exception ignored) {}
    }

    private void removeOverlay() {
        if (windowManager != null) {
            if (gameBubble != null) try { windowManager.removeView(gameBubble); } catch (Exception ignored) {}
            if (resultCard != null) try { windowManager.removeView(resultCard); } catch (Exception ignored) {}
        }
        gameBubble = null;
        resultCard = null;
        translationBubble = null;
        bubbleParams = null;
        resultParams = null;
        overlayShown = false;
    }

    private GradientDrawable rounded(int color, float radius, int stroke) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(radius);
        drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }



    private void scheduleNextScan(long delay) {
        if (!autoTranslateEnabled) return;
        if (pollRunnable == null) {
            pollRunnable = new Runnable() {
                @Override public void run() {
                    if (!autoTranslateEnabled) return;
                    if (isMlbbForeground() && !captureInFlight && !recognizerBusy) {
                        long wait = SCAN_INTERVAL_MS - (System.currentTimeMillis() - lastCaptureAt);
                        if (wait <= 0) captureGameWindow();
                    }
                    main.postDelayed(this, SCAN_INTERVAL_MS);
                }
            };
        }
        main.removeCallbacks(pollRunnable);
        main.postDelayed(pollRunnable, delay);
    }

    private boolean isMlbbForeground() {
        AccessibilityNodeInfo root = null;
        try {
            root = getRootInActiveWindow();
            if (root != null && root.getPackageName() != null
                    && MLBB_PACKAGE.contentEquals(root.getPackageName())) return true;
            for (AccessibilityWindowInfo window : getWindows()) {
                if (window.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
                AccessibilityNodeInfo windowRoot = window.getRoot();
                boolean match = windowRoot != null && windowRoot.getPackageName() != null
                        && MLBB_PACKAGE.contentEquals(windowRoot.getPackageName());
                if (windowRoot != null) windowRoot.recycle();
                if (match) return true;
            }
        } catch (Exception ignored) {
        } finally {
            if (root != null) root.recycle();
        }
        return false;
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        // Screen capture and translation are user-triggered only by tapping the floating bubble.
    }

    private void acceptAccessibilityLine(CharSequence raw) {
        if (raw == null) return;
        String value = raw.toString().trim();
        if (value.length() < 2 || value.length() > 120
                || !value.matches("(?s).*\\p{IsLatin}.*")) return;
        String key = value.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
        if (key.equals("on") || key.equals("off") || !seenLines.add(key)) return;
        while (seenLines.size() > MAX_SEEN_LINES) {
            String first = seenLines.iterator().next();
            seenLines.remove(first);
        }
        translateNewLines(java.util.Collections.singletonList(value));
    }

    @Override public void onInterrupt() {}

    private void requestCapture(boolean targeted, float targetX, float targetY) {
        if (gameBubble == null) return;
        gameBubble.setVisibility(View.INVISIBLE);
        main.postDelayed(() -> captureGameWindow(targeted, targetX, targetY), 110L);
    }

    private void restoreBubbleAfterCapture() {
        main.post(() -> {
            if (gameBubble != null) gameBubble.setVisibility(View.VISIBLE);
        });
    }

    private void captureGameWindow() {
        captureGameWindow(false, 0f, 0f);
    }

    private void captureGameWindow(boolean targeted, float targetX, float targetY) {
        if (Build.VERSION.SDK_INT < 30) {
            Toast.makeText(this, "Screenshot ဘာသာပြန်ရန် Android 11 နှင့်အထက် လိုအပ်ပါတယ်။", Toast.LENGTH_LONG).show();
            restoreBubbleAfterCapture();
            return;
        }
        if (!autoTranslateEnabled || captureInFlight || !isMlbbForeground()) {
            restoreBubbleAfterCapture();
            return;
        }
        seenLines.clear();
        captureInFlight = true;
        lastCaptureAt = System.currentTimeMillis();
        TakeScreenshotCallback callback = new TakeScreenshotCallback() {
            @Override public void onSuccess(ScreenshotResult result) {
                Bitmap software = null;
                HardwareBuffer buffer = null;
                try {
                    buffer = result.getHardwareBuffer();
                    Bitmap hardwareBitmap = buffer == null ? null : Bitmap.wrapHardwareBuffer(buffer, result.getColorSpace());
                    if (hardwareBitmap != null) {
                        software = hardwareBitmap.copy(Bitmap.Config.ARGB_8888, false);
                        hardwareBitmap.recycle();
                    }
                } catch (Exception ignored) {
                } finally {
                    if (buffer != null) buffer.close();
                }
                if (software == null) {
                    captureInFlight = false;
                    restoreBubbleAfterCapture();
                    return;
                }
                restoreBubbleAfterCapture();
                Bitmap cropped = cropChatRegion(software, targeted, targetX, targetY);
                if (cropped != software) software.recycle();
                runOcr(cropped);
            }

            @Override public void onFailure(int errorCode) {
                captureInFlight = false;
                restoreBubbleAfterCapture();
            }
        };

        if (Build.VERSION.SDK_INT >= 34) {
            try {
                for (AccessibilityWindowInfo window : getWindows()) {
                    if (window.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
                    AccessibilityNodeInfo root = window.getRoot();
                    boolean isGame = root != null && root.getPackageName() != null
                            && MLBB_PACKAGE.contentEquals(root.getPackageName());
                    if (root != null) root.recycle();
                    if (isGame) {
                        takeScreenshotOfWindow(window.getId(), SCREENSHOT_EXECUTOR, callback);
                        return;
                    }
                }
            } catch (Exception ignored) {
            }
        }
        try {
            takeScreenshot(Display.DEFAULT_DISPLAY, SCREENSHOT_EXECUTOR, callback);
        } catch (Exception ignored) {
            captureInFlight = false;
            restoreBubbleAfterCapture();
        }
    }

    private Bitmap cropChatRegion(Bitmap source, boolean targeted, float targetX, float targetY) {
        float screenW = getResources().getDisplayMetrics().widthPixels;
        float screenH = getResources().getDisplayMetrics().heightPixels;
        float sx = source.getWidth() / Math.max(1f, screenW);
        float sy = source.getHeight() / Math.max(1f, screenH);
        float left, top, right, bottom;
        if (targeted) {
            float stripW = dp(420) * sx;
            float stripH = dp(90) * sy;
            float cx = targetX * sx;
            float cy = targetY * sy;
            left = Math.max(0f, Math.min(source.getWidth() - stripW, cx - stripW / 2f));
            top = Math.max(0f, Math.min(source.getHeight() - stripH, cy - stripH / 2f));
            right = Math.min(source.getWidth(), left + stripW);
            bottom = Math.min(source.getHeight(), top + stripH);
        } else {
            left = source.getWidth() * 0.08f;
            right = source.getWidth() * 0.52f;
            top = source.getHeight() * 0.15f;
            bottom = source.getHeight() * 0.88f;
        }
        int x = Math.max(0, Math.min(source.getWidth() - 1, Math.round(left)));
        int y = Math.max(0, Math.min(source.getHeight() - 1, Math.round(top)));
        int w = Math.max(1, Math.min(source.getWidth() - x, Math.round(right) - x));
        int h = Math.max(1, Math.min(source.getHeight() - y, Math.round(bottom) - y));
        return Bitmap.createBitmap(source, x, y, w, h);
    }

    private boolean isSystemUiText(String text) {
        if (text == null) return true;
        String normalized = text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9 ]", " ")
                .replaceAll("\\s+", " ").trim();
        String[] blocked = {"all", "friends", "english", "public chat", "send", "join",
                "full", "ranked", "brawl", "apprentice", "lobby"};
        for (String word : blocked) if (normalized.equals(word)) return true;
        return false;
    }

    private void runOcr(Bitmap bitmap) {
        recognizerBusy = true;
        TextRecognizer recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        recognizer.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener(result -> {
                    List<String> newLines = new ArrayList<>();
                    int width = bitmap.getWidth();
                    int height = bitmap.getHeight();
                    for (com.google.mlkit.vision.text.Text.TextBlock block : result.getTextBlocks()) {
                        for (com.google.mlkit.vision.text.Text.Line line : block.getLines()) {
                            String value = line.getText() == null ? "" : line.getText().trim();
                            Rect bounds = line.getBoundingBox();
                            if (bounds == null || value.length() < 2 || value.length() > 120) continue;
                            if (isSystemUiText(value)) continue;
                            if (!value.matches("(?s).*\\p{IsLatin}.*")) continue;
                            String lower = value.toLowerCase(Locale.ROOT);
                            if (lower.equals("on") || lower.equals("off")) continue;
                            String key = lower.replaceAll("\\s+", " ").trim();
                            if (key.isEmpty() || !seenLines.add(key)) continue;
                            newLines.add(value);
                        }
                    }
                    while (seenLines.size() > MAX_SEEN_LINES) {
                        String first = seenLines.iterator().next();
                        seenLines.remove(first);
                    }
                    if (!newLines.isEmpty()) {
                        int start = Math.max(0, newLines.size() - 3);
                        translateNewLines(newLines.subList(start, newLines.size()));
                    } else {
                        main.post(() -> showTranslation(java.util.Collections.singletonList(
                                new String[]{"", "ဖတ်လို့ရတဲ့ English Chat စာ မတွေ့ပါ။ Chat ကို ဖွင့်ပြီး Bubble ကို ထပ်နှိပ်ပါ."})));
                    }
                })
                .addOnFailureListener(error -> { /* retry on the next scheduled scan */ })
                .addOnCompleteListener(task -> {
                    recognizer.close();
                    bitmap.recycle();
                    recognizerBusy = false;
                    captureInFlight = false;
                });
    }

    private String gamingPhraseTranslation(String source) {
        String key = source.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9 ]", " ")
                .replaceAll("\\s+", " ").trim();
        if ("play po".equals(key)) return "ကစားပေးပါနော်";
        if ("core mid".equals(key)) return "မစ်လမ်းက အဓိကကစားသမား";
        if ("grind mmr".equals(key)) return "MMR တက်အောင် ကြိုးစားကစားမယ်";
        if ("play".equals(key)) return "ကစားပါ";
        if ("po".equals(key)) return "နော် (ယဉ်ကျေးစွာ ပြောဆိုသည့် အသုံးအနှုန်း)";
        return null;
    }

    private void translateNewLines(List<String> lines) {
        List<String> batch = new ArrayList<>(lines);
        translationExecutor.execute(() -> {
            List<String[]> rendered = new ArrayList<>();
            for (String source : batch) {
                String translated = gamingPhraseTranslation(source);
                try {
                    if (translated == null && dictionaryDb != null)
                        translated = dictionaryDb.getCachedTranslation(source, "auto", "my");
                    if (translated == null && dictionaryDb != null) {
                        OfflineDictionaryDb.Entry entry = dictionaryDb.findEnglish(source);
                        if (entry != null && entry.script != null && !entry.script.trim().isEmpty())
                            translated = entry.script;
                    }
                    if (translated == null) {
                        translated = requestOnlineTranslation(source);
                        if (translated != null && dictionaryDb != null)
                            dictionaryDb.putCachedTranslation(source, "auto", "my", translated);
                    }
                } catch (Exception ignored) {}
                if (translated == null || translated.trim().isEmpty())
                    translated = "ဘာသာပြန်မရသေးပါ။ အင်တာနက်စစ်ပါ။";
                rendered.add(new String[]{source, translated});
            }
            main.post(() -> showTranslation(rendered));
        });
    }

    private String requestOnlineTranslation(String source) {
        try {
            String query = URLEncoder.encode(source, StandardCharsets.UTF_8.name());
            String url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=my&dt=t&q=" + query;
            Request request = new Request.Builder().url(url).get().header("Accept", "application/json").build();
            try (Response response = HTTP.newCall(request).execute()) {
                if (!response.isSuccessful() || response.body() == null) return null;
                org.json.JSONArray root = new org.json.JSONArray(response.body().string());
                org.json.JSONArray segments = root.optJSONArray(0);
                if (segments == null) return null;
                StringBuilder out = new StringBuilder();
                for (int i = 0; i < segments.length(); i++) {
                    org.json.JSONArray segment = segments.optJSONArray(i);
                    if (segment != null && segment.length() > 0) out.append(segment.optString(0, ""));
                }
                String translated = out.toString().trim();
                return translated.isEmpty() ? null : translated;
            }
        } catch (Exception ignored) {
            return null;
        }
    }

    private void showTranslation(List<String[]> items) {
        if (translationBubble == null || resultCard == null || items == null || items.isEmpty()) return;
        translationBubble.removeAllViews();
        int start = Math.max(0, items.size() - 3);
        for (int i = start; i < items.size(); i++) {
            String[] pair = items.get(i);
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setPadding(0, dp(2), 0, dp(5));
            TextView original = new TextView(this);
            original.setText(pair[0]);
            original.setTextColor(Color.rgb(148, 163, 184));
            original.setTextSize(11);
            original.setMaxWidth(dp(245));
            original.setMaxLines(2);
            item.addView(original, new LinearLayout.LayoutParams(-1, -2));
            TextView translated = new TextView(this);
            translated.setText(pair[1]);
            translated.setTextColor(Color.WHITE);
            translated.setTextSize(14);
            translated.setTypeface(null, Typeface.BOLD);
            translated.setMaxWidth(dp(245));
            translated.setMaxLines(3);
            item.addView(translated, new LinearLayout.LayoutParams(-1, -2));
            translationBubble.addView(item, new LinearLayout.LayoutParams(-1, -2));
        }
        resultCard.setVisibility(View.VISIBLE);
        main.removeCallbacks(hideTranslation);
        main.postDelayed(hideTranslation, RESULT_VISIBLE_MS);
    }

    private final Runnable hideTranslation = () -> {
        if (resultCard != null) resultCard.setVisibility(View.GONE);
    };

    @Override public void onServiceConnected() {
        super.onServiceConnected();
        if (GameTranslatorSetup.isEnabled(this) && GameTranslatorSetup.hasOverlayPermission(this)) {
            enableGameTranslator();
        }
    }

    @Override public void onDestroy() {
        autoTranslateEnabled = false;
        main.removeCallbacksAndMessages(null);
        removeOverlay();
        translationExecutor.shutdownNow();
        if (dictionaryDb != null) {
            dictionaryDb.close();
            dictionaryDb = null;
        }
        if (activeService.get() == this) activeService = new WeakReference<>(null);
        super.onDestroy();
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
