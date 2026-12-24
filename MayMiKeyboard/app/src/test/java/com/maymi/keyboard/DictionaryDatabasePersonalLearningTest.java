package com.maymi.keyboard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class DictionaryDatabasePersonalLearningTest {
    private DictionaryDatabaseHelper database;

    @Before public void resetDatabase() throws Exception {
        Context context=RuntimeEnvironment.getApplication();
        context.deleteDatabase("maymi_assets.db");
        Field instance=DictionaryDatabaseHelper.class.getDeclaredField("instance");
        instance.setAccessible(true);
        instance.set(null,null);
        database=DictionaryDatabaseHelper.getInstance(context);
        database.getWritableDatabase();
    }

    @Test public void learnsMyanmarAndEnglishIntoSeparateCategoriesAndRanksThem() {
        assertTrue(database.learnWordOrPhrase("မေမီကီးဘုတ်",false));
        assertTrue(database.learnWordOrPhrase("MayMi Keyboard",true));

        SQLiteDatabase db=database.getReadableDatabase();
        try(Cursor c=db.rawQuery("SELECT category,frequency FROM dictionary WHERE word=?",
                new String[]{"မေမီကီးဘုတ်"})) {
            assertTrue(c.moveToFirst());
            assertEquals("USER_MY",c.getString(0));
            assertEquals(155,c.getInt(1));
        }
        try(Cursor c=db.rawQuery("SELECT category,frequency FROM dictionary WHERE word=?",
                new String[]{"maymi keyboard"})) {
            assertTrue(c.moveToFirst());
            assertEquals("USER_EN",c.getString(0));
            assertEquals(155,c.getInt(1));
        }

        List<String> myanmar=database.myanmarDictionaryPrefix("မေ",3);
        List<String> english=database.englishPrefix("may",3);
        assertTrue(myanmar.contains("မေမီကီးဘုတ်"));
        assertTrue(english.contains("maymi keyboard"));
    }

    @Test public void doesNotCreatePersonalCopyOfExistingBaseDictionaryWord() {
        ContentValues values=new ContentValues();
        values.put("category","ENGLISH");
        values.put("word","keyboard");
        values.put("frequency",12000);
        database.getWritableDatabase().insertOrThrow("dictionary",null,values);

        assertFalse(database.learnWordOrPhrase("keyboard",true));
        try(Cursor c=database.getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM dictionary WHERE word='keyboard' AND category='USER_EN'",null)) {
            assertTrue(c.moveToFirst());
            assertEquals(0,c.getInt(0));
        }
    }

    @Test public void personalDictionaryStoresLongSentencesAndMoreThanThirtyTwoEntries() {
        String longEnglish="this is a very long personal dictionary sentence that contains far more than thirty two characters";
        String longMyanmar="မင်္ဂလာပါ ".repeat(10);
        assertTrue(database.addPersonalEntry(longEnglish,true));
        assertTrue(database.addPersonalEntry(longMyanmar,false));
        for(int i=0;i<100;i++)assertTrue(database.addPersonalEntry("entry"+letters(i),true));
        String normalizedMyanmar=DictionaryDatabaseHelper.normalizePersonalEntry(longMyanmar,false);
        assertTrue(database.getPersonalEntries(true).contains(longEnglish));
        assertTrue(database.getPersonalEntries(false).contains(normalizedMyanmar));
        for(int i=0;i<100;i++){
            String myanmarEntry="စကားစု"+new String(Character.toChars(0x1000+i));
            assertTrue(database.addPersonalEntry(myanmarEntry,false));
        }
        assertEquals(101,database.getPersonalEntries(true).size());
        assertEquals(101,database.getPersonalEntries(false).size());
    }

    private static String letters(int value) {
        StringBuilder result=new StringBuilder();
        do {
            result.insert(0,(char)('a'+value%26));
            value=value/26-1;
        } while(value>=0);
        return result.toString();
    }

    @Test public void personalEntryCanBeListedAndRemovedWithoutTouchingBaseEntries() {
        database.addPersonalEntry("custom word",true);
        ContentValues base=new ContentValues();
        base.put("category","ENGLISH");
        base.put("word","custom word");
        base.put("frequency",900);
        database.getWritableDatabase().insertOrThrow("dictionary",null,base);

        assertTrue(database.getPersonalEntries(true).contains("custom word"));
        assertEquals(1,database.deletePersonalEntry("custom word"));
        try(Cursor c=database.getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM dictionary WHERE word='custom word' AND category='ENGLISH'",null)) {
            assertTrue(c.moveToFirst());
            assertEquals(1,c.getInt(0));
        }
    }
}
