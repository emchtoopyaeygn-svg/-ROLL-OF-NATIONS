package com.maymi.keyboard;

import org.junit.Test;
import static org.junit.Assert.*;

public class MyanglishEngineTest {
    @Test
    public void recognizesCommonMyanmarPhrase() {
        MyanglishEngine.Result result = MyanglishEngine.interpretIncoming("nay kaung lar");
        assertTrue(result.supported);
        assertEquals("နေကောင်းလား", result.myanmar);
        assertEquals("How are you?", result.englishMeaning);
        assertEquals("nay kaung lar", result.original);
    }

    @Test
    public void recognizesUnspacedKnownPhrase() {
        MyanglishEngine.Result result = MyanglishEngine.interpretIncoming("naykaunglar");
        assertTrue(result.supported);
        assertEquals("နေကောင်းလား", result.myanmar);
    }

    @Test
    public void recognizesUnspacedPaliFormula() {
        MyanglishEngine.Result result = MyanglishEngine.interpretIncoming("buddhamsaranamgacchami");
        assertTrue(result.supported);
        assertEquals("ဗုဒ္ဓံ သရဏံ ဂစ္ဆာမိ", result.myanmar);
    }

    @Test
    public void segmentsAdjacentUnspacedKnownPhrases() {
        MyanglishEngine.Result result = MyanglishEngine.interpretIncoming("naykaunglarmingalarpar");
        assertTrue(result.supported);
        assertEquals("နေကောင်းလား မင်္ဂလာပါ", result.myanmar);
    }

    @Test
    public void rejectsUnknownSuffixInUnspacedInput() {
        MyanglishEngine.Result result = MyanglishEngine.interpretIncoming("naykaunglarxyz");
        assertFalse(result.supported);
    }

    @Test
    public void recognizesAlternativeSpelling() {
        MyanglishEngine.Result result = MyanglishEngine.interpretIncoming("ne kaung lar");
        assertTrue(result.supported);
        assertEquals("နေကောင်းလား", result.myanmar);
    }

    @Test
    public void segmentsAdjacentKnownPhrases() {
        MyanglishEngine.Result result = MyanglishEngine.interpretIncoming("nay kaung lar mingalarpar");
        assertTrue(result.supported);
        assertEquals("နေကောင်းလား မင်္ဂလာပါ", result.myanmar);
    }

    @Test
    public void recognizesPaliRefugeFormula() {
        MyanglishEngine.Result result = MyanglishEngine.interpretIncoming("buddham saranam gacchami");
        assertTrue(result.supported);
        assertEquals("ဗုဒ္ဓံ သရဏံ ဂစ္ဆာမိ", result.myanmar);
        assertEquals("I go to the Buddha for refuge.", result.englishMeaning);
    }

    @Test
    public void rejectsUnknownTextInsteadOfGuessing() {
        MyanglishEngine.Result result = MyanglishEngine.interpretIncoming("unknown words not in dictionary");
        assertFalse(result.supported);
        assertNull(result.myanmar);
        assertNull(result.englishMeaning);
    }

    @Test
    public void rendersKnownMyanmarReplyAsMyanglish() {
        MyanglishEngine.Result result = MyanglishEngine.renderMyanmarReply("နေကောင်းလား");
        assertTrue(result.supported);
        assertEquals("nay kaung lar", result.myanglish);
    }

    @Test
    public void recognizesMultiplePhrasesSeparatedBySentencePunctuation() {
        MyanglishEngine.Result result = MyanglishEngine.interpretIncoming("nay kaung lar. mingalarpar!");
        assertTrue(result.supported);
        assertEquals("နေကောင်းလား မင်္ဂလာပါ", result.myanmar);
    }

    @Test
    public void recognizesPhrasesSeparatedByNewLines() {
        MyanglishEngine.Result result = MyanglishEngine.interpretIncoming("nay kaung lar\nmingalarpar");
        assertTrue(result.supported);
        assertEquals("နေကောင်းလား မင်္ဂလာပါ", result.myanmar);
        assertEquals("How are you? Hello.", result.englishMeaning);
    }

    @Test
    public void recognizesCommaSeparatedPhrases() {
        MyanglishEngine.Result result = MyanglishEngine.interpretIncoming("nay kaung lar, mingalarpar");
        assertTrue(result.supported);
        assertEquals("နေကောင်းလား မင်္ဂလာပါ", result.myanmar);
    }

    @Test
    public void preservesOriginalInputForReview() {
        String input = "  NAY KAUNG LAR!! ";
        MyanglishEngine.Result result = MyanglishEngine.interpretIncoming(input);
        assertTrue(result.supported);
        assertEquals(input, result.original);
        assertEquals("နေကောင်းလား", result.myanmar);
    }

    @Test
    public void rejectsEmptyAndWhitespaceOnlyInput() {
        assertFalse(MyanglishEngine.interpretIncoming("").supported);
        assertFalse(MyanglishEngine.interpretIncoming("   ").supported);
        assertFalse(MyanglishEngine.interpretIncoming(null).supported);
    }

    @Test
    public void rejectsUnknownMyanmarReply() {
        MyanglishEngine.Result result = MyanglishEngine.renderMyanmarReply("မသိသေးတဲ့စာသား");
        assertFalse(result.supported);
        assertNull(result.myanglish);
    }

    @Test
    public void recognizesPhrasesSeparatedByWindowsStyleNewLines() {
        MyanglishEngine.Result result = MyanglishEngine.interpretIncoming("nay kaung lar\r\nmingalarpar");
        assertTrue(result.supported);
        assertEquals("နေကောင်းလား မင်္ဂလာပါ", result.myanmar);
    }

