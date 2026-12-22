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

/** Indexed offline importer for Pali/Myanmar, Myanmar spelling and Myanglish assets. */
public final class DictionaryDatabaseHelper extends SQLiteOpenHelper {
    private static final String DB_NAME = "maymi_assets.db";
    private static final int DB_VERSION = 1;
    private final Context appContext;

    public DictionaryDatabaseHelper(Context context) {
        super(context.getApplicationContext(), DB_NAME, null, DB_VERSION);
        appContext = context.getApplicationContext();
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

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) { }

    /** Imports all text assets once on the supplied background executor. */
    public void importAssetsAsync(ExecutorService executor, Runnable onComplete) {
        if (executor == null) return;
        executor.execute(() -> {
            try {
                SQLiteDatabase db = getWritableDatabase();
                if (!isImported(db, "all_assets_v1")) {
                    db.beginTransaction();
                    try {
                        int count = importPali(db);
                        count += importPairs(db, "myanmar_spellcheck.txt", "spellcheck");
                        count += importPairs(db, "myanglish_dict.txt", "myanglish");
                        ContentValues state = new ContentValues();
                        state.put("asset", "all_assets_v1");
                        state.put("imported_at", System.currentTimeMillis());
                        state.put("row_count", count);
                        db.insertWithOnConflict("import_state", null, state, SQLiteDatabase.CONFLICT_REPLACE);
                        db.setTransactionSuccessful();
                    } finally {
                        db.endTransaction();
                    }
                }
            } catch (Exception ignored) {
                // No completion marker is written on failure; next launch retries.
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
                appContext.getAssets().open("myanmar_words.txt"), StandardCharsets.UTF_8), 32768)) {
            String line;
            while ((line = reader.readLine()) != null) {
                String word = Normalizer.normalize(line.trim(), Normalizer.Form.NFC);
                if (word.isEmpty()) continue;
                count += insertPali(db, word, "phrase");
                for (String token : word.split("\\s+")) {
                    if (!token.isEmpty()) count += insertPali(db, token, "word");
                }
            }
        }
        return count;
    }

    private int insertPali(SQLiteDatabase db, String word, String kind) {
        String key = normalize(word);
        if (key.isEmpty()) return 0;
        ContentValues values = new ContentValues();
        values.put("word", word);
        values.put("normalized", key);
        values.put("kind", kind);
        long id = db.insertWithOnConflict("pali_words", null, values, SQLiteDatabase.CONFLICT_IGNORE);
        return id == -1 ? 0 : 1;
    }

    private int importPairs(SQLiteDatabase db, String asset, String table) throws Exception {
        int count = 0;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                appContext.getAssets().open(asset), StandardCharsets.UTF_8), 32768)) {
            String line;
            while ((line = reader.readLine()) != null) {
                int split = line.indexOf('=');
                if (split <= 0 || split == line.length() - 1) continue;
                String alias = line.substring(0, split).trim();
                String output = Normalizer.normalize(line.substring(split + 1).trim(), Normalizer.Form.NFC);
                String key = normalize(alias);
                if (key.isEmpty() || output.isEmpty()) continue;
                ContentValues values = new ContentValues();
                if ("spellcheck".equals(table)) {
                    values.put("misspelled", alias);
                    values.put("corrected", output);
                    values.put("normalized", key);
                } else {
                    values.put("alias", alias);
                    values.put("normalized", key);
                    values.put("compact", compact(alias));
                    values.put("output", output);
                }
                long id = db.insertWithOnConflict(table, null, values, SQLiteDatabase.CONFLICT_IGNORE);
                if (id != -1) count++;
            }
        }
        return count;
    }

    private static String normalize(String value) {
        if (value == null) return "";
        return Normalizer.normalize(value.trim(), Normalizer.Form.NFC).toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ");
    }

    private static String compact(String value) {
        return normalize(value).replace(" ", "");
    }

    private static String upperBound(String prefix) { return prefix + Character.MAX_VALUE; }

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
        try (Cursor c = getReadableDatabase().query(table, new String[]{outputColumn},
                keyColumn + ">=? AND " + keyColumn + "<?",
                new String[]{prefix, upperBound(prefix)}, null, null, keyColumn + " ASC",
                String.valueOf(Math.min(limit, 20)))) {
            while (c.moveToNext()) {
                String value = c.getString(0);
                if (value != null && !result.contains(value)) result.add(value);
            }
        }
        return result;
    }
}
