package com.maymi.keyboard.v2.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KeyboardLayoutCatalogTest {
    @Test
    fun catalogDoesNotAdvertiseUnverifiedLayouts() {
        val catalog = KeyboardLayoutCatalog(KeyboardLayoutProvider { null })

        assertEquals(emptyList<KeyboardStyle>(), catalog.availableStyles())
        assertNull(catalog.layoutFor(KeyboardStyle.BAGAN))
        assertNull(catalog.layoutFor(KeyboardStyle.THANBONE_GYI))
    }

    @Test
    fun catalogExposesOnlyProviderVerifiedDefinitions() {
        val definition = KeyboardLayoutDefinition(
            style = KeyboardStyle.UNICODE,
            rows = listOf(
                listOf(KeyboardKeyDefinition(id = "letter-ka", label = "က", output = "က")),
                listOf(KeyboardKeyDefinition(id = "space", label = "Space", actionId = "space"))
            ),
            referenceDescription = "Test fixture: explicitly supplied reference"
        )
        val catalog = KeyboardLayoutCatalog(
            KeyboardLayoutProvider { requested ->
                if (requested == KeyboardStyle.UNICODE) definition else null
            }
        )

        assertEquals(listOf(KeyboardStyle.UNICODE), catalog.availableStyles())
        assertEquals(definition, catalog.layoutFor(KeyboardStyle.UNICODE))
        assertNull(catalog.layoutFor(KeyboardStyle.BAGAN))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsDuplicateKeyIds() {
        KeyboardLayoutDefinition(
            style = KeyboardStyle.UNICODE,
            rows = listOf(
                listOf(KeyboardKeyDefinition(id = "same", label = "က", output = "က")),
                listOf(KeyboardKeyDefinition(id = "same", label = "ခ", output = "ခ"))
            ),
            referenceDescription = "Invalid test fixture"
        )
    }
}
