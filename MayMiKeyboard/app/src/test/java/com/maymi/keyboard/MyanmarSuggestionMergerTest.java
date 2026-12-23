package com.maymi.keyboard;

import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class MyanmarSuggestionMergerTest {
    @Test
    public void prefersDictionaryResultsAndRemovesDuplicates() {
        List<String> result = MyanmarSuggestionMerger.merge("က",
                Arrays.asList("ကား", "ကောင်း", "ကား"),
                Arrays.asList("ကောင်း", "ကလေး"), 3);
        assertEquals(Arrays.asList("ကား", "ကောင်း", "ကလေး"), result);
    }

    @Test
    public void excludesExactPrefixFromDictionaryButKeepsFallbackText() {
        List<String> result = MyanmarSuggestionMerger.merge("က",
                Arrays.asList("က", "ကား"), Collections.singletonList("က"), 3);
        assertEquals(Arrays.asList("ကား", "က"), result);
    }

    @Test
    public void deduplicatesCandidatesAfterMyanmarLookupNormalization() {
        List<String> result = MyanmarSuggestionMerger.merge("က",
                Arrays.asList("ကား။", "ကား", "ကောင်း"),
                Arrays.asList("ကောင်း၊", "ကလေး"), 4);
        assertEquals(Arrays.asList("ကား။", "ကောင်း", "ကလေး"), result);
    }

    @Test
    public void excludesDictionaryPrefixAfterNormalization() {
        List<String> result = MyanmarSuggestionMerger.merge("က၊",
                Arrays.asList("က", "ကား"), Collections.singletonList("ကလေး"), 3);
        assertEquals(Arrays.asList("ကား", "ကလေး"), result);
    }

    @Test
    public void respectsCandidateLimit() {
        List<String> result = MyanmarSuggestionMerger.merge("က",
                Arrays.asList("ကား", "ကောင်း", "ကလေး"),
                Collections.singletonList("က"), 2);
        assertEquals(Arrays.asList("ကား", "ကောင်း"), result);
    }

    @Test
    public void excludesPaliTermsFromNormalMyanmarSuggestions() {
        List<String> result = MyanmarSuggestionMerger.merge("အ",
                Arrays.asList("အာရမ္မဏပစ္စယော", "အဓိပတိပစ္စယော", "အဆင်ပြေလား"),
                Arrays.asList("အခုပဲ", "အရမ်းကောင်းတယ်"),
                Arrays.asList("အာရမ္မဏပစ္စယော", "အဓိပတိပစ္စယော"), 3);
        assertEquals(Arrays.asList("အဆင်ပြေလား", "အခုပဲ", "အရမ်းကောင်းတယ်"), result);
    }

    @Test
    public void handlesMissingListsAndInvalidLimit() {
        assertEquals(Collections.emptyList(),
                MyanmarSuggestionMerger.merge("က", null, null, 3));
        assertEquals(Collections.emptyList(),
                MyanmarSuggestionMerger.merge("က", Arrays.asList("ကား"), null, 0));
    }

    @Test
    public void ignoresNullAndEmptyCandidates() {
        List<String> result = MyanmarSuggestionMerger.merge("က",
                Arrays.asList(null, "", "ကား"), Arrays.asList(null, "", "ကောင်း"), 3);
        assertEquals(Arrays.asList("ကား", "ကောင်း"), result);
    }
}
