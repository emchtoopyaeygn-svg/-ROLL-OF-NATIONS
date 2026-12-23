package com.maymi.keyboard;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.pm.ServiceInfo;
import android.os.Build;
import androidx.annotation.NonNull;
import androidx.work.BackoffPolicy;
import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.ExistingWorkPolicy;
import androidx.work.ForegroundInfo;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.concurrent.TimeUnit;

public final class VoiceModelDownloadWorker extends Worker {
    public static final String UNIQUE_WORK_NAME = "voice_model_download";
    public static final String PROGRESS_KEY = "progress";
    public static final String STATUS_KEY = "status";
    public static final String ERROR_KEY = "error";
    private static final String MODEL = "my-whisper-small-q8.bin";
    private static final String MODEL_URL = "https://huggingface.co/AladdinChen/trans-local-speech-models/resolve/main/models/my-small-q8-v1/my-whisper-small-q8.bin";
    private static final String SHA256 = "0a740e12761acceb1a18b0c2de583511994bc27bbcef9e97a84f20886716d488";
    private static final long EXPECTED_SIZE = 264464624L;
    private static final int NOTIFICATION_ID = 4207;
    private static final String CHANNEL_ID = "maymi_voice_model_download";

    public VoiceModelDownloadWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    public static void enqueue(Context context) {
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();
        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(VoiceModelDownloadWorker.class)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build();
        WorkManager.getInstance(context.getApplicationContext())
                .enqueueUniqueWork(UNIQUE_WORK_NAME, ExistingWorkPolicy.KEEP, request);
    }

