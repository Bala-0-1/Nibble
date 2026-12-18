package com.nibble.app.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WavingHand
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.font.FontWeight
import com.nibble.app.core.data.AppState
import com.nibble.app.core.data.Event
import com.nibble.app.core.data.Tab
import com.nibble.app.core.design.ClayButton
import com.nibble.app.core.design.Dimens
import com.nibble.app.core.design.Radii
import com.nibble.app.core.design.LibraryDimens
import com.nibble.app.core.design.LibraryTypography
import com.nibble.app.core.design.LibraryColors
import com.nibble.app.core.design.Kicker
import com.nibble.app.core.design.LocalNibbleColors
import com.nibble.app.core.design.LocalAppHaptics
import com.nibble.app.core.design.HapticCue
import com.nibble.app.core.design.LocalNibbleType
import com.nibble.app.core.design.StreakPill
import com.nibble.app.core.design.resolve
import com.nibble.app.core.design.tap
import com.nibble.app.core.domain.BookSearch
import com.nibble.app.LocalImportEpub
import com.nibble.app.LocalPostDrip
import com.nibble.app.LocalShareText
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow

import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.pluralStringResource
import com.nibble.app.resources.Res
import com.nibble.app.resources.home_abandoned_heading
import com.nibble.app.resources.shelf_format_pdf
import com.nibble.app.resources.shelf_format_epub
import com.nibble.app.resources.home_catch_up
import com.nibble.app.resources.home_chapter_label
import com.nibble.app.resources.home_drip_action
import com.nibble.app.resources.home_drip_title
import com.nibble.app.resources.home_goal_done
import com.nibble.app.resources.home_goal_progress
import com.nibble.app.resources.home_greeting_afternoon
import com.nibble.app.resources.home_greeting_evening
import com.nibble.app.resources.home_greeting_late
import com.nibble.app.resources.home_greeting_morning
import com.nibble.app.resources.home_hands_free_action
import com.nibble.app.resources.home_hands_free_title
import com.nibble.app.resources.home_listen_description
import com.nibble.app.resources.home_nibble_duration
import com.nibble.app.resources.home_nibble_position
import com.nibble.app.resources.home_paused_progress
import com.nibble.app.resources.home_read_action
import com.nibble.app.resources.home_see_all
import com.nibble.app.resources.home_share_action
import com.nibble.app.resources.home_share_message
import com.nibble.app.resources.home_share_streak
import com.nibble.app.resources.home_share_streak_zero
import com.nibble.app.resources.home_share_title
import com.nibble.app.resources.home_sneak_heading
import com.nibble.app.resources.home_today_goal
import com.nibble.app.resources.home_today_nibble
import com.nibble.app.resources.settings_account
import com.nibble.app.resources.settings_account_connect_drive
import com.nibble.app.resources.settings_account_sign_in
import com.nibble.app.resources.settings_account_sign_out
import com.nibble.app.resources.settings_account_synced
import com.nibble.app.resources.settings_account_web_description
import com.nibble.app.resources.settings_ago_days
import com.nibble.app.resources.settings_ago_hours
import com.nibble.app.resources.settings_ago_just_now
import com.nibble.app.resources.settings_ago_minutes
import com.nibble.app.resources.settings_daily_goal
import com.nibble.app.resources.settings_daily_goal_hint
import com.nibble.app.resources.settings_drive
import com.nibble.app.resources.settings_drive_connect
import com.nibble.app.resources.settings_drive_connected
import com.nibble.app.resources.settings_drive_description
import com.nibble.app.resources.settings_drive_disconnect
import com.nibble.app.resources.settings_drive_last_synced
import com.nibble.app.resources.settings_drive_not_synced
import com.nibble.app.resources.settings_drive_sync
import com.nibble.app.resources.settings_drive_syncing
import com.nibble.app.resources.settings_goal_minutes
import com.nibble.app.resources.settings_theme
import com.nibble.app.resources.settings_theme_dark
import com.nibble.app.resources.settings_theme_light
import com.nibble.app.resources.settings_theme_sunset
import com.nibble.app.resources.settings_theme_system
import com.nibble.app.resources.settings_title
import com.nibble.app.resources.settings_voice
import com.nibble.app.resources.settings_voice_dry
import com.nibble.app.resources.settings_voice_neutral
import com.nibble.app.resources.shelf_book_backing_up
import com.nibble.app.resources.shelf_book_finished
import com.nibble.app.resources.shelf_book_not_backed_up
import com.nibble.app.resources.shelf_book_resume
import com.nibble.app.resources.shelf_book_synced
import com.nibble.app.resources.shelf_book_unread
import com.nibble.app.resources.shelf_duration_hours_minutes
import com.nibble.app.resources.shelf_duration_minutes
import com.nibble.app.resources.shelf_import_subtitle
import com.nibble.app.resources.shelf_import_title
import com.nibble.app.resources.shelf_remove_cancel
import com.nibble.app.resources.shelf_remove_confirm
import com.nibble.app.resources.shelf_remove_message
import com.nibble.app.resources.shelf_remove_title
import com.nibble.app.resources.shelf_saved_lines
import com.nibble.app.resources.shelf_saved_lines_count
import com.nibble.app.resources.shelf_saved_lines_empty
import com.nibble.app.resources.shelf_search_clear
import com.nibble.app.resources.shelf_search_description
import com.nibble.app.resources.shelf_search_ellipsis
import com.nibble.app.resources.shelf_search_empty
import com.nibble.app.resources.shelf_search_hint
import com.nibble.app.resources.shelf_search_minimum
import com.nibble.app.resources.shelf_search_result_heading
import com.nibble.app.resources.shelf_search_results
import com.nibble.app.resources.shelf_subtitle
import com.nibble.app.resources.shelf_title

