package com.nibble.app.feature.lines

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.font.FontWeight
import com.nibble.app.LocalShareText
import com.nibble.app.core.data.AppState
import com.nibble.app.core.data.Event
import com.nibble.app.core.domain.ReadingJumpReason
import com.nibble.app.core.design.Dimens
import com.nibble.app.core.design.Radii
import com.nibble.app.core.design.LibraryDimens
import com.nibble.app.core.design.LibraryTypography
import com.nibble.app.core.design.Kicker
import com.nibble.app.core.design.LocalNibbleColors
import com.nibble.app.core.design.LocalAppHaptics
import com.nibble.app.core.design.HapticCue
import com.nibble.app.core.design.LocalNibbleType
import com.nibble.app.core.design.tap

import org.jetbrains.compose.resources.stringResource
import com.nibble.app.resources.Res
import com.nibble.app.resources.lines_back
import com.nibble.app.resources.lines_book_fallback
import com.nibble.app.resources.lines_chapter_label
import com.nibble.app.resources.lines_count
import com.nibble.app.resources.lines_delete_description
import com.nibble.app.resources.lines_empty
import com.nibble.app.resources.lines_quotation
import com.nibble.app.resources.lines_remove_cancel
import com.nibble.app.resources.lines_remove_confirm
import com.nibble.app.resources.lines_remove_title
import com.nibble.app.resources.lines_removed_book
import com.nibble.app.resources.lines_search_clear
import com.nibble.app.resources.lines_search_description
import com.nibble.app.resources.lines_search_empty
import com.nibble.app.resources.lines_search_hint
import com.nibble.app.resources.lines_share_description
import com.nibble.app.resources.lines_share_message
import com.nibble.app.resources.lines_subtitle
import com.nibble.app.resources.lines_title

