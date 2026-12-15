package com.nibble.app.feature.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.nibble.app.LocalImportEpub
import com.nibble.app.core.data.AppState
import com.nibble.app.core.data.Event
import com.nibble.app.core.design.BookCover
import com.nibble.app.core.design.AccountDimens
import com.nibble.app.core.design.AccountTypography
import com.nibble.app.core.design.Dimens
import com.nibble.app.core.design.ClayButton
import com.nibble.app.core.design.LocalNibbleColors
import com.nibble.app.core.design.LocalAppHaptics
import com.nibble.app.core.design.HapticCue
import com.nibble.app.core.design.LocalNibbleType
import com.nibble.app.core.design.QuietButton
import com.nibble.app.core.design.SegmentedControl
import com.nibble.app.core.domain.BookSource
import com.nibble.app.core.design.resolve
import com.nibble.app.core.design.durationText
import com.nibble.app.core.domain.Wit
import kotlin.random.Random
import com.nibble.app.resources.*
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.pluralStringResource

/** Choose a bundled book or import one before opening the reader. */
@Composable
fun PickBookScreen(state: AppState, onEvent: (Event) -> Unit) {
    val haptics = LocalAppHaptics.current
    val c = LocalNibbleColors.current
    val type = LocalNibbleType.current
    val importBook = LocalImportEpub.current
    var library by rememberSaveable { mutableStateOf(0) }
    val curated = state.books.filter { it.source == BookSource.CATALOG }
    val imported = state.books.filter { it.source == BookSource.IMPORT }
    val books = if (library == 0) curated else imported
    val selectedBook = books.firstOrNull { it.id == state.selectedBookId } ?: books.firstOrNull()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = AccountDimens.pageInset, end = AccountDimens.pageInset, top = AccountDimens.pickerTopInset, bottom = Dimens.gutter),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            IconButton(onClick = { onEvent(Event.Back) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.onboarding_back), tint = c.ink, modifier = Modifier.size(AccountDimens.iconSize))
            }
            Text(stringResource(Res.string.onboarding_first_book), color = c.inkFaint, fontSize = AccountTypography.finePrint, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.size(AccountDimens.supportingGap))
        Text(stringResource(Res.string.onboarding_pick_title), style = type.display.copy(fontSize = AccountTypography.pickerTitle, lineHeight = AccountTypography.pickerLineHeight), color = c.ink)
        Spacer(Modifier.size(AccountDimens.titleDescriptionGap))
        Text(
            Wit.pickSub.resolve(state.voice, remember { Random.nextInt(99) }),
            color = c.inkMuted, fontSize = AccountTypography.secondaryBody, style = type.body,
        )
        Spacer(Modifier.size(AccountDimens.blockGap))
        SegmentedControl(
            listOf(
                stringResource(Res.string.onboarding_curated_count, curated.size),
                stringResource(Res.string.onboarding_imported_count, imported.size),
            ),
            selectedIndex = library,
            onSelect = {
                if (library != it) {
                    library = it
                    haptics(HapticCue.SELECTION)
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.size(AccountDimens.blockGap))

        if (library == 1) {
            QuietButton(stringResource(Res.string.onboarding_import), onClick = {
                onEvent(Event.ClearImportError)
                importBook()
            })
            Spacer(Modifier.size(AccountDimens.supportingGap))
        }

        state.importError?.let { message ->
            Text(message.resolve(), color = c.clayPress, fontSize = AccountTypography.supporting, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            QuietButton(stringResource(Res.string.onboarding_dismiss), onClick = { onEvent(Event.ClearImportError) })
            Spacer(Modifier.size(AccountDimens.supportingGap))
        }

        if (books.isEmpty()) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AccountDimens.cardRadius))
                    .background(c.card).border(AccountDimens.borderWidth, c.rule, RoundedCornerShape(AccountDimens.cardRadius)).padding(Dimens.gutter),
                verticalArrangement = Arrangement.spacedBy(AccountDimens.brandGap),
            ) {
                Text(stringResource(Res.string.onboarding_empty_title), style = type.title, color = c.ink)
                Text(
                    stringResource(Res.string.onboarding_empty_description),
                    color = c.inkMuted, fontSize = AccountTypography.secondaryBody,
                )
            }
        } else {
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(AccountDimens.controlGap)) {
                books.chunked(2).forEach { rowBooks ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AccountDimens.controlGap)) {
                        rowBooks.forEach { book ->
                            val selected = book.id == selectedBook?.id
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(AccountDimens.coverRadius))
                                    .selectable(selected = selected, role = Role.RadioButton) {
                                        onEvent(Event.SelectBook(book.id))
                                    },
                            ) {
                                Box(
                                    Modifier.fillMaxWidth()
                                        .border(if (selected) AccountDimens.selectedCoverBorder else AccountDimens.borderWidth, if (selected) c.clay else c.rule, RoundedCornerShape(AccountDimens.coverRadius))
                                        .padding(AccountDimens.coverInset),
                                ) {
                                    BookCover(
                                        title = book.title,
                                        author = book.author,
                                        ground = Color(book.coverGround),
                                        accent = Color(book.coverAccent),
                                        onColor = Color(book.onCover),
                                        imagePath = book.coverPath,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    if (selected) {
                                        Box(
                                            Modifier.align(Alignment.TopEnd).padding(AccountDimens.selectionBadgeInset).size(AccountDimens.selectionBadgeSize)
                                                .clip(CircleShape).background(c.clay)
                                                .border(AccountDimens.selectionBorder, c.paper, CircleShape),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(Icons.Filled.Check, null, tint = c.onClay, modifier = Modifier.size(AccountDimens.selectionIconSize))
                                        }
                                    }
                                }
                                Text(
                                    pluralStringResource(
                                        Res.plurals.onboarding_book_nibbles,
                                        state.nibbleCount(book.id),
                                        state.nibbleCount(book.id),
                                        durationText(state.durationSeconds(book.id)),
                                    ),
                                    color = c.inkFaint, fontSize = AccountTypography.finePrint,
                                    modifier = Modifier.padding(top = AccountDimens.captionGap, start = AccountDimens.captionInset, end = AccountDimens.captionInset, bottom = AccountDimens.captionInset),
                                )
                            }
                        }
                        if (rowBooks.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        Spacer(Modifier.size(AccountDimens.actionGap))
        ClayButton(
            selectedBook?.let { stringResource(Res.string.onboarding_start_with, it.shortTitle) } ?: stringResource(Res.string.onboarding_choose_book),
            onClick = {
                selectedBook?.let {
                    onEvent(Event.SelectBook(it.id))
                    onEvent(Event.StartWithBook)
                }
            },
            enabled = selectedBook != null,
            trailing = Icons.AutoMirrored.Filled.ArrowForward,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
