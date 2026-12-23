package com.maymi.keyboard;

import android.content.Context;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Background-loaded offline Myanglish dictionary with indexed, typo-tolerant prefix lookup. */
public final class MyanglishDictionary {
    private volatile Map<String,String> entries=Collections.emptyMap();
    private volatile NavigableMap<String,String> prefixIndex=new TreeMap<>();
    private volatile boolean loaded;
    private final ExecutorService loader=Executors.newSingleThreadExecutor(r->{
        Thread t=new Thread(r,"MayMi-Myanglish-Dictionary");
        t.setDaemon(true);
        return t;
    });

    public MyanglishDictionary(Context context){this(context,null);}

    public MyanglishDictionary(Context context,Runnable onLoaded){
        final Context app=context.getApplicationContext();
        loader.execute(()->{
            load(app);
            if(onLoaded!=null)onLoaded.run();
        });
    }

    private void load(Context context){
        Map<String,String> loadedEntries=new LinkedHashMap<>();
        try(BufferedReader reader=new BufferedReader(new InputStreamReader(
                context.getAssets().open("myanglish_dict.txt"),StandardCharsets.UTF_8))){
            String line;
            while((line=reader.readLine())!=null){
                int split=line.indexOf('=');
                if(split<=0||split==line.length()-1)continue;
                String key=normalize(line.substring(0,split));
                String value=line.substring(split+1).trim();
                if(!key.isEmpty()&&!value.isEmpty())loadedEntries.putIfAbsent(key,value);
            }
        }catch(Exception ignored){
            // Keep an empty dictionary; rule-based transliteration remains available.
        }
        TreeMap<String,String> index=new TreeMap<>();
        for(Map.Entry<String,String> item:loadedEntries.entrySet())
            index.put(compact(item.getKey()),item.getValue());
        entries=Collections.unmodifiableMap(loadedEntries);
        prefixIndex=index; // Published once after construction; never mutated afterwards.
        loaded=true;
        loader.shutdown();
    }

    public boolean isLoaded(){return loaded;}

    static String normalize(String value){
        if(value==null)return "";
        return value.toLowerCase(Locale.ROOT).trim().replaceAll("\\s+"," ");
    }

    private static String compact(String value){return normalize(value).replace(" ","");}

    public List<String> suggestions(String raw,int limit){
        List<String> result=new ArrayList<>();
        String query=compact(raw);
        if(query.isEmpty()||limit<1)return result;
        NavigableMap<String,String> index=prefixIndex;
        // Exact prefix matches are fetched from the ordered index, not by scanning the asset.
        for(Map.Entry<String,String> item:index.tailMap(query,true).entrySet()){
            if(!item.getKey().startsWith(query))break;
            addUnique(result,item.getValue());
            if(result.size()>=limit)return result;
        }
        // One-edit prefix tolerance for common mistypes (insert/delete/substitute).
        if(result.size()<limit&&query.length()>=3){
            for(Map.Entry<String,String> item:index.entrySet()){
                if(prefixDistanceAtMostOne(query,item.getKey())){
                    addUnique(result,item.getValue());
                    if(result.size()>=limit)break;
                }
            }
        }
        return result;
    }

    private static void addUnique(List<String> values,String value){
        if(value!=null&&!values.contains(value))values.add(value);
    }

    private static boolean prefixDistanceAtMostOne(String query,String alias){
        int q=query.length(),a=alias.length();
        if(a<q-1)return false;
        int compare=Math.min(a,q+1);
        String prefix=alias.substring(0,compare);
        return editDistanceAtMostOne(query,prefix);
    }

    private static boolean editDistanceAtMostOne(String a,String b){
        if(Math.abs(a.length()-b.length())>1)return false;
        int i=0,j=0,edits=0;
        while(i<a.length()&&j<b.length()){
            if(a.charAt(i)==b.charAt(j)){i++;j++;continue;}
            if(++edits>1)return false;
            if(a.length()>b.length())i++;
            else if(b.length()>a.length())j++;
            else{i++;j++;}
        }
        if(i<a.length()||j<b.length())edits++;
        return edits<=1;
    }

