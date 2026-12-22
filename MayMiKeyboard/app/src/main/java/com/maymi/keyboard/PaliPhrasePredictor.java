package com.maymi.keyboard;

import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;

/**
 * Pali/Myanmar suggestions backed by the indexed SQLite corpus.
 * Database work always runs on the supplied single-thread dictionary executor;
 * callbacks are delivered on the main thread for safe Suggestion Bar updates.
 */
public final class PaliPhrasePredictor {
    public interface SuggestionsCallback {
        void onSuggestions(List<String> words);
    }

    private final DictionaryDatabaseHelper database;
    private final ExecutorService executor;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public PaliPhrasePredictor(DictionaryDatabaseHelper database, ExecutorService executor) {
        this.database = database;
        this.executor = executor;
    }

    public void suggestAsync(String prefix, SuggestionsCallback callback) {
        if (callback == null) return;
        if (database == null || executor == null || prefix == null || prefix.trim().isEmpty()) {
            mainHandler.post(() -> callback.onSuggestions(new ArrayList<>()));
            return;
        }
        try {
            executor.execute(() -> {
                List<String> result;
                try {
                    result = database.searchMyanmarWords(prefix);
                } catch (Exception error) {
                    result = new ArrayList<>();
                }
                final List<String> delivered = result;
                mainHandler.post(() -> callback.onSuggestions(delivered));
            });
        } catch (RejectedExecutionException ignored) {
            mainHandler.post(() -> callback.onSuggestions(new ArrayList<>()));
        }
    }

    public void nextWordsAsync(CharSequence beforeCursor, SuggestionsCallback callback) {
        if (callback == null) return;
        if (database == null || executor == null || beforeCursor == null) {
            mainHandler.post(() -> callback.onSuggestions(new ArrayList<>()));
            return;
        }
        final String context = beforeCursor.toString();
        try {
            executor.execute(() -> {
                List<String> result;
                try {
                    result = database.nextPaliWords(context, 3);
                } catch (Exception error) {
                    result = new ArrayList<>();
                }
                final List<String> delivered = result;
                mainHandler.post(() -> callback.onSuggestions(delivered));
            });
        } catch (RejectedExecutionException ignored) {
            mainHandler.post(() -> callback.onSuggestions(new ArrayList<>()));
        }
    }
}
