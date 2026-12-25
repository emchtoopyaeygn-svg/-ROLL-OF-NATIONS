package com.maymi.keyboard.v2.model

/**
 * A physical key definition. The output is Unicode text, independent of the
 * label shown on the key. Special actions are represented by a stable action id.
 */
data class KeyboardKeyDefinition(
    val id: String,
    val label: String,
    val output: String? = null,
    val actionId: String? = null
) {
    init {
        require(id.isNotBlank()) { "Key id must not be blank" }
        require(label.isNotBlank()) { "Key label must not be blank" }
        require((output != null) xor (actionId != null)) {
            "A key must define exactly one of output or actionId"
        }
        require(output == null || output.isNotEmpty()) { "Key output must not be empty" }
        require(actionId == null || actionId.isNotBlank()) { "Action id must not be blank" }
    }
}

/**
 * A layout is data, not input-composition logic. Only verified definitions
 * should be made available to the keyboard UI.
 */
data class KeyboardLayoutDefinition(
    val style: KeyboardStyle,
    val rows: List<List<KeyboardKeyDefinition>>,
    val referenceDescription: String
) {
    init {
        require(referenceDescription.isNotBlank()) {
            "A verified layout must identify its reference"
        }
        require(rows.isNotEmpty() && rows.all { it.isNotEmpty() }) {
            "A layout must contain non-empty rows"
        }
        val ids = rows.flatten().map { it.id }
        require(ids.size == ids.distinct().size) { "Key ids must be unique within a layout" }
    }
}

/** Supplies only layouts whose key mappings have been independently verified. */
fun interface KeyboardLayoutProvider {
    fun find(style: KeyboardStyle): KeyboardLayoutDefinition?
}

/** Small immutable catalog used by the IME and unit tests. */
class KeyboardLayoutCatalog(
    private val provider: KeyboardLayoutProvider
) {
    fun availableStyles(): List<KeyboardStyle> =
        KeyboardStyle.values().filter { provider.find(it) != null }

    fun layoutFor(style: KeyboardStyle): KeyboardLayoutDefinition? =
        provider.find(style)
}
