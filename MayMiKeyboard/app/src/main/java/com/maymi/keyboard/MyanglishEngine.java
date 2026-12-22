package com.maymi.keyboard;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Offline, conservative Myanglish phrase engine.
 *
 * This version supports reviewed phrase variants and multi-line / punctuated
 * sequences of known phrases. It deliberately does not pretend to be a
 * general-purpose phonetic transliterator or semantic translator.
 */
public final class MyanglishEngine {
    private static final Map<String, Entry> ROMAN_TO_ENTRY = new LinkedHashMap<>();
    private static final Map<String, String> MYANMAR_TO_ROMAN = new LinkedHashMap<>();

    static {
        add(new String[]{"mingalarpar", "mingalaba", "mingalar ba"}, "မင်္ဂလာပါ", "Hello.");
        add(new String[]{"nay kaung lar", "nay kaung la", "ne kaung lar", "nay kaung larr"}, "နေကောင်းလား", "How are you?");
        add(new String[]{"nay kaung par tal", "nay kaung par de", "ne kaung par tal"}, "နေကောင်းပါတယ်", "I'm fine.");
        add(new String[]{"kyay zu tin par tal", "kyay zu tin de", "kyeizu tin par tal", "kyay zuu tin par tal"}, "ကျေးဇူးတင်ပါတယ်", "Thank you.");
        add(new String[]{"bar lote nay tal", "bar lote nay de", "ba lote nay tal"}, "ဘာလုပ်နေလဲ", "What are you doing?");
        add(new String[]{"ma shi bu", "ma shi phu", "ma shi boo"}, "မရှိဘူး", "I don't have it.");
        add(new String[]{"ma lote bu", "ma lote phu"}, "မလုပ်ဘူး", "I won't do it.");
        add(new String[]{"thwa mal", "thwar mal", "thwa meh"}, "သွားမယ်", "I'll go.");
        add(new String[]{"chit tal", "kyit tal", "chit de"}, "ချစ်တယ်", "I love you.");
        add(new String[]{"ko ko"}, "ကိုကို", "An affectionate way to address an older brother or a close male.");
        add(new String[]{"ma ma"}, "မမ", "An affectionate way to address an older sister or a close female.");
        add(new String[]{"ta ta", "tata"}, "တာတာ", "Bye-bye.");
        add(new String[]{"thank you", "than kyu"}, "ကျေးဇူးတင်ပါတယ်", "Thank you.");
        add(new String[]{"sorry", "so ri"}, "ဆောရီး", "Sorry.");
        add(new String[]{"ok par tal", "okay par tal", "oke par tal"}, "အိုကေပါတယ်", "Okay.");
        add(new String[]{"ya par tal", "ya par de"}, "ရပါတယ်", "It's okay / No problem.");
        add(new String[]{"ma ya bu", "ma ya phu"}, "မရဘူး", "It can't be done / I can't.");
        add(new String[]{"ya tal", "ya de"}, "ရတယ်", "It is possible / I can.");
        add(new String[]{"ma thi bu", "ma thi phu"}, "မသိဘူး", "I don't know.");
        add(new String[]{"thi tal", "thi de"}, "သိတယ်", "I know.");
        add(new String[]{"ba pyit nay tal", "bar pyit nay tal"}, "ဘာဖြစ်နေလဲ", "What's happening?");
        add(new String[]{"a ku bar lote nay tal"}, "အခုဘာလုပ်နေလဲ", "What are you doing now?");
        add(new String[]{"ဘယ်သွားမလဲ"}, "ဘယ်သွားမလဲ", "Where are you going?");
        add(new String[]{"ဘယ်မှာလဲ"}, "ဘယ်မှာလဲ", "Where is it?");
        add(new String[]{"ma thwa nae", "ma thwar nae"}, "မသွားနဲ့", "Don't go.");
        add(new String[]{"a yan kaung tal", "အရမ်းကောင်းတယ်"}, "အရမ်းကောင်းတယ်", "Very good.");
        add(new String[]{"kaung tal", "kaung de"}, "ကောင်းတယ်", "Good.");
        add(new String[]{"ma kaung bu"}, "မကောင်းဘူး", "Not good.");
        add(new String[]{"a khu", "ah ku"}, "အခု", "Now.");
        add(new String[]{"ma net", "ma nay"}, "မနက်", "Morning.");
        add(new String[]{"nya", "nyar"}, "ည", "Night.");
        add(new String[]{"min ga lar par"}, "မင်္ဂလာပါ", "Hello.");
        add(new String[]{"bar loh lal"}, "ဘာလို့လဲ", "Why?");
        add(new String[]{"bar a twet lal"}, "ဘာအတွက်လဲ", "What for?");
        add(new String[]{"thwa pyi", "thwar pyi"}, "သွားပြီ", "I'm leaving / gone.");
        add(new String[]{"pya tal", "pyaw tal"}, "ပြောတယ်", "Say / speak.");
        add(new String[]{"ma pyaw nae", "ma pyaw nae naw"}, "မပြောနဲ့", "Don't say it.");
        add(new String[]{"kaung ka tal"}, "ကောင်းကာတယ်", "Unverified phrase; needs native-speaker review.");
        add(new String[]{"buddham saranam gacchami", "buddham saranam gachchami"}, "ဗုဒ္ဓံ သရဏံ ဂစ္ဆာမိ", "I go to the Buddha for refuge.");
        add(new String[]{"dhammam saranam gacchami", "dhammam saranam gachchami"}, "ဓမ္မံ သရဏံ ဂစ္ဆာမိ", "I go to the Dhamma for refuge.");
        add(new String[]{"sangham saranam gacchami", "sangham saranam gachchami"}, "သံဃံ သရဏံ ဂစ္ဆာမိ", "I go to the Sangha for refuge.");
        add(new String[]{"namo tassa bhagavato arahato samma sambuddhassa"}, "နမော တဿ ဘဂဝတော အရဟတော သမ္မာသမ္ဗုဒ္ဓဿ", "Homage to the Blessed One, the Worthy One, the Perfectly Enlightened Buddha.");
    }