/** 2c — Home · today's nibble. */
@Composable
fun HomeTodayScreen(state: AppState, onEvent: (Event) -> Unit) {
    val c = LocalNibbleColors.current
    val type = LocalNibbleType.current
    // Today's nibble is derived from the primary book + its real resume point.
    val book = state.bookOf(state.selectedBookId) ?: state.books.firstOrNull() ?: return
    val pos = state.position(book.id)
    val spineIndex = pos?.spineIndex ?: book.spine.firstOrNull()?.index ?: 0
    val chapter = book.spine.firstOrNull { it.index == spineIndex } ?: book.spine.firstOrNull()
    val total = state.nibbleCount(book.id)
    val resumeIdx = state.resumeIndex(book.id)
    val chapterLabel = chapter?.let { stringResource(Res.string.home_chapter_label, it.index + 1, it.title) } ?: book.title
    val heroBg = LibraryColors.heroBackground(c)
    val heroOn = LibraryColors.heroText
    val heroMuted = LibraryColors.heroMutedText(c)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = Dimens.gutter, end = Dimens.gutter, top = LibraryDimens.pageHeaderInset, bottom = LibraryDimens.sectionGap),
    ) {
        // Greeting + streak — greeting is real (time of day), subtitle reflects real streak.
        val hour = com.nibble.app.core.domain.Time.hour()
        val greeting = when {
            hour < 12 -> stringResource(Res.string.home_greeting_morning)
            hour < 17 -> stringResource(Res.string.home_greeting_afternoon)
            hour < 22 -> stringResource(Res.string.home_greeting_evening)
            else -> stringResource(Res.string.home_greeting_late)
        }
        val subtitle = if (state.streak == 0)
            com.nibble.app.core.domain.Wit.homeSubZero.resolve(state.voice, rememberSaveable { kotlin.random.Random.nextInt(99) })
        else
            com.nibble.app.core.domain.Wit.homeSubStreak.resolve(state.voice, rememberSaveable { kotlin.random.Random.nextInt(99) }, state.streak)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(LibraryDimens.contentInset)) {
            Column(Modifier.weight(1f)) {
                Text(greeting, style = type.title, color = c.ink)
                Text(subtitle, color = c.inkFaint, fontSize = LibraryTypography.compactBody, modifier = Modifier.padding(top = LibraryDimens.captionGap))
            }
            StreakPill(state.streak)
        }
        Spacer(Modifier.size(LibraryDimens.cardInset))

        // Daily goal — real minutes read today against the goal set in You.
        val goalSecs = state.dailyGoalMinutes * 60
        val todaySecs = state.todaySeconds
        val goalFrac = (todaySecs.toFloat() / goalSecs.coerceAtLeast(1)).coerceIn(0f, 1f)
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(LibraryDimens.goalCardRadius)).background(c.card)
                .border(LibraryDimens.ruleThickness, c.rule, RoundedCornerShape(LibraryDimens.goalCardRadius)).padding(horizontal = LibraryDimens.rowHorizontalInset, vertical = LibraryDimens.listItemGap),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LibraryDimens.listItemGap),
        ) {
            Column(Modifier.weight(1f)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(Res.string.home_today_goal), color = c.inkFaint, fontSize = LibraryTypography.smallLabel, fontWeight = FontWeight.Medium)
                    Text(
                        if (todaySecs >= goalSecs) stringResource(Res.string.home_goal_done)
                        else stringResource(Res.string.home_goal_progress, todaySecs / 60, state.dailyGoalMinutes),
                        color = if (todaySecs >= goalSecs) c.moss else c.inkMuted,
                        fontSize = LibraryTypography.smallLabel, fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.size(LibraryDimens.relatedGap))
                Box(Modifier.fillMaxWidth().height(LibraryDimens.progressHeight).clip(RoundedCornerShape(LibraryDimens.progressRadius)).background(LibraryColors.progressTrack(c))) {
                    if (goalFrac > 0f) {
                        Box(Modifier.fillMaxWidth(goalFrac).height(LibraryDimens.progressHeight).clip(RoundedCornerShape(LibraryDimens.progressRadius)).background(if (todaySecs >= goalSecs) c.moss else c.clay))
                    }
                }
            }
        }
        Spacer(Modifier.size(Dimens.sectionGap))

        // Hero — today's nibble (dark feature card in both themes)
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(Radii.hero)).background(heroBg)
                .then(if (c.isDark) Modifier.border(LibraryDimens.ruleThickness, LibraryColors.heroOutline, RoundedCornerShape(Radii.hero)) else Modifier)
                .padding(LibraryDimens.spaciousCardInset),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LibraryDimens.badgeGap)) {
                Box(Modifier.size(LibraryDimens.statusDotSize).clip(RoundedCornerShape(LibraryDimens.progressRadius)).background(c.clay))
                Text(stringResource(Res.string.home_today_nibble), color = c.gold, style = type.kicker)
            }
            Spacer(Modifier.size(LibraryDimens.cardInset))
            Row(horizontalArrangement = Arrangement.spacedBy(LibraryDimens.cardInset)) {
                // mini cover — the real one when the book brought its own
                if (book.coverPath != null) {
                    com.nibble.app.core.design.CoverThumb(
                        imagePath = book.coverPath, ground = LibraryColors.heroCoverBackground(c),
                        modifier = Modifier.width(LibraryDimens.heroCoverWidth).height(LibraryDimens.heroCoverHeight).clip(RoundedCornerShape(LibraryDimens.compactActionRadius)),
                    )
                } else {
                    Column(
                        Modifier.width(LibraryDimens.heroCoverWidth).height(LibraryDimens.heroCoverHeight).clip(RoundedCornerShape(LibraryDimens.compactActionRadius))
                            .background(LibraryColors.heroCoverBackground(c)).padding(LibraryDimens.listItemGap),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Box(Modifier.width(LibraryDimens.coverRuleWidth).height(LibraryDimens.coverRuleThickness).background(c.clay))
                        Text(book.shortTitle, style = type.title.copy(fontSize = LibraryTypography.body, lineHeight = LibraryTypography.coverTitleLineHeight), color = if (c.isDark) c.paper else c.ink)
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(chapterLabel, style = type.title.copy(fontSize = LibraryTypography.heroTitle, lineHeight = LibraryTypography.heroLineHeight), color = heroOn)
                    Spacer(Modifier.size(LibraryDimens.badgeGap))
                    Text(book.blurb, color = heroMuted, fontSize = LibraryTypography.compactBody, style = type.body)
                    Spacer(Modifier.size(LibraryDimens.rowVerticalInset))
                    Row(horizontalArrangement = Arrangement.spacedBy(LibraryDimens.contentInset), verticalAlignment = Alignment.CenterVertically) {
                        MetaBit(Icons.Filled.Timer, stringResource(Res.string.home_nibble_duration), c.gold, heroMuted)
                        MetaBit(Icons.Filled.Layers, stringResource(Res.string.home_nibble_position, resumeIdx + 1, total), heroMuted, heroMuted)
                    }
                }
            }
            Spacer(Modifier.size(LibraryDimens.sectionGap))
            Row(horizontalArrangement = Arrangement.spacedBy(LibraryDimens.listItemGap), verticalAlignment = Alignment.CenterVertically) {
                ClayButton(
                    stringResource(Res.string.home_read_action),
                    onClick = { onEvent(Event.OpenReader(book.id)) },
                    leading = Icons.Filled.PlayArrow,
                    faceHeight = LibraryDimens.heroActionMinHeight,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    Modifier.size(LibraryDimens.listenTarget).clip(RoundedCornerShape(LibraryDimens.searchResultRadius))
                        .background(LibraryColors.listenBackground(c))
                        .tap { onEvent(Event.OpenReader(book.id)); onEvent(Event.HandoffToAudio) },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Headphones, stringResource(Res.string.home_listen_description, book.shortTitle), tint = c.gold, modifier = Modifier.size(LibraryDimens.iconSize)) }
            }
        }
        Spacer(Modifier.size(LibraryDimens.largeSectionGap))

        // Sneak it in
        Kicker(stringResource(Res.string.home_sneak_heading))
        Spacer(Modifier.size(LibraryDimens.listItemGap))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.cardGap)) {
            val postDrip = LocalPostDrip.current
            val share = LocalShareText.current
            SneakTile(Icons.Filled.Smartphone, stringResource(Res.string.home_drip_title), stringResource(Res.string.home_drip_action), c.moss, Modifier.weight(1f), onClick = postDrip)
            val streakBit = if (state.streak > 0) pluralStringResource(Res.plurals.home_share_streak, state.streak, state.streak)
            else stringResource(Res.string.home_share_streak_zero)
            val streakMessage = stringResource(Res.string.home_share_message, streakBit, book.title)
            SneakTile(Icons.Filled.WavingHand, stringResource(Res.string.home_share_title), stringResource(Res.string.home_share_action), c.inkFaint, Modifier.weight(1f), onClick = { share(streakMessage) })
            SneakTile(Icons.Filled.DirectionsCar, stringResource(Res.string.home_hands_free_title), stringResource(Res.string.home_hands_free_action), c.inkFaint, Modifier.weight(1f), onClick = { onEvent(Event.OpenReader(book.id)); onEvent(Event.HandoffToAudio) })
        }
        Spacer(Modifier.size(LibraryDimens.largeSectionGap))

        // Abandoned — real books you started, paused, and haven't finished.
        val abandoned = state.books.filter { b ->
            b.id != book.id && state.position(b.id) != null && !state.isFinished(b.id) &&
                state.resumeIndex(b.id) in 1 until state.nibbleCount(b.id).coerceAtLeast(1)
        }
        if (abandoned.isNotEmpty()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Kicker(stringResource(Res.string.home_abandoned_heading))
                Text(stringResource(Res.string.home_see_all), color = c.clay, fontSize = LibraryTypography.supportingText, fontWeight = FontWeight.Medium, modifier = Modifier.defaultMinSize(minHeight = Dimens.touchMin).tap { onEvent(Event.SelectTab(Tab.SHELF)) }.padding(horizontal = LibraryDimens.inlineGap, vertical = LibraryDimens.cardInset))
            }
            Spacer(Modifier.size(LibraryDimens.listItemGap))
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.cardGap)) {
                abandoned.forEach { b ->
                    val pct = ((state.resumeIndex(b.id) + 1) * 100 / state.nibbleCount(b.id).coerceAtLeast(1)).coerceIn(1, 99)
                    AbandonedRow(b.shortTitle, stringResource(Res.string.home_paused_progress, pct), pct, Color(b.coverGround), b.coverPath) { onEvent(Event.OpenReader(b.id)) }
                }
            }
            Spacer(Modifier.size(LibraryDimens.inlineGap))
        }
    }
}

