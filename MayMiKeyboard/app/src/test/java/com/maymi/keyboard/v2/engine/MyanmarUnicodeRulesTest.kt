package com.maymi.keyboard.v2.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MyanmarUnicodeRulesTest {
    @Test
    fun recognizesMyanmarBasicAndExtendedBlocks() {
        assertTrue(MyanmarUnicodeRules.isMyanmarCodePoint(0x1000))
        assertTrue(MyanmarUnicodeRules.isMyanmarCodePoint(0xAA60))
        assertTrue(MyanmarUnicodeRules.isMyanmarCodePoint(0xA9E0))
        assertFalse(MyanmarUnicodeRules.isMyanmarCodePoint('A'.code))
    }

    @Test
    fun reordersAsatAndDotBelowWithoutChangingOtherText() {
        assertEquals("က့္", MyanmarUnicodeRules.normalizeCommonSignOrder("က့်"))
    }

    @Test
    fun reordersAnusvaraAndUVowelWithoutChangingOtherText() {
        assertEquals("ကုံ", MyanmarUnicodeRules.normalizeCommonSignOrder("ကံု"))
    }

    @Test
    fun leavesUnrelatedSequencesUntouched() {
        val input = "မင်္ဂလာပါ😀"
        assertEquals(input, MyanmarUnicodeRules.normalizeCommonSignOrder(input))
    }
}
