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

/** Refreshes ML Kit's Myanmar and English handwriting models in the background. */
public class HandwritingModelUpdateWorker extends Worker {
    public HandwritingModelUpdateWorker(
            @NonNull Context context,
            @NonNull WorkerParameters parameters) {
        super(context, parameters);
    }

    @NonNull
    @Override
    public Result doWork() {
        // Pali currently uses the Myanmar (my) model plus local vocabulary ranking.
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
