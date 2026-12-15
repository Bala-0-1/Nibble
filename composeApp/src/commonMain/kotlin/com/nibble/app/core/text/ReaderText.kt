package com.nibble.app.core.text

/** A displayed word and its UTF-16 range, relative to the text passed to [wordAt]. */
data class TextWord(val word: String, val start: Int, val endExclusive: Int)

/** Display text and the absolute chapter offset of its first remaining character. */
data class TextSlice(val text: String, val startChar: Int)

// A joining apostrophe or hyphen must connect letter groups, never enclosing quotations.
// Marks stay attached to their letters; Unicode letter properties also cover surrogate pairs.
private val readerWord = Regex("""\p{L}[\p{L}\p{M}]*(?:['‘’‐‑-]\p{L}[\p{L}\p{M}]*)*""")

/**
 * Returns the word actually covering [offset], without snapping whitespace or punctuation
 * to a nearby word. Original spelling is retained; dictionary normalization belongs to the store.
 * Internal ASCII/curly apostrophes and ASCII/Unicode hyphens are part of the word.
 */
fun wordAt(text: String, offset: Int): TextWord? {
    if (offset !in text.indices || !text[offset].isWordCandidate()) return null

    // Search only the surrounding candidate run rather than the entire chapter on every tap.
    var start = offset
    var end = offset + 1
    while (start > 0 && text[start - 1].isWordCandidate()) start--
    while (end < text.length && text[end].isWordCandidate()) end++

    val relativeOffset = offset - start
    val match = readerWord.findAll(text.substring(start, end))
        .firstOrNull { relativeOffset in it.range } ?: return null
    return TextWord(
        word = match.value,
        start = start + match.range.first,
        endExclusive = start + match.range.last + 1,
    )
}

private fun Char.isWordCandidate(): Boolean =
    isLetter() || category == CharCategory.NON_SPACING_MARK ||
        category == CharCategory.COMBINING_SPACING_MARK || category == CharCategory.ENCLOSING_MARK ||
        code in 0xD800..0xDFFF || this in "'‘’‐‑-"

/**
 * Trims only display whitespace while preserving the chapter coordinate system.
 * Bounds are clamped; reversed bounds produce an empty slice at the clamped start.
 * An all-whitespace slice is anchored at its end, after the removed leading whitespace.
 */
fun readingTextSlice(chapterText: String, start: Int, endExclusive: Int): TextSlice {
    var displayStart = start.coerceIn(0, chapterText.length)
    var displayEnd = endExclusive.coerceIn(displayStart, chapterText.length)
    while (displayStart < displayEnd && chapterText[displayStart].isWhitespace()) displayStart++
    while (displayEnd > displayStart && chapterText[displayEnd - 1].isWhitespace()) displayEnd--
    return TextSlice(chapterText.substring(displayStart, displayEnd), displayStart)
}
