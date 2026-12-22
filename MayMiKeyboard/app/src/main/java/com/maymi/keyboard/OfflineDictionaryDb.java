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
 * Offline-first dictionary and phrasebook with an explicit local translation cache.
 * Clipboard, handwriting, and audio data are never persisted here.
 */
public final class OfflineDictionaryDb extends SQLiteOpenHelper {
    private static final String DB_NAME = "maymi_lexicon.db";
    private static final int DB_VERSION = 5;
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
        db.execSQL("CREATE TABLE translation_cache (source_text TEXT NOT NULL, source_lang TEXT NOT NULL, target_lang TEXT NOT NULL, translated_text TEXT NOT NULL, created_at INTEGER NOT NULL, PRIMARY KEY(source_text, source_lang, target_lang))");
        db.execSQL("CREATE INDEX translation_cache_recent_idx ON translation_cache(created_at)");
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
            db.execSQL("CREATE TABLE IF NOT EXISTS translation_cache (source_text TEXT NOT NULL, source_lang TEXT NOT NULL, target_lang TEXT NOT NULL, translated_text TEXT NOT NULL, created_at INTEGER NOT NULL, PRIMARY KEY(source_text, source_lang, target_lang))");
            db.execSQL("CREATE INDEX IF NOT EXISTS translation_cache_recent_idx ON translation_cache(created_at)");
            db.execSQL("INSERT INTO lexicon_fts(language,roman_key,script_text,english_meaning) SELECT language,roman_key,script_text,english_meaning FROM " + TABLE);
        }
        seed(db);
    }

    private void seed(SQLiteDatabase db) {
        String[][] rows = {
            {"en","hello","မင်္ဂလာပါ","မင်္ဂလာပါ"},
            {"en","hi","မင်္ဂလာပါ","မင်္ဂလာပါ"},
            {"en","good morning","မင်္ဂလာနံနက်ခင်းပါ","မင်္ဂလာနံနက်ခင်းပါ"},
            {"en","good evening","မင်္ဂလာညနေခင်းပါ","မင်္ဂလာညနေခင်းပါ"},
            {"en","good night","ကောင်းသောညပါ","ကောင်းသောညပါ"},
            {"en","thank you","ကျေးဇူးတင်ပါတယ်","ကျေးဇူးတင်ပါတယ်"},
            {"en","thanks","ကျေးဇူးပါ","ကျေးဇူးပါ"},
            {"en","sorry","တောင်းပန်ပါတယ်","တောင်းပန်ပါတယ်"},
            {"en","please","ကျေးဇူးပြု၍","ကျေးဇူးပြု၍"},
            {"en","yes","ဟုတ်ကဲ့","ဟုတ်ကဲ့"},
            {"en","no","မဟုတ်ဘူး","မဟုတ်ဘူး"},
            {"en","how are you","နေကောင်းလား","နေကောင်းလား"},
            {"en","i am fine","ကျွန်တော် နေကောင်းပါတယ်","ကျွန်တော် နေကောင်းပါတယ်"},
            {"en","what are you doing","ဘာလုပ်နေလဲ","ဘာလုပ်နေလဲ"},
            {"en","where are you","ဘယ်မှာလဲ","ဘယ်မှာလဲ"},
            {"en","i don't know","မသိဘူး","မသိဘူး"},
            {"en","i understand","နားလည်ပါတယ်","နားလည်ပါတယ်"},
            {"en","i love you","ချစ်တယ်","ချစ်တယ်"},
            {"en","wait","စောင့်ပါ","စောင့်ပါ"},
            {"en","wait for me","ငါ့ကိုစောင့်ပါ","ငါ့ကိုစောင့်ပါ"},
            {"en","let's go","သွားကြရအောင်","သွားကြရအောင်"},
            {"en","help me","ကျွန်တော့်ကို ကူညီပါ","ကျွန်တော့်ကို ကူညီပါ"},
            {"en","attack","တိုက်ခိုက်ပါ","တိုက်ခိုက်ပါ"},
            {"en","stop","ရပ်ပါ","ရပ်ပါ"},
            {"en","good","ကောင်းတယ်","ကောင်းတယ်"},
            {"en","bad","မကောင်းဘူး","မကောင်းဘူး"},
            {"en","love","ချစ်ခြင်း","ချစ်ခြင်း"},
            {"en","family","မိသားစု","မိသားစု"},
            {"en","friend","သူငယ်ချင်း","သူငယ်ချင်း"},
            {"en","water","ရေ","ရေ"},
            {"en","food","အစားအစာ","အစားအစာ"},
            {"en","today","ဒီနေ့","ဒီနေ့"},
            {"en","tomorrow","မနက်ဖြန်","မနက်ဖြန်"},
            {"en","yesterday","မနေ့က","မနေ့က"},
            {"en","buddha","ဗုဒ္ဓ","ဗုဒ္ဓ"},
            {"en","dhamma","ဓမ္မ","ဓမ္မ"},
            {"en","sangha","သံဃာ","သံဃာ"},
            {"en","gg","ကောင်းကောင်းကစားနိုင်ခဲ့တယ်","ကောင်းကောင်းကစားနိုင်ခဲ့တယ်"},
            {"en","wp","အရမ်းကောင်းတယ်","အရမ်းကောင်းတယ်"},
            {"en","report","တိုင်ကြားမယ်","တိုင်ကြားမယ်"},
            {"en","afk","ဂိမ်းထွက်သွားသူ","ဂိမ်းထွက်သွားသူ"},
            {"en","push","တာဝါဖြိုမယ်","တာဝါဖြိုမယ်"},
            {"en","def","ခုခံမယ်","ခုခံမယ်"},
            {"en","gather","လူစုမယ်","လူစုမယ်"},
            {"en","retreat","ဆုတ်ခွာမယ်","ဆုတ်ခွာမယ်"},
            {"en","lag","လိုင်းထစ်နေတယ်","လိုင်းထစ်နေတယ်"},
            {"en","ss","ရန်သူ မမြင်ရတော့ဘူး / အထူးစကေး","ရန်သူ မမြင်ရတော့ဘူး / အထူးစကေး"},
            {"en","farm","ပိုက်ဆံနဲ့ အတွေ့အကြုံစုမယ်","ပိုက်ဆံနဲ့ အတွေ့အကြုံစုမယ်"},
            {"en","gank","ဝိုင်းတိုက်မယ်","ဝိုင်းတိုက်မယ်"},
            {"en","lord","လော့ဒ်ယူမယ်","လော့ဒ်ယူမယ်"},
            {"en","turtle","လိပ်ယူမယ်","လိပ်ယူမယ်"},
            {"en","careful","သတိထား","သတိထား"},
            {"en","missing","လမ်းကြောင်းမှာ မရှိတော့ဘူး","လမ်းကြောင်းမှာ မရှိတော့ဘူး"},
            {"en","well played","အရမ်းကောင်းကောင်း ကစားနိုင်ခဲ့တယ်","အရမ်းကောင်းကောင်း ကစားနိုင်ခဲ့တယ်"},
            {"en","nice try","ကြိုးစားတာ ကောင်းပါတယ်","ကြိုးစားတာ ကောင်းပါတယ်"},
            {"my","mingalarpar","မင်္ဂလာပါ","Hello."},
            {"my","mingalaba","မင်္ဂလာပါ","Hello."},
            {"my","nay kaung lar","နေကောင်းလား","How are you?"},
            {"my","nay kaung la","နေကောင်းလား","How are you?"},
            {"my","ne kaung lar","နေကောင်းလား","How are you?"},
            {"my","nay kaung par tal","နေကောင်းပါတယ်","I'm fine."},
            {"my","kyay zu tin par tal","ကျေးဇူးတင်ပါတယ်","Thank you."},
            {"my","kyeizu tin par tal","ကျေးဇူးတင်ပါတယ်","Thank you."},
            {"my","bar lote nay tal","ဘာလုပ်နေလဲ","What are you doing?"},
            {"my","ma shi bu","မရှိဘူး","I don't have it."},
            {"my","ma lote bu","မလုပ်ဘူး","I won't do it."},
            {"my","thwa mal","သွားမယ်","I'll go."},
            {"my","chit tal","ချစ်တယ်","I love you."},
            {"my","ko ko","ကိုကို","Affectionate form of address."},
            {"my","ta ta","တာတာ","Bye-bye."},
            {"my","ya par tal","ရပါတယ်","It's okay / No problem."},
            {"my","ma ya bu","မရဘူး","It can't be done / I can't."},
            {"my","ma thi bu","မသိဘူး","I don't know."},
            {"my","thi tal","သိတယ်","I know."},
            {"my","a yan kaung tal","အရမ်းကောင်းတယ်","Very good."},
            {"my","kaung tal","ကောင်းတယ်","Good."},
            {"my","ma kaung bu","မကောင်းဘူး","Not good."},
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

    /** Cached full-sentence translations are stored locally for repeat offline use. */
    public String getCachedTranslation(String source, String from, String to) {
        try (Cursor c = getReadableDatabase().query("translation_cache",
                new String[]{"translated_text"}, "source_text=? AND source_lang=? AND target_lang=?",
                new String[]{source, from, to}, null, null, null, "1")) {
            return c.moveToFirst() ? c.getString(0) : null;
        }
    }

    public void putCachedTranslation(String source, String from, String to, String translated) {
        if (source == null || translated == null || source.length() > 2000 || translated.length() > 4000) return;
        ContentValues values = new ContentValues();
        values.put("source_text", source); values.put("source_lang", from);
        values.put("target_lang", to); values.put("translated_text", translated);
        values.put("created_at", System.currentTimeMillis());
        getWritableDatabase().insertWithOnConflict("translation_cache", null, values, SQLiteDatabase.CONFLICT_REPLACE);
    }

    /** Searches both Myanmar and Pali starter entries for backward compatibility. */
    public Entry findRoman(String text) {
        return findRoman(text, null);
    }

    /** Searches only the requested language code ("my" or "pi") when supplied. */
    public Entry findRoman(String text, String language) {
        String normalizedLanguage = normalizeLanguageCode(language);
        if (language != null && normalizedLanguage.isEmpty()) return null;
        String normalized = normalizeKey(text);
        if (normalized.isEmpty()) return null;
        Entry exact = queryOne("roman_key=?", new String[]{normalized}, normalizedLanguage.isEmpty() ? null : normalizedLanguage);
        if (exact != null) return exact;
        String compact = compactKey(normalized);
        return compact.isEmpty() ? null
                : queryOne("compact_key=?", new String[]{compact}, normalizedLanguage.isEmpty() ? null : normalizedLanguage);
    }

    private Entry findFts(String query, String language, String column) {
        String safe = query == null ? "" : query.trim().replace("\"", "");
        if (safe.isEmpty()) return null;
        String match = column + " : \"" + safe + "\"";
        try (Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT lexicon.language,lexicon.roman_key,lexicon.script_text,lexicon.english_meaning,lexicon.source,lexicon.license,lexicon.confidence FROM lexicon_fts "
                + "JOIN " + TABLE + " USING(language,roman_key,script_text) WHERE lexicon_fts MATCH ? AND lexicon.language=? LIMIT 1",
                new String[]{match, language})) {
            if (!cursor.moveToFirst()) return null;
            return new Entry(cursor.getString(0), cursor.getString(1), cursor.getString(2),
                    cursor.getString(3), cursor.getString(4), cursor.getString(5), cursor.getFloat(6));
        } catch (Exception ignored) {
            return null;
        }
    }

    /** Looks up a built-in English phrase and returns its Myanmar script translation. */
    public Entry findEnglish(String text) {
        String normalized = normalizeKey(text);
        if (normalized.isEmpty()) return null;
        Entry exact = queryOne("roman_key=?", new String[]{normalized}, "en");
        if (exact != null) return exact;
        String compact = compactKey(normalized);
        Entry compactMatch = compact.isEmpty() ? null
                : queryOne("compact_key=?", new String[]{compact}, "en");
        return compactMatch != null ? compactMatch : findFts(normalized, "en", "roman_key");
    }

    /** Looks up a Myanmar phrase and returns its built-in English meaning. */
    public Entry findMyanmarTranslation(String text) {
        String normalized = normalizeMyanmarLookupKey(text);
        if (normalized.isEmpty()) return null;
        return queryOne("script_text=?", new String[]{normalized}, "my");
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
        return ("my".equals(normalized) || "pi".equals(normalized) || "en".equals(normalized)) ? normalized : "";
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
