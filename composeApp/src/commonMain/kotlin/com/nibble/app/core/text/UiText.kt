package com.nibble.app.core.text

import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource

/**
 * Unresolved presentation text. Stores and services carry resource IDs and arguments;
 * the UI resolves them in its current locale without suspending event reducers.
 * Raw is reserved for book content and messages supplied by an external service.
 */
sealed interface UiText {
    data class Resource(val id: StringResource, val args: List<Any> = emptyList()) : UiText
    data class Plural(val id: PluralStringResource, val quantity: Int, val args: List<Any> = emptyList()) : UiText
    data class Raw(val value: String) : UiText
    data class Joined(val parts: List<UiText>, val separator: StringResource) : UiText
}

fun textResource(id: StringResource, vararg args: Any): UiText = UiText.Resource(id, args.toList())

fun pluralResource(id: PluralStringResource, quantity: Int, vararg args: Any): UiText =
    UiText.Plural(id, quantity, args.toList())

/** Resource-bearing failures can cross platform/service boundaries without losing localization. */
open class UiTextException(val uiText: UiText, cause: Throwable? = null) :
    Exception(uiText.toString(), cause)

fun Throwable.asUiText(fallback: UiText): UiText = when (this) {
    is UiTextException -> uiText
    else -> fallback
}
