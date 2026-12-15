package com.nibble.app.core.design

import androidx.compose.ui.unit.dp

/** Geometry for the reader's saved jump locations and reserved undo affordance. */
object HistoryDimens {
    const val sheetHeightFraction = 0.86f
    val sheetHorizontalPadding = Dimens.gutter
    val sheetVerticalPadding = ReaderDimens.controlsSheetVerticalPadding
    val headerGap = ReaderDimens.contentGap
    val listItemGap = 10.dp
    val rowPadding = 14.dp
    val rowContentGap = ReaderDimens.detailGap
    val rowBorderWidth = ComponentDimens.border
    val rowCornerRadius = Radii.card
    val bannerHorizontalPadding = ReaderDimens.detailGap
    val bannerVerticalPadding = 4.dp
    val undoHorizontalPadding = ReaderDimens.detailGap
    val undoVerticalPadding = ReaderDimens.detailGap

    const val excerptMaxCharacters = 140
    const val excerptMaxLines = 3
    const val bannerMessageMaxLines = 3
}
