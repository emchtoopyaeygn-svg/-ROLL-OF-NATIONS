package com.maymi.keyboard.v2.engine

/**
 * Small, platform-independent composing buffer.
 *
 * This first layer intentionally performs Unicode code-point-safe editing.
 * Myanmar grapheme/stacking rules belong in the verified layout-specific
 * composition layer, not in guessed character-range heuristics.
 */
class CompositionBuffer(initialText: String = "") {
    private val value = StringBuilder(initialText)

    val text: String
        get() = value.toString()

    fun append(text: String) {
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
