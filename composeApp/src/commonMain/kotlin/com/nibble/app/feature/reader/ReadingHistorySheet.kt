package com.nibble.app.feature.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.nibble.app.core.data.AppState
import com.nibble.app.core.data.Event
import com.nibble.app.core.design.Dimens
import com.nibble.app.core.design.HistoryDimens
import com.nibble.app.core.design.LocalNibbleColors
import com.nibble.app.core.design.LocalAppHaptics
import com.nibble.app.core.design.HapticCue
import com.nibble.app.core.design.LocalNibbleType
import com.nibble.app.core.design.ReaderColors
import com.nibble.app.core.design.ReaderDimens
import com.nibble.app.core.design.tap
import com.nibble.app.core.domain.Book
import com.nibble.app.core.domain.ReaderMode
import com.nibble.app.core.domain.ReadingHistoryEntry
import com.nibble.app.core.domain.ReadingJumpReason
import com.nibble.app.resources.*
import org.jetbrains.compose.resources.stringResource

/** A reserved layout row, so undo never covers prose, navigation or narration controls. */
@Composable
internal fun ReadingJumpBanner(audioActive: Boolean, onEvent: (Event) -> Unit) {
    val c = LocalNibbleColors.current
    val type = LocalNibbleType.current
    val background = if (audioActive) ReaderColors.audioBackground else c.card
    val foreground = if (audioActive) ReaderColors.audioSpokenText else c.ink
    val action = if (audioActive) ReaderColors.audioClay else c.clay
    Row(
        Modifier.fillMaxWidth().background(background)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = HistoryDimens.bannerHorizontalPadding, vertical = HistoryDimens.bannerVerticalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(Res.string.history_jump_notice),
            style = type.label,
            color = foreground,
            maxLines = HistoryDimens.bannerMessageMaxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Box(
            Modifier.defaultMinSize(minWidth = Dimens.touchMin, minHeight = Dimens.touchMin)
                .clip(RoundedCornerShape(ReaderDimens.actionCornerRadius))
                .tap { onEvent(Event.UndoReadingJump) }
                .padding(horizontal = HistoryDimens.undoHorizontalPadding, vertical = HistoryDimens.undoVerticalPadding),
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(Res.string.history_undo), style = type.label, fontWeight = FontWeight.Bold, color = action)
        }
        ReaderIconAction(Icons.Filled.History, stringResource(Res.string.history_open), action) { onEvent(Event.OpenReadingHistory) }
        ReaderIconAction(Icons.Filled.Close, stringResource(Res.string.history_dismiss_undo), foreground) { onEvent(Event.DismissReadingJump) }
    }
}

/** Prior bookmarks for the open book, in reverse chronological order. */
@Composable
internal fun ReadingHistorySheet(state: AppState, onEvent: (Event) -> Unit) {
    val haptics = LocalAppHaptics.current
    val reader = state.reader ?: return
    val book = state.bookOf(reader.bookId) ?: return
    val c = LocalNibbleColors.current
    val type = LocalNibbleType.current
    val entries = remember(state.readingHistory, book.id) {
        state.readingHistory.filter { it.position.bookId == book.id }.asReversed()
    }
    var confirmClear by rememberSaveable(book.id) { mutableStateOf(false) }
    val closeLabel = stringResource(Res.string.history_close)

    ReaderSheetHost(onDismiss = { onEvent(Event.CloseReadingHistory) }) { sheetModifier ->
        Column(
            sheetModifier
                .fillMaxHeight(HistoryDimens.sheetHeightFraction)
                .clip(RoundedCornerShape(topStart = ReaderDimens.sheetCornerRadius, topEnd = ReaderDimens.sheetCornerRadius))
                .background(c.card)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = HistoryDimens.sheetHorizontalPadding, vertical = HistoryDimens.sheetVerticalPadding),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(Res.string.history_title), style = type.title, color = c.ink, modifier = Modifier.weight(1f))
                ReaderIconAction(Icons.Filled.Close, closeLabel, c.inkFaint) { onEvent(Event.CloseReadingHistory) }
            }
            Text(stringResource(Res.string.history_book_detail, book.shortTitle), style = type.body, color = c.inkMuted)
            Spacer(Modifier.size(HistoryDimens.headerGap))
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(HistoryDimens.listItemGap),
            ) {
                if (entries.isEmpty()) {
                    item {
                        Text(stringResource(Res.string.history_empty), style = type.body, color = c.inkMuted, modifier = Modifier.padding(vertical = HistoryDimens.rowPadding))
                    }
                }
                items(entries, key = { it.id }) { entry ->
                    HistoryEntryRow(book, entry) { onEvent(Event.RestoreReadingHistory(entry.id)) }
                }
            }
            if (entries.isNotEmpty()) {
                TextButton(onClick = {
                    if (!confirmClear) {
                        confirmClear = true
                        haptics(HapticCue.TAP)
                    }
                }, modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = Dimens.touchMin)) {
                    Text(stringResource(Res.string.history_clear), style = type.label)
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(Res.string.history_clear_title)) },
            text = { Text(stringResource(Res.string.history_clear_message, book.shortTitle)) },
            confirmButton = {
                TextButton(onClick = { confirmClear = false; onEvent(Event.ClearReadingHistory) }) {
                    Text(stringResource(Res.string.history_clear_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    if (confirmClear) {
                        confirmClear = false
                        haptics(HapticCue.TAP)
                    }
                }) {
                    Text(stringResource(Res.string.history_clear_cancel))
                }
            },
        )
    }
}

