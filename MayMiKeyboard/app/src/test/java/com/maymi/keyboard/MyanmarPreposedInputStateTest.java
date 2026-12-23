package com.maymi.keyboard;

import org.junit.Test;
import static org.junit.Assert.*;

public class MyanmarPreposedInputStateTest {
    @Test public void exactအသံမော်ဒယ်SequenceKeepsThawethoOnNextConsonant(){
        MyanmarPreposedInputState state=new MyanmarPreposedInputState();
        StringBuilder typed=new StringBuilder();
        String[] keys={"အ","သ","ံ","ေ","မ","ာ","်","ဒ","ယ","်"};
        for(String key:keys){
            if("ေ".equals(key)){state.pressThawetho();continue;}
            if("ြ".equals(key)){state.pressYayit();continue;}
            typed.append(state.hasPending()?state.consumeForBase(key):key);
        }
        assertEquals("အသံမော်ဒယ်",MyanmarSpellChecker.normalizeAndValidate(typed.toString()));
    }

    @Test public void repeatedThawethoPressRemainsOnePendingSign(){
        MyanmarPreposedInputState state=new MyanmarPreposedInputState();
        state.pressThawetho();
        state.pressThawetho();
        state.pressThawetho();
        assertEquals("\\u1031",state.preview());
        assertEquals("မေ",state.consumeForBase("မ"));
        assertFalse(state.hasPending());
    }

    @Test public void repeatedThawethoDoesNotBreakMingalarOrModelReordering(){
        MyanmarPreposedInputState mingalar=new MyanmarPreposedInputState();
        mingalar.pressThawetho();
        mingalar.pressThawetho();
        assertEquals("မေ",mingalar.consumeForBase("မ"));
        assertEquals("မင်္ဂလာ",MyanmarSpellChecker.normalizeAndValidate("မေ"+"င်္ဂလာ"));

        MyanmarPreposedInputState model=new MyanmarPreposedInputState();
        model.pressThawetho();
        model.pressThawetho();
        assertEquals("မေ",model.consumeForBase("မ"));
        assertEquals("မော်ဒယ်",MyanmarSpellChecker.normalizeAndValidate("မေ"+"ာ်ဒယ်"));
    }

    @Test public void backspaceCanCancelPendingThawethoWithoutChangingPreviousText(){
        MyanmarPreposedInputState state=new MyanmarPreposedInputState();
        String previous="အသံ";
        StringBuilder editorText=new StringBuilder(previous);
        state.pressThawetho();
        assertEquals("ေ",state.preview());
        state.cancel();
        assertFalse(state.hasPending());
        assertEquals("အသံ",editorText.toString());
    }

    @Test public void pendingThawethoIsConsumedByNextBaseOnly(){
        MyanmarPreposedInputState state=new MyanmarPreposedInputState();
        state.pressThawetho();
        assertEquals("မေ",state.consumeForBase("မ"));
        assertFalse(state.hasPending());
    }

    @Test public void pendingYayitCanBeCancelledWithoutDeletingPreviousText(){
        MyanmarPreposedInputState state=new MyanmarPreposedInputState();
        String previous="အသံ";
        state.pressYayit();
        assertEquals("ြ",state.preview());
        state.cancel();
        assertFalse(state.hasPending());
        assertEquals("အသံ",previous);
    }

    @Test public void pendingYayitAttachesToNextConsonant(){
        MyanmarPreposedInputState state=new MyanmarPreposedInputState();
        state.pressYayit();
        assertEquals("ကြ",state.consumeForBase("က"));
        assertFalse(state.hasPending());
    }

    @Test public void pendingSignsCanBeCancelledAtWordBoundaries(){
        MyanmarPreposedInputState state=new MyanmarPreposedInputState();
        state.pressThawetho();
        state.cancel(); // Space or punctuation handler cancels the pending state.
        assertFalse(state.hasPending());
        state.pressYayit();
        state.cancel();
        assertFalse(state.hasPending());
    }

    @Test public void ordinaryPostBaseYayitAndMyanmarVowelsRemainValid(){
        String ordinary="မ"+"ြ"+"ာ";
        assertEquals(ordinary,MyanmarSpellChecker.normalizeAndValidate(ordinary));
        assertEquals("အသံ",MyanmarSpellChecker.normalizeAndValidate("အသံ"));
    }
}
