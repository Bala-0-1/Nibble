package com.nibble.app.feature.reader

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import com.nibble.app.core.data.AppState
import com.nibble.app.core.data.Event
import com.nibble.app.core.design.Kicker
import com.nibble.app.core.design.LocalNibbleColors
import com.nibble.app.core.design.LocalAppHaptics
import com.nibble.app.core.design.HapticCue
import com.nibble.app.core.design.LocalNibbleType
import com.nibble.app.core.design.SegmentedControl
import com.nibble.app.core.design.tap
import com.nibble.app.core.design.Dimens
import com.nibble.app.core.design.ReaderColors
import com.nibble.app.core.design.ReaderDimens
import com.nibble.app.core.design.ReaderTypography
import com.nibble.app.core.domain.ReaderInk
import com.nibble.app.core.domain.ReaderMode
import com.nibble.app.resources.*
import org.jetbrains.compose.resources.stringResource

/** 2e — Reader · controls + audio handoff (bottom sheet). */
@Composable
fun ReaderControlsSheet(state: AppState, onEvent: (Event) -> Unit) {
    val haptics = LocalAppHaptics.current
    val c = LocalNibbleColors.current
    val type = LocalNibbleType.current
    val r = state.reader ?: return
    var textScaleGestureStart by remember { mutableStateOf<Float?>(null) }
    var textScaleGestureEnd by remember { mutableStateOf(state.textScale) }
    val textSizeDescription = stringResource(Res.string.reader_text_size_description)
    val textSizePercent = stringResource(Res.string.reader_text_size_percent, (state.textScale * 100).toInt())

    ReaderSheetHost(onDismiss = { onEvent(Event.CloseControls) }) { sheetModifier ->
        Column(
            sheetModifier
                .clip(RoundedCornerShape(topStart = ReaderDimens.sheetCornerRadius, topEnd = ReaderDimens.sheetCornerRadius))
                .background(c.card)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.gutter, vertical = ReaderDimens.controlsSheetVerticalPadding),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).width(ReaderDimens.sheetHandleWidth).height(ReaderDimens.sheetHandleHeight).clip(RoundedCornerShape(ReaderDimens.sheetHandleCornerRadius)).background(c.rule))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(Res.string.reader_controls_title), style = type.title, color = c.ink, modifier = Modifier.weight(1f))
                ReaderIconAction(Icons.Filled.Close, stringResource(Res.string.reader_close_controls), c.inkFaint) { onEvent(Event.CloseControls) }
            }
            Spacer(Modifier.size(ReaderDimens.contentGap))

            // Hand off to audio
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(ReaderDimens.handoffCornerRadius)).background(c.ink)
                    .tap { onEvent(Event.HandoffToAudio) }.padding(ReaderDimens.handoffPadding),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ReaderDimens.handoffGap),
            ) {
                Box(Modifier.size(ReaderDimens.handoffBadgeSize).clip(CircleShape).background(c.clay), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Headphones, null, tint = c.onClay, modifier = Modifier.size(ReaderDimens.handoffIconSize))
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(Res.string.reader_audio_handoff), color = c.paper, fontSize = ReaderTypography.handoffTitleSize, fontWeight = FontWeight.Bold)
                    Text(stringResource(Res.string.reader_audio_handoff_detail), color = c.paper.copy(alpha = ReaderColors.handoffDetailAlpha), fontSize = ReaderTypography.metadataSize)
                }
            }
            Spacer(Modifier.size(ReaderDimens.handoffBottomGap))

            Kicker(stringResource(Res.string.reader_text_size))
            Spacer(Modifier.size(ReaderDimens.selectedChapterDotSize))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ReaderDimens.textSizePreviewGap)) {
                Text(stringResource(Res.string.reader_font_sample), style = type.title.copy(fontSize = ReaderTypography.smallTextPreviewSize), color = c.inkFaint)
                Slider(
                    value = (state.textScale - ReaderTypography.minimumTextScale) / ReaderTypography.textScaleRange,
                    onValueChange = {
                        if (textScaleGestureStart == null) textScaleGestureStart = state.textScale
                        val scale = ReaderTypography.minimumTextScale + it * ReaderTypography.textScaleRange
                        textScaleGestureEnd = scale
                        onEvent(Event.SetTextScale(scale))
                    },
                    onValueChangeFinished = {
                        val start = textScaleGestureStart
                        textScaleGestureStart = null
                        if (start != null && kotlin.math.abs(start - textScaleGestureEnd) > 0.001f) haptics(HapticCue.SELECTION)
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = c.clay,
                        activeTrackColor = c.clay,
                        inactiveTrackColor = ReaderColors.inactiveSliderTrack(c),
                    ),
                    modifier = Modifier.weight(1f).semantics {
                        contentDescription = textSizeDescription
                        stateDescription = textSizePercent
                    },
                )
                Text(stringResource(Res.string.reader_font_sample), style = type.title.copy(fontSize = ReaderTypography.largeTextPreviewSize), color = c.ink)
            }
            Spacer(Modifier.size(ReaderDimens.contentGap))

            // Reading-text colour — swatches read against the live paper so the choice is literal.
            Kicker(stringResource(Res.string.reader_text_colour))
            Spacer(Modifier.size(ReaderDimens.selectedChapterDotSize))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ReaderDimens.textSizePreviewGap)) {
                ReaderInk.entries.forEach { mode ->
                    val selected = state.readerInk == mode
                    val label = when (mode) {
                        ReaderInk.CREAM -> stringResource(Res.string.reader_ink_cream)
                        ReaderInk.CRISP -> stringResource(Res.string.reader_ink_crisp)
                        ReaderInk.SEPIA -> stringResource(Res.string.reader_ink_sepia)
                        ReaderInk.GREY -> stringResource(Res.string.reader_ink_grey)
                    }
                    Column(
                        Modifier.weight(1f)
                            .clip(RoundedCornerShape(ReaderDimens.controlsCardCornerRadius))
                            .background(if (selected) c.clayWash else c.paperSunk)
                            .semantics { this.selected = selected }
                            .tap { if (!selected) { onEvent(Event.SetReaderInk(mode)); haptics(HapticCue.SELECTION) } }
                            .padding(vertical = ReaderDimens.chapterRowVerticalPadding),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(ReaderDimens.selectedChapterDotSize),
                    ) {
                        Box(
                            Modifier.size(ReaderDimens.handoffBadgeSize).clip(CircleShape).background(c.paper),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Aa", style = type.title.copy(fontSize = ReaderTypography.smallTextPreviewSize), color = ReaderColors.ink(mode, c))
                        }
                        Text(label, style = type.label, color = if (selected) c.ink else c.inkMuted, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
            Spacer(Modifier.size(ReaderDimens.contentGap))

            Kicker(stringResource(Res.string.reader_mode))
            Spacer(Modifier.size(ReaderDimens.selectedChapterDotSize))
            SegmentedControl(
                options = listOf(stringResource(Res.string.reader_mode_nibbles), stringResource(Res.string.reader_mode_chapter), stringResource(Res.string.reader_mode_feed)),
                selectedIndex = r.mode.ordinal,
                onSelect = { onEvent(Event.SetMode(ReaderMode.entries[it])); onEvent(Event.CloseControls) },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.size(ReaderDimens.sectionGap))

            Row(
                Modifier.fillMaxWidth().defaultMinSize(minHeight = Dimens.touchMin)
                    .clip(RoundedCornerShape(ReaderDimens.controlsCardCornerRadius)).background(c.paperSunk)
                    .tap { onEvent(Event.OpenReadingHistory) }.padding(ReaderDimens.controlsCardHorizontalPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ReaderDimens.chapterRowGap),
            ) {
                Icon(Icons.Filled.History, null, tint = c.clay, modifier = Modifier.size(ReaderDimens.toolbarIconSize))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(Res.string.history_title), style = type.body, fontWeight = FontWeight.Bold, color = c.ink)
                    Text(stringResource(Res.string.history_controls_detail), style = type.label, color = c.inkMuted)
                }
            }
            Spacer(Modifier.size(ReaderDimens.sectionGap))

            // Chapters — jump anywhere; the position stays canonical (§7).
            val book = state.bookOf(r.bookId)
            val currentSpine = state.position(r.bookId)?.spineIndex
            if (book != null && book.spine.size > 1) {
                Kicker(stringResource(Res.string.reader_chapters))
                Spacer(Modifier.size(ReaderDimens.selectedChapterDotSize))
                Column(
                    Modifier.fillMaxWidth().heightIn(max = ReaderDimens.chapterListMaxHeight)
                        .clip(RoundedCornerShape(ReaderDimens.controlsCardCornerRadius)).background(c.paperSunk)
                        .verticalScroll(rememberScrollState()),
                ) {
                    book.spine.forEachIndexed { ordinal, ch ->
                        val here = ch.index == currentSpine
                        Row(
                            Modifier.fillMaxWidth().defaultMinSize(minHeight = Dimens.touchMin)
                                .semantics { selected = here }.tap { onEvent(Event.GoToChapter(ch.index)) }
                                .padding(horizontal = ReaderDimens.controlsCardHorizontalPadding, vertical = ReaderDimens.chapterRowVerticalPadding),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(ReaderDimens.chapterRowGap),
                        ) {
                            Text(
                                stringResource(Res.string.reader_ordinal, ordinal + 1), color = if (here) c.clay else c.inkFaint,
                                fontSize = ReaderTypography.metadataSize, fontWeight = FontWeight.Bold, modifier = Modifier.width(ReaderDimens.chapterNumberWidth),
                            )
                            Text(
                                ch.title, color = if (here) c.ink else c.inkMuted, fontSize = ReaderTypography.secondaryBodySize,
                                fontWeight = if (here) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                            )
                            if (here) Box(Modifier.size(ReaderDimens.selectedChapterDotSize).clip(CircleShape).background(c.clay))
                        }
                    }
                }
                Spacer(Modifier.size(ReaderDimens.sectionGap))
            }

            // Nag row
            Row(
                Modifier.fillMaxWidth().heightIn(min = ReaderDimens.reminderMinHeight).clip(RoundedCornerShape(ReaderDimens.controlsCardCornerRadius)).background(c.paperSunk).padding(horizontal = ReaderDimens.controlsCardHorizontalPadding),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ReaderDimens.chapterRowGap)) {
                    Icon(Icons.Filled.NotificationsActive, null, tint = c.clay, modifier = Modifier.size(ReaderDimens.reminderIconSize))
                    Text(stringResource(Res.string.reader_reminders), color = c.ink, fontSize = ReaderTypography.reminderLabelSize, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f).padding(vertical = ReaderDimens.reminderLabelVerticalPadding))
                }
                NibbleToggle(on = state.nagEnabled, label = stringResource(Res.string.reader_reminders)) { onEvent(Event.ToggleNag) }
            }
            Spacer(Modifier.size(ReaderDimens.selectedChapterDotSize))
        }
    }
}

@Composable
fun NibbleToggle(on: Boolean, label: String? = null, onToggle: () -> Unit) {
    val toggleLabel = label ?: stringResource(Res.string.reader_reminder)
    val c = LocalNibbleColors.current
    val toggleTarget = if (on) ReaderDimens.toggleOnOffset else ReaderDimens.toggleOffOffset
    val toggleAnim by animateDpAsState(toggleTarget)
    val thumbX = if (com.nibble.app.LocalReduceMotion.current) toggleTarget else toggleAnim
    Box(
        Modifier.size(Dimens.touchMin).toggleable(value = on, role = Role.Switch, onValueChange = { onToggle() })
            .semantics { contentDescription = toggleLabel },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.width(ReaderDimens.toggleTrackWidth).height(ReaderDimens.toggleTrackHeight).clip(RoundedCornerShape(ReaderDimens.toggleCornerRadius)).background(if (on) c.moss else c.rule)) {
            Box(
                Modifier.align(Alignment.CenterStart).offset(x = thumbX).size(ReaderDimens.toggleThumbSize).clip(CircleShape)
                    .background(if (on) ReaderColors.activeToggleThumb else c.card),
            )
        }
    }
}
