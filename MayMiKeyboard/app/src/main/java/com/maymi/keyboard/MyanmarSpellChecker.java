package com.maymi.keyboard;

import android.content.Context;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Offline Myanmar spelling corrections loaded from assets on a background thread. */
public final class MyanmarSpellChecker {
    private volatile Map<String,String> corrections=Collections.emptyMap();
    private volatile List<String> officialWords=Collections.emptyList();
    private volatile boolean loaded;
    private final ExecutorService loader=Executors.newSingleThreadExecutor(r->{
        Thread t=new Thread(r,"MayMi-Myanmar-Spellcheck");t.setDaemon(true);return t;
    });

    public MyanmarSpellChecker(Context context,Runnable onLoaded){
        Context app=context.getApplicationContext();
        loader.execute(()->{
            Map<String,String> map=new LinkedHashMap<>();
            try(BufferedReader reader=new BufferedReader(new InputStreamReader(
                    app.getAssets().open("myanmar_spellcheck.txt"),StandardCharsets.UTF_8))){
                String line;
                while((line=reader.readLine())!=null){
                    int split=line.indexOf('=');
                    if(split<=0||split==line.length()-1)continue;
                    String wrong=normalizeAndValidate(line.substring(0,split));
                    String right=normalizeAndValidate(line.substring(split+1));
                    if(!wrong.isEmpty()&&!right.isEmpty())map.put(wrong,right);
                }
            }catch(Exception ignored){}
            corrections=Collections.unmodifiableMap(map);
            List<String> words=new ArrayList<>();
            for(String value:map.values())if(!words.contains(value))words.add(value);
            officialWords=Collections.unmodifiableList(words);
            loaded=true;
            loader.shutdown();
            if(onLoaded!=null)onLoaded.run();
        });
    }

    public boolean isLoaded(){return loaded;}
    public String correct(String word){
        if(word==null)return null;
        String normalized=normalizeAndValidate(word);
        if(normalized.isEmpty())return null;
        String value=corrections.get(normalized);
        return normalized.equals(value)?null:value;
    }
    public List<String> getOfficialWords(){return officialWords;}
    public List<String> suggestions(String word,int limit){
        List<String> out=new ArrayList<>();
        String exact=correct(word);
        if(exact!=null)out.add(exact);
        if(word==null||limit<=out.size())return out;
        String query=normalizeWord(word);
        for(String official:officialWords){
            if(official.startsWith(query)&&!out.contains(official))out.add(official);
            if(out.size()>=limit)break;
        }
        return out;
    }
    public static String normalizeWord(String value){
        if(value==null)return "";
        return Normalizer.normalize(value.trim(),Normalizer.Form.NFC);
    }

    /** Canonical Myanmar mark order followed by NFC and malformed-sequence guards. */
    public static String normalizeAndValidate(String input){
        if(input==null)return "";
        String value=Normalizer.normalize(
                MyanmarUnicodeOrder.canonicalize(input),Normalizer.Form.NFC);
        if(value.isEmpty())return value;
        int previous=-1;
        for(int offset=0;offset<value.length();){
            int cp=value.codePointAt(offset);
            offset+=Character.charCount(cp);
            if((cp==0x1037||cp==0x1038)&&previous==cp)return "";
            // A virama may be temporarily unfinished while the user is typing.
            if(previous==0x1039 && !(cp>=0x1000&&cp<=0x102A))return "";
            previous=cp;
        }
        return value;
    }
}
