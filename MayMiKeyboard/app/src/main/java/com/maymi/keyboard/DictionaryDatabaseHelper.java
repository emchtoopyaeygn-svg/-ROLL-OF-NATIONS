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

/** Indexed offline importer for Pali/Myanmar words and Myanmar spelling assets. */
public final class DictionaryDatabaseHelper extends SQLiteOpenHelper {
    private static final String DB_NAME = "maymi_assets.db";
    private static final int DB_VERSION = 6;
    private final Context appContext;
    private static volatile DictionaryDatabaseHelper instance;

    public static DictionaryDatabaseHelper getInstance(Context context) {
        if (instance == null) {
            synchronized (DictionaryDatabaseHelper.class) {
                if (instance == null) instance = new DictionaryDatabaseHelper(context.getApplicationContext());
            }
        }
        return instance;
    }

    private DictionaryDatabaseHelper(Context context) {
        super(context.getApplicationContext(), DB_NAME, null, DB_VERSION);
        appContext = context.getApplicationContext();
        setWriteAheadLoggingEnabled(true);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE pali_words (id INTEGER PRIMARY KEY, word TEXT NOT NULL, normalized TEXT NOT NULL UNIQUE, kind TEXT NOT NULL)");
        db.execSQL("CREATE TABLE myanmar_words (id INTEGER PRIMARY KEY AUTOINCREMENT, word TEXT UNIQUE, unstacked_key TEXT, frequency INTEGER DEFAULT 1)");
        db.execSQL("CREATE INDEX idx_word ON myanmar_words(word COLLATE NOCASE)");
        db.execSQL("CREATE INDEX idx_unstacked ON myanmar_words(unstacked_key)");
        db.execSQL("CREATE INDEX pali_words_prefix_idx ON pali_words(normalized)");
        db.execSQL("CREATE TABLE pali_continuations (id INTEGER PRIMARY KEY, context_key TEXT NOT NULL, next_word TEXT NOT NULL, UNIQUE(context_key,next_word))");
        db.execSQL("CREATE INDEX pali_continuations_context_idx ON pali_continuations(context_key)");
        db.execSQL("CREATE TABLE spellcheck (id INTEGER PRIMARY KEY, misspelled TEXT NOT NULL UNIQUE, corrected TEXT NOT NULL, normalized TEXT NOT NULL)");
        db.execSQL("CREATE INDEX spellcheck_misspelled_idx ON spellcheck(normalized)");
        db.execSQL("CREATE INDEX spellcheck_corrected_idx ON spellcheck(corrected)");
        db.execSQL("CREATE TABLE dictionary (id INTEGER PRIMARY KEY, category TEXT NOT NULL, word TEXT NOT NULL, frequency INTEGER NOT NULL, UNIQUE(category,word))");
        db.execSQL("CREATE INDEX dictionary_category_word_frequency_idx ON dictionary(category,word COLLATE NOCASE,frequency DESC)");
        db.execSQL("CREATE TABLE import_state (asset TEXT PRIMARY KEY, imported_at INTEGER NOT NULL, row_count INTEGER NOT NULL)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL("CREATE TABLE IF NOT EXISTS pali_continuations (id INTEGER PRIMARY KEY, context_key TEXT NOT NULL, next_word TEXT NOT NULL, UNIQUE(context_key,next_word))");
            db.execSQL("CREATE INDEX IF NOT EXISTS pali_continuations_context_idx ON pali_continuations(context_key)");
        }
        if (oldVersion < 3) {
            db.execSQL("CREATE TABLE IF NOT EXISTS myanmar_words (id INTEGER PRIMARY KEY AUTOINCREMENT, word TEXT UNIQUE, unstacked_key TEXT, frequency INTEGER DEFAULT 1)");
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_word ON myanmar_words(word COLLATE NOCASE)");
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_unstacked ON myanmar_words(unstacked_key)");
        }
        if (oldVersion < 4) {
            db.execSQL("CREATE TABLE IF NOT EXISTS dictionary (id INTEGER PRIMARY KEY, category TEXT NOT NULL, word TEXT NOT NULL, frequency INTEGER NOT NULL, UNIQUE(category,word))");
            db.execSQL("CREATE INDEX IF NOT EXISTS dictionary_category_word_frequency_idx ON dictionary(category,word COLLATE NOCASE,frequency DESC)");
            db.execSQL("INSERT OR IGNORE INTO dictionary(category,word,frequency) SELECT 'MYANMAR',word,frequency FROM myanmar_words");
        }
        if (oldVersion < 5) db.execSQL("DROP TABLE IF EXISTS myanglish");
        if (oldVersion < 6) {
            db.execSQL("CREATE TABLE IF NOT EXISTS dictionary (id INTEGER PRIMARY KEY, category TEXT NOT NULL, word TEXT NOT NULL, frequency INTEGER NOT NULL, UNIQUE(category,word))");
            db.execSQL("CREATE INDEX IF NOT EXISTS dictionary_category_word_frequency_idx ON dictionary(category,word COLLATE NOCASE,frequency DESC)");
        }
    }

