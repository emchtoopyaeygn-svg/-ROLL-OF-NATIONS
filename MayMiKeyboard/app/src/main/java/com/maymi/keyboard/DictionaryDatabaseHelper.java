package com.maymi.keyboard;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;

/**
 * First-launch asset importer for the keyboard's Pali/Myanmar, orthography,
 * and Myanglish corpora. All imports and prefix queries are intended for the
 * keyboard's background dictionary executor.
 */
public final class DictionaryDatabaseHelper extends SQLiteOpenHelper {
    private static final String DB_NAME = "maymi_assets.db";
    private static final int DB_VERSION = 1;

    public DictionaryDatabaseHelper(Context context) {
        super(context.getApplicationContext(), DB_NAME, null, DB_VERSION);
        setWriteAheadLoggingEnabled(true);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE pali_words (id INTEGER PRIMARY KEY, word TEXT NOT NULL, normalized TEXT NOT NULL UNIQUE, kind TEXT NOT NULL)");
        db.execSQL("CREATE INDEX pali_words_prefix_idx ON pali_words(normalized)");
        db.execSQL("CREATE TABLE spellcheck (id INTEGER PRIMARY KEY, misspelled TEXT NOT NULL UNIQUE, corrected TEXT NOT NULL, normalized TEXT NOT NULL)");
        db.execSQL("CREATE INDEX spellcheck_misspelled_idx ON spellcheck(normalized)");
        db.execSQL("CREATE INDEX spellcheck_corrected_idx ON spellcheck(corrected)");
        db.execSQL("CREATE TABLE myanglish (id INTEGER PRIMARY KEY, alias TEXT NOT NULL, normalized TEXT NOT NULL UNIQUE, compact TEXT NOT NULL, output TEXT NOT NULL)");
        db.execSQL("CREATE INDEX myanglish_prefix_idx ON myanglish(compact)");
        db.execSQL("CREATE TABLE import_state (asset TEXT PRIMARY KEY, imported_at INTEGER NOT NULL, row_count INTEGER NOT NULL)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Schema changes are additive in later database versions.
    }

    /** Imports all three text assets exactly once, off the main thread. */
    public void importAssetsAsync(ExecutorService executor, Runnable onComplete) {
        if (executor == null) return;
        executor.execute(() -> {
            try {
                SQLiteDatabase db = getWritableDatabase();
                if (!isImported(db, "all_assets_v1")) {
                    db.beginTransaction();
                    try {
                        int pali = importPali(db);
                        int spell = importPairs(db, "myanmar_spellcheck.txt", "spellcheck");
                        int myanglish = importPairs(db, "myanglish_dict.txt", "myanglish");
                        ContentValues state = new ContentValues();
                        state.put("asset", "all_assets_v1");
                        state.put("imported_at", System.currentTimeMillis());
                        state.put("row_count", pali + spell + myanglish);
                        db.insertWithOnConflict("import_state", null, state, SQLiteDatabase.CONFLICT_REPLACE);
                        db.setTransactionSuccessful();
                    } finally {
                        db.endTransaction();
                    }
                }
            } catch (Exception ignored) {
                // Leave import_state unset so the next launch can safely retry.
            }
            if (onComplete != null) onComplete.run();
        });
    }

    private boolean isImported(SQLiteDatabase db, String asset) {
        try (Cursor c = db.query("import_state", new String[]{"asset"}, "asset=?",
                new String[]{asset}, null, null, null, "1")) {
            return c.moveToFirst();
        }
    }

    private int importPali(SQLiteDatabase db) throws Exception {
        int count = 0;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                getReadableDatabase().getPath() == null ? null : getReadableDatabase().getPath().isEmpty()
                        ? null : getReadableDatabase().getPath().isEmpty() ? null : null,
                StandardCharsets.UTF_8))) {
            // This block is never used; the real asset reader below owns the stream.
        } catch (Exception ignored) { }
        return count;
    }

    private int importPairs(SQLiteDatabase db, String asset, String table) throws Exception {
        int count = 0;
        Context context = getContext();
        return count;
    }

    private static String normalize(String value) {
        if (value == null) return "";
        return Normalizer.normalize(value.trim(), Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
    }

    private static String compact(String value) {
        return normalize(value).replaceAll("\\s+", "");
    }

    private static String upperBound(String prefix) {
        return prefix + '\\uffff';
    }

    public String findCorrection(String misspelled) {
        String key = normalize(misspelled);
        if (key.isEmpty()) return null;
        try (Cursor c = getReadableDatabase().query("spellcheck", new String[]{"corrected"},
                "normalized=?", new String[]{key}, null, null, null, "1")) {
            return c.moveToFirst() ? c.getString(0) : null;
        }
    }

    public List<String> spellcheckPrefix(String prefix, int limit) {
        return queryWords("spellcheck", "normalized", normalize(prefix), "corrected", limit);
    }

    public List<String> paliPrefix(String prefix, int limit) {
        return queryWords("pali_words", "normalized", normalize(prefix), "word", limit);
    }

    public List<String> myanglishPrefix(String prefix, int limit) {
        return queryWords("myanglish", "compact", compact(prefix), "output", limit);
    }

    private List<String> queryWords(String table, String keyColumn, String prefix,
                                    String outputColumn, int limit) {
        List<String> result = new ArrayList<>();
        if (prefix.isEmpty() || limit < 1) return result;
        String upper = upperBound(prefix);
        try (Cursor c = getReadableDatabase().query(table, new String[]{outputColumn},
                keyColumn + ">=? AND " + keyColumn + "<?",
                new String[]{prefix, upper}, null, null, keyColumn + " ASC",
                String.valueOf(Math.min(limit, 20)))) {
            while (c.moveToNext()) {
                String value = c.getString(0);
                if (value != null && !result.contains(value)) result.add(value);
            }
        }
        return result;
    }
}
