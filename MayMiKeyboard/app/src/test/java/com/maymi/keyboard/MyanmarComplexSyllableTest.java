package com.maymi.keyboard;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class MyanmarComplexSyllableTest {
    private static String canonical(String visualOrder) {
        return MyanmarSpellChecker.normalizeAndValidate(visualOrder);
    }

    @Test public void reordersPyaungLeWhenThawethoIsTypedFirst() {
        assertEquals("ပြောင်းလဲ", canonical("ေပြာင်းလဲ"));
    }

    @Test public void reordersKyaungTharWhenThawethoIsTypedFirst() {
        assertEquals("ကျောင်းသား", canonical("ေကျာင်းသား"));
    }

    @Test public void reordersMyaungMyWhenThawethoIsTypedFirst() {
        assertEquals("မြောင်းမြ", canonical("ေမြောင်းမြ"));
    }

    @Test public void reordersChyaungWhenThawethoIsTypedFirst() {
        assertEquals("ချောင်း", canonical("ေချောင်း"));
    }

    @Test public void reordersThwayThitWhenThawethoIsTypedFirst() {
        assertEquals("သွေးသစ်", canonical("ေသွးသစ်"));
    }

    @Test public void reordersHlayKarrWhenThawethoIsTypedFirst() {
        assertEquals("လှေကား", canonical("ေလှကား"));
    }

    @Test public void thawethoAfterFinalBelongsToNextSyllable() {
        assertEquals("အသံမော်ဒယ်", canonical("အသံေမာ်ဒယ်"));
    }

    @Test public void supportsYayitThenThawethoBeforeTheBase() {
        assertEquals("ပြောင်း", canonical("ြေပာင်း"));
    }

    @Test public void supportsThawethoThenMedialsAndVowelsAfterBase() {
        assertEquals("ပြောင်း", canonical("ေပြာင်း"));
        assertEquals("ကျောင်း", canonical("ေကျာင်း"));
    }

    @Test public void doesNotMoveNextSyllablesThawethoBackwardAcrossFinals() {
        assertEquals("အသံမော်ဒယ်", canonical("အသံေမာ်ဒယ်"));
    }
}