    /** Imports base assets once and refreshes the expandable spelling asset each launch. */
    public void importAssetsAsync(ExecutorService executor, Runnable onComplete) {
        if (executor == null) return;
        executor.execute(() -> {
            try {
                SQLiteDatabase db = getWritableDatabase();
                db.beginTransaction();
                try {
                    if (!isImported(db, "all_assets_v4")) {
                        int count = importPali(db);
                        count += importMyanmarWords(db);
                        ContentValues state = new ContentValues();
                        state.put("asset", "all_assets_v4");
                        state.put("imported_at", System.currentTimeMillis());
                        state.put("row_count", count);
                        db.insertWithOnConflict("import_state", null, state,
                                SQLiteDatabase.CONFLICT_REPLACE);
                    }
                    // Always reread this small text file: appending new spelling pairs
                    // updates corrections and the autocomplete word index without code changes.
                    importSpellcheck(db);
                    if (!isImported(db, "english_10000_v1")) {
                        int englishCount;
                        try { englishCount = importEnglishWords(db); }
                        catch (Exception unavailable) { englishCount = -1; }
                        // Missing/unlicensed optional English corpus must not roll back other dictionaries.
                        if (englishCount >= 0) {
                            ContentValues englishState = new ContentValues();
                            englishState.put("asset", "english_10000_v1");
                            englishState.put("imported_at", System.currentTimeMillis());
                            englishState.put("row_count", englishCount);
                            db.insertWithOnConflict("import_state", null, englishState, SQLiteDatabase.CONFLICT_REPLACE);
                        }
                    }
                    db.setTransactionSuccessful();
                } finally {
                    db.endTransaction();
                }
            } catch (Exception ignored) {
                // A failed transaction is rolled back and retried on the next launch.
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
                String[] tokens = word.split("\\s+");
                for (String token : tokens) {
                    if (!token.isEmpty()) count += insertPali(db, token, "word");
                }
                for (int end = 1; end < tokens.length; end++) {
                    for (int begin = 0; begin < end; begin++) {
                        StringBuilder context = new StringBuilder();
                        for (int k = begin; k < end; k++) {
                            if (context.length() > 0) context.append(' ');
                            context.append(tokens[k]);
                        }
                        ContentValues continuation = new ContentValues();
                        continuation.put("context_key", normalize(context.toString()));
                        continuation.put("next_word", tokens[end]);
                        db.insertWithOnConflict("pali_continuations", null, continuation, SQLiteDatabase.CONFLICT_IGNORE);
                    }
                }
            }
        }
        return count;
    }


    private int importMyanmarWords(SQLiteDatabase db) throws Exception {
        int count = 0;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                appContext.getAssets().open("myanmar_words.txt"), StandardCharsets.UTF_8), 32768)) {
            String line;
            while ((line = reader.readLine()) != null) {
                String phrase = Normalizer.normalize(line.trim(), Normalizer.Form.NFC);
                if (phrase.isEmpty()) continue;
                count += insertMyanmarWord(db, phrase);
                for (String token : phrase.split("\\s+")) {
                    if (!token.isEmpty()) count += insertMyanmarWord(db, token);
                }
            }
        }
        return count;
    }

    private int insertMyanmarWord(SQLiteDatabase db, String word) {
        ContentValues values = new ContentValues();
        values.put("word", word);
        values.put("unstacked_key", unstackedKey(word));
        values.put("frequency", 1);
        long id = db.insertWithOnConflict("myanmar_words", null, values, SQLiteDatabase.CONFLICT_IGNORE);
        if (id != -1) {
            insertDictionaryWord(db, "MYANMAR", word, 1);
            return 1;
        }
        db.execSQL("UPDATE myanmar_words SET frequency=frequency+1 WHERE word=?", new Object[]{word});
        db.execSQL("UPDATE dictionary SET frequency=frequency+1 WHERE category='MYANMAR' AND word=?", new Object[]{word});
        return 0;
    }

    private static String unstackedKey(String word) {
        String value = word == null ? "" : word.replace("\u1039", "");
        return Normalizer.normalize(value, Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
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


    private int importSpellcheck(SQLiteDatabase db) throws Exception {
        int count = 0;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                appContext.getAssets().open("myanmar_spellcheck.txt"), StandardCharsets.UTF_8), 32768)) {
            String line;
            while ((line = reader.readLine()) != null) {
                int split = line.indexOf('=');
                if (split <= 0 || split == line.length() - 1) continue;
                String alias = line.substring(0, split).trim();
                String rawOutput = Normalizer.normalize(line.substring(split + 1).trim(), Normalizer.Form.NFC);
                String output = MyanmarSpellChecker.normalizeAndValidate(rawOutput);
                String key = normalize(alias);
                if (key.isEmpty() || output.isEmpty()) continue;
                ContentValues values = new ContentValues();
                values.put("misspelled", alias);
                values.put("corrected", output);
                values.put("normalized", key);
                long id = db.insertWithOnConflict("spellcheck", null, values, SQLiteDatabase.CONFLICT_REPLACE);
                if (id != -1) count++;
                String[] correctedWords = output.split("\\s+");
                List<String> wordsToIndex = new ArrayList<>();
                wordsToIndex.add(output);
                for (String token : correctedWords) if (!token.isEmpty() && !wordsToIndex.contains(token)) wordsToIndex.add(token);
                for (String correctedWord : wordsToIndex) {
                    ContentValues wordValues = new ContentValues();
                    wordValues.put("word", correctedWord);
                    wordValues.put("unstacked_key", unstackedKey(correctedWord));
                    wordValues.put("frequency", 1);
                    db.insertWithOnConflict("myanmar_words", null, wordValues, SQLiteDatabase.CONFLICT_IGNORE);
                    insertDictionaryWord(db, "MYANMAR", correctedWord, 1);
                }
            }
        }
        return count;
    }

    private static String normalize(String value) {
        if (value == null) return "";
        return Normalizer.normalize(value.trim(), Normalizer.Form.NFC).toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ");
    }



    public List<String> nextPaliWords(CharSequence beforeCursor, int limit) {
        List<String> result = new ArrayList<>();
        if (beforeCursor == null || limit < 1) return result;
        String[] words = normalize(beforeCursor.toString()).split(" ");
        if (words.length == 0) return result;
        SQLiteDatabase db = getReadableDatabase();
        for (int overlap = words.length; overlap >= 1 && result.size() < limit; overlap--) {
            StringBuilder key = new StringBuilder();
            for (int i = words.length - overlap; i < words.length; i++) {
                if (key.length() > 0) key.append(' ');
                key.append(words[i]);
            }
            try (Cursor c = db.query("pali_continuations", new String[]{"next_word"},
                    "context_key=?", new String[]{key.toString()}, null, null, "next_word ASC",
                    String.valueOf(Math.min(limit - result.size(), 10)))) {
                while (c.moveToNext()) {
                    String value = c.getString(0);
                    if (value != null && !result.contains(value)) result.add(value);
                }
            }
        }
        return result;
    }


    private int importEnglishWords(SQLiteDatabase db) throws Exception {
        int count = 0;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                appContext.getAssets().open("english_words.txt"), StandardCharsets.UTF_8), 32768)) {
            String line;
            int rank = 0;
            while ((line = reader.readLine()) != null) {
                String word = line.replace("\uFEFF", "").trim().toLowerCase(Locale.ROOT);
                if (word.isEmpty() || !word.matches("[a-z]+")) continue;
                rank++;
                ContentValues values = new ContentValues();
                values.put("category", "ENGLISH");
                values.put("word", word);
                values.put("frequency", 10000 - Math.min(rank, 9999));
                long id = db.insertWithOnConflict("dictionary", null, values, SQLiteDatabase.CONFLICT_IGNORE);
                if (id != -1) count++;
            }
        }
        String[] modern = {"ai","agent","prompt","github","android","kotlin","java","liquid","glass",
                "keyboard","handwriting","myanmar","yangon","mandalay","gg","wp"};
        for (String word : modern) {
            ContentValues values = new ContentValues();
            values.put("category", "ENGLISH"); values.put("word", word); values.put("frequency", 12000);
            if (db.insertWithOnConflict("dictionary", null, values, SQLiteDatabase.CONFLICT_IGNORE) != -1) count++;
        }
        return count;
    }

    /** Load the small offline English lexicon for in-memory typo correction. */
    public java.util.Map<String,Integer> loadEnglishWordFrequencies() {
        java.util.Map<String,Integer> words = new java.util.HashMap<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT word,frequency FROM dictionary WHERE category='ENGLISH'",
                null)) {
            while (c.moveToNext()) {
                String word=c.getString(0);
                if(word!=null)words.put(word.toLowerCase(Locale.ROOT),c.getInt(1));
            }
        }
        return words;
    }

    /** Case-insensitive prefix lookup, frequency ranked; call only from the suggestion worker. */
    public List<String> englishPrefix(String prefix, int limit) {
        return dictionaryPrefix(prefix, "ENGLISH", "USER_EN", limit);
    }

    /** Prefix lookup for the Myanmar lexicon and learned personal entries. */
    public List<String> myanmarDictionaryPrefix(String prefix, int limit) {
        return dictionaryPrefix(prefix, "MYANMAR", "USER_MY", limit);
    }

    private List<String> dictionaryPrefix(String prefix, String baseCategory, String userCategory, int limit) {
        List<String> result = new ArrayList<>();
        if (prefix == null || prefix.isEmpty() || limit < 1) return result;
        String normalizedPrefix = baseCategory.equals("ENGLISH")
                ? prefix.toLowerCase(Locale.ROOT) : Normalizer.normalize(prefix, Normalizer.Form.NFC);
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT word FROM dictionary WHERE category IN (?,?) AND word LIKE ? COLLATE NOCASE "
                        + "ORDER BY frequency DESC LIMIT ?",
                new String[]{baseCategory, userCategory, normalizedPrefix + "%",
                        String.valueOf(Math.min(limit, 3))})) {
            while (c.moveToNext()) {
                String word = c.getString(0);
                if (word != null && !result.contains(word)) result.add(word);
            }
        }
        return result;
    }

    private static void insertDictionaryWord(SQLiteDatabase db, String category, String word, int frequency) {
        if (word == null || word.trim().isEmpty()) return;
        ContentValues values = new ContentValues();
        values.put("category", category);
        values.put("word", word);
        values.put("frequency", frequency);
        db.insertWithOnConflict("dictionary", null, values, SQLiteDatabase.CONFLICT_IGNORE);
    }

    /** Learns a word/phrase without duplicating an entry already present in the base lexicon. */
    public boolean learnWordOrPhrase(String word, boolean english) {
        String value = normalizePersonalEntry(word, english);
        if (!isValidPersonalEntry(value, english)) return false;
        String base = english ? "ENGLISH" : "MYANMAR";
        String user = english ? "USER_EN" : "USER_MY";
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            try (Cursor c = db.query("dictionary", new String[]{"id"}, "category=? AND word=?",
                    new String[]{base, value}, null, null, null, "1")) {
                if (c.moveToFirst()) { db.setTransactionSuccessful(); return false; }
            }
            upsertPersonalEntry(db, value, user);
            db.setTransactionSuccessful();
            return true;
        } finally {
            db.endTransaction();
        }
    }

    /** Adds a manually entered personal word or phrase. */
    public boolean addPersonalEntry(String word, boolean english) {
        String value = normalizePersonalEntry(word, english);
        if (!isValidPersonalEntry(value, english)) return false;
        SQLiteDatabase db = getWritableDatabase();
        String category = english ? "USER_EN" : "USER_MY";
        db.beginTransaction();
        try {
            upsertPersonalEntry(db, value, category);
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
        return true;
    }

    private static void upsertPersonalEntry(SQLiteDatabase db, String word, String category) {
        ContentValues values = new ContentValues();
        values.put("category", category);
        values.put("word", word);
        values.put("frequency", 150);
        db.insertWithOnConflict("dictionary", null, values, SQLiteDatabase.CONFLICT_IGNORE);
        db.execSQL("UPDATE dictionary SET frequency=frequency+5 WHERE word=? AND category=?",
                new Object[]{word, category});
    }

    public int deletePersonalEntry(String word) {
        return getWritableDatabase().delete("dictionary", "word=? AND category LIKE 'USER_%'",
                new String[]{word});
    }

    public List<String> getPersonalEntries(boolean english) {
        List<String> result = new ArrayList<>();
        String category = english ? "USER_EN" : "USER_MY";
        try (Cursor c = getReadableDatabase().query("dictionary", new String[]{"word"},
                "category=?", new String[]{category}, null, null, "frequency DESC, word COLLATE NOCASE ASC")) {
            while (c.moveToNext()) result.add(c.getString(0));
        }
        return result;
    }

    public static String normalizePersonalEntry(String word, boolean english) {
        if (word == null) return "";
        String value = Normalizer.normalize(word.trim(), Normalizer.Form.NFC).replaceAll("\\s+", " ");
        return english ? value.toLowerCase(Locale.ROOT) : value;
    }

    public static boolean isValidPersonalEntry(String word, boolean english) {
        if (word == null || word.trim().isEmpty() || word.length() > 32) return false;
        if (word.codePointCount(0, word.length()) < 2 || word.matches("[0-9]+")) return false;
        if (english) return word.matches("[A-Za-z]+(?: [A-Za-z]+)?");
        return word.matches(".*[\\u1000-\\u109F].*") && !word.matches(".*[A-Za-z].*");
    }

    /** Run from the dictionary ExecutorService, never the UI thread. */
    public List<String> searchMyanmarWords(String prefix) {
        List<String> result = new ArrayList<>();
        if (prefix == null || prefix.trim().isEmpty()) return result;
        String value = Normalizer.normalize(prefix.trim(), Normalizer.Form.NFC);
        String pattern = value + "%";
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT word FROM myanmar_words WHERE word LIKE ? OR unstacked_key LIKE ? ORDER BY frequency DESC LIMIT 3",
                new String[]{pattern, unstackedKey(value) + "%"})) {
            while (c.moveToNext()) {
                String word = c.getString(0);
                if (word != null && !result.contains(word)) result.add(word);
            }
        }
        return result;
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
        List<String> result = new ArrayList<>();
        String key = normalize(prefix);
        if (key.isEmpty() || limit < 1) return result;
        String unstacked = key.replace("\u1039", "");
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT word FROM pali_words WHERE normalized LIKE ? OR REPLACE(word, char(4153), '') LIKE ? "
                        + "ORDER BY CASE WHEN kind='phrase' THEN 0 ELSE 1 END, normalized ASC LIMIT ?",
                new String[]{key + "%", unstacked + "%", String.valueOf(Math.min(limit, 20))})) {
            while (c.moveToNext()) {
                String value = c.getString(0);
                if (value != null && !result.contains(value)) result.add(value);
            }
        }
        return result;
    }



    private static String upperBound(String prefix) {
        return prefix + Character.MAX_VALUE;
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
