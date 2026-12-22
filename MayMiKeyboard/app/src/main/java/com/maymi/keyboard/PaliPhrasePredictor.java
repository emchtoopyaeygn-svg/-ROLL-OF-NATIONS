package com.maymi.keyboard;

import android.content.Context;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Phrase continuation and virama-tolerant Pali prefix lookup. */
public final class PaliPhrasePredictor {
    private final List<String[]> phrases=new ArrayList<>();
    private final Set<String> vocabulary=new LinkedHashSet<>();

    public PaliPhrasePredictor(Context context){
        try(BufferedReader reader=new BufferedReader(new InputStreamReader(
                context.getAssets().open("myanmar_words.txt"), StandardCharsets.UTF_8))){
            String line;
            while((line=reader.readLine())!=null){
                String normalized=clean(line);
                if(normalized.isEmpty())continue;
                String[] words=normalized.split(" ");
                if(words.length<2)continue;
                phrases.add(words);
                for(String word:words)vocabulary.add(word);
            }
        }catch(Exception ignored){
            // Optional phrase data must never prevent the keyboard from opening.
        }
        String[] starter={"ဗုဒ္ဓံ","ဓမ္မံ","သံဃံ","နမော","တဿ","ဘဂဝတော","အရဟတော","သမ္မာသမ္ဗုဒ္ဓဿ"};
        for(String word:starter)vocabulary.add(word);
    }

    public List<String> nextWords(CharSequence beforeCursor,int limit){
        List<String> result=new ArrayList<>();
        if(beforeCursor==null||limit<1)return result;
        String text=clean(beforeCursor.toString());
        if(text.isEmpty())return result;
        String[] context=text.split(" ");
        for(String[] phrase:phrases){
            int max=Math.min(context.length,phrase.length-1);
            for(int overlap=max;overlap>=1;overlap--){
                boolean match=true;
                for(int i=0;i<overlap;i++){
                    String actual=context[context.length-overlap+i];
                    if(!actual.equals(phrase[i])){match=false;break;}
                }
                if(match){
                    String next=phrase[overlap];
                    if(!result.contains(next))result.add(next);
                    break;
                }
            }
            if(result.size()>=limit)break;
        }
        return result;
    }

    public List<String> prefixSuggestions(String prefix,int limit){
        List<String> result=new ArrayList<>();
        String query=clean(prefix);
        if(query.isEmpty()||limit<1)return result;
        String unstacked=withoutVirama(query);
        for(String word:vocabulary){
            String candidate=clean(word);
            if(candidate.startsWith(query)||withoutVirama(candidate).startsWith(unstacked)){
                if(!candidate.equals(query)&&!result.contains(candidate))result.add(candidate);
                if(result.size()>=limit)break;
            }
        }
        return result;
    }

    private static String withoutVirama(String value){
        return value.replace("\u1039","");
    }
    private static String clean(String value){
        if(value==null)return "";
        String normalized=Normalizer.normalize(value,Normalizer.Form.NFC).trim();
        normalized=normalized.toLowerCase(Locale.ROOT)
                .replaceAll("[၊။,;:!?]+"," ")
                .replaceAll("\\s+"," ");
        return normalized;
    }
}
