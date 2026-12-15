package com.nibble.app.core.design

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.font.FontWeight

val LocalNibbleColors = staticCompositionLocalOf { NibbleLightColors }
val LocalNibbleType = staticCompositionLocalOf<NibbleType> { error("NibbleType not provided") }

/** MaterialTheme.nibble accessor from the guide. */
val MaterialTheme.nibble: NibbleColors
    @Composable @ReadOnlyComposable get() = LocalNibbleColors.current

val MaterialTheme.nibbleType: NibbleType
    @Composable @ReadOnlyComposable get() = LocalNibbleType.current

@Composable
fun NibbleTheme(
    dark: Boolean,
    content: @Composable () -> Unit,
) {
    val colors = if (dark) NibbleDarkColors else NibbleLightColors
    val type = rememberNibbleType()
    CompositionLocalProvider(
        LocalNibbleColors provides colors,
        LocalNibbleType provides type,
    ) {
        // Dialogs, sliders, switches and selection share the book's palette and fonts.
        val scheme = if (dark) darkColorScheme() else lightColorScheme()
        MaterialTheme(
            colorScheme = scheme.copy(
                primary = colors.clay, onPrimary = colors.onClay,
                primaryContainer = colors.clayWash, onPrimaryContainer = colors.ink,
                secondary = if (dark) colors.mossLeaf else colors.moss,
                onSecondary = if (dark) colors.paper else colors.onMoss,
                secondaryContainer = colors.moss, onSecondaryContainer = colors.onMoss,
                background = colors.paper, onBackground = colors.ink,
                surface = colors.card, onSurface = colors.ink,
                surfaceVariant = colors.paperSunk, onSurfaceVariant = colors.inkMuted,
                surfaceTint = colors.clay,
                outline = colors.inkFaint, outlineVariant = colors.rule,
                inverseSurface = colors.ink, inverseOnSurface = colors.paper,
                error = if (dark) ThemeColors.errorDark else ThemeColors.errorLight,
                onError = if (dark) ThemeColors.onErrorDark else ThemeColors.onErrorLight,
            ),
            typography = Typography(
                displayLarge = type.display, displayMedium = type.display, displaySmall = type.display,
                headlineLarge = type.display, headlineMedium = type.title, headlineSmall = type.title,
                titleLarge = type.title, titleMedium = type.body.copy(fontWeight = FontWeight.Bold),
                titleSmall = type.label,
                bodyLarge = type.body.copy(fontSize = TypographySizes.bodyLarge, lineHeight = TypographySizes.bodyLargeLineHeight),
                bodyMedium = type.body, bodySmall = type.label,
                labelLarge = type.body.copy(fontWeight = FontWeight.Bold),
                labelMedium = type.label, labelSmall = type.kicker,
            ),
            content = content,
        )
    }
}
