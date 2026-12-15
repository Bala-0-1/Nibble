package com.nibble.app.core.domain

/**
 * Localized metadata fallbacks supplied by the importing platform.
 * The EPUB parser stays synchronous and never performs resource or UI work.
 * Book titles, authors and headings present in the EPUB remain untouched content.
 */
data class BookMetadataLabels(
    val unknownAuthor: String,
    val importedBy: (String) -> String,
    val chapterTitle: (Int) -> String,
    val shortTitle: (String) -> String,
)
