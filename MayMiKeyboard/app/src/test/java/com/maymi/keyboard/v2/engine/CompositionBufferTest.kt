package com.maymi.keyboard.v2.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompositionBufferTest {
    @Test
    fun appendsAndClearsText() {
        val buffer = CompositionBuffer()
        buffer.append("မင်္ဂလာ")
        assertEquals("မင်္ဂလာ", buffer.text)
        buffer.clear()
        assertEquals("", buffer.text)
    }

    @Test
    fun deletesOneUnicodeCodePointWithoutBreakingSurrogatePair() {
        val buffer = CompositionBuffer("A😀")
        assertTrue(buffer.deleteLastCodePoint())
        assertEquals("A", buffer.text)
    }

    @Test
    fun deletingEmptyBufferIsSafe() {
        val buffer = CompositionBuffer()
        assertFalse(buffer.deleteLastCodePoint())
        assertEquals("", buffer.text)
    }
}
