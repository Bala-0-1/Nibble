package com.nibble.app.core.design

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * The palette is bespoke, not Material (§3). We keep MaterialTheme underneath only for
 * ripple and text selection, and ship [NibbleColors] behind a CompositionLocal. Left
 * value = light (turn 2), right value = dark (turn 3).
 */
@Immutable
data class NibbleColors(
    val paper: Color,
    val paperSunk: Color,
    val card: Color,
    val ink: Color,
    val inkMuted: Color,
    val inkFaint: Color,
    val rule: Color,
    val clay: Color,
    val clayPress: Color,
    val clayWash: Color,
    val onClay: Color,      // text/icon that sits on a clay button
    val moss: Color,
    val mossLeaf: Color,
    val onMoss: Color,
    val marker: Color,      // reading highlight (already includes its alpha)
    val gold: Color,        // kicker dots, timer icon, amber accents
    val isDark: Boolean,
)

val NibbleLightColors = NibbleColors(
    paper = Color(0xFFF7F2E8),
    paperSunk = Color(0xFFF4EDDF),
    card = Color(0xFFFFFCF6),
    ink = Color(0xFF221E1A),
    inkMuted = Color(0xFF6B6155),
    inkFaint = Color(0xFF756B5E),
    rule = Color(0xFFE6DCCA),
    clay = Color(0xFFA85732),
    clayPress = Color(0xFF8B4830),
    clayWash = Color(0xFFF1E2D8),
    onClay = Color(0xFFFFF7EF),
    moss = Color(0xFF1F4D3D),
    mossLeaf = Color(0xFF8FB79E),
    onMoss = Color(0xFFEAF3EC),
    marker = Color(0xFFEDD9A5),
    gold = Color(0xFFD9A85C),
    isDark = false,
)

val NibbleDarkColors = NibbleColors(
    paper = Color(0xFF14110F),
    paperSunk = Color(0xFF17130F),
    card = Color(0xFF1F1B17),
    ink = Color(0xFFF4ECDD),
    inkMuted = Color(0xFFA2957F),
    inkFaint = Color(0xFFA39684),
    rule = Color(0xFF332C24),
    clay = Color(0xFFC97A56),
    clayPress = Color(0xFF8A5238),
    clayWash = Color(0xFF2E251E),
    onClay = Color(0xFF1A1411),
    moss = Color(0xFF1B3A2E),
    mossLeaf = Color(0xFF8FB79E),
    onMoss = Color(0xFFCFE6D8),
    marker = Color(0x38D9A85C),   // amber @ ~22%
    gold = Color(0xFFD9A85C),
    isDark = true,
)


/** Additional shared component surfaces. Theme wiring only selects these roles. */
object ComponentColors {
    val segmentedTrackLight = Color(0xFFEBE3D3)
    val segmentedTrackDark = Color(0xFF1A1613)
    val recapSurfaceLight = Color(0xFFEDE4D0)
    val recapSurfaceDark = Color(0xFF221D18)
    const val pressedDarkAlpha = 0.8f
    const val coverAuthorAlpha = 0.7f
}

/** Material error roles are kept with the palette, never inside the theme wiring. */
object ThemeColors {
    val errorLight = Color(0xFF9A3025)
    val errorDark = Color(0xFFFFB4A9)
    val onErrorLight = Color.White
    val onErrorDark = Color(0xFF5F1410)
}
