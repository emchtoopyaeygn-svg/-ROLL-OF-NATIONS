package com.maymi.keyboard;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;

/**
 * Conservative offline phrase/segment engine.
 * Unknown segments are rejected rather than silently guessed.
 * This is a foundation, not a general-purpose transliterator or translator.
 */
public final class MyanglishEngine {
    private static final Map<String, Entry> ROMAN_TO_ENTRY = new LinkedHashMap<>();
    private static final Map<String, String> MYANMAR_TO_ROMAN = new LinkedHashMap<>();
    private static final Map<String, Entry> COMPACT_TO_ENTRY = new LinkedHashMap<>();
    private static final Set<String> AMBIGUOUS_COMPACT = new HashSet<>();
    private static int MAX_PHRASE_WORDS = 1;
    private static int MAX_COMPACT_LENGTH = 1;
    // Bound dynamic-programming work for pasted unspaced input.
    private static final int MAX_COMPACT_INPUT_LENGTH = 512;
    // Bound total incoming text before sentence splitting and phrase matching.
    private static final int MAX_INPUT_LENGTH = 4096;

    static {
        add(new String[]{"mingalarpar", "mingalaba", "mingalar ba", "min ga lar par"}, "မင်္ဂလာပါ", "Hello.");
        add(new String[]{"nay kaung lar", "nay kaung la", "ne kaung lar", "nay kaung larr"}, "နေကောင်းလား", "How are you?");
        add(new String[]{"nay kaung par tal", "nay kaung par de", "ne kaung par tal"}, "နေကောင်းပါတယ်", "I'm fine.");
        add(new String[]{"kyay zu tin par tal", "kyay zu tin de", "kyeizu tin par tal", "kyay zuu tin par tal"}, "ကျေးဇူးတင်ပါတယ်", "Thank you.");
        add(new String[]{"bar lote nay tal", "bar lote nay de", "ba lote nay tal"}, "ဘာလုပ်နေလဲ", "What are you doing?");
        add(new String[]{"ma shi bu", "ma shi phu", "ma shi boo"}, "မရှိဘူး", "I don't have it.");
        add(new String[]{"ma lote bu", "ma lote phu"}, "မလုပ်ဘူး", "I won't do it.");
        add(new String[]{"thwa mal", "thwar mal", "thwa meh"}, "သွားမယ်", "I'll go.");
        add(new String[]{"chit tal", "kyit tal", "chit de"}, "ချစ်တယ်", "I love you.");
        add(new String[]{"ko ko"}, "ကိုကို", "An affectionate form of address.");
        add(new String[]{"ma ma"}, "မမ", "An affectionate form of address.");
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
        add(new String[]{"ma thwa nae", "ma thwar nae"}, "မသွားနဲ့", "Don't go.");
        add(new String[]{"a yan kaung tal"}, "အရမ်းကောင်းတယ်", "Very good.");
        add(new String[]{"kaung tal", "kaung de"}, "ကောင်းတယ်", "Good.");
        add(new String[]{"ma kaung bu"}, "မကောင်းဘူး", "Not good.");
        add(new String[]{"a khu", "ah ku"}, "အခု", "Now.");
        add(new String[]{"ma net", "ma nay"}, "မနက်", "Morning.");
        add(new String[]{"nya", "nyar"}, "ည", "Night.");
        add(new String[]{"bar loh lal"}, "ဘာလို့လဲ", "Why?");
        add(new String[]{"bar a twet lal"}, "ဘာအတွက်လဲ", "What for?");
        add(new String[]{"thwa pyi", "thwar pyi"}, "သွားပြီ", "I'm leaving / gone.");
        add(new String[]{"pya tal", "pyaw tal"}, "ပြောတယ်", "Say / speak.");
        add(new String[]{"ma pyaw nae", "ma pyaw nae naw"}, "မပြောနဲ့", "Don't say it.");

        // Common Pali formulae. Transliteration variants are explicit, not guessed.
        add(new String[]{"buddham saranam gacchami", "buddham saranam gachchami",
                        "buddhaṃ saraṇaṃ gacchāmi"},
                "ဗုဒ္ဓံ သရဏံ ဂစ္ဆာမိ", "I go to the Buddha for refuge.");
        add(new String[]{"dhammam saranam gacchami", "dhammam saranam gachchami",
                        "dhammaṃ saraṇaṃ gacchāmi"},
                "ဓမ္မံ သရဏံ ဂစ္ဆာမိ", "I go to the Dhamma for refuge.");
        add(new String[]{"sangham saranam gacchami", "sangham saranam gachchami",
                        "saṅghaṃ saraṇaṃ gacchāmi"},
                "သံဃံ သရဏံ ဂစ္ဆာမိ", "I go to the Sangha for refuge.");
        add(new String[]{"namo tassa bhagavato arahato samma sambuddhassa",
                        "namo tassa bhagavato arahato sammāsambuddhassa"},
                "နမော တဿ ဘဂဝတော အရဟတော သမ္မာသမ္ဗုဒ္ဓဿ",
                "Homage to the Blessed One, the Worthy One, the Perfectly Enlightened Buddha.");
    }

    private MyanglishEngine() {}