    private MyanglishEngine() {}

    private static void add(String[] romanForms, String myanmar, String english) {
        Entry entry = new Entry(myanmar, english);
        for (String form : romanForms) {
            ROMAN_TO_ENTRY.put(normalize(form), entry);
        }
        if (myanmar != null && !myanmar.isEmpty()) {
            MYANMAR_TO_ROMAN.putIfAbsent(myanmar, romanForms[0]);
        }
    }

    private static String normalize(String value) {
        if (value == null) return "";
        return value.trim().toLowerCase(Locale.ROOT)
                .replaceAll("[,;:!?။၊]+", " ")
                .replaceAll("[.]+", " ")
                .replaceAll("\\s+", " ");
    }

    public static Result interpretIncoming(String original) {
        String key = normalize(original);
        Entry entry = ROMAN_TO_ENTRY.get(key);
        if (entry != null) {
            return new Result(original, entry.myanmar, entry.english, null, true);
        }

        // Multi-line / multi-sentence mode: only combine segments that are
        // individually present in the reviewed offline phrase table.
        String[] segments = key.split("\\s*(?:\\n|[။.!?]+)\\s*");
        if (segments.length > 1) {
            StringBuilder myanmar = new StringBuilder();
            StringBuilder english = new StringBuilder();
            for (String segment : segments) {
                String part = normalize(segment);
                if (part.isEmpty()) continue;
                Entry partEntry = ROMAN_TO_ENTRY.get(part);
                if (partEntry == null) return Result.unsupported(original);
                if (myanmar.length() > 0) myanmar.append(" ");
                if (english.length() > 0) english.append(" ");
                myanmar.append(partEntry.myanmar);
                english.append(partEntry.english);
            }
            if (myanmar.length() > 0) {
                return new Result(original, myanmar.toString(), english.toString(), null, true);
            }
        }
        return Result.unsupported(original);
    }

    public static Result renderMyanmarReply(String original) {
        String roman = MYANMAR_TO_ROMAN.get(original == null ? "" : original.trim());
        if (roman == null) return Result.unsupported(original);
        return new Result(original, original, null, roman, true);
    }

    public static final class Result {
        public final String original;
        public final String myanmar;
        public final String englishMeaning;
        public final String myanglish;
        public final boolean supported;

        private Result(String original, String myanmar, String englishMeaning,
                       String myanglish, boolean supported) {
            this.original = original == null ? "" : original;
            this.myanmar = myanmar;
            this.englishMeaning = englishMeaning;
            this.myanglish = myanglish;
            this.supported = supported;
        }

        private static Result unsupported(String original) {
            return new Result(original, null, null, null, false);
        }
    }

    private static final class Entry {
        final String myanmar;
        final String english;
        Entry(String myanmar, String english) {
            this.myanmar = myanmar;
            this.english = english;
        }
    }
}