    /** True when the current input is only the beginning of a longer dictionary phrase. */
    public boolean hasLongerAliasPrefix(String raw){
        String query=compact(raw);
        if(query.isEmpty())return false;
        for(String alias:prefixIndex.tailMap(query,false).keySet()){
            if(alias.startsWith(query)&&alias.length()>query.length())return true;
            if(alias.compareTo(query)>0&&!alias.startsWith(query))break;
        }
        return false;
    }

    static String exactFromEntries(Map<String,String> source,String raw){
        String query=normalize(raw);
        String found=source.get(query);
        if(found!=null)return found;
        return source.get(compact(query));
    }

    /** Returns every romanized alias whose space-insensitive key starts with the typed prefix.
     * Asset insertion order is retained so canonical spellings stay ahead of variants.
     */
    public List<String> prefixAliases(String raw){
        List<String> result=new ArrayList<>();
        String query=compact(raw);
        if(query.isEmpty())return result;
        for(String alias:entries.keySet()){
            if(compact(alias).startsWith(query))result.add(alias);
        }
        return result;
    }

    /** Returns the best full romanized dictionary phrase for a typed prefix. */
    public String romanizedCompletion(String raw){
        String normalized=normalize(raw);
        if(normalized.isEmpty())return "";
        if(entries.containsKey(normalized))return normalized;
        String query=compact(normalized);
        String best=null;
        for(String alias:entries.keySet()){
            String candidate=compact(alias);
            if(candidate.startsWith(query)&&(best==null||candidate.length()<compact(best).length()))best=alias;
        }
        return best==null?normalized:best;
    }

    public String exact(String raw){
        String found=exactFromEntries(entries,raw);
        if(found!=null)return found;
        return prefixIndex.get(compact(raw));
    }

    public static List<String> transliterationCandidates(String raw){
        List<String> result=new ArrayList<>();
        String base=transliterate(raw);
        if(base==null||base.isEmpty())return result;
        result.add(base);
        String lower=compact(raw);
        if(lower.indexOf('b')>=0){
            String alternate=base.replace("ဗ","ဘ");
            if(!alternate.equals(base)&&!result.contains(alternate))result.add(alternate);
        }
        if(lower.indexOf('y')>=0){
            String alternate=base.replace("ယ","ရ");
            if(!alternate.equals(base)&&!result.contains(alternate))result.add(alternate);
        }
        return result;
    }

    /** Longest-token phonetic fallback; dictionary matches always take priority. */
    public static String transliterate(String raw){
        String normalized=normalize(raw);
        if(normalized.isEmpty())return "";
        StringBuilder phrase=new StringBuilder();
        String[] syllables=normalized.split(" ");
        for(String syllable:syllables){
            if(syllable.isEmpty())continue;
            if(phrase.length()>0)phrase.append("");
            String special=transliterateSyllable(syllable);
            phrase.append(special!=null?special:transliterateCompact(syllable));
        }
        return phrase.toString();
    }

    /** Small phonotactic rules for common Myanmar syllable spellings. */
    private static String transliterateSyllable(String syllable){
        if("oo".equals(syllable))return "ဦး";
        if("pyin".equals(syllable))return "ပြင်";
        if("lwin".equals(syllable))return "လွင်";
        return null;
    }

    private static String transliterateCompact(String raw){
        String input=compact(raw);
        String[] tokens={"hs","kh","ng","ny","ht","ph","th","sh","zh","ee","oo","ay","ae","aw","ar",
                "k","g","s","z","t","d","n","p","b","m","y","r","l","w","h","a","i","u","o","e","c","j","f","v"};
        String[] values={"ဆ","ခ","င","ည","ထ","ဖ","သ","ရှ","ဇ","ီ","ူ","ေ","ဲ","ော်","ာ",
                "က","ဂ","စ","ဇ","တ","ဒ","န","ပ","ဗ","မ","ယ","ရ","လ","ဝ","ဟ","အ","ိ","ု","ို","ေ","စ","ဇ","ဖ","ဝ"};
        StringBuilder out=new StringBuilder();
        for(int i=0;i<input.length();){
            boolean matched=false;
            for(int t=0;t<tokens.length;t++){
                String token=tokens[t];
                if(input.startsWith(token,i)){
                    out.append(values[t]);i+=token.length();matched=true;break;
                }
            }
            if(!matched){
                int cp=input.codePointAt(i);
                if(Character.isLetter(cp))return "";
                out.appendCodePoint(cp);i+=Character.charCount(cp);
            }
        }
        return out.toString();
    }
}