@Composable
private fun MetaBit(icon: ImageVector, text: String, iconTint: Color, textColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LibraryDimens.detailGap)) {
        Icon(icon, null, tint = iconTint, modifier = Modifier.size(LibraryDimens.metadataIconSize))
        Text(text, color = textColor, fontSize = LibraryTypography.bookMetadata)
    }
}

@Composable
private fun SneakTile(icon: ImageVector, title: String, sub: String, subColor: Color, modifier: Modifier, onClick: () -> Unit = {}) {
    val c = LocalNibbleColors.current
    Column(
        modifier.defaultMinSize(minHeight = LibraryDimens.shortcutMinHeight).clip(RoundedCornerShape(Radii.card))
            .background(c.card).border(LibraryDimens.ruleThickness, c.rule, RoundedCornerShape(Radii.card)).tap(onClick = onClick).padding(horizontal = LibraryDimens.contentInset, vertical = LibraryDimens.rowHorizontalInset),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Icon(icon, null, tint = c.clay, modifier = Modifier.size(LibraryDimens.iconSize))
        Column {
            Text(title, color = c.ink, fontSize = LibraryTypography.compactBody, fontWeight = FontWeight.Bold, lineHeight = LibraryTypography.bookTitle)
            Text(sub, color = subColor, fontSize = LibraryTypography.shortcutCaption, fontWeight = if (subColor == c.moss) FontWeight.Medium else FontWeight.Normal, modifier = Modifier.padding(top = LibraryDimens.captionGap))
        }
    }
}

