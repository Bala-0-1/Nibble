package com.nibble.app.core.domain

import com.nibble.app.resources.Res

/** The bundled catalog. Full public-domain texts are ingested into real chapter spines. */
object Catalog {

    data class Meta(
        val id: String,
        val file: String,
        val title: String,
        val shortTitle: String,
        val author: String,
        val blurb: String,
        val ground: Long,
        val accent: Long,
        val onCover: Long,
    )

    val bundled = listOf(
        Meta("jekyll", "files/books/jekyll.txt", "Dr Jekyll and Mr Hyde", "Jekyll & Hyde", "R. L. Stevenson",
            "A maid sees something out of a window. It goes badly for everyone.", BookColors.jekyll.ground, BookColors.jekyll.accent, BookColors.jekyll.onCover),
        Meta("dorian", "files/books/dorian.txt", "The Picture of Dorian Gray", "Dorian Gray", "Oscar Wilde",
            "A painter, a portrait, and a summer that refuses to end.", BookColors.dorian.ground, BookColors.dorian.accent, BookColors.dorian.onCover),
        Meta("timemachine", "files/books/timemachine.txt", "The Time Machine", "The Time Machine", "H. G. Wells",
            "A dinner party, a small brass machine, and an argument about time.", BookColors.timeMachine.ground, BookColors.timeMachine.accent, BookColors.timeMachine.onCover),
        Meta("metamorphosis", "files/books/metamorphosis.txt", "The Metamorphosis", "The Metamorphosis", "Franz Kafka",
            "A man wakes up as something else entirely. His family adjusts, slowly.", BookColors.metamorphosis.ground, BookColors.metamorphosis.accent, BookColors.metamorphosis.onCover),
    )

    suspend fun ingestAll(): List<Book> = bundled.mapNotNull { meta ->
        runCatching {
            val raw = Res.readBytes(meta.file).decodeToString()
            val spine = BookIngest.chapters(raw)
            if (spine.isEmpty()) return@runCatching null
            Book(
                id = meta.id,
                title = meta.title,
                shortTitle = meta.shortTitle,
                author = meta.author,
                source = BookSource.CATALOG,
                coverGround = meta.ground,
                coverAccent = meta.accent,
                onCover = meta.onCover,
                blurb = meta.blurb,
                spine = spine,
            )
        }.getOrNull()
    }
}
