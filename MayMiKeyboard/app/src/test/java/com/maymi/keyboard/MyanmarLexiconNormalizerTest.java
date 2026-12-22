package com.maymi.keyboard;

import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class MyanmarLexiconNormalizerTest {
    @Test
    public void trimsAndRemovesTrailingSentencePunctuation() {
        List<String> result = MyanmarLexiconNormalizer.normalizeAndSort(
                Arrays.asList(" မင်္ဂလာပါ။ ", "နေကောင်းလား၊", "ကျေးဇူးတင်ပါတယ်!"));
        assertEquals(Arrays.asList("ကျေးဇူးတင်ပါတယ်", "မင်္ဂလာပါ", "နေကောင်းလား"), result);
    }

    @Test
    public void removesDuplicatesAndEmptyEntries() {
        List<String> result = MyanmarLexiconNormalizer.normalizeAndSort(
                Arrays.asList("မင်္ဂလာပါ", " မင်္ဂလာပါ။", "", "   ", null));
        assertEquals(Collections.singletonList("မင်္ဂလာပါ"), result);
    }

    @Test
    public void returnsAnEmptyListForMissingInput() {
        assertEquals(Collections.emptyList(), MyanmarLexiconNormalizer.normalizeAndSort(null));
        assertEquals(Collections.emptyList(), MyanmarLexiconNormalizer.normalizeAndSort(
                Collections.<String>emptyList()));
    }

    @Test
    public void preservesInternalWordSpacing() {
        List<String> result = MyanmarLexiconNormalizer.normalizeAndSort(
                Collections.singletonList("ဗုဒ္ဓံ  သရဏံ  ဂစ္ဆာမိ"));
        assertEquals(Collections.singletonList("ဗုဒ္ဓံ  သရဏံ  ဂစ္ဆာမိ"), result);
    }
}
