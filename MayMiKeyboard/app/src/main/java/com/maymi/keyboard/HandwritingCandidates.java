package com.maymi.keyboard;

import java.util.ArrayList;
import java.util.List;

/** Removes blank and duplicate handwriting results while preserving model order. */
final class HandwritingCandidates {
    private HandwritingCandidates() {}

    static List<String> normalize(List<String> candidates,int limit) {
        List<String> result=new ArrayList<>();
        if(candidates==null || limit<=0)return result;
        for(String text:candidates){
            if(text==null)continue;
            String normalized=text.trim();
            if(normalized.isEmpty() || result.contains(normalized))continue;
            result.add(normalized);
            if(result.size()>=limit)break;
        }
        return result;
    }
}