    @Test
    public void recognizesAdjacentPhrasesWithoutSpaceAfterPunctuation() {
        MyanglishEngine.Result result = MyanglishEngine.interpretIncoming("nay kaung lar,mingalarpar!");
        assertTrue(result.supported);
        assertEquals("နေကောင်းလား မင်္ဂလာပါ", result.myanmar);
        assertEquals("How are you? Hello.", result.englishMeaning);
    }

    @Test
    public void rejectsWholeInputWhenLaterSentenceIsUnknown() {
        MyanglishEngine.Result result = MyanglishEngine.interpretIncoming("nay kaung lar\nunknown phrase");
        assertFalse(result.supported);
        assertNull(result.myanmar);
        assertNull(result.englishMeaning);
    }
    @Test
    public void recognizesPhrasesSeparatedByUnicodeLineBreaks() {
        MyanglishEngine.Result lineSeparator = MyanglishEngine.interpretIncoming("nay kaung lar\u2028mingalarpar");
        assertTrue(lineSeparator.supported);
        assertEquals("နေကောင်းလား မင်္ဂလာပါ", lineSeparator.myanmar);

        MyanglishEngine.Result paragraphSeparator = MyanglishEngine.interpretIncoming("nay kaung lar\u2029mingalarpar");
        assertTrue(paragraphSeparator.supported);
        assertEquals("နေကောင်းလား မင်္ဂလာပါ", paragraphSeparator.myanmar);
    }

    @Test
    public void recognizesPhrasesAcrossMixedConsecutiveLineBreaks() {
        String input = "nay kaung lar\r\n\u0085\u2028mingalarpar";
        MyanglishEngine.Result result = MyanglishEngine.interpretIncoming(input);
        assertTrue(result.supported);
        assertEquals("နေကောင်းလား မင်္ဂလာပါ", result.myanmar);
        assertEquals("How are you? Hello.", result.englishMeaning);
    }

    @Test
    public void recognizesSentencesAdjacentToExclamationAndQuestionMarks() {
        MyanglishEngine.Result result = MyanglishEngine.interpretIncoming("nay kaung lar!mingalarpar?");

        assertTrue(result.supported);
        assertEquals("နေကောင်းလား မင်္ဂလာပါ", result.myanmar);
        assertEquals("How are you? Hello.", result.englishMeaning);
    }

    @Test
    public void rejectsExcessivelyLongUnspacedInputWithoutAttemptingSegmentation() {
        StringBuilder input = new StringBuilder();
        for (int i = 0; i < 513; i++) input.append('x');
        MyanglishEngine.Result result = MyanglishEngine.interpretIncoming(input.toString());
        assertFalse(result.supported);
        assertNull(result.myanmar);
        assertNull(result.englishMeaning);
    }

    @Test
    public void stillSegmentsUnspacedInputAtTheSupportedLengthBoundary() {
        MyanglishEngine.Result result = MyanglishEngine.interpretIncoming("naykaunglarmingalarpar");
        assertTrue(result.supported);
        assertEquals("နေကောင်းလား မင်္ဂလာပါ", result.myanmar);
    }

    @Test
    public void rejectsExcessivelyLongSpacedInputBeforePhraseMatching() {
        StringBuilder input = new StringBuilder();
        for (int i = 0; i < 4097; i++) input.append("a ");
        MyanglishEngine.Result result = MyanglishEngine.interpretIncoming(input.toString());
        assertFalse(result.supported);
        assertNull(result.myanmar);
        assertNull(result.englishMeaning);
    }

    @Test
    public void acceptsInputAtTheTotalLengthBoundary() {
        MyanglishEngine.Result result = MyanglishEngine.interpretIncoming("nay kaung lar");
        assertTrue(result.supported);
        assertEquals("နေကောင်းလား", result.myanmar);
    }

    @Test
    public void recognizesPaliRefugeWithRomanDiacritics() {
        MyanglishEngine.Result result =
                MyanglishEngine.interpretIncoming("buddhaṃ saraṇaṃ gacchāmi");
        assertTrue(result.supported);
        assertEquals("ဗုဒ္ဓံ သရဏံ ဂစ္ဆာမိ", result.myanmar);
    }

    @Test
    public void recognizesDhammaRefugeWithRomanDiacritics() {
        MyanglishEngine.Result result =
                MyanglishEngine.interpretIncoming("dhammaṃ saraṇaṃ gacchāmi");
        assertTrue(result.supported);
        assertEquals("ဓမ္မံ သရဏံ ဂစ္ဆာမိ", result.myanmar);
    }

    @Test
    public void recognizesSanghaRefugeWithRomanDiacritics() {
        MyanglishEngine.Result result =
                MyanglishEngine.interpretIncoming("saṅghaṃ saraṇaṃ gacchāmi");
        assertTrue(result.supported);
        assertEquals("သံဃံ သရဏံ ဂစ္ဆာမိ", result.myanmar);
    }

    @Test
    public void recognizesNamoFormulaWithRomanDiacritics() {
        MyanglishEngine.Result result = MyanglishEngine.interpretIncoming(
                "namo tassa bhagavato arahato sammāsambuddhassa");
        assertTrue(result.supported);
        assertEquals("နမော တဿ ဘဂဝတော အရဟတော သမ္မာသမ္ဗုဒ္ဓဿ", result.myanmar);
    }

}
