package com.nibble.app.feature.reader

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalInspectionMode
import com.nibble.app.LocalReduceMotion
import com.nibble.app.core.design.ReaderColors
import com.nibble.app.core.design.ReaderMotion
import com.nibble.app.core.design.tap

/** Full reader viewport with a stationary scrim and a surface entering from below its bottom. */
@Composable
internal fun ReaderSheetHost(
    onDismiss: () -> Unit,
    content: @Composable (Modifier) -> Unit,
) {
    val skipMotion = LocalReduceMotion.current || LocalInspectionMode.current
    val entrance = remember { Animatable(if (skipMotion) 0f else 1f) }
    LaunchedEffect(skipMotion) {
        if (skipMotion) entrance.snapTo(0f)
        else entrance.animateTo(
            0f,
            animationSpec = tween(ReaderMotion.sheetEnterDurationMillis, easing = FastOutSlowInEasing),
        )
    }

    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars).clipToBounds()) {
        Box(
            Modifier.fillMaxSize()
                .drawBehind { drawRect(ReaderColors.sheetScrim, alpha = 1f - entrance.value) }
                .tap(onClick = onDismiss),
        )
        content(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().graphicsLayer {
                // Use the measured surface height, including its navigation inset.
                // At 1 it is wholly below the viewport; at 0 its bottom meets the screen bottom.
                translationY = size.height * entrance.value
            },
        )
    }
}
