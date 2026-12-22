package com.maymi.keyboard;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.common.model.DownloadConditions;
import com.google.mlkit.common.model.RemoteModelManager;
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModel;
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModelIdentifier;

import java.util.concurrent.TimeUnit;

/**
 * Refreshes one ML Kit Digital Ink model per WorkManager run.
 * Pali currently uses the Myanmar (my) model plus local vocabulary ranking.
 */
public class HandwritingModelUpdateWorker extends Worker {
    private static final String INPUT_LANGUAGE_TAG = "language_tag";
    private static final long DOWNLOAD_TIMEOUT_MINUTES = 8;

    public HandwritingModelUpdateWorker(
            @NonNull Context context,
            @NonNull WorkerParameters parameters) {
        super(context, parameters);
    }

    @NonNull
    @Override
    public Result doWork() {
        String languageTag = getInputData().getString(INPUT_LANGUAGE_TAG);
        if (!"my".equals(languageTag) && !"en-US".equals(languageTag)) {
            return Result.failure();
        }

        try {
            DigitalInkRecognitionModelIdentifier identifier =
                    DigitalInkRecognitionModelIdentifier.fromLanguageTag(languageTag);
            if (identifier == null) {
                return Result.failure();
            }

            DigitalInkRecognitionModel model =
                    DigitalInkRecognitionModel.builder(identifier).build();

            Tasks.await(
                    RemoteModelManager.getInstance().download(
                            model,
                            new DownloadConditions.Builder().build()),
                    DOWNLOAD_TIMEOUT_MINUTES,
                    TimeUnit.MINUTES);

            return Result.success();
        } catch (Exception error) {
            // Retain the currently installed model; WorkManager will retry later.
            return Result.retry();
        }
    }
}
