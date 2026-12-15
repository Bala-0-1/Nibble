package com.nibble.app.core.design

import androidx.compose.runtime.Composable
import com.nibble.app.core.text.UiText
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Resolve state-driven messages at the presentation boundary, never while reducing an event. */
@Composable
fun UiText.resolve(): String = when (this) {
    is UiText.Resource -> stringResource(id, *args.toTypedArray())
    is UiText.Plural -> pluralStringResource(id, quantity, *args.toTypedArray())
    is UiText.Raw -> value
    is UiText.Joined -> {
        val separatorText = stringResource(separator)
        parts.map { it.resolve() }.joinToString(separatorText)
    }
}

