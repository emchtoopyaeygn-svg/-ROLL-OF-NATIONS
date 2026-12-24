package com.maymi.keyboard;

import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class OtpCodeParser {
    private static final Pattern CODE = Pattern.compile("(?<!\\d)(\\d{4,6})(?!\\d)");
    private static final Pattern CONTEXT = Pattern.compile(
            "(otp|sms\\s+code|verification\\s+code|security\\s+code|login\\s+code|confirmation\\s+code|one[- ]time|passcode|2fa|verify|\\bpin\\b|ကုဒ်|ကုတ်|လျှို့ဝှက်နံပါတ်)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern PHONE = Pattern.compile("(?<!\\d)(?:\\+?959|09)[0-9\\s-]{6,12}(?!\\d)");
    private static final Pattern CURRENCY = Pattern.compile(
            "(?i)(?:ks|mmk|ကျပ်)\\s*\\d{1,}(?:[,.]\\d+)?|\\d{1,}(?:[,.]\\d+)?\\s*(?:ks|mmk|ကျပ်)");
    private static final Pattern DATE = Pattern.compile(
            "\\b(?:19|20)\\d{2}[-/.]\\d{1,2}[-/.]\\d{1,2}\\b|\\b\\d{1,2}[-/.]\\d{1,2}[-/.](?:19|20)\\d{2}\\b");

    private OtpCodeParser() {}

    static boolean isRecentClipboardCode(String value, long copiedAt, long now) {
        if (value == null || copiedAt <= 0L) return false;
        long age = now - copiedAt;
        return age >= 0L && age < 45_000L && value.trim().matches("\\d{4,6}");
    }

    static String extract(String title, String body) {
        String text = ((title == null ? "" : title) + " " + (body == null ? "" : body)).trim();
        if (text.isEmpty() || !CONTEXT.matcher(text).find()) return null;

        ArrayList<int[]> blocked = new ArrayList<>();
        addBlockedRanges(PHONE.matcher(text), blocked);
        addBlockedRanges(CURRENCY.matcher(text), blocked);
        addBlockedRanges(DATE.matcher(text), blocked);

        Matcher matcher = CODE.matcher(text);
        while (matcher.find()) {
            boolean isBlocked = false;
            for (int[] range : blocked) {
                if (matcher.start() < range[1] && matcher.end() > range[0]) {
                    isBlocked = true;
                    break;
                }
            }
            if (!isBlocked) return matcher.group(1);
        }
        return null;
    }

    private static void addBlockedRanges(Matcher m, ArrayList<int[]> blocked) {
        while (m.find()) {
            blocked.add(new int[]{m.start(), m.end()});
        }
    }
}
