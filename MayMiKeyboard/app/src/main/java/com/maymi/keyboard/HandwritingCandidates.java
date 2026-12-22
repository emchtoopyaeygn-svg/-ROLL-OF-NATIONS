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
            String normalized=stripOuterWhitespace(text);
            if(normalized.isEmpty() || result.contains(normalized))continue;
            result.add(normalized);
            if(result.size()>=limit)break;
        }
        return result;
    }

    private static String stripOuterWhitespace(String value) {
        int start=0;
        int end=value.length();
        while(start<end){
            int cp=value.codePointAt(start);
            if(!isWhitespace(cp))break;
            start+=Character.charCount(cp);
        }
        while(start<end){
            int cp=value.codePointBefore(end);
            if(!isWhitespace(cp))break;
            end-=Character.charCount(cp);
        }
        return value.substring(start,end);
    }

    private static boolean isWhitespace(int codePoint) {
        return Character.isWhitespace(codePoint) || Character.isSpaceChar(codePoint);
    }
}
