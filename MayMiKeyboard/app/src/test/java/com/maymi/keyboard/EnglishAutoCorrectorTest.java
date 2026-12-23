package com.maymi.keyboard;

import org.junit.Test;
import java.util.HashMap;
import java.util.Map;
import static org.junit.Assert.*;

public class EnglishAutoCorrectorTest {
    private Map<String,Integer> words(){
        Map<String,Integer> values=new HashMap<>();
        values.put("the",9999);values.put("and",9998);values.put("their",9000);
        values.put("receive",8800);values.put("hello",9700);values.put("world",9600);
        values.put("cat",9500);values.put("car",9400);
        return values;
    }

    @Test public void correctsCommonTransposition(){
        assertEquals("the",EnglishAutoCorrector.correct("teh",words()));
    }

    @Test public void correctsCommonMisspellings(){
        assertEquals("receive",EnglishAutoCorrector.correct("recieve",words()));
        assertEquals("friend",EnglishAutoCorrector.correct("freind",words()));
    }

    @Test public void preservesInitialCapitalization(){
        assertEquals("The",EnglishAutoCorrector.correct("Teh",words()));
    }

    @Test public void preservesAllCaps(){
        assertEquals("THE",EnglishAutoCorrector.correct("TEH",words()));
    }

    @Test public void leavesCorrectWordsAndShortTokensAlone(){
        assertNull(EnglishAutoCorrector.correct("hello",words()));
        assertNull(EnglishAutoCorrector.correct("ok",words()));
    }

    @Test public void ignoresNonEnglishAndUncertainCorrections(){
        assertNull(EnglishAutoCorrector.correct("မင်္ဂလာပါ",words()));
        assertNull(EnglishAutoCorrector.correct("qzxv",words()));
    }
}
