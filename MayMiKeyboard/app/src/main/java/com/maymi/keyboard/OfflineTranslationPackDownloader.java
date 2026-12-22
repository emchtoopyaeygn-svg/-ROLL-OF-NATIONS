package com.maymi.keyboard;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Downloads only a published, SHA-256 verified translation pack into private filesDir storage. */
public final class OfflineTranslationPackDownloader {
    public interface Listener {
        void onProgress(int percent, String message);
        void onComplete(File directory);
        void onError(String message);
    }

    private static final String MANIFEST_URL =
            "https://raw.githubusercontent.com/emchtoopyaeygn-svg/-ROLL-OF-NATIONS/feature/maymi-screen-translator/MayMiKeyboard/translation-pack/manifest.json";
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile boolean downloading;

    private OfflineTranslationPackDownloader() {}

    public static boolean isInstalled(Context context) {
        File manifest = new File(new File(context.getFilesDir(), "offline-translation-pack"), "installed.json");
        return manifest.isFile();
    }

    public static synchronized boolean start(Context context, Listener listener) {
        if (downloading) return false;
        downloading = true;
        Context app = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            try {
                JSONObject manifest = fetchManifest();
                if (!"ready".equalsIgnoreCase(manifest.optString("status"))) {
                    throw new IllegalStateException(
                            "သေးငယ်တဲ့ မြန်မာ↔English AI Model ကို အရည်အသွေး၊ RAM နဲ့ လိုင်စင် စစ်ဆေးနေဆဲပါ။ အခုတော့ အခြေခံ Offline Dictionary ကို သုံးနိုင်ပါတယ်။");
                }
                JSONArray files = manifest.optJSONArray("files");
                if (files == null || files.length() == 0)
                    throw new IllegalStateException("Offline Pack မှာ ဒေါင်းလုဒ်ဖိုင် မပါသေးပါ။");
                File root = new File(app.getFilesDir(), "offline-translation-pack");
                File staging = new File(app.getFilesDir(), "offline-translation-pack.tmp");
                deleteTree(staging);
                if (!staging.mkdirs() && !staging.isDirectory())
                    throw new IllegalStateException("ဖိုင်သိမ်းမယ့်နေရာ ဖန်တီးမရပါ။");
                long total = 0;
                for (int i = 0; i < files.length(); i++) total += files.getJSONObject(i).optLong("bytes");
                if (total <= 0 || total > 150L * 1024L * 1024L)
                    throw new IllegalStateException("Model Pack အရွယ်အစား သတ်မှတ်ချက် မကိုက်ညီပါ။");
                long completed = 0;
                for (int i = 0; i < files.length(); i++) {
                    JSONObject item = files.getJSONObject(i);
                    String name = item.getString("name");
                    if (name.contains("/") || name.contains("\\") || name.startsWith("."))
                        throw new SecurityException("မမှန်ကန်သော model ဖိုင်အမည်။");
                    File target = new File(staging, name);
                    long expectedBytes = item.getLong("bytes");
                    String expectedSha = item.getString("sha256").toLowerCase(java.util.Locale.ROOT);
                    if (expectedBytes <= 0 || expectedBytes > total)
                        throw new IllegalStateException("Model ဖိုင်အရွယ်အစား မမှန်ပါ။");
                    downloadFile(item.getString("url"), target, expectedBytes, expectedSha,
                            completed, total, listener);
                    completed += expectedBytes;
                }
                JSONObject installed = new JSONObject();
                installed.put("version", manifest.optInt("version", 1));
                installed.put("installed_at", System.currentTimeMillis());
                try (FileOutputStream out = new FileOutputStream(new File(staging, "installed.json"))) {
                    out.write(installed.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    out.getFD().sync();
                }
                deleteTree(root);
                if (!staging.renameTo(root))
                    throw new IllegalStateException("Model Pack ကို အပြီးသတ်သိမ်းမရပါ။");
                post(() -> listener.onComplete(root));
            } catch (Exception error) {
                post(() -> listener.onError(error.getMessage() == null
                        ? "Offline Pack ဒေါင်းလုဒ် မအောင်မြင်ပါ။" : error.getMessage()));
            } finally {
                downloading = false;
            }
        });
        return true;
    }

    private static JSONObject fetchManifest() throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(MANIFEST_URL).openConnection();
        connection.setConnectTimeout(12000);
        connection.setReadTimeout(12000);
        connection.setRequestProperty("Accept", "application/json");
        try {
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) throw new IllegalStateException("Model manifest ကို မရနိုင်ပါ။");
            try (InputStream input = connection.getInputStream();
                 java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192];
                int read;
                while ((read = input.read(buffer)) != -1) bytes.write(buffer, 0, read);
                return new JSONObject(bytes.toString("UTF-8"));
            }
        } finally {
            connection.disconnect();
        }
    }

    private static void downloadFile(String url, File target, long expectedBytes,
                                     String expectedSha, long completed, long total,
                                     Listener listener) throws Exception {
        File part = new File(target.getParentFile(), target.getName() + ".part");
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(20000);
        connection.setReadTimeout(45000);
        try {
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) throw new IllegalStateException("Model ဖိုင် ဒေါင်းလုဒ်မရပါ။");
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            long count = 0;
            try (InputStream input = new BufferedInputStream(connection.getInputStream());
                 FileOutputStream output = new FileOutputStream(part)) {
                byte[] buffer = new byte[65536];
                int read;
                while ((read = input.read(buffer)) != -1) {
                    count += read;
                    if (count > expectedBytes) throw new IllegalStateException("Model ဖိုင် အရွယ်အစား ကျော်လွန်နေပါတယ်။");
                    output.write(buffer, 0, read);
                    digest.update(buffer, 0, read);
                    int percent = (int) Math.min(99, ((completed + count) * 100L) / total);
                    post(() -> listener.onProgress(percent, "Offline AI Model ဒေါင်းလုဒ်လုပ်နေပါတယ်… " + percent + "%"));
                }
                output.getFD().sync();
            }
            if (count != expectedBytes || !toHex(digest.digest()).equals(expectedSha)) {
                part.delete();
                throw new SecurityException("Model ဖိုင်အရွယ်အစား သို့မဟုတ် SHA-256 မကိုက်ညီပါ။");
            }
            if (!part.renameTo(target)) {
                part.delete();
                throw new IllegalStateException("Model ဖိုင် သိမ်းမရပါ။");
            }
        } finally {
            connection.disconnect();
        }
    }

    private static String toHex(byte[] bytes) {
        StringBuilder value = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) value.append(String.format(java.util.Locale.ROOT, "%02x", b & 0xff));
        return value.toString();
    }

    private static void deleteTree(File file) {
        if (file == null || !file.exists()) return;
        File[] children = file.listFiles();
        if (children != null) for (File child : children) deleteTree(child);
        file.delete();
    }

    private static void post(Runnable action) { MAIN.post(action); }
}
