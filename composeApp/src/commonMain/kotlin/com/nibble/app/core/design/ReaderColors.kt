package com.nibble.app.core.design

import androidx.compose.ui.graphics.Color

/** Reader-specific roles, including the fixed dark palette used by narration. */
object ReaderColors {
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
