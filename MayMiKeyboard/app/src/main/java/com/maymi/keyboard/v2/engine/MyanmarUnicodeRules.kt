package com.maymi.keyboard.v2.engine

/**
 * Small, deterministic Unicode helpers for Myanmar text.
 *
 * This is intentionally not a full syllable parser. Context involving stacked
 * consonants and medials requires a full orthographic parser and is not
 * rewritten by these conservative adjacent-code-point rules.
 */
object MyanmarUnicodeRules {
    private const val MYANMAR_START = 0x1000
    private const val MYANMAR_END = 0x109F
    private const val MYANMAR_EXT_A_START = 0xAA60
    private const val MYANMAR_EXT_A_END = 0xAA7F
    private const val MYANMAR_EXT_B_START = 0xA9E0
    private const val MYANMAR_EXT_B_END = 0xA9FF

    private const val BASE_CONSONANT_START = 0x1000
    private const val BASE_CONSONANT_END = 0x1021
    private const val E_VOWEL = 0x1031
    private const val ANUSVARA = 0x1036
    private const val DOT_BELOW = 0x1037
    private const val U_VOWEL = 0x102F
    private const val ASAT = 0x103A

    fun isMyanmarCodePoint(codePoint: Int): Boolean =
        codePoint in MYANMAR_START..MYANMAR_END ||
            codePoint in MYANMAR_EXT_A_START..MYANMAR_EXT_A_END ||
            codePoint in MYANMAR_EXT_B_START..MYANMAR_EXT_B_END

    fun isBaseConsonant(codePoint: Int): Boolean =
        codePoint in BASE_CONSONANT_START..BASE_CONSONANT_END

    /**
     * Applies only narrowly-scoped, adjacent input-order corrections:
     * - a directly typed E vowel after a base consonant is stored before it;
     * - U+103A/U+1037 and U+1036/U+102F pairs are placed in canonical order.
     *
     * Stacked consonants, medials, and wider syllable context are deliberately
     * left untouched until a complete parser is implemented and validated.
     */
    fun normalizeCommonSignOrder(input: String): String {
        if (input.length < 2) return input
        val points = input.codePoints().toArray()
        val output = StringBuilder(input.length)
        var index = 0
        while (index < points.size) {
            if (index + 1 < points.size) {
                val first = points[index]
                val second = points[index + 1]
                when {
                    isBaseConsonant(first) && second == E_VOWEL -> {
                        output.appendCodePoint(E_VOWEL)
                        output.appendCodePoint(first)
                        index += 2
                        continue
                    }
                    first == ASAT && second == DOT_BELOW -> {
                        output.appendCodePoint(DOT_BELOW)
                        output.appendCodePoint(ASAT)
                        index += 2
                        continue
                    }
                    first == ANUSVARA && second == U_VOWEL -> {
                        output.appendCodePoint(U_VOWEL)
                        output.appendCodePoint(ANUSVARA)
                        index += 2
                        continue
                    }
                }
            }
            output.appendCodePoint(points[index])
            index++
        }
        return output.toString()
    }
}
