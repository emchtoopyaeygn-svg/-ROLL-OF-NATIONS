package com.maymi.keyboard;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Conservative, offline starter phrasebook for the explicit Myanglish helper.
 * This is deliberately not advertised as a general transliteration engine:
 * unknown or ambiguous text is returned as unsupported rather than guessed.
 */
public final class MyanglishEngine {
    private static final Map<String, Entry> ROMAN_TO_ENTRY = new LinkedHashMap<>();
    private static final Map<String, String> MYANMAR_TO_ROMAN = new LinkedHashMap<>();

    static {
        add(new String[]{"mingalarpar", "mingalaba", "mingalar ba"}, "မင်္ဂလာပါ", "Hello.");
        add(new String[]{"nay kaung lar", "nay kaung la"}, "နေကောင်းလား", "How are you?");
        add(new String[]{"nay kaung par tal", "nay kaung par de"}, "နေကောင်းပါတယ်", "I'm fine.");
        add(new String[]{"kyay zu tin par tal", "kyay zu tin de"}, "ကျေးဇူးတင်ပါတယ်", "Thank you.");
        add(new String[]{"bar lote nay tal", "bar lote nay de"}, "ဘာလုပ်နေလဲ", "What are you doing?");
        add(new String[]{"ma shi bu", "ma shi phu"}, "မရှိဘူး", "I don't have it.");
        add(new String[]{"ma lote bu"}, "မလုပ်ဘူး", "I won't do it.");
        add(new String[]{"thwa mal", "thwar mal"}, "သွားမယ်", "I'll go.");
        add(new String[]{"chit tal", "kyit tal"}, "ချစ်တယ်", "I love you.");
        add(new String[]{"ko ko"}, "ကိုကို", "An affectionate way to address an older brother or a close male.");
        add(new String[]{"ma ma"}, "မမ", "An affectionate way to address an older sister or a close female.");
        add(new String[]{"ta ta"}, "တာတာ", "Bye-bye.");
    }

    private MyanglishEngine() {}

    private static void add(String[] romanForms, String myanmar, String english) {
        Entry entry = new Entry(myanmar, english);
        for (String form : romanForms) {
            ROMAN_TO_ENTRY.put(normalize(form), entry);
        }
        MYANMAR_TO_ROMAN.put(myanmar, romanForms[0]);
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ");
    }

    public static Result interpretIncoming(String original) {
        String key = normalize(original);
        Entry entry = ROMAN_TO_ENTRY.get(key);
        if (entry == null) return Result.unsupported(original);
        return new Result(original, entry.myanmar, entry.english, null, true);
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
