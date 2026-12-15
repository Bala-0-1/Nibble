package com.nibble.app.core.design

import androidx.compose.ui.unit.dp

/** Shared layout tokens. Feature measurements live in their own Dimens files. */
object Dimens {
    val gutter = 20.dp
    val cardGap = 9.dp
    val sectionGap = 18.dp
    val touchMin = 48.dp
}

object Radii {
    val card = 15.dp
    val hero = 20.dp
    val sheet = 24.dp
    val pill = 999.dp
}

/** Shared controls. Equal numeric values keep independent names when they serve different roles. */
object ComponentDimens {
    val border = 1.dp
    val buttonHeight = 54.dp
    val buttonRadius = 14.dp
    val buttonHorizontalPadding = 16.dp
    val buttonVerticalPadding = 12.dp
    val buttonIconGap = 8.dp
    val buttonLeadingIcon = 18.dp
    val buttonTrailingIcon = 16.dp
    val quietHorizontalPadding = 12.dp
    val quietVerticalPadding = 10.dp
    val coverRadius = 12.dp
    val coverPadding = 15.dp
    val coverRuleWidth = 26.dp
    val coverRuleHeight = 3.dp
    val coverAuthorGap = 7.dp
    val progressGap = 5.dp
    val progressActiveWidth = 30.dp
    val progressWidth = 16.dp
    val progressHeight = 4.dp
    val progressRadius = 2.dp
    val pillRadius = 99.dp
    val streakHorizontalPadding = 12.dp
    val streakVerticalPadding = 7.dp
    val streakIconGap = 5.dp
    val streakIcon = 14.dp
    val segmentedRadius = 13.dp
    val segmentedPadding = 4.dp
    val segmentedGap = 5.dp
    val segmentRadius = 10.dp
    val segmentHorizontalPadding = 8.dp
    val segmentVerticalPadding = 11.dp
    val bottomBarTopPadding = 8.dp
    val bottomBarHorizontalPadding = 16.dp
    val bottomBarBottomPadding = 4.dp
    val bottomTabHeight = 56.dp
    val bottomTabRadius = 12.dp
    val bottomTabHorizontalPadding = 4.dp
    val bottomTabVerticalPadding = 6.dp
    val bottomTabIcon = 21.dp
    val bottomTabLabelGap = 3.dp
    val recapRadius = 14.dp
    val recapPadding = 13.dp
    val recapIconGap = 11.dp
    val recapIcon = 17.dp
    val recapIconTopPadding = 2.dp
    val pillHorizontalPadding = 11.dp
    val pillVerticalPadding = 6.dp
    const val bookCoverAspectRatio = 3f / 4f
}

object AppDimens {
    val loadingMaxWidth = 400.dp
    val loadingPadding = 24.dp
    val loadingGap = 16.dp
    val loadingBrandSize = 40.dp
    val loadingIndicatorSize = 24.dp
    val loadingIndicatorStroke = 2.dp
    val contentMaxWidth = 560.dp
}
