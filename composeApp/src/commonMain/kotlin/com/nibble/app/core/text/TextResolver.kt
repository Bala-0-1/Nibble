package com.nibble.app.core.text

import com.nibble.app.core.domain.Voice
import com.nibble.app.core.domain.WittyLine
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString

/** Platform workers and import threads share the same resources without a composition. */
suspend fun UiText.resolveText(): String = when (this) {
    is UiText.Resource -> getString(id, *args.toTypedArray())
    is UiText.Plural -> getPluralString(id, quantity, *args.toTypedArray())
    is UiText.Raw -> value
    is UiText.Joined -> {
        val separatorText = getString(separator)
        parts.map { it.resolveText() }.joinToString(separatorText)
    }
}

/** Workers use the same resources without introducing a Compose dependency into their lifecycle. */
suspend fun WittyLine.resolveText(voice: Voice, index: Int, vararg args: Any): String =
    getString(resource(voice, index), *(formatArgs + args).toTypedArray())