@Composable
private fun AbandonedRow(title: String, label: String, percent: Int, ground: Color, coverPath: String?, onClick: () -> Unit) {
    val c = LocalNibbleColors.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Radii.card)).background(c.card)
            .border(LibraryDimens.ruleThickness, c.rule, RoundedCornerShape(Radii.card)).tap(onClick = onClick).padding(horizontal = LibraryDimens.rowHorizontalInset, vertical = LibraryDimens.rowVerticalInset),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LibraryDimens.contentInset),
    ) {
        com.nibble.app.core.design.CoverThumb(
            imagePath = coverPath, ground = ground,
            modifier = Modifier.width(LibraryDimens.compactCoverWidth).height(Dimens.touchMin).clip(RoundedCornerShape(LibraryDimens.compactCoverRadius)),
        )
        Column(Modifier.weight(1f)) {
            Text(title, color = c.ink, fontSize = LibraryTypography.bodyEmphasis, fontWeight = FontWeight.Bold)
            Text(label, color = c.inkFaint, fontSize = LibraryTypography.smallLabel)
            Box(Modifier.fillMaxWidth().height(LibraryDimens.progressHeight).clip(RoundedCornerShape(LibraryDimens.progressRadius)).background(LibraryColors.progressTrack(c))) {
                Box(Modifier.fillMaxWidth(percent / 100f).height(LibraryDimens.progressHeight).clip(RoundedCornerShape(LibraryDimens.progressRadius)).background(c.clay))
            }
        }
        Text(stringResource(Res.string.home_catch_up), color = c.clay, fontSize = LibraryTypography.bookMetadata, fontWeight = FontWeight.Bold)
    }
}

