package com.nibble.app.core.text

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ReaderTextTest {
    private fun assertWordOffsets(text: String, word: String, start: Int = text.indexOf(word)) {
        val expected = TextWord(word, start, start + word.length)
        for (offset in start until expected.endExclusive) {
            assertEquals(expected, wordAt(text, offset), "offset $offset in $text")
        }
        assertEquals(word, text.substring(expected.start, expected.endExclusive))
    }

    @Test
    fun outOfBoundsDoesNotSnapToAnEdgeWord() {
        assertNull(wordAt("", 0))
        assertNull(wordAt("word", -1))
        assertNull(wordAt("word", 4))
        assertNull(wordAt("word", Int.MAX_VALUE))
        assertWordOffsets("word", "word")
    }

    @Test
    fun whitespaceNeverSelectsItsNeighbor() {
        val text = "alpha beta\tgamma\n\rdelta\u00A0end"
        for (offset in text.indices.filter { text[it].isWhitespace() }) {
            assertNull(wordAt(text, offset), "whitespace at $offset")
        }
        assertWordOffsets(text, "alpha")
        assertWordOffsets(text, "end")
    }

    @Test
    fun punctuationTapsDoNotSelectAnAdjacentWord() {
        val text = "(Hello), world!"
        for (punctuation in listOf(0, 6, 7, text.lastIndex)) {
            assertNull(wordAt(text, punctuation))
        }
        assertWordOffsets(text, "Hello")
        assertWordOffsets(text, "world")
    }

    @Test
    fun surroundingQuotesAreExcludedButInternalApostrophesRemain() {
        val text = "'don't' “naïve” ‘mother-in-law’"
        val words = listOf("don't", "naïve", "mother-in-law")
        words.forEach { assertWordOffsets(text, it) }
        val wordRanges = words.map { word -> text.indexOf(word) until text.indexOf(word) + word.length }
        for (offset in text.indices.filter { i -> wordRanges.none { i in it } }) {
            assertNull(wordAt(text, offset), "enclosing quote/space at $offset")
        }
    }

    @Test
    fun internalAsciiAndCurlyApostrophesJoinOnlyLetterGroups() {
        val text = "don't O’Neill l‘amour James'"
        listOf("don't", "O’Neill", "l‘amour", "James").forEach { assertWordOffsets(text, it) }
        assertNull(wordAt(text, text.lastIndex))
    }

    @Test
    fun internalAsciiAndUnicodeHyphensArePartOfTheWord() {
        val text = "-well-read re‐enter non‑fiction-"
        listOf("well-read", "re‐enter", "non‑fiction").forEach { assertWordOffsets(text, it) }
        assertNull(wordAt(text, 0))
        assertNull(wordAt(text, text.lastIndex))
    }

    @Test
    fun doubledOrMixedJoinersDoNotBridgeWords() {
        for (text in listOf("one--two", "one''two", "one-’two")) {
            assertWordOffsets(text, "one")
            assertWordOffsets(text, "two")
            assertNull(wordAt(text, 3))
            assertNull(wordAt(text, 4))
        }
    }

    @Test
    fun enAndEmDashesSeparateWords() {
        val text = "first—second–third"
        listOf("first", "second", "third").forEach { assertWordOffsets(text, it) }
        assertNull(wordAt(text, text.indexOf('—')))
        assertNull(wordAt(text, text.indexOf('–')))
    }

    @Test
    fun unicodeLettersAndCombiningMarksKeepTheirSourceOffsets() {
        val text = "café Ελληνικά हिन्दी cafe\u0301 cafe\u0301-au-lait 漢字"
        listOf("café", "Ελληνικά", "हिन्दी", "cafe\u0301", "cafe\u0301-au-lait", "漢字")
            .forEach { assertWordOffsets(text, it) }
        assertNull(wordAt("\u0301word", 0))
        assertWordOffsets("\u0301word", "word")
    }

    @Test
    fun supplementaryLettersUseUtf16RangesAndEmojiIsNotAWord() {
        val text = "go 𐐀𐐨 😀"
        assertWordOffsets(text, "𐐀𐐨")
        val emoji = text.indexOf("😀")
        assertNull(wordAt(text, emoji))
        assertNull(wordAt(text, emoji + 1))
    }

    @Test
    fun oneLetterWordsAndOriginalCaseArePreserved() {
        assertEquals(TextWord("I", 0, 1), wordAt("I", 0))
        assertEquals(TextWord("a", 0, 1), wordAt("a", 0))
        assertWordOffsets("Élan", "Élan")
        assertNull(wordAt("123", 1))
    }

    @Test
    fun sliceTrimmingAdjustsTheAbsoluteStartWithoutChangingInteriorText() {
        val chapter = "outside| \n\t First,\n  second. \t\n|outside"
        val slice = readingTextSlice(chapter, chapter.indexOf('|') + 1, chapter.lastIndexOf('|'))
        assertEquals(TextSlice("First,\n  second.", chapter.indexOf("First")), slice)
        assertEquals(slice.text, chapter.substring(slice.startChar, slice.startChar + slice.text.length))
    }

    @Test
    fun unicodeWhitespaceIsTrimmedButQuotesAndCombiningMarksRemain() {
        val chapter = "prefix|\u00A0\u2003 ‘cafe\u0301’ \u00A0|suffix"
        val slice = readingTextSlice(chapter, chapter.indexOf('|') + 1, chapter.lastIndexOf('|'))
        assertEquals(TextSlice("‘cafe\u0301’", chapter.indexOf('‘')), slice)
    }

    @Test
    fun slicesClampBoundsAndHandleEmptyOrWhitespaceOnlyRanges() {
        assertEquals(TextSlice("word", 2), readingTextSlice("  word ", -20, Int.MAX_VALUE))
        assertEquals(TextSlice("", 7), readingTextSlice("  word ", 50, 80))
        assertEquals(TextSlice("", 5), readingTextSlice("  word ", 5, 2))
        assertEquals(TextSlice("", 0), readingTextSlice("  word ", -5, -1))
        assertEquals(TextSlice("", 3), readingTextSlice("abc", 3, 3))
        assertEquals(TextSlice("", 4), readingTextSlice(" \n\t ", 0, 4))
        assertEquals(TextSlice("", 0), readingTextSlice("", 0, 10))
    }

    @Test
    fun tappedWordInTrimmedSliceMapsBackToItsExactChapterRange() {
        val chapter = "😀 intro| \n\t‘don't’ and café.\n |outro"
        val slice = readingTextSlice(chapter, chapter.indexOf('|') + 1, chapter.lastIndexOf('|'))
        val localWord = assertNotNull(wordAt(slice.text, slice.text.indexOf("don't") + 3))
        val absoluteStart = slice.startChar + localWord.start
        val absoluteEnd = slice.startChar + localWord.endExclusive
        assertEquals(chapter.indexOf("don't"), absoluteStart)
        assertEquals("don't", chapter.substring(absoluteStart, absoluteEnd))
    }
}
