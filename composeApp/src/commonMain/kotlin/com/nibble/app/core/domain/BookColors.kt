package com.nibble.app.core.domain

/** Persistable ARGB cover palettes. Long values keep domain models independent of UI types. */
object BookColors {
    data class Palette(val ground: Long, val accent: Long, val onCover: Long)

    val jekyll = Palette(0xFF221E1AL, 0xFFD9A85CL, 0xFFF7F2E8L)
    val dorian = Palette(0xFF3C5C4EL, 0xFFBFD3C6L, 0xFFF2F6F1L)
    val timeMachine = Palette(0xFFA96A4EL, 0xFFF6ECE4L, 0xFFF6ECE4L)
    val metamorphosis = Palette(0xFFEFE6D2L, 0xFF221E1AL, 0xFF221E1AL)
    val warmImport = Palette(0xFF54402FL, 0xFFD89173L, 0xFFEFDDD1L)
    val slateImport = Palette(0xFF2E3A46L, 0xFFBFD3C6L, 0xFFF2F6F1L)

    /** Stable order preserves the existing title-hash choice for imported books. */
    val imported = listOf(jekyll, dorian, timeMachine, warmImport)
}
