package com.nibble.app.core.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.nibble.app.resources.Res
import com.nibble.app.resources.dmsans
import com.nibble.app.resources.newsreader
import org.jetbrains.compose.resources.Font

/**
 * Two families, strictly separated by role (§3): Newsreader is book prose only,
 * DM Sans is every interface string. `prose` is the only style the text-size slider scales.
 */
@Immutable
data class NibbleType(
    val display: TextStyle,
    val title: TextStyle,
    val prose: TextStyle,
    val proseTight: TextStyle,
    val body: TextStyle,
    val label: TextStyle,
    val kicker: TextStyle,
)

@Composable
fun rememberNibbleType(): NibbleType {
    val newsreader = FontFamily(
        Font(Res.font.newsreader, FontWeight.Light),
        Font(Res.font.newsreader, FontWeight.Normal),
        Font(Res.font.newsreader, FontWeight.Medium),
    )
    val dmSans = FontFamily(
        Font(Res.font.dmsans, FontWeight.Normal),
        Font(Res.font.dmsans, FontWeight.Medium),
        Font(Res.font.dmsans, FontWeight.Bold),
    )
    return remember {
        NibbleType(
            display = TextStyle(
                fontFamily = newsreader, fontWeight = FontWeight.Medium,
                fontSize = 33.sp, lineHeight = 36.sp, letterSpacing = (-0.02).em,
            ),
            title = TextStyle(
                fontFamily = newsreader, fontWeight = FontWeight.Normal,
                fontSize = 24.sp, lineHeight = 26.sp, letterSpacing = (-0.01).em,
            ),
            prose = TextStyle(
                fontFamily = newsreader, fontWeight = FontWeight.Normal,
                fontSize = 22.sp, lineHeight = 35.sp,
            ),
            proseTight = TextStyle(
                fontFamily = newsreader, fontWeight = FontWeight.Normal,
                fontSize = 17.sp, lineHeight = 26.sp,
            ),
            body = TextStyle(
                fontFamily = dmSans, fontWeight = FontWeight.Normal,
                fontSize = 14.sp, lineHeight = 22.sp,
            ),
            label = TextStyle(
                fontFamily = dmSans, fontWeight = FontWeight.Medium,
                fontSize = 12.5.sp, lineHeight = 17.sp,
            ),
            kicker = TextStyle(
                fontFamily = dmSans, fontWeight = FontWeight.Bold,
                fontSize = 10.5.sp, lineHeight = 14.sp, letterSpacing = 0.18.em,
            ),
        )
    }
}


/** Text sizes specific to shared controls; prose families remain defined above. */
object ComponentTypography {
    val button = 16.sp
    val quietButton = 13.5.sp
    val coverTitle = 17.sp
    val coverTitleLineHeight = 20.sp
    val coverAuthor = 10.5.sp
    val coverAuthorTracking = 0.06.em
    val streakCount = 13.sp
    val segmentedLabel = 13.5.sp
    val bottomTabLabel = 10.5.sp
    val recap = 13.sp
    val recapLineHeight = 20.sp
    val pill = 11.sp
}

/** Sizes used to bridge Nibble typography into Material components. */
object TypographySizes {
    val bodyLarge = 16.sp
    val bodyLargeLineHeight = 24.sp
}
