package com.nibble.app.core.design

import androidx.compose.runtime.Composable

/** Platform feedback only; App owns semantic policy, rate limiting and user-action dispatch. */
@Composable
internal expect fun rememberPlatformHapticFeedback(): (HapticCue) -> Unit
