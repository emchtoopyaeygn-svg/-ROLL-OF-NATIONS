package com.maymi.keyboard.v2.engine

import com.maymi.keyboard.v2.model.KeyboardStyle

/**
 * Contract for layout-specific Myanmar input engines.
 * Implementations must be deterministic and independently unit-testable.
 */
interface MyanmarInputEngine {
    val style: KeyboardStyle
    fun insert(key: String): String
    fun deleteBackward(): String
    fun composingText(): String
    fun reset()
}
