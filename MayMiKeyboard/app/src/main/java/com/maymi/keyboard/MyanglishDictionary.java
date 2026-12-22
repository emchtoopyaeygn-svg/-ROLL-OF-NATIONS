package com.maymi.keyboard;

import android.content.Context;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Offline phonetic-to-Myanmar dictionary with forgiving spaced/unspaced aliases. */
public final class MyanglishDictionary {
    private final Map<String,String> entries=new LinkedHashMap<>();

    public MyanglishDictionary(Context context){
        try(BufferedReader reader=new BufferedReader(new InputStreamReader(
                context.getAssets().open("myanglish_dict.txt"), StandardCharsets.UTF_8))){
            String line;
            while((line=reader.readLine())!=null){
                int split=line.indexOf('=');
                if(split<=0||split==line.length()-1)continue;
                String key=normalize(line.substring(0,split));
                String value=line.substring(split+1).trim();
                if(!key.isEmpty()&&!value.isEmpty())entries.put(key,value);
            }
        }catch(Exception ignored){
            // The keyboard still offers the built-in phonetic fallback if an asset is missing.
        }
    }

    static String normalize(String value){
        if(value==null)return "";
        return value.toLowerCase(Locale.ROOT).trim().replaceAll("\\s+"," ");
    }

    public List<String> suggestions(String raw,int limit){
        List<String> result=new ArrayList<>();
        String query=normalize(raw);
        if(query.isEmpty()||limit<1)return result;
        String compact=query.replace(" ","");
        for(Map.Entry<String,String> item:entries.entrySet()){
            String alias=item.getKey();
            if(alias.startsWith(query)||alias.replace(" ","").startsWith(compact)){
                if(!result.contains(item.getValue()))result.add(item.getValue());
                if(result.size()>=limit)break;
            }
        }
        return result;
    }

    /** True when the current input is only the beginning of a longer dictionary phrase. */
    public boolean hasLongerAliasPrefix(String raw){
        String query=normalize(raw).replace(" ","");
        if(query.isEmpty())return false;
        for(String alias:entries.keySet()){
            String compact=alias.replace(" ","");
            if(compact.length()>query.length()&&compact.startsWith(query))return true;
        }
        return false;
    }

    public String exact(String raw){
        String query=normalize(raw);
        String found=entries.get(query);
        if(found!=null)return found;
        String compact=query.replace(" ","");
        for(Map.Entry<String,String> item:entries.entrySet())
            if(item.getKey().replace(" ","").equals(compact))return item.getValue();
        return null;
    }

    public static List<String> transliterationCandidates(String raw){
        List<String> result=new ArrayList<>();
        String base=transliterate(raw);
        if(base==null||base.isEmpty())return result;
        result.add(base);
        String lower=normalize(raw);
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

    /** Basic longest-token phonetic fallback; dictionary matches always take priority. */
    public static String transliterate(String raw){
        String input=normalize(raw).replace(" ","");
        if(input.isEmpty())return "";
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
                    out.append(values[t]);
                    i+=token.length();
                    matched=true;
                    break;
                }
            }
            if(!matched){
                int cp=input.codePointAt(i);
                if(Character.isLetter(cp))return "";
                out.appendCodePoint(cp);
                i+=Character.charCount(cp);
            }
        }
        return out.toString();
    }
}
