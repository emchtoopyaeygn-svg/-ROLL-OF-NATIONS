package com.maymi.keyboard.v2.engine

import com.maymi.keyboard.v2.model.KeyboardStyle

/**
 * Initial Unicode-mode engine.
 * The keyboard's visual key map is kept outside this text-composition layer.
 */
class UnicodeInputEngine : MyanmarInputEngine {
    override val style: KeyboardStyle = KeyboardStyle.UNICODE
    private val buffer = CompositionBuffer()

    override fun insert(key: String): String {
        buffer.append(key)
        buffer.replace(MyanmarUnicodeRules.normalizeCommonSignOrder(buffer.text))
        return buffer.text
    }

    override fun deleteBackward(): String {
        buffer.deleteLastCodePoint()
        return buffer.text
    }

    override fun composingText(): String = buffer.text

    override fun reset() = buffer.clear()
}
