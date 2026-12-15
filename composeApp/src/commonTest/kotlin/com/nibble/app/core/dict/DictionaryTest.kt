package com.nibble.app.core.dict

import kotlin.test.Test
import kotlin.test.assertEquals

class DictionaryTest {
    @Test
    fun normalizesBookApostrophesWithoutLosingTheInternalApostrophe() {
        assertEquals("reader's", normalizeWord(" “Reader’s” "))
        assertEquals("don't", normalizeWord("'Don't'"))
    }

    @Test
    fun normalizesHyphenTypographyAndRemovesOnlySurroundingPunctuation() {
        assertEquals("well-known", normalizeWord("(Well‑known),"))
        assertEquals("well-known", normalizeWord("Well‐known"))
        assertEquals("traveller", normalizeWord("—Traveller!"))
    }
}
