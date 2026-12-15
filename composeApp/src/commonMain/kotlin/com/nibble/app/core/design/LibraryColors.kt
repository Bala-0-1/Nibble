package com.nibble.app.core.design

import androidx.compose.ui.graphics.Color

/** Screen-specific color roles shared by the shelf, reading rewards and progress views. */
object LibraryColors {
    private val heroDark = Color(0xFF241E18)
    private val heroMutedLight = Color(0xFFB3A99A)
    private val heroCoverDark = Color(0xFF3A2F25)
    private val listenLight = Color(0xFF37312A)
    private val progressTrackDark = Color(0xFF2E271F)
    private val progressTrackLight = Color(0xFFEBE3D3)
    private val activityHighDark = Color(0xFFA06B50)
    private val activityHighLight = Color(0xFFC99B82)
    private val activityMediumDark = Color(0xFF6B4A3A)
    private val activityMediumLight = Color(0xFFDBBBA8)
    private val activityLowDark = Color(0xFF3B2E26)
    private val activityLowLight = Color(0xFFE8D6CA)
    private val clayBadgeDark = Color(0xFFD9A188)
    private val mossBadgeDark = Color(0xFF1A2C24)
    private val mossBadgeLight = Color(0xFFE7EFE8)
    private val paperBadgeDark = Color(0xFF2A241D)

    private const val secondaryOnMossAlpha = 0.8f
    private const val supportingOnMossAlpha = 0.85f
    private const val heatOutlineAlpha = 0.4f
    private const val heatMinimumAlpha = 0.4f
    private const val heatAlphaRange = 0.6f

    val heroText = NibbleLightColors.paper
    val heroOutline = Color(0xFF3A3026)
    val emptyHeatCell = Color(0x24FFFFFF)

    fun heroBackground(colors: NibbleColors): Color = if (colors.isDark) heroDark else NibbleLightColors.ink
    fun heroMutedText(colors: NibbleColors): Color = if (colors.isDark) colors.inkMuted else heroMutedLight
    fun heroCoverBackground(colors: NibbleColors): Color = if (colors.isDark) heroCoverDark else colors.paper
    fun listenBackground(colors: NibbleColors): Color = if (colors.isDark) heroOutline else listenLight
    fun progressTrack(colors: NibbleColors): Color = if (colors.isDark) progressTrackDark else progressTrackLight
    fun clayBadgeText(colors: NibbleColors): Color = if (colors.isDark) clayBadgeDark else colors.clayPress
    fun mossBadgeBackground(colors: NibbleColors): Color = if (colors.isDark) mossBadgeDark else mossBadgeLight
    fun mossBadgeText(colors: NibbleColors): Color = if (colors.isDark) colors.mossLeaf else colors.moss
    fun paperBadgeBackground(colors: NibbleColors): Color = if (colors.isDark) paperBadgeDark else progressTrackLight

    fun secondaryOnMoss(colors: NibbleColors): Color = colors.onMoss.copy(alpha = secondaryOnMossAlpha)
    fun supportingOnMoss(colors: NibbleColors): Color = colors.onMoss.copy(alpha = supportingOnMossAlpha)
    fun heatTodayOutline(colors: NibbleColors): Color = colors.onMoss.copy(alpha = heatOutlineAlpha)

    fun heatCell(colors: NibbleColors, strength: Float): Color =
        if (strength > 0.9f) colors.gold
        else colors.mossLeaf.copy(alpha = heatMinimumAlpha + heatAlphaRange * strength)

    fun activityBar(colors: NibbleColors, strength: Float): Color = when {
        strength > 0.85f -> colors.clay
        strength > 0.6f -> if (colors.isDark) activityHighDark else activityHighLight
        strength > 0.33f -> if (colors.isDark) activityMediumDark else activityMediumLight
        else -> if (colors.isDark) activityLowDark else activityLowLight
    }
}
