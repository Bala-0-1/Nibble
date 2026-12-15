package com.nibble.app.core.dict

/**
 * Word lookup. v1 is an OFFLINE bundled dictionary (works in airplane mode); an online
 * tier (dictionaryapi.dev over the existing REST layer) can slot in behind this interface
 * later for the long tail and richer examples.
 */
data class WordSense(val pos: String, val definition: String, val example: String? = null)
data class WordEntry(val word: String, val senses: List<WordSense>)

/** The exact source word; looking it up never moves the reading bookmark. */
data class WordSelection(
    val bookId: String,
    val spineIndex: Int,
    val startChar: Int,
    val endChar: Int,
)

/** The reader's definition popup state, separate from its canonical reading position. */
data class WordLookup(
    val query: String,
    val loading: Boolean = false,
    val entry: WordEntry? = null,
    val notFound: Boolean = false,
    val failed: Boolean = false,
    val selection: WordSelection? = null,
)

interface Dictionary {
    /** Define a word; null if it isn't in the dictionary. Normalisation is the impl's job. */
    suspend fun define(word: String): WordEntry?
}

/** Used before a platform dictionary is wired in (previews, tests). */
class NoopDictionary : Dictionary {
    override suspend fun define(word: String): WordEntry? = null
}

/** Normalize book typography to dictionary spelling while preserving internal word joins. */
fun normalizeWord(raw: String): String =
    raw.trim().trim('"', '“', '”', '‘', '’', '\'', '(', ')', '[', ']', '.', ',', ';', ':', '!', '?', '—', '–', '-')
        .replace('‘', '\'').replace('’', '\'')
        .replace('‐', '-').replace('‑', '-')
        .lowercase()
