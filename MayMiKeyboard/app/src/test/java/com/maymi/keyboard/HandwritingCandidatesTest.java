package com.maymi.keyboard;

import com.google.mlkit.vision.digitalink.recognition.RecognitionCandidate;
import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.*;

public class HandwritingCandidatesTest {
    private RecognitionCandidate candidate(String text) {
        return RecognitionCandidate.create(text);
    }

    @Test
    public void trimsAndRemovesDuplicateCandidates() {
        List<String> actual=HandwritingCandidates.normalize(
                Arrays.asList(candidate(" မင်္ဂလာ "),candidate("မင်္ဂလာ"),
                        candidate(""),candidate(" နေကောင်းလား ")),4);
        assertEquals(Arrays.asList("မင်္ဂလာ","နေကောင်းလား"),actual);
    }

    @Test
    public void keepsModelOrderAndRespectsLimit() {
        List<String> actual=HandwritingCandidates.normalize(
                Arrays.asList(candidate("က"),candidate("ခ"),candidate("ဂ")),2);
        assertEquals(Arrays.asList("က","ခ"),actual);
    }

    @Test
    public void handlesNullAndNonPositiveLimit() {
        assertEquals(Collections.emptyList(),HandwritingCandidates.normalize(null,4));
        assertEquals(Collections.emptyList(),HandwritingCandidates.normalize(
                Arrays.asList(candidate("က")),0));
    }
}