/** Shelf tab — the real library: search inside every book, import, saved lines. */
@Composable
fun ShelfScreen(state: AppState, onEvent: (Event) -> Unit) {
    val haptics = LocalAppHaptics.current
    val c = LocalNibbleColors.current
    val type = LocalNibbleType.current
    val importEpub = LocalImportEpub.current
    val focusManager = LocalFocusManager.current
    val searchDescription = stringResource(Res.string.shelf_search_description)
    val searchEllipsis = stringResource(Res.string.shelf_search_ellipsis)
    var query by rememberSaveable { mutableStateOf("") }
    var removingBookId by rememberSaveable { mutableStateOf<String?>(null) }
    val removingBook = state.bookOf(removingBookId)
    if (removingBook != null) {
        AlertDialog(
            onDismissRequest = { removingBookId = null },
            title = { Text(stringResource(Res.string.shelf_remove_title, removingBook.shortTitle)) },
            text = { Text(stringResource(Res.string.shelf_remove_message)) },
            confirmButton = {
                TextButton(onClick = {
                    removingBookId = null
                    onEvent(Event.RemoveBook(removingBook.id))
                }) { Text(stringResource(Res.string.shelf_remove_confirm), color = c.clayPress) }
            },
            dismissButton = {
                TextButton(onClick = {
                    if (removingBookId != null) {
                        removingBookId = null
                        haptics(HapticCue.TAP)
                    }
                }) { Text(stringResource(Res.string.shelf_remove_cancel), color = c.inkMuted) }
            },
            containerColor = c.card,
            titleContentColor = c.ink,
            textContentColor = c.inkMuted,
        )
    }
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(Dimens.gutter)) {
        Text(stringResource(Res.string.shelf_title), style = type.display.copy(fontSize = LibraryTypography.screenTitle), color = c.ink)
        Text(stringResource(Res.string.shelf_subtitle), color = c.inkFaint, fontSize = LibraryTypography.body, modifier = Modifier.padding(top = LibraryDimens.detailGap, bottom = LibraryDimens.sectionGap))

        // Full-text search across every book on the shelf.
        Row(
            Modifier.fillMaxWidth().padding(bottom = LibraryDimens.contentInset).clip(RoundedCornerShape(LibraryDimens.controlCardRadius))
                .background(c.card).border(LibraryDimens.ruleThickness, c.rule, RoundedCornerShape(LibraryDimens.controlCardRadius))
                .padding(horizontal = LibraryDimens.rowHorizontalInset, vertical = LibraryDimens.contentInset),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LibraryDimens.listItemGap),
        ) {
            Icon(Icons.Filled.Search, null, tint = c.inkFaint, modifier = Modifier.size(LibraryDimens.smallIconSize))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) Text(stringResource(Res.string.shelf_search_hint), color = c.inkFaint, fontSize = LibraryTypography.input)
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    textStyle = type.body.copy(fontSize = LibraryTypography.input, color = c.ink),
                    cursorBrush = SolidColor(c.clay),
                    singleLine = true,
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
                    Icon(Icons.Filled.Close, stringResource(Res.string.shelf_search_clear), tint = c.inkFaint, modifier = Modifier.size(LibraryDimens.smallIconSize))
                }
            }
        }

        val hits = remember(query, state.books) { BookSearch.search(state.books, query) }
        if (query.trim().length >= 2) {
            Text(
                if (hits.isEmpty()) stringResource(Res.string.shelf_search_empty, query.trim())
                else pluralStringResource(Res.plurals.shelf_search_results, hits.size, hits.size),
                color = c.inkFaint, fontSize = LibraryTypography.compactBody, modifier = Modifier.padding(bottom = LibraryDimens.contentInset),
            )
            hits.forEach { hit ->
                Column(
                    Modifier.fillMaxWidth().padding(bottom = LibraryDimens.inlineGap).clip(RoundedCornerShape(LibraryDimens.searchResultRadius)).background(c.card)
                        .border(LibraryDimens.ruleThickness, c.rule, RoundedCornerShape(LibraryDimens.searchResultRadius))
                        .tap { focusManager.clearFocus(); onEvent(Event.OpenReaderAt(hit.bookId, hit.spineIndex, hit.charOffset)) }
                        .padding(LibraryDimens.contentInset),
                ) {
                    Kicker(stringResource(Res.string.shelf_search_result_heading, hit.bookTitle, hit.spineIndex + 1))
                    Spacer(Modifier.size(LibraryDimens.relatedGap))
                    val snippet = buildAnnotatedString {
                        append(searchEllipsis)
                        append(hit.snippet)
                        append(searchEllipsis)
                        val s = (hit.matchStart + searchEllipsis.length).coerceIn(0, hit.snippet.length + searchEllipsis.length)
                        val e = (hit.matchEnd + searchEllipsis.length).coerceIn(s, hit.snippet.length + searchEllipsis.length)
                        if (e > s) addStyle(SpanStyle(background = c.marker, color = c.ink), s, e)
                    }
                    Text(snippet, style = type.proseTight.copy(fontSize = LibraryTypography.bodyEmphasis, lineHeight = LibraryTypography.searchLineHeight), color = c.inkMuted)
                }
            }
            Spacer(Modifier.size(LibraryDimens.inlineGap))
            return@Column   // searching replaces the shelf list until cleared
        }

        if (query.isNotBlank()) {
            Text(stringResource(Res.string.shelf_search_minimum), color = c.inkFaint, fontSize = LibraryTypography.compactBody, modifier = Modifier.padding(bottom = LibraryDimens.contentInset))
        }

        Row(
            Modifier.fillMaxWidth().padding(bottom = LibraryDimens.listItemGap).clip(RoundedCornerShape(LibraryDimens.controlCardRadius))
                .background(c.clayWash).tap { importEpub() }.padding(LibraryDimens.cardInset),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LibraryDimens.rowVerticalInset),
        ) {
            Icon(Icons.Filled.Add, null, tint = c.clay, modifier = Modifier.size(LibraryDimens.importIconSize))
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.shelf_import_title), color = c.ink, fontSize = LibraryTypography.settingTitle, fontWeight = FontWeight.Bold)
                Text(stringResource(Res.string.shelf_import_subtitle), color = c.inkMuted, fontSize = LibraryTypography.supportingText)
            }
        }

        // Saved lines — the margin you actually kept.
        Row(
            Modifier.fillMaxWidth().padding(bottom = LibraryDimens.sectionGap).clip(RoundedCornerShape(LibraryDimens.controlCardRadius))
                .background(c.card).border(LibraryDimens.ruleThickness, c.rule, RoundedCornerShape(LibraryDimens.controlCardRadius))
                .tap { onEvent(Event.OpenSavedLines) }.padding(LibraryDimens.cardInset),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LibraryDimens.rowVerticalInset),
        ) {
            Icon(Icons.Filled.Favorite, null, tint = c.clay, modifier = Modifier.size(LibraryDimens.iconSize))
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.shelf_saved_lines), color = c.ink, fontSize = LibraryTypography.settingTitle, fontWeight = FontWeight.Bold)
                Text(
                    if (state.savedLines.isEmpty()) stringResource(Res.string.shelf_saved_lines_empty)
                    else pluralStringResource(Res.plurals.shelf_saved_lines_count, state.savedLines.size, state.savedLines.size),
                    color = c.inkMuted, fontSize = LibraryTypography.supportingText,
                )
            }
        }
        state.importError?.let { err ->
            Text(err.resolve(), color = c.clayPress, fontSize = LibraryTypography.compactBody, modifier = Modifier.padding(bottom = LibraryDimens.contentInset))
        }

        state.books.forEach { b ->
            val total = state.nibbleCount(b.id)
            val started = state.position(b.id) != null
            val finished = state.isFinished(b.id)
            val idx = state.resumeIndex(b.id)
            val imported = b.source == com.nibble.app.core.domain.BookSource.IMPORT
            Row(
                Modifier.fillMaxWidth().padding(bottom = LibraryDimens.listItemGap).clip(RoundedCornerShape(Radii.card)).background(c.card)
                    .border(LibraryDimens.ruleThickness, c.rule, RoundedCornerShape(Radii.card)).tap { onEvent(Event.OpenReader(b.id)) }.padding(LibraryDimens.rowHorizontalInset),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LibraryDimens.contentInset),
            ) {
                com.nibble.app.core.design.CoverThumb(
                    imagePath = b.coverPath, ground = Color(b.coverGround),
                    modifier = Modifier.width(LibraryDimens.shelfCoverWidth).height(LibraryDimens.shelfCoverHeight).clip(RoundedCornerShape(LibraryDimens.shelfCoverRadius)),
                )
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LibraryDimens.listItemGap)) {
                        Text(
                            b.shortTitle, color = c.ink, fontSize = LibraryTypography.bookTitle, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                        )
                        // Which reader a book opens in — PDFs go to the native page viewer,
                        // everything else (EPUB/text) to the nibble reader.
                        val formatLabel = stringResource(
                            if (b.format == com.nibble.app.core.domain.BookFormat.PDF) Res.string.shelf_format_pdf
                            else Res.string.shelf_format_epub,
                        )
                        com.nibble.app.core.design.Pill(formatLabel, bg = c.paperSunk, fg = c.inkMuted)
                    }
                    Text(b.author, color = c.inkFaint, fontSize = LibraryTypography.bookMetadata)
                    val meta = when {
                        finished -> pluralStringResource(Res.plurals.shelf_book_finished, total, total)
                        started -> stringResource(Res.string.shelf_book_resume, idx + 1, total)
                        else -> pluralStringResource(Res.plurals.shelf_book_unread, total, total, shelfDuration(total * 2 * 60))
                    }
                    Text(meta, color = if (finished) c.moss else c.inkMuted, fontSize = LibraryTypography.bookMetadata, fontWeight = if (finished) FontWeight.Medium else FontWeight.Normal, modifier = Modifier.padding(top = LibraryDimens.captionGap))
                    // Drive backup status — only meaningful for imported books, only when connected.
                    if (imported && state.drive != null) {
                        val (dot, label, tint) = when {
                            state.syncingBookId == b.id -> Triple(c.gold, stringResource(Res.string.shelf_book_backing_up), c.gold)
                            b.id in state.syncedBookIds -> Triple(c.mossLeaf, stringResource(Res.string.shelf_book_synced), c.moss)
                            else -> Triple(c.inkFaint, stringResource(Res.string.shelf_book_not_backed_up), c.inkFaint)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LibraryDimens.progressHeight), modifier = Modifier.padding(top = LibraryDimens.detailGap)) {
                            Box(Modifier.size(LibraryDimens.statusDotSize).clip(RoundedCornerShape(LibraryDimens.progressRadius)).background(dot))
                            Text(label, color = tint, fontSize = LibraryTypography.smallLabel, fontWeight = FontWeight.Medium)
                        }
                    }
                }
                if (imported) {
                    Icon(
                        Icons.Filled.Close, stringResource(Res.string.shelf_remove_confirm), tint = c.inkFaint,
                        modifier = Modifier.size(Dimens.touchMin).clip(RoundedCornerShape(LibraryDimens.iconButtonRadius))
                            .tap {
                                if (removingBookId != b.id) {
                                    removingBookId = b.id
                                    haptics(HapticCue.TAP)
                                }
                            }.padding(LibraryDimens.iconInset),
                    )
                }
            }
        }
    }
}

