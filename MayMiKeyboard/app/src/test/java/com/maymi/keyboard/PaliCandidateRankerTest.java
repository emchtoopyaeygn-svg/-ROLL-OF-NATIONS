package com.maymi.keyboard;

import org.junit.Test;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class PaliCandidateRankerTest {
    private final List<String> lexicon = Arrays.asList(
            "ဂစ္ဆာမိ", "ဗုဒ္ဓံ", "သရဏံ");

    @Test
    public void countsKnownWordsAndIgnoresMyanmarSentencePunctuation() {
        assertEquals(2, PaliCandidateRanker.score(
                "ဗုဒ္ဓံ၊ သရဏံ။ မသိ", lexicon, true));
    }

    @Test
    public void countsMultipleKnownWordsInOneCandidate() {
        assertEquals(3, PaliCandidateRanker.score(
                "ဗုဒ္ဓံ သရဏံ ဂစ္ဆာမိ", lexicon, true));
    }

    @Test
    public void returnsZeroWhenLexiconIsUnavailableOrCandidateIsEmpty() {
        assertEquals(0, PaliCandidateRanker.score("ဗုဒ္ဓံ", lexicon, false));
        assertEquals(0, PaliCandidateRanker.score("ဗုဒ္ဓံ", null, true));
        assertEquals(0, PaliCandidateRanker.score("", lexicon, true));
        assertEquals(0, PaliCandidateRanker.score(null, lexicon, true));
    }

    @Test
    public void returnsZeroForWordsOutsideThePaliLexicon() {
        assertEquals(0, PaliCandidateRanker.score(
                "မင်္ဂလာပါ နေကောင်းလား", lexicon, true));
    }
}
