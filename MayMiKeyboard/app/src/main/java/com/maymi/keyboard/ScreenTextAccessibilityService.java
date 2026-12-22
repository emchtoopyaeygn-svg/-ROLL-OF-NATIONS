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
    private static final long RESULT_VISIBLE_MS = 5500L;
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
    private LinearLayout controlBar;
    private TextView stateButton;
    private TextView translationBubble;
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
        return service != null && service.enableGameTranslator();
    }

    public static void stopGameOverlay() {
        ScreenTextAccessibilityService service = activeService.get();
        if (service != null) service.disableGameTranslator(true);
    }

    private boolean enableGameTranslator() {
        if (!showOverlay()) return false;
        autoTranslateEnabled = true;
        updateStateButton();
        scheduleNextScan(250L);
        return true;
    }

    private void disableGameTranslator(boolean remove) {
        autoTranslateEnabled = false;
        main.removeCallbacksAndMessages(null);
        if (remove) removeOverlay();
    }

    private boolean showOverlay() {
        if (overlayShown) return true;
        if (windowManager == null) return false;
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(5), dp(3), dp(5), dp(3));
        GradientDrawable barBg = rounded(Color.argb(218, 25, 28, 37), dp(20), Color.argb(170, 130, 140, 175));
        bar.setBackground(barBg);

        stateButton = new TextView(this);
        stateButton.setTextColor(Color.WHITE);
        stateButton.setTextSize(12);
        stateButton.setTypeface(null, Typeface.BOLD);
        stateButton.setGravity(Gravity.CENTER);
        stateButton.setPadding(dp(11), 0, dp(11), 0);
        stateButton.setOnClickListener(v -> {
            autoTranslateEnabled = !autoTranslateEnabled;
            updateStateButton();
            if (autoTranslateEnabled) scheduleNextScan(200L);
            else main.removeCallbacks(pollRunnable);
        });
        bar.addView(stateButton, new LinearLayout.LayoutParams(-2, dp(38)));

        TextView close = new TextView(this);
        close.setText("×");
        close.setTextColor(Color.WHITE);
        close.setTextSize(21);
        close.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams closeParams = new LinearLayout.LayoutParams(dp(36), dp(38));
        bar.addView(close, closeParams);
        close.setOnClickListener(v -> disableGameTranslator(true));

        WindowManager.LayoutParams controls = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        controls.gravity = Gravity.TOP | Gravity.END;
        controls.x = dp(8);
        controls.y = dp(72);

        TextView result = new TextView(this);
        result.setTextColor(Color.WHITE);
        result.setTextSize(14);
        result.setTypeface(null, Typeface.BOLD);
        result.setGravity(Gravity.CENTER);
        result.setPadding(dp(12), dp(8), dp(12), dp(8));
        result.setMaxWidth(dp(310));
        result.setBackground(rounded(Color.argb(225, 28, 31, 42), dp(12), Color.argb(180, 160, 170, 210)));
        result.setVisibility(View.GONE);
        result.setOnClickListener(v -> result.setVisibility(View.GONE));
        WindowManager.LayoutParams resultParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        resultParams.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        resultParams.y = dp(72);

        try {
            windowManager.addView(bar, controls);
            windowManager.addView(result, resultParams);
            controlBar = bar;
            translationBubble = result;
            overlayShown = true;
            updateStateButton();
            return true;
        } catch (Exception ignored) {
            try { windowManager.removeView(bar); } catch (Exception ignoredAgain) {}
            try { windowManager.removeView(result); } catch (Exception ignoredAgain) {}
            controlBar = null;
            translationBubble = null;
            overlayShown = false;
            return false;
        }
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

    private void updateStateButton() {
        if (stateButton != null) stateButton.setText(autoTranslateEnabled ? "ON" : "OFF");
    }

    private void removeOverlay() {
        if (windowManager != null) {
            if (controlBar != null) try { windowManager.removeView(controlBar); } catch (Exception ignored) {}
            if (translationBubble != null) try { windowManager.removeView(translationBubble); } catch (Exception ignored) {}
        }
        controlBar = null;
        stateButton = null;
        translationBubble = null;
        overlayShown = false;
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
        if (event == null || event.getPackageName() == null || !autoTranslateEnabled
                || !MLBB_PACKAGE.contentEquals(event.getPackageName())) return;

        // Prefer real accessibility text when the game exposes chat as text.
        // Canvas-rendered chat is still handled by the slower screenshot/OCR fallback.
        int type = event.getEventType();
        if (type != AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED
                && type != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
                && type != AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED) return;

        CharSequence description = event.getContentDescription();
        if (description != null) acceptAccessibilityLine(description);
        for (CharSequence item : event.getText()) {
            acceptAccessibilityLine(item);
        }
    }

    private void acceptAccessibilityLine(CharSequence raw) {
        if (raw == null) return;
        String value = raw.toString().trim();
        if (value.length() < 2 || value.length() > 120
                || !value.matches("(?s).*\\\\p{IsLatin}.*")) return;
        String key = value.toLowerCase(Locale.ROOT).replaceAll("\\\\s+", " ").trim();
        if (key.equals("on") || key.equals("off") || !seenLines.add(key)) return;
        while (seenLines.size() > MAX_SEEN_LINES) {
            String first = seenLines.iterator().next();
            seenLines.remove(first);
        }
        translateNewLines(java.util.Collections.singletonList(value));
    }

    @Override public void onInterrupt() {}

    private void captureGameWindow() {
        if (Build.VERSION.SDK_INT < 30 || captureInFlight) return;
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
                    return;
                }
                runOcr(software);
            }

            @Override public void onFailure(int errorCode) {
                captureInFlight = false;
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
        }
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
                            if (bounds.centerX() > width * 0.78f || bounds.centerY() < height * 0.30f
                                    || bounds.centerY() > height * 0.94f) continue;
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
                        int start = Math.max(0, newLines.size() - 2);
                        translateNewLines(newLines.subList(start, newLines.size()));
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

    private void translateNewLines(List<String> lines) {
        List<String> batch = new ArrayList<>(lines);
        translationExecutor.execute(() -> {
            StringBuilder rendered = new StringBuilder();
            for (String source : batch) {
                String translated = null;
                try {
                    translated = dictionaryDb == null ? null : dictionaryDb.getCachedTranslation(source, "en", "my");
                    if (translated == null && dictionaryDb != null) {
                        OfflineDictionaryDb.Entry entry = dictionaryDb.findEnglish(source);
                        if (entry != null && entry.script != null && !entry.script.trim().isEmpty()) {
                            translated = entry.script;
                        }
                    }
                    if (translated == null) {
                        translated = requestOnlineTranslation(source);
                        if (translated != null && dictionaryDb != null)
                            dictionaryDb.putCachedTranslation(source, "en", "my", translated);
                    }
                } catch (Exception ignored) {
                }
                if (rendered.length() > 0) rendered.append("\n");
                if (translated != null && !translated.trim().isEmpty()) rendered.append(translated);
                else rendered.append(source).append("  ·  အင်တာနက်လိုနိုင်ပါတယ်");
            }
            final String display = rendered.toString();
            main.post(() -> showTranslation(display));
        });
    }

    private String requestOnlineTranslation(String source) {
        try {
            String query = URLEncoder.encode(source, StandardCharsets.UTF_8.name());
            String url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=en&tl=my&dt=t&q=" + query;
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

    private void showTranslation(String text) {
        if (translationBubble == null || text == null || text.trim().isEmpty()) return;
        translationBubble.setText(text);
        translationBubble.setVisibility(View.VISIBLE);
        main.removeCallbacks(hideTranslation);
        main.postDelayed(hideTranslation, RESULT_VISIBLE_MS);
    }

    private final Runnable hideTranslation = () -> {
        if (translationBubble != null) translationBubble.setVisibility(View.GONE);
    };

    @Override public void onServiceConnected() {
        super.onServiceConnected();
        // Keep the screenshot capability and flags declared in the XML metadata.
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