@Composable
fun YouScreen(state: AppState, onEvent: (Event) -> Unit) {
    val c = LocalNibbleColors.current
    val type = LocalNibbleType.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Dimens.gutter)) {
        Text(stringResource(Res.string.settings_title), style = type.display.copy(fontSize = LibraryTypography.screenTitle), color = c.ink)
        Spacer(Modifier.size(Dimens.sectionGap))
        SettingRow(stringResource(Res.string.settings_theme))
        ThemePicker(state, onEvent)
        Spacer(Modifier.size(LibraryDimens.cardInset))
        SettingRow(stringResource(Res.string.settings_voice))
        VoicePicker(state, onEvent)
        Spacer(Modifier.size(LibraryDimens.cardInset))
        SettingRow(stringResource(Res.string.settings_daily_goal))
        GoalPicker(state, onEvent)
        val c2 = LocalNibbleColors.current
        Text(
            stringResource(Res.string.settings_daily_goal_hint),
            color = c2.inkFaint, fontSize = LibraryTypography.bookMetadata, modifier = Modifier.padding(top = LibraryDimens.inlineGap),
        )
        Spacer(Modifier.size(Dimens.sectionGap))
        SettingRow(stringResource(Res.string.settings_account))
        AccountSection(state, onEvent)
        if (state.driveConfigured) {
            Spacer(Modifier.size(Dimens.sectionGap))
            SettingRow(stringResource(Res.string.settings_drive))
            DriveSection(state, onEvent)
        }
    }
}

