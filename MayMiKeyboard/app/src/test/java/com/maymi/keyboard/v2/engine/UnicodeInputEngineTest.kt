package com.maymi.keyboard.v2.engine

import com.maymi.keyboard.v2.model.KeyboardStyle
import org.junit.Assert.assertEquals
import org.junit.Test

class UnicodeInputEngineTest {
    @Test
    fun exposesUnicodeStyle() {
        assertEquals(KeyboardStyle.UNICODE, UnicodeInputEngine().style)
    }

    @Test
    fun insertsAndNormalizesMyanmarText() {
        val engine = UnicodeInputEngine()
        engine.insert("က")
        engine.insert("က့်")
        assertEquals("ကက့်", engine.composingText())
    }

    @Test
    fun movesDirectlyTypedEVowelBeforeBaseConsonant() {
        val engine = UnicodeInputEngine()
        engine.insert("က")
        assertEquals("ေက", engine.insert("ေ"))
    }

    @Test
    fun leavesEAfterMedialUntouchedUntilSyllableParserExists() {
        val input = "ကြေ"
        assertEquals(input, MyanmarUnicodeRules.normalizeCommonSignOrder(input))
    }

    @Test
    fun deleteRemovesLastCodePointAndResetClearsText() {
        val engine = UnicodeInputEngine()
        engine.insert("A😀")
        assertEquals("A", engine.deleteBackward())
        engine.reset()
        assertEquals("", engine.composingText())
    }
}
