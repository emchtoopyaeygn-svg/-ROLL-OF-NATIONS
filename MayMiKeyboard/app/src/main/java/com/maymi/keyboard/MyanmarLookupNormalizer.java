package com.maymi.keyboard;

import java.text.Normalizer;

/** Shared canonical lookup-key normalization for Myanmar-script dictionary features. */
public final class MyanmarLookupNormalizer {
    private MyanmarLookupNormalizer() {}

    public static String normalize(String value) {
        if (value == null) return "";
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFC).trim();
        return normalized.replaceAll("[\\s\\u104A\\u104B.,;:!?]+$", "").trim();
    }
}