    private static void add(String[] forms, String myanmar, String english) {
        Entry entry = new Entry(myanmar, english);
        for (String form : forms) {
            String key = normalize(form);
            ROMAN_TO_ENTRY.put(key, entry);
            String compact = key.replace(" ", "");
            if (!compact.isEmpty() && !AMBIGUOUS_COMPACT.contains(compact)) {
                if (compact.length() > MAX_COMPACT_LENGTH) MAX_COMPACT_LENGTH = compact.length();
                Entry previous = COMPACT_TO_ENTRY.get(compact);
                if (previous == null || (previous.myanmar.equals(entry.myanmar)
                        && previous.english.equals(entry.english))) {
                    COMPACT_TO_ENTRY.put(compact, entry);
                } else {
                    COMPACT_TO_ENTRY.remove(compact);
                    AMBIGUOUS_COMPACT.add(compact);
                }
            }
            int count = key.isEmpty() ? 0 : key.split(" ").length;
            if (count > MAX_PHRASE_WORDS) MAX_PHRASE_WORDS = count;
        }
        if (myanmar != null && !myanmar.isEmpty()) {
            if (!MYANMAR_TO_ROMAN.containsKey(myanmar)) {
                MYANMAR_TO_ROMAN.put(myanmar, forms[0]);
            }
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
        if (original == null || original.trim().isEmpty()
                || original.length() > MAX_INPUT_LENGTH) return Result.unsupported(original);
        String[] sentences = original.trim().split("(?:\\R+|(?<=[.!?။])\\s*)");
        List<String> myanmarParts = new ArrayList<>();
        List<String> englishParts = new ArrayList<>();
        for (String sentence : sentences) {
            String normalized = normalize(sentence);
            if (normalized.isEmpty()) continue;
            Entry exact = ROMAN_TO_ENTRY.get(normalized);
            if (exact == null && normalized.indexOf(' ') < 0
                    && !AMBIGUOUS_COMPACT.contains(normalized)) {
                exact = COMPACT_TO_ENTRY.get(normalized);
            }
            if (exact != null) {
                myanmarParts.add(exact.myanmar);
                englishParts.add(exact.english);
                continue;
            }
            if (normalized.indexOf(' ') < 0) {
                if (normalized.length() > MAX_COMPACT_INPUT_LENGTH)
                    return Result.unsupported(original);
                List<Entry> compactParts = segmentCompact(normalized);
                if (compactParts == null) return Result.unsupported(original);
                for (Entry part : compactParts) {
                    myanmarParts.add(part.myanmar);
                    englishParts.add(part.english);
                }
                continue;
            }
            String[] words = normalized.split(" ");
            int index = 0;
            while (index < words.length) {
                Entry match = null;
                int matchedWords = 0;
                int max = Math.min(MAX_PHRASE_WORDS, words.length - index);
                for (int length = max; length >= 1; length--) {
                    String candidate = join(words, index, length);
                    Entry found = ROMAN_TO_ENTRY.get(candidate);
                    if (found != null) {
                        match = found;
                        matchedWords = length;
                        break;
                    }
                }
                if (match == null) return Result.unsupported(original);
                myanmarParts.add(match.myanmar);
                englishParts.add(match.english);
                index += matchedWords;
            }
        }
        if (myanmarParts.isEmpty()) return Result.unsupported(original);
        return new Result(original, joinList(myanmarParts, " "), joinList(englishParts, " "), null, true);
    }

    /**
     * Finds a complete segmentation of a concatenated input. Greedy longest-match
     * can reject valid text when its first choice blocks a later phrase, so use
     * bounded dynamic programming. Ambiguous complete readings are rejected.
     */
    private static List<Entry> segmentCompact(String value) {
        @SuppressWarnings("unchecked")
        List<List<Entry>>[] paths = new List[value.length() + 1];
        for (int i = 0; i <= value.length(); i++) paths[i] = new ArrayList<>();
        paths[value.length()].add(new ArrayList<Entry>());

        for (int index = value.length() - 1; index >= 0; index--) {
            int max = Math.min(MAX_COMPACT_LENGTH, value.length() - index);
            for (int length = 1; length <= max; length++) {
                Entry found = COMPACT_TO_ENTRY.get(value.substring(index, index + length));
                if (found == null || paths[index + length].isEmpty()) continue;
                for (List<Entry> suffix : paths[index + length]) {
                    List<Entry> candidate = new ArrayList<>();
                    candidate.add(found);
                    candidate.addAll(suffix);
                    String signature = segmentationSignature(candidate);
                    boolean duplicate = false;
                    for (List<Entry> existing : paths[index]) {
                        if (segmentationSignature(existing).equals(signature)) {
                            duplicate = true;
                            break;
                        }
                    }
                    if (!duplicate) paths[index].add(candidate);
                    if (paths[index].size() > 1) break;
                }
                if (paths[index].size() > 1) break;
            }
        }
        return paths[0].size() == 1 && !paths[0].get(0).isEmpty()
                ? paths[0].get(0) : null;
    }

    private static String segmentationSignature(List<Entry> entries) {
        StringBuilder signature = new StringBuilder();
        for (Entry entry : entries) {
            signature.append(entry.myanmar).append('\u0001')
                    .append(entry.english).append('\u0002');
        }
        return signature.toString();
    }

    private static String join(String[] words, int start, int count) {
        StringBuilder out = new StringBuilder();
        for (int i = start; i < start + count; i++) {
            if (out.length() > 0) out.append(' ');
            out.append(words[i]);
        }
        return out.toString();
    }

    private static String joinList(List<String> values, String separator) {
        StringBuilder out = new StringBuilder();
        for (String value : values) {
            if (out.length() > 0) out.append(separator);
            out.append(value);
        }
        return out.toString();
    }

    public static Result renderMyanmarReply(String original) {
        String key = original == null ? "" : original.trim();
        String roman = MYANMAR_TO_ROMAN.get(key);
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

        static Result fromDictionary(String original, String myanmar,
                                     String englishMeaning, String myanglish) {
            return new Result(original, myanmar, englishMeaning, myanglish, true);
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
