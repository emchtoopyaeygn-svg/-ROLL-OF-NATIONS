package com.maymi.keyboard;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.common.model.DownloadConditions;
import com.google.mlkit.common.model.RemoteModelManager;
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModel;
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModelIdentifier;

import java.util.concurrent.TimeUnit;

/**
 * Checks ML Kit's installed handwriting models once per day while connected.
 * Pali currently shares the Myanmar (my) recognition model.
 */
public class HandwritingModelUpdateScheduler {
    private static final String UNIQUE_WORK_NAME = "maymi_handwriting_model_daily_update";

    private HandwritingModelUpdateScheduler() {}

    public static void schedule(Context context) {
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();

        PeriodicWorkRequest request =
                new PeriodicWorkRequest.Builder(
                        HandwritingModelUpdateWorker.class,
                        24, TimeUnit.HOURS,
                        2, TimeUnit.HOURS)
                        .setConstraints(constraints)
                        .setBackoffCriteria(
                                androidx.work.BackoffPolicy.EXPONENTIAL,
                                30, TimeUnit.MINUTES)
                        .build();

        WorkManager.getInstance(context.getApplicationContext())
                .enqueueUniquePeriodicWork(
                        UNIQUE_WORK_NAME,
                        ExistingPeriodicWorkPolicy.KEEP,
                        request);
    }
}

class HandwritingModelUpdateWorker extends Worker {
    public HandwritingModelUpdateWorker(
            @NonNull Context context,
            @NonNull WorkerParameters parameters) {
        super(context, parameters);
    }

    @NonNull
    @Override
    public Result doWork() {
        String[] languageTags = {"my", "en-US"};
        RemoteModelManager manager = RemoteModelManager.getInstance();

        try {
            for (String tag : languageTags) {
                DigitalInkRecognitionModelIdentifier identifier =
                        DigitalInkRecognitionModelIdentifier.fromLanguageTag(tag);
                if (identifier == null) continue;

                DigitalInkRecognitionModel model =
                        DigitalInkRecognitionModel.builder(identifier).build();

                Tasks.await(
                        manager.download(model, new DownloadConditions.Builder().build()),
                        8, TimeUnit.MINUTES);
            }
            return Result.success();
        } catch (Exception error) {
            return Result.retry();
        }
    }
}
