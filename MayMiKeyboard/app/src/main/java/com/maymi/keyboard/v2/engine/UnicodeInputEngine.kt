package com.maymi.keyboard.v2.engine

import com.maymi.keyboard.v2.model.KeyboardStyle

/**
 * Minimal Unicode-mode buffer implementation.
 * This is the foundation only; key mapping and Myanmar syllable composition
 * will be implemented after the Unicode layout specification is validated.
 */
class UnicodeInputEngine : MyanmarInputEngine {
    override val style: KeyboardStyle = KeyboardStyle.UNICODE
    private val buffer = CompositionBuffer()

    override fun insert(key: String): String {
        buffer.append(key)
        return buffer.text
    }

    override fun deleteBackward(): String {
        buffer.deleteLastCodePoint()
        return buffer.text
    }

    override fun composingText(): String = buffer.text

    override fun reset() = buffer.clear()
}