@Composable
private fun HistoryEntryRow(book: Book, entry: ReadingHistoryEntry, onRestore: () -> Unit) {
    val c = LocalNibbleColors.current
    val type = LocalNibbleType.current
    val chapter = book.spine.firstOrNull { it.index == entry.position.spineIndex }
    val chapterTitle = chapter?.title ?: stringResource(Res.string.history_chapter_fallback, entry.position.spineIndex + 1)
    val (snippet, truncated) = remember(chapter?.plainText, entry.position.charOffset) {
        chapter?.plainText?.let { text ->
            val start = entry.position.charOffset.coerceIn(0, text.length)
            val end = (start + HistoryDimens.excerptMaxCharacters).coerceAtMost(text.length)
            text.substring(start, end).replace(Regex("\\s+"), " ").trim() to (end < text.length)
        } ?: ("" to false)
    }
    val preview = when {
        snippet.isBlank() -> stringResource(Res.string.history_excerpt_unavailable)
        truncated -> stringResource(Res.string.history_excerpt_truncated, snippet)
        else -> snippet
    }
    val reason = stringResource(when (entry.reason) {
        ReadingJumpReason.SEARCH_RESULT -> Res.string.history_reason_search
        ReadingJumpReason.SAVED_LINE -> Res.string.history_reason_saved_line
        ReadingJumpReason.CHAPTER -> Res.string.history_reason_chapter
        ReadingJumpReason.HISTORY -> Res.string.history_reason_history
    })
    val mode = stringResource(when (entry.mode) {
        ReaderMode.NIBBLES -> Res.string.reader_mode_nibbles
        ReaderMode.CHAPTER -> Res.string.reader_mode_chapter
        ReaderMode.FEED -> Res.string.reader_mode_feed
    })
    val returnLabel = stringResource(Res.string.history_return_action)
    val interaction = remember { MutableInteractionSource() }

    Column(
        Modifier.fillMaxWidth().defaultMinSize(minHeight = Dimens.touchMin)
            .clip(RoundedCornerShape(HistoryDimens.rowCornerRadius))
            .background(c.paperSunk)
            .border(HistoryDimens.rowBorderWidth, c.rule, RoundedCornerShape(HistoryDimens.rowCornerRadius))
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClickLabel = returnLabel, onClick = onRestore)
            .padding(HistoryDimens.rowPadding),
        verticalArrangement = Arrangement.spacedBy(HistoryDimens.rowContentGap),
    ) {
        Text(reason, style = type.label, color = c.clay)
        Text(chapterTitle, style = type.body, fontWeight = FontWeight.Bold, color = c.ink)
        Text(preview, style = type.proseTight, color = c.inkMuted, maxLines = HistoryDimens.excerptMaxLines, overflow = TextOverflow.Ellipsis)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(mode, style = type.label, color = c.inkFaint, modifier = Modifier.weight(1f))
            Text(stringResource(Res.string.history_return), style = type.label, color = c.clay)
            Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = c.clay, modifier = Modifier.size(ReaderDimens.toolbarIconSize))
        }
    }
}
