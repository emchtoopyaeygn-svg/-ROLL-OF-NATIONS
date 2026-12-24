package com.maymi.keyboard.v2.model

sealed interface KeyAction {
    data class CommitText(val text: String) : KeyAction
    data object DeleteBackward : KeyAction
    data object MoveCursorLeft : KeyAction
    data object MoveCursorRight : KeyAction
    data object Enter : KeyAction
    data object Space : KeyAction
}
