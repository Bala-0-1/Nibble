package com.nibble.app.core.design

import androidx.compose.runtime.Composable
import com.nibble.app.resources.*
import org.jetbrains.compose.resources.stringResource

/** A duration is domain data; its units and ordering belong to the current UI locale. */
@Composable
fun durationText(seconds: Int): String {
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    return if (hours > 0) stringResource(Res.string.common_duration_hours, hours, minutes)
        else stringResource(Res.string.common_duration_minutes, minutes)
}
