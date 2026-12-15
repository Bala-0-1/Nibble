package com.nibble.app.core.design

import androidx.compose.runtime.staticCompositionLocalOf

/** Semantic feedback keeps controls independent of platform vibration constants. */
enum class HapticCue { TAP, SELECTION, TOGGLE_ON, TOGGLE_OFF, CONFIRM, REJECT, LONG_PRESS }

/** Previews stay silent; App provides one shared, rate-limited feedback sink. */
val LocalAppHaptics = staticCompositionLocalOf<(HapticCue) -> Unit> { {} }
