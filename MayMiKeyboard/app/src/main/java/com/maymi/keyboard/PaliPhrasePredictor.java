package com.maymi.keyboard;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Small in-memory fallback; the full phrase corpus is queried from indexed SQLite. */
public final class PaliPhrasePredictor {
    private final List<String[]> phrases = new ArrayList<>();
    private final Set<String> vocabulary = new LinkedHashSet<>();

    public PaliPhrasePredictor(android.content.Context ignored) {
        phrases.add(new String[]{"ဗုဒ္ဓံ","သရဏံ","ဂစ္ဆာမိ"});
        phrases.add(new String[]{"ဓမ္မံ","သရဏံ","ဂစ္ဆာမိ"});
        phrases.add(new String[]{"သံဃံ","သရဏံ","ဂစ္ဆာမိ"});
        String[] starter={"ဗုဒ္ဓံ","ဓမ္မံ","သံဃံ","နမော","တဿ","ဘဂဝတော","အရဟတော","သမ္မာသမ္ဗုဒ္ဓဿ"};
        for(String word:starter)vocabulary.add(word);
    }

    public List<String> nextWords(CharSequence beforeCursor,int limit) {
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
                    if(!context[context.length-overlap+i].equals(phrase[i])){match=false;break;}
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

    public List<String> prefixSuggestions(String prefix,int limit) {
        List<String> result=new ArrayList<>();
        String query=clean(prefix);
        if(query.isEmpty()||limit<1)return result;
        String unstacked=withoutVirama(query);
        for(String word:vocabulary){
            String candidate=clean(word);
            if((candidate.startsWith(query)||withoutVirama(candidate).startsWith(unstacked))
                    &&!candidate.equals(query)&&!result.contains(candidate)){
                result.add(candidate);
                if(result.size()>=limit)break;
            }
        }
        return result;
    }

    private static String withoutVirama(String value){return value.replace("\u1039","");}
    private static String clean(String value){
        if(value==null)return "";
        return Normalizer.normalize(value,Normalizer.Form.NFC).trim().toLowerCase(Locale.ROOT)
                .replaceAll("[၊။,;:!?]+"," ").replaceAll("\\s+"," ");
    }
}
