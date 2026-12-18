package com.nibble.app.core.design

import androidx.compose.ui.graphics.Color
import com.nibble.app.core.domain.ReaderInk

/** Reader-specific roles, including the fixed dark palette used by narration. */
object ReaderColors {

    /**
     * Resolve the reading-text colour for a [ReaderInk] mode against the active palette.
     * Values are tuned per background: a low-glare off-white on dark paper, a softened
     * (never pure-black) dark on light paper — gentler for long reading than full contrast.
     */
    fun ink(mode: ReaderInk, colors: NibbleColors): Color = if (colors.isDark) when (mode) {
        ReaderInk.CREAM -> Color(0xFFE7DFCB)   // warm, low-glare off-white (default)
        ReaderInk.CRISP -> Color(0xFFF6EFE2)   // near-white, maximum contrast
        ReaderInk.SEPIA -> Color(0xFFE4C99F)   // warm amber
        ReaderInk.GREY  -> Color(0xFFCCC6BB)   // soft neutral grey
    } else when (mode) {
        ReaderInk.CREAM -> Color(0xFF3B342A)   // warm, soft dark (default)
        ReaderInk.CRISP -> Color(0xFF201C18)   // near-black, maximum contrast
        ReaderInk.SEPIA -> Color(0xFF4A3A26)   // sepia brown
        ReaderInk.GREY  -> Color(0xFF474139)   // neutral slate
    }

    val sheetScrim = Color(0x66000000)
    private val progressTrackLight = Color(0xFFE2D8C5)
    private val progressTrackDark = Color(0xFF2E271F)
    private val sliderTrackLight = Color(0xFFEBE3D3)
    val activeToggleThumb = NibbleDarkColors.onMoss
    val handoffDetailAlpha = 0.7f

    fun progressTrack(colors: NibbleColors): Color =
        if (colors.isDark) progressTrackDark else progressTrackLight

    fun inactiveSliderTrack(colors: NibbleColors): Color =
        if (colors.isDark) colors.rule else sliderTrackLight

    val audioBackground = Color(0xFF1E1915)
    val audioUnreadText = Color(0xFF6E655A)
    val audioSpokenText = NibbleLightColors.onClay
    val audioGold = NibbleLightColors.gold
    val audioClay = NibbleDarkColors.clay
    val audioMutedText = Color(0xFFA99F90)
    val audioWaveformMiddle = Color(0xFF5C5347)
    val audioWaveformTail = Color(0xFF3A342D)
    val audioIdleTimerSurface = Color(0x14F7F2E8)
    val audioSecondaryControlSurface = Color(0x1AF7F2E8)
    val audioSecondaryControlIcon = Color(0xFFE4DCCF)
    val audioPlayShadow = NibbleDarkColors.clayPress
    val audioPlayIcon = NibbleLightColors.onClay
}
