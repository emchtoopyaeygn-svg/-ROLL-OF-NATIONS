package com.maymi.keyboard;

import java.util.Locale;
import java.util.Map;

/** Conservative, fully offline English typo correction using the bundled frequency lexicon. */
public final class EnglishAutoCorrector {
    private static final Map<String,String> COMMON_TYPOS = new java.util.HashMap<>();
    static {
        COMMON_TYPOS.put("teh","the");
        COMMON_TYPOS.put("adn","and");
        COMMON_TYPOS.put("thier","their");
        COMMON_TYPOS.put("recieve","receive");
        COMMON_TYPOS.put("becuase","because");
        COMMON_TYPOS.put("freind","friend");
        COMMON_TYPOS.put("seperate","separate");
        COMMON_TYPOS.put("definately","definitely");
        COMMON_TYPOS.put("occassion","occasion");
        COMMON_TYPOS.put("untill","until");
        COMMON_TYPOS.put("goverment","government");
        COMMON_TYPOS.put("begining","beginning");
        COMMON_TYPOS.put("tommorow","tomorrow");
        COMMON_TYPOS.put("wich","which");
        COMMON_TYPOS.put("woudl","would");
    }

    private EnglishAutoCorrector() {}

    public static String correct(String input, Map<String,Integer> frequencies) {
        if(input==null||frequencies==null||frequencies.isEmpty())return null;
        String raw=input.trim();
        if(raw.length()<3||!raw.matches("[A-Za-z]+"))return null;
        String lower=raw.toLowerCase(Locale.ROOT);
        if(frequencies.containsKey(lower))return null;
        String candidate=COMMON_TYPOS.get(lower);
        if(candidate==null){
            int bestFrequency=-1;
            int secondFrequency=-1;
            for(Map.Entry<String,Integer> entry:frequencies.entrySet()){
                String word=entry.getKey();
                if(word==null||Math.abs(word.length()-lower.length())>1)continue;
                if(editDistanceAtMostOne(lower,word)){
                    int frequency=entry.getValue()==null?0:entry.getValue();
                    if(frequency>bestFrequency){
                        secondFrequency=bestFrequency;
                        bestFrequency=frequency;
                        candidate=word;
                    }else if(frequency>secondFrequency){
                        secondFrequency=frequency;
                    }
                }
            }
            // Only auto-replace with a very common, clearly dominant dictionary word.
            if(bestFrequency<8500||bestFrequency<secondFrequency*1.35)return null;
        }
        if(candidate==null||candidate.equals(lower))return null;
        if(raw.equals(raw.toUpperCase(Locale.ROOT)))return candidate.toUpperCase(Locale.ROOT);
        if(Character.isUpperCase(raw.charAt(0)))
            return candidate.substring(0,1).toUpperCase(Locale.ROOT)+candidate.substring(1);
        return candidate;
    }

    private static boolean editDistanceAtMostOne(String a,String b){
        if(a.equals(b))return false;
        int n=a.length(),m=b.length();
        if(Math.abs(n-m)>1)return false;
        int i=0,j=0,edits=0;
        while(i<n&&j<m){
            if(a.charAt(i)==b.charAt(j)){i++;j++;continue;}
            if(++edits>1)return false;
            if(n==m){
                // Treat adjacent transposition as a single common typing error.
                if(i+1<n&&j+1<m&&a.charAt(i)==b.charAt(j+1)&&a.charAt(i+1)==b.charAt(j)){
                    i+=2;j+=2;
                }else{i++;j++;}
            }else if(n>m)i++;
            else j++;
        }
        if(i<n||j<m)edits++;
        return edits<=1;
    }
}