/** Lines the reader chose to keep — grouped by book, searchable. Tap to reopen there (§7). */
@Composable
fun SavedLinesScreen(state: AppState, onEvent: (Event) -> Unit) {
    val haptics = LocalAppHaptics.current
    val c = LocalNibbleColors.current
    val type = LocalNibbleType.current
    val share = LocalShareText.current
    val focusManager = LocalFocusManager.current
    val searchDescription = stringResource(Res.string.lines_search_description)
    var query by rememberSaveable { mutableStateOf("") }
    var deletingLineId by rememberSaveable { mutableStateOf<Long?>(null) }
    val deletingLine = state.savedLines.firstOrNull { it.id == deletingLineId }
    if (deletingLine != null) {
        AlertDialog(
            onDismissRequest = { deletingLineId = null },
            title = { Text(stringResource(Res.string.lines_remove_title)) },
            text = { Text(stringResource(Res.string.lines_quotation, deletingLine.text)) },
            confirmButton = {
                TextButton(onClick = {
                    deletingLineId = null
                    onEvent(Event.DeleteSavedLine(deletingLine.id))
                }) { Text(stringResource(Res.string.lines_remove_confirm), color = c.clayPress) }
            },
            dismissButton = {
                TextButton(onClick = {
                    if (deletingLineId != null) {
                        deletingLineId = null
                        haptics(HapticCue.TAP)
                    }
                }) { Text(stringResource(Res.string.lines_remove_cancel), color = c.inkMuted) }
            },
            containerColor = c.card,
            titleContentColor = c.ink,
            textContentColor = c.inkMuted,
        )
    }
    val q = query.trim()

    // Filter by line text or book title, then group by book.
    val filtered = state.savedLines.filter { line ->
        if (q.isEmpty()) return@filter true
        line.text.contains(q, ignoreCase = true) ||
            (state.bookOf(line.bookId)?.shortTitle?.contains(q, ignoreCase = true) == true)
    }
    // Group ordered by most-recently-saved book first; lines within a book in reading order.
    val groups = filtered.groupBy { it.bookId }.entries
        .sortedByDescending { entry -> entry.value.maxOf { it.savedAt } }
        .map { it.key to it.value.sortedWith(compareBy({ l -> l.spineIndex }, { l -> l.startChar })) }

    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(Dimens.gutter)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LibraryDimens.listItemGap)) {
            Box(Modifier.size(Dimens.touchMin).tap { focusManager.clearFocus(); onEvent(Event.Back) }, contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.lines_back), tint = c.inkFaint, modifier = Modifier.size(LibraryDimens.iconSize))
            }
            Text(stringResource(Res.string.lines_title), style = type.display.copy(fontSize = LibraryTypography.screenTitle), color = c.ink)
        }
        Text(
            if (state.savedLines.isEmpty()) stringResource(Res.string.lines_empty)
            else stringResource(Res.string.lines_subtitle),
            color = c.inkFaint, fontSize = LibraryTypography.body, modifier = Modifier.padding(top = LibraryDimens.detailGap, bottom = LibraryDimens.cardInset),
        )

        // Keep search available while filtering, even if a removal empties the list.
        if (state.savedLines.isNotEmpty() || query.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().padding(bottom = LibraryDimens.cardInset).clip(RoundedCornerShape(LibraryDimens.controlCardRadius))
                    .background(c.card).border(LibraryDimens.ruleThickness, c.rule, RoundedCornerShape(LibraryDimens.controlCardRadius))
                    .padding(horizontal = LibraryDimens.rowHorizontalInset, vertical = LibraryDimens.contentInset),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LibraryDimens.listItemGap),
            ) {
                Icon(Icons.Filled.Search, null, tint = c.inkFaint, modifier = Modifier.size(LibraryDimens.smallIconSize))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text(stringResource(Res.string.lines_search_hint), color = c.inkFaint, fontSize = LibraryTypography.input)
                    BasicTextField(
                        value = query, onValueChange = { query = it },
                        textStyle = type.body.copy(fontSize = LibraryTypography.input, color = c.ink),
                        cursorBrush = SolidColor(c.clay), singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = searchDescription },
                    )
                }
                if (query.isNotEmpty()) {
                    Box(Modifier.size(Dimens.touchMin).tap {
                        if (query.isNotEmpty()) {
                            query = ""
                            haptics(HapticCue.TAP)
                        }
                    }, contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Close, stringResource(Res.string.lines_search_clear), tint = c.inkFaint, modifier = Modifier.size(LibraryDimens.smallIconSize))
                    }
                }
            }
        }

        if (groups.isEmpty() && q.isNotEmpty()) {
            Text(stringResource(Res.string.lines_search_empty, q), color = c.inkFaint, fontSize = LibraryTypography.compactBody)
        }

        groups.forEach { (bookId, bookLines) ->
            val book = state.bookOf(bookId)
            Row(
                Modifier.fillMaxWidth().padding(top = LibraryDimens.detailGap, bottom = LibraryDimens.inlineGap),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LibraryDimens.inlineGap),
            ) {
                Kicker(book?.shortTitle ?: stringResource(Res.string.lines_removed_book))
                Box(Modifier.size(LibraryDimens.separatorDotSize).clip(RoundedCornerShape(LibraryDimens.separatorDotRadius)).background(c.rule))
                Text(stringResource(Res.string.lines_count, bookLines.size), color = c.inkFaint, fontSize = LibraryTypography.smallLabel, fontWeight = FontWeight.Bold)
            }
            bookLines.forEach { line ->
                val shareMessage = stringResource(Res.string.lines_share_message, line.text, book?.title ?: stringResource(Res.string.lines_book_fallback))
                Column(
                    Modifier.fillMaxWidth().padding(bottom = LibraryDimens.listItemGap).clip(RoundedCornerShape(Radii.card))
                        .background(c.card).border(LibraryDimens.ruleThickness, c.rule, RoundedCornerShape(Radii.card))
                        .tap(enabled = book != null) { focusManager.clearFocus(); onEvent(Event.OpenReaderAt(line.bookId, line.spineIndex, line.startChar, ReadingJumpReason.SAVED_LINE)) }
                        .padding(LibraryDimens.cardInset),
                ) {
                    Text(stringResource(Res.string.lines_quotation, line.text), style = type.proseTight, color = c.ink)
                    Spacer(Modifier.size(LibraryDimens.listItemGap))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Kicker(stringResource(Res.string.lines_chapter_label, line.spineIndex + 1), Modifier.weight(1f))
                        Icon(
                            Icons.Filled.Share, stringResource(Res.string.lines_share_description), tint = c.inkFaint,
                            modifier = Modifier.size(Dimens.touchMin).clip(RoundedCornerShape(LibraryDimens.compactActionRadius))
                                .tap { share(shareMessage) }
                                .padding(LibraryDimens.iconInset),
                        )
                        Icon(
                            Icons.Filled.Close, stringResource(Res.string.lines_delete_description), tint = c.inkFaint,
                            modifier = Modifier.size(Dimens.touchMin).clip(RoundedCornerShape(LibraryDimens.compactActionRadius))
                                .tap {
                                    if (deletingLineId != line.id) {
                                        deletingLineId = line.id
                                        haptics(HapticCue.TAP)
                                    }
                                }
                                .padding(LibraryDimens.iconInset),
                        )
                    }
                }
            }
            Spacer(Modifier.size(LibraryDimens.relatedGap))
        }
    }
}
