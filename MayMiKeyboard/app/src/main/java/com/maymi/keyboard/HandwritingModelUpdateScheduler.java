package com.maymi.keyboard;

import android.content.Context;

import androidx.work.Constraints;
import androidx.work.Data;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import java.util.concurrent.TimeUnit;

/**
 * Schedules independent daily refreshes for the Myanmar and English handwriting models.
 * Each language gets its own WorkManager execution window so one slow download cannot
 * consume the other language's worker runtime.
 */
public final class HandwritingModelUpdateScheduler {
    private static final String WORK_PREFIX = "maymi_handwriting_model_daily_update_";
    private static final String INPUT_LANGUAGE_TAG = "language_tag";
    private static final String[] LANGUAGE_TAGS = {"my", "en-US"};

    private HandwritingModelUpdateScheduler() {}

    public static void schedule(Context context) {
        Context appContext = context.getApplicationContext();
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();

        WorkManager workManager = WorkManager.getInstance(appContext);
        for (String languageTag : LANGUAGE_TAGS) {
            Data input = new Data.Builder()
                    .putString(INPUT_LANGUAGE_TAG, languageTag)
                    .build();

            PeriodicWorkRequest request =
                    new PeriodicWorkRequest.Builder(
                            HandwritingModelUpdateWorker.class,
                            24, TimeUnit.HOURS,
                            2, TimeUnit.HOURS)
                            .setInputData(input)
                            .setConstraints(constraints)
                            .setBackoffCriteria(
                                    androidx.work.BackoffPolicy.EXPONENTIAL,
                                    30, TimeUnit.MINUTES)
                            .build();

            workManager.enqueueUniquePeriodicWork(
                    WORK_PREFIX + languageTag.replace('-', '_'),
                    ExistingPeriodicWorkPolicy.KEEP,
                    request);
        }
    }
}
