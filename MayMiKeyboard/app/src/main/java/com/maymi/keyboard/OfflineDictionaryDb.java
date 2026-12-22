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
 * Small, offline-first lexicon. It stores dictionary data only; no typed text,
 * clipboard content, handwriting, audio, or correction history is persisted.
 */
public final class OfflineDictionaryDb extends SQLiteOpenHelper {
    private static final String DB_NAME = "maymi_lexicon.db";
    private static final int DB_VERSION = 1;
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
        seed(db);
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Future upgrades must be additive/migrated. Never drop a user's lexicon.
    }

    private void seed(SQLiteDatabase db) {
        String[][] rows = {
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
            {"my","buddham saranam gacchami","ဗုဒ္ဓံ သရဏံ ဂစ္ဆာမိ","I go to the Buddha for refuge."},
            {"my","dhammam saranam gacchami","ဓမ္မံ သရဏံ ဂစ္ဆာမိ","I go to the Dhamma for refuge."},
            {"my","sangham saranam gacchami","သံဃံ သရဏံ ဂစ္ဆာမိ","I go to the Sangha for refuge."},
            {"my","namo tassa bhagavato arahato samma sambuddhassa","နမော တဿ ဘဂဝတော အရဟတော သမ္မာသမ္ဗုဒ္ဓဿ","Homage to the Blessed One, the Worthy One, the Perfectly Enlightened Buddha."}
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
                values.put("source", "MayMi curated starter lexicon");
                values.put("license", "CC0-1.0");
                values.put("confidence", 1.0);
                db.insertWithOnConflict(TABLE, null, values, SQLiteDatabase.CONFLICT_IGNORE);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public Entry findRoman(String text) {
        String normalized = normalizeKey(text);
        if (normalized.isEmpty()) return null;
        Entry exact = queryOne("roman_key=?", new String[]{normalized});
        if (exact != null) return exact;
        String compact = compactKey(normalized);
        return compact.isEmpty() ? null
                : queryOne("compact_key=?", new String[]{compact});
    }

    public Entry findMyanmar(String text) {
        if (text == null || text.trim().isEmpty()) return null;
        return queryOne("script_text=?", new String[]{text.trim()});
    }

    private Entry queryOne(String selection, String[] args) {
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor cursor = db.query(TABLE,
                new String[]{"language","roman_key","script_text","english_meaning",
                        "source","license","confidence"},
                selection + " AND language=?", append(args, "my"),
                null, null, "confidence DESC, id ASC", "1")) {
            if (!cursor.moveToFirst()) return null;
            return new Entry(cursor.getString(0), cursor.getString(1),
                    cursor.getString(2), cursor.getString(3), cursor.getString(4),
                    cursor.getString(5), cursor.getFloat(6));
        }
    }

    private String[] append(String[] values, String extra) {
        String[] result = new String[values.length + 1];
        System.arraycopy(values, 0, result, 0, values.length);
        result[values.length] = extra;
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
