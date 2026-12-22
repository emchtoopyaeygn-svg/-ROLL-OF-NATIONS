package com.maymi.keyboard;

import com.google.mlkit.vision.digitalink.recognition.RecognitionCandidate;
import java.util.ArrayList;
import java.util.List;

/** Removes blank and duplicate handwriting results while preserving model order. */
final class HandwritingCandidates {
    private HandwritingCandidates() {}

    static List<String> normalize(List<RecognitionCandidate> candidates,int limit) {
        List<String> result=new ArrayList<>();
        if(candidates==null || limit<=0)return result;
        for(RecognitionCandidate candidate:candidates){
            if(candidate==null)continue;
            String text=candidate.getText();
            if(text==null)continue;
            String normalized=text.trim();
            if(normalized.isEmpty() || result.contains(normalized))continue;
            result.add(normalized);
            if(result.size()>=limit)break;
        }
        return result;
    }
}
