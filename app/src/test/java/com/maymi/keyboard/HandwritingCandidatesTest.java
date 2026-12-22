package com.maymi.keyboard;

import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.*;

public class HandwritingCandidatesTest {
    @Test
    public void trimsAndRemovesDuplicateCandidates() {
        List<String> actual=HandwritingCandidates.normalize(
                Arrays.asList(" မင်္ဂလာ ","မင်္ဂလာ","",null," နေကောင်းလား "),4);
        assertEquals(Arrays.asList("မင်္ဂလာ","နေကောင်းလား"),actual);
    }

    @Test
    public void keepsModelOrderAndRespectsLimit() {
        List<String> actual=HandwritingCandidates.normalize(
                Arrays.asList("က","ခ","ဂ"),2);
        assertEquals(Arrays.asList("က","ခ"),actual);
    }

    @Test
    public void handlesNullAndNonPositiveLimit() {
        assertEquals(Collections.emptyList(),HandwritingCandidates.normalize(null,4));
        assertEquals(Collections.emptyList(),HandwritingCandidates.normalize(
                Arrays.asList("က"),0));
    }
}