/** Sync through the reader's OWN Drive (hidden app folder) — no server of ours. */
@Composable
private fun DriveSection(state: AppState, onEvent: (Event) -> Unit) {
    val c = LocalNibbleColors.current
    val tokens = state.drive
    if (tokens == null) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(LibraryDimens.controlCardRadius)).background(c.card)
                .border(LibraryDimens.ruleThickness, c.rule, RoundedCornerShape(LibraryDimens.controlCardRadius))
                .tap { onEvent(Event.ConnectDrive) }.padding(LibraryDimens.cardInset),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LibraryDimens.rowVerticalInset),
        ) {
            Icon(Icons.Filled.Cloud, null, tint = c.clay, modifier = Modifier.size(LibraryDimens.iconSize))
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.settings_drive_connect), color = c.ink, fontSize = LibraryTypography.settingTitle, fontWeight = FontWeight.Bold)
                Text(stringResource(Res.string.settings_drive_description), color = c.inkMuted, fontSize = LibraryTypography.supportingText)
            }
        }
        state.driveError?.let {
            Text(it.resolve(), color = c.clayPress, fontSize = LibraryTypography.supportingText, modifier = Modifier.padding(top = LibraryDimens.inlineGap))
        }
    } else {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(LibraryDimens.controlCardRadius)).background(c.card)
                .border(LibraryDimens.ruleThickness, c.rule, RoundedCornerShape(LibraryDimens.controlCardRadius)).padding(LibraryDimens.cardInset),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LibraryDimens.rowVerticalInset)) {
                Icon(Icons.Filled.Cloud, null, tint = c.moss, modifier = Modifier.size(LibraryDimens.iconSize))
                Column(Modifier.weight(1f)) {
                    Text(tokens.email ?: stringResource(Res.string.settings_drive_connected), color = c.ink, fontSize = LibraryTypography.settingTitle, fontWeight = FontWeight.Bold)
                    Text(
                        when {
                            state.driveBusy -> state.syncPhaseLabel?.resolve() ?: stringResource(Res.string.settings_drive_syncing)
                            state.lastSyncMillis > 0 -> stringResource(Res.string.settings_drive_last_synced, agoLabel(state.lastSyncMillis))
                            else -> stringResource(Res.string.settings_drive_not_synced)
                        },
                        color = c.inkMuted, fontSize = LibraryTypography.supportingText,
                    )
                }
            }
            state.driveNotice?.let {
                Text(it.resolve(), color = c.moss, fontSize = LibraryTypography.supportingText, modifier = Modifier.padding(top = LibraryDimens.inlineGap))
            }
            state.driveError?.let {
                Text(it.resolve(), color = c.clayPress, fontSize = LibraryTypography.supportingText, modifier = Modifier.padding(top = LibraryDimens.inlineGap))
            }
            Row(Modifier.fillMaxWidth().padding(top = LibraryDimens.detailGap)) {
                com.nibble.app.core.design.QuietButton(
                    if (state.driveBusy) stringResource(Res.string.settings_drive_syncing) else stringResource(Res.string.settings_drive_sync),
                    onClick = { if (!state.driveBusy) onEvent(Event.SyncNow) },
                    modifier = Modifier.weight(1f),
                )
                com.nibble.app.core.design.QuietButton(
                    stringResource(Res.string.settings_drive_disconnect),
                    onClick = { onEvent(Event.DisconnectDrive) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun agoLabel(millis: Long): String {
    val mins = ((com.nibble.app.core.domain.Time.nowMillis() - millis) / 60_000).coerceAtLeast(0)
    return when {
        mins < 1 -> stringResource(Res.string.settings_ago_just_now)
        mins < 60 -> pluralStringResource(Res.plurals.settings_ago_minutes, mins.toInt(), mins)
        mins < 48 * 60 -> pluralStringResource(Res.plurals.settings_ago_hours, (mins / 60).toInt(), mins / 60)
        else -> pluralStringResource(Res.plurals.settings_ago_days, (mins / (60 * 24)).toInt(), mins / (60 * 24))
    }
}

/** Signed out: an invitation, not a wall. Signed in: who you are, and the way out. */
@Composable
private fun AccountSection(state: AppState, onEvent: (Event) -> Unit) {
    val c = LocalNibbleColors.current
    val account = state.account
    if (account == null) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(LibraryDimens.controlCardRadius)).background(c.card)
                .border(LibraryDimens.ruleThickness, c.rule, RoundedCornerShape(LibraryDimens.controlCardRadius))
                .tap { onEvent(Event.OpenAuth) }.padding(LibraryDimens.cardInset),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LibraryDimens.rowVerticalInset),
        ) {
            Icon(Icons.Filled.Person, null, tint = c.clay, modifier = Modifier.size(LibraryDimens.iconSize))
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.settings_account_sign_in), color = c.ink, fontSize = LibraryTypography.settingTitle, fontWeight = FontWeight.Bold)
                Text(stringResource(Res.string.settings_account_web_description), color = c.inkMuted, fontSize = LibraryTypography.supportingText)
            }
        }
    } else {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(LibraryDimens.controlCardRadius)).background(c.card)
                .border(LibraryDimens.ruleThickness, c.rule, RoundedCornerShape(LibraryDimens.controlCardRadius)).padding(LibraryDimens.cardInset),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LibraryDimens.rowVerticalInset)) {
                Icon(Icons.Filled.Person, null, tint = c.moss, modifier = Modifier.size(LibraryDimens.iconSize))
                Column(Modifier.weight(1f)) {
                    Text(account.email, color = c.ink, fontSize = LibraryTypography.settingTitle, fontWeight = FontWeight.Bold)
                    Text(if (state.drive != null) stringResource(Res.string.settings_account_synced) else stringResource(Res.string.settings_account_connect_drive), color = c.inkMuted, fontSize = LibraryTypography.supportingText)
                }
            }
            com.nibble.app.core.design.QuietButton(stringResource(Res.string.settings_account_sign_out), onClick = { onEvent(Event.SignOut) })
        }
    }
}