    @NonNull @Override public Result doWork() {
        try {
            // Promote before filesystem work or network I/O for Android 14+ and HyperOS.
            setForegroundAsync(foregroundInfo(0)).get();
        } catch (Exception foregroundError) {
            return Result.retry();
        }
        File directory = new File(getApplicationContext().getFilesDir(), "voice-models");
        if (!directory.exists() && !directory.mkdirs()) return Result.failure();
        File target = new File(directory, MODEL);
        File part = new File(directory, MODEL + ".part");
        try {
            if (target.isFile() && target.length() == EXPECTED_SIZE && SHA256.equals(sha256(target)))
                return Result.success();
            if (target.exists() && !target.delete()) return Result.failure();
            if (part.length() > EXPECTED_SIZE) part.delete();

            long offset = part.length();
            HttpURLConnection connection = (HttpURLConnection) new URL(MODEL_URL).openConnection();
            connection.setConnectTimeout(20000);
            connection.setReadTimeout(60000);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestProperty("Accept-Encoding", "identity");
            if (offset > 0) connection.setRequestProperty("Range", "bytes=" + offset + "-");
            try {
                int code = connection.getResponseCode();
                boolean append = offset > 0 && code == HttpURLConnection.HTTP_PARTIAL;
                if (append) {
                    String range = connection.getHeaderField("Content-Range");
                    if (range == null || !range.startsWith("bytes " + offset + "-"))
                        throw new IOException("Server returned an invalid resume range");
                } else if (code == HttpURLConnection.HTTP_OK) {
                    // The server ignored Range; safely restart from byte zero.
                    offset = 0;
                } else if (code == 416 && offset == EXPECTED_SIZE) {
                    // The previous attempt may have received the final byte before disconnecting.
                    connection.disconnect();
                    if (SHA256.equals(sha256(part))) {
                        if (!part.renameTo(target)) throw new IOException("Could not activate verified model");
                        updateProgress(100);
                        return Result.success();
                    }
                    part.delete();
                    return Result.retry();
                } else {
                    throw new IOException("Voice model HTTP response: " + code);
                }

                try (InputStream input = connection.getInputStream();
                     FileOutputStream output = new FileOutputStream(part, append)) {
                    byte[] buffer = new byte[65536];
                    long downloaded = offset;
                    int count;
                    int lastPercent = (int) Math.min(99, downloaded * 100 / EXPECTED_SIZE);
                    while ((count = input.read(buffer)) != -1) {
                        if (isStopped()) return Result.retry();
                        if (downloaded + count > EXPECTED_SIZE)
                            throw new IOException("Downloaded model exceeds expected size");
                        output.write(buffer, 0, count);
                        downloaded += count;
                        int percent = (int) Math.min(99, downloaded * 100 / EXPECTED_SIZE);
                        if (percent >= lastPercent + 2) {
                            lastPercent = percent;
                            updateProgress(percent);
                        }
                    }
                    output.getFD().sync();
                }
            } finally {
                connection.disconnect();
            }

            if (part.length() != EXPECTED_SIZE) return Result.retry();
            if (!SHA256.equals(sha256(part))) {
                part.delete();
                return Result.failure(new Data.Builder()
                        .putString(ERROR_KEY, "ဒေါင်းလုဒ် မအောင်မြင်ပါ - ပြန်စမ်းရန် နှိပ်ပါ")
                        .build());
            }
            // Same-directory rename is atomic on Android/Linux filesystems.
            if (!part.renameTo(target)) throw new IOException("Could not atomically activate verified model");
            updateProgress(100);
            NotificationManager manager = (NotificationManager) getApplicationContext()
                    .getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager != null) manager.notify(NOTIFICATION_ID, buildNotification(100, true));
            return Result.success();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Result.retry();
        } catch (Exception e) {
            try {
                setProgressAsync(new Data.Builder()
                        .putInt(PROGRESS_KEY, (int) Math.min(99, part.length() * 100 / EXPECTED_SIZE))
                        .putString(STATUS_KEY, "ဒေါင်းလုဒ် မအောင်မြင်ပါ - ပြန်စမ်းရန် နှိပ်ပါ")
                        .build()).get();
            } catch (Exception ignored) { }
            return Result.retry(); // Keep the .part file so the next attempt resumes with HTTP Range.
        }
    }

    private void updateProgress(int percent) throws Exception {
        setProgressAsync(new Data.Builder().putInt(PROGRESS_KEY, percent)
                .putString(STATUS_KEY, "အသံမော်ဒယ် ဒေါင်းလုဒ်ဆွဲနေသည်... " + percent + "%")
                .build()).get();
        NotificationManager manager = (NotificationManager) getApplicationContext()
                .getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) manager.notify(NOTIFICATION_ID, buildNotification(percent, false));
    }

    private ForegroundInfo foregroundInfo(int percent) {
        createChannel();
        Notification notification = buildNotification(percent, false);
        if (Build.VERSION.SDK_INT >= 29)
            return new ForegroundInfo(NOTIFICATION_ID, notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        return new ForegroundInfo(NOTIFICATION_ID, notification);
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                    "MayMi voice model download", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Progress of the offline voice model download");
            NotificationManager manager = (NotificationManager) getApplicationContext()
                    .getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager != null) manager.createNotificationChannel(channel);
        }
    }

    private Notification buildNotification(int percent, boolean complete) {
        createChannel();
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(getApplicationContext(), CHANNEL_ID)
                : new Notification.Builder(getApplicationContext());
        String message = complete ? "အသံမော်ဒယ် ဒေါင်းလုဒ်ပြီးပါပြီ" :
                "အသံမော်ဒယ် ဒေါင်းလုဒ်လုပ်နေပါတယ်... " + percent + "%";
        builder.setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle("MayMi Keyboard")
                .setContentText(message)
                .setOnlyAlertOnce(true)
                .setOngoing(!complete)
                .setProgress(100, percent, false);
        return builder.build();
    }

    private static String sha256(File file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream input = new java.io.FileInputStream(file)) {
            byte[] buffer = new byte[65536];
            int count;
            while ((count = input.read(buffer)) != -1) digest.update(buffer, 0, count);
        }
        StringBuilder result = new StringBuilder();
        for (byte value : digest.digest()) result.append(String.format("%02x", value & 0xff));
        return result.toString();
    }
}
