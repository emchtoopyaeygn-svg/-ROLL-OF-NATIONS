package com.maymi.keyboard;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Offline Myanmar/Pali lexicon used for keyboard spelling and prefix suggestions.
 * Clipboard, handwriting, and audio data are never persisted here.
 */
public final class OfflineDictionaryDb extends SQLiteOpenHelper {
    private static final String DB_NAME = "maymi_lexicon.db";
    private static final int DB_VERSION = 6;
    public static final String STARTER_LICENSE_STATUS = "PENDING_REVIEW_NOT_FOR_REDISTRIBUTION";
    private static final String TABLE = "lexicon";

    public OfflineDictionaryDb(Context context) {
        super(context.getApplicationContext(), DB_NAME, null, DB_VERSION);
        setWriteAheadLoggingEnabled(true);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "language TEXT NOT NULL,"
                + "roman_key TEXT NOT NULL,"
                + "compact_key TEXT NOT NULL,"
                + "script_text TEXT NOT NULL,"
                + "english_meaning TEXT,"
                + "source TEXT NOT NULL,"
                + "license TEXT NOT NULL,"
                + "confidence REAL NOT NULL DEFAULT 1.0,"
                + "UNIQUE(language, roman_key, script_text))");
        db.execSQL("CREATE INDEX lexicon_roman_idx ON " + TABLE
                + "(language, roman_key)");
        db.execSQL("CREATE INDEX lexicon_compact_idx ON " + TABLE
                + "(language, compact_key)");
        db.execSQL("CREATE INDEX lexicon_script_idx ON " + TABLE
                + "(language, script_text)");
        db.execSQL("CREATE INDEX lexicon_english_idx ON " + TABLE
                + "(english_meaning)");
        db.execSQL("CREATE VIRTUAL TABLE lexicon_fts USING fts4(language, roman_key, script_text, english_meaning, tokenize=unicode61)");
        seed(db);
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL("UPDATE " + TABLE + " SET license=? WHERE license='CC0-1.0'", new Object[]{STARTER_LICENSE_STATUS});
            db.execSQL("UPDATE " + TABLE + " SET language='pi' WHERE roman_key IN (?,?,?,?)", new Object[]{
                    normalizeKey("buddham saranam gacchami"), normalizeKey("dhammam saranam gacchami"),
                    normalizeKey("sangham saranam gacchami"), normalizeKey("namo tassa bhagavato arahato samma sambuddhassa")});
        }
        if (oldVersion < 3) db.execSQL("CREATE INDEX IF NOT EXISTS lexicon_english_idx ON " + TABLE + "(english_meaning)");
        if (oldVersion < 4) {
            db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS lexicon_fts USING fts4(language, roman_key, script_text, english_meaning, tokenize=unicode61)");
            db.execSQL("INSERT INTO lexicon_fts(language,roman_key,script_text,english_meaning) SELECT language,roman_key,script_text,english_meaning FROM " + TABLE);
        }
        if (oldVersion < 6) db.execSQL("DROP TABLE IF EXISTS translation_cache");
        seed(db);
    }

    private void seed(SQLiteDatabase db) {
        String[][] rows = {
            {"pi","buddham saranam gacchami","ဗုဒ္ဓံ သရဏံ ဂစ္ဆာမိ","I go to the Buddha for refuge."},
            {"pi","buddhaṃ saraṇaṃ gacchāmi","ဗုဒ္ဓံ သရဏံ ဂစ္ဆာမိ","I go to the Buddha for refuge."},
            {"pi","dhammam saranam gacchami","ဓမ္မံ သရဏံ ဂစ္ဆာမိ","I go to the Dhamma for refuge."},
            {"pi","dhammaṃ saraṇaṃ gacchāmi","ဓမ္မံ သရဏံ ဂစ္ဆာမိ","I go to the Dhamma for refuge."},
            {"pi","sangham saranam gacchami","သံဃံ သရဏံ ဂစ္ဆာမိ","I go to the Sangha for refuge."},
            {"pi","saṅghaṃ saraṇaṃ gacchāmi","သံဃံ သရဏံ ဂစ္ဆာမိ","I go to the Sangha for refuge."},
            {"pi","namo tassa bhagavato arahato samma sambuddhassa","နမော တဿ ဘဂဝတော အရဟတော သမ္မာသမ္ဗုဒ္ဓဿ","Homage to the Blessed One, the Worthy One, the Perfectly Enlightened Buddha."},
            {"pi","namo tassa bhagavato arahato sammāsambuddhassa","နမော တဿ ဘဂဝတော အရဟတော သမ္မာသမ္ဗုဒ္ဓဿ","Homage to the Blessed One, the Worthy One, the Perfectly Enlightened Buddha."}
        };
        db.beginTransaction();
        try {
            for (String[] row : rows) {
                ContentValues values = new ContentValues();
                values.put("language", row[0]);
                values.put("roman_key", normalizeKey(row[1]));
                values.put("compact_key", compactKey(row[1]));
                values.put("script_text", row[2]);
                values.put("english_meaning", row[3]);
                values.put("source", "MayMi starter sample; provenance review required");
                values.put("license", STARTER_LICENSE_STATUS);
                values.put("confidence", 1.0);
                long inserted = db.insertWithOnConflict(TABLE, null, values, SQLiteDatabase.CONFLICT_IGNORE);
                if (inserted != -1) {
                    ContentValues fts = new ContentValues();
                    fts.put("language", row[0]); fts.put("roman_key", normalizeKey(row[1]));
                    fts.put("script_text", row[2]); fts.put("english_meaning", row[3]);
                    db.insert("lexicon_fts", null, fts);
                }
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    /** Searches both Myanmar and Pali starter entries for backward compatibility. */
    public Entry findMyanmar(String text) {
        return findMyanmar(text, null);
    }

    /** Searches only the requested language code ("my" or "pi") when supplied. */
    public Entry findMyanmar(String text, String language) {
        String normalizedLanguage = normalizeLanguageCode(language);
        if (language != null && normalizedLanguage.isEmpty()) return null;
        String normalized = normalizeMyanmarLookupKey(text);
        if (normalized.isEmpty()) return null;
        return queryOne("script_text=?", new String[]{normalized}, normalizedLanguage.isEmpty() ? null : normalizedLanguage);
    }

    /** Prefix suggestions for Myanmar-script text, scoped to one supported language. */
    public List<Entry> findMyanmarPrefix(String text, String language, int limit) {
        String normalizedLanguage = normalizeLanguageCode(language);
        String prefix = normalizeMyanmarLookupKey(text);
        if (normalizedLanguage.isEmpty() || prefix.isEmpty() || limit < 1) {
            return new ArrayList<>();
        }
        String pattern = escapeLikePrefix(prefix) + "%";
        List<Entry> results = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor cursor = db.query(TABLE,
                new String[]{"language","roman_key","script_text","english_meaning",
                        "source","license","confidence"},
                "language=? AND script_text LIKE ? ESCAPE '\\'",
                new String[]{normalizedLanguage, pattern}, null, null,
                "confidence DESC, id ASC", String.valueOf(Math.min(limit, 10)))) {
            while (cursor.moveToNext()) {
                results.add(new Entry(cursor.getString(0), cursor.getString(1),
                        cursor.getString(2), cursor.getString(3), cursor.getString(4),
                        cursor.getString(5), cursor.getFloat(6)));
            }
        }
        return results;
    }

    /** Escapes SQLite LIKE metacharacters so user input is treated literally. */
    static String escapeLikePrefix(String value) {
        if (value == null) return "";
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /** Maps the keyboard candidate mode to its dictionary language partition. */
    static String suggestionLanguageForMode(String mode) {
        return "pali".equals(mode) ? "pi" : "my";
    }

    /** Accepts only supported language identifiers; null/blank means search both languages. */
    static String normalizeLanguageCode(String language) {
        if (language == null || language.trim().isEmpty()) return "";
        String normalized = language.trim().toLowerCase(Locale.ROOT);
        return ("my".equals(normalized) || "pi".equals(normalized)) ? normalized : "";
    }

    /** Normalizes only outer spacing and trailing sentence punctuation for exact script lookup. */
    static String normalizeMyanmarLookupKey(String value) {
        if (value == null) return "";
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFC).trim();
        normalized = normalized.replaceAll("[\\s\\u104A\\u104B.,;:!?]+$", "").trim();
        return normalized;
    }

    private Entry queryOne(String selection, String[] args, String language) {
        SQLiteDatabase db = getReadableDatabase();
        String where = selection + (language == null ? " AND language IN (?,?)" : " AND language=?");
        String[] whereArgs = language == null
                ? append(args, new String[]{"my", "pi"}) : append(args, new String[]{language});
        try (Cursor cursor = db.query(TABLE,
                new String[]{"language","roman_key","script_text","english_meaning",
                        "source","license","confidence"},
                where, whereArgs, null, null, "confidence DESC, id ASC", "1")) {
            if (!cursor.moveToFirst()) return null;
            return new Entry(cursor.getString(0), cursor.getString(1),
                    cursor.getString(2), cursor.getString(3), cursor.getString(4),
                    cursor.getString(5), cursor.getFloat(6));
        }
    }

    private String[] append(String[] values, String[] extras) {
        String[] result = new String[values.length + extras.length];
        System.arraycopy(values, 0, result, 0, values.length);
        System.arraycopy(extras, 0, result, values.length, extras.length);
        return result;
    }

    public static String normalizeKey(String value) {
        if (value == null) return "";
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFC)
                .toLowerCase(Locale.ROOT).trim();
        normalized = normalized.replaceAll("[,;:!?။၊.]+", " ");
        return normalized.replaceAll("\\s+", " ").trim();
    }

    public static String compactKey(String value) {
        return normalizeKey(value).replace(" ", "");
    }

    public static final class Entry {
        public final String language;
        public final String roman;
        public final String script;
        public final String englishMeaning;
        public final String source;
        public final String license;
        public final float confidence;

        Entry(String language, String roman, String script, String englishMeaning,
              String source, String license, float confidence) {
            this.language = language;
            this.roman = roman;
            this.script = script;
            this.englishMeaning = englishMeaning;
            this.source = source;
            this.license = license;
            this.confidence = confidence;
        }
    }
}
