package com.maymi.keyboard.v2.engine

/**
 * Small, platform-independent composing buffer.
 *
 * Editing is code-point-safe. Myanmar grapheme-aware deletion is a separate
 * concern and will be added in the IME composition layer.
 */
class CompositionBuffer(initialText: String = "") {
    private val value = StringBuilder(initialText)

    val text: String
        get() = value.toString()

    fun append(text: String) {
        value.append(text)
    }

    fun replace(text: String) {
        value.setLength(0)
        value.append(text)
    }

    fun clear() {
        value.setLength(0)
    }

    fun deleteLastCodePoint(): Boolean {
        if (value.isEmpty()) return false
        val start = Character.offsetByCodePoints(value, value.length, -1)
        value.delete(start, value.length)
        return true
    }
}
