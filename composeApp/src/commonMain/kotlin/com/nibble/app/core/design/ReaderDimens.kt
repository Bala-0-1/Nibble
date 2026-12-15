package com.nibble.app.core.design

import androidx.compose.ui.unit.dp

/** Reader geometry shared by text, dictionary, controls and narration surfaces. */
object ReaderDimens {
    val contentGap = 12.dp
    val sectionGap = 16.dp
    val detailGap = 8.dp
    val captionGap = 6.dp
    val readingHorizontalPadding = 24.dp
    val nibbleVerticalPadding = 14.dp
    val nibbleContentGap = 14.dp
    val screenVerticalPadding = 12.dp
    val toolbarIconSize = 20.dp
    val actionIconSize = 22.dp
    val actionCornerRadius = 12.dp
    val actionHorizontalPadding = 8.dp
    val actionVerticalPadding = 12.dp
    val progressHeight = 5.dp
    val progressCornerRadius = 3.dp
    val illustrationCornerRadius = 12.dp

    val sheetCornerRadius = Radii.sheet
    val sheetHandleWidth = 38.dp
    val sheetHandleHeight = 5.dp
    val sheetHandleCornerRadius = 3.dp
    val controlsSheetVerticalPadding = 12.dp
    val handoffCornerRadius = 16.dp
    val handoffPadding = 14.dp
    val handoffGap = 13.dp
    val handoffBadgeSize = 46.dp
    val handoffIconSize = 21.dp
    val handoffBottomGap = 20.dp
    val textSizePreviewGap = 10.dp
    val chapterListMaxHeight = 190.dp
    val controlsCardCornerRadius = 14.dp
    val controlsCardHorizontalPadding = 14.dp
    val chapterRowVerticalPadding = 10.dp
    val chapterRowGap = 10.dp
    val chapterNumberWidth = 20.dp
    val selectedChapterDotSize = 6.dp
    val reminderMinHeight = 56.dp
    val reminderIconSize = 18.dp
    val reminderLabelVerticalPadding = 8.dp
    val toggleOnOffset = 23.dp
    val toggleOffOffset = 3.dp
    val toggleTrackWidth = Dimens.touchMin
    val toggleTrackHeight = 28.dp
    val toggleCornerRadius = 99.dp
    val toggleThumbSize = 22.dp

    val audioTextMinHeight = 180.dp
    val audioTextVerticalPadding = 20.dp
    val audioWaveformHeight = 46.dp
    val audioWaveformGap = 3.dp
    val audioWaveformCornerRadius = 2.dp
    val audioWaveformHeightFractions = listOf(24, 52, 36, 78, 96, 62, 44, 70, 30, 56, 38, 66, 28, 48).map { it / 100f }
    val audioPillCornerRadius = 99.dp
    val audioSpeedHorizontalPadding = 16.dp
    val audioPillVerticalPadding = 12.dp
    val audioTimerHorizontalPadding = 4.dp
    val audioSecondaryControlSize = 50.dp
    val audioControlGap = 24.dp
    val audioPlaySize = 70.dp
    val audioPlayBottomEdge = 5.dp
    val audioPlayIconSize = 28.dp
    val audioSecondaryIconSize = 19.dp

    val nibbleSwipeThresholdPx = 60f
}