private val GOAL_OPTIONS = listOf(5, 10, 15, 20)

@Composable
private fun GoalPicker(state: AppState, onEvent: (Event) -> Unit) {
    com.nibble.app.core.design.SegmentedControl(
        options = GOAL_OPTIONS.map { pluralStringResource(Res.plurals.settings_goal_minutes, it, it) },
        selectedIndex = GOAL_OPTIONS.indexOf(state.dailyGoalMinutes).coerceAtLeast(0),
        onSelect = { onEvent(Event.SetDailyGoal(GOAL_OPTIONS[it])) },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun SettingRow(label: String) {
    Kicker(label, Modifier.padding(bottom = LibraryDimens.listItemGap))
}

@Composable
private fun ThemePicker(state: AppState, onEvent: (Event) -> Unit) {
    com.nibble.app.core.design.SegmentedControl(
        options = listOf(stringResource(Res.string.settings_theme_system), stringResource(Res.string.settings_theme_light), stringResource(Res.string.settings_theme_dark), stringResource(Res.string.settings_theme_sunset)),
        selectedIndex = state.theme.ordinal,
        onSelect = { onEvent(Event.SetTheme(com.nibble.app.core.domain.ThemeChoice.entries[it])) },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun VoicePicker(state: AppState, onEvent: (Event) -> Unit) {
    com.nibble.app.core.design.SegmentedControl(
        options = listOf(stringResource(Res.string.settings_voice_dry), stringResource(Res.string.settings_voice_neutral)),
        selectedIndex = state.voice.ordinal,
        onSelect = { onEvent(Event.SetVoice(com.nibble.app.core.domain.Voice.entries[it])) },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun shelfDuration(seconds: Int): String {
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    return if (hours > 0) stringResource(Res.string.shelf_duration_hours_minutes, hours, minutes)
    else stringResource(Res.string.shelf_duration_minutes, minutes)
}
