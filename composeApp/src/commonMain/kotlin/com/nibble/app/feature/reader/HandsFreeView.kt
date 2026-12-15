package com.nibble.app.feature.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.nibble.app.core.audio.NarratorState
import com.nibble.app.core.data.AppState
import com.nibble.app.core.data.Event
import com.nibble.app.core.data.currentNibble
import com.nibble.app.core.design.LocalNibbleType
import com.nibble.app.core.design.tap
import com.nibble.app.core.design.Dimens
import com.nibble.app.core.design.ReaderColors
import com.nibble.app.core.design.ReaderDimens
import com.nibble.app.core.design.ReaderTypography
import com.nibble.app.resources.*
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.pluralStringResource

/** 2k — Hybrid · voice reads, text keeps up. Always a dark surface. */
@Composable
fun HandsFreeView(state: AppState, onEvent: (Event) -> Unit, chapterText: String) {
    val type = LocalNibbleType.current
    val r = state.reader!!
    val changeSpeedLabel = stringResource(Res.string.audio_change_speed)
    val speedDescription = stringResource(Res.string.audio_speed_description, rateLabel(state.audioRate))
    val nib = state.currentNibble()
    val bg = ReaderColors.audioBackground
    val dim = ReaderColors.audioUnreadText
    val bright = ReaderColors.audioSpokenText
    val gold = ReaderColors.audioGold
    val clay = ReaderColors.audioClay

    // Show only the sentence the voice is on (like 2k), with the spoken portion bright.
    val spoken = r.spokenChar ?: (nib?.startChar ?: 0)
    val beat = nib?.beats?.firstOrNull { spoken in it } ?: nib?.beats?.firstOrNull()
    val sentence = if (beat != null) chapterText.substring(beat.first, (beat.last + 1).coerceAtMost(chapterText.length)).trim() else chapterText.take(160)
    val cutRel = if (beat != null) (spoken - beat.first).coerceIn(0, sentence.length) else 0
    val annotated: AnnotatedString = buildAnnotatedString {
        append(sentence)
        addStyle(SpanStyle(color = dim), 0, sentence.length)
        if (cutRel > 0) addStyle(SpanStyle(color = bright), 0, cutRel)
    }

    Column(
        Modifier.fillMaxSize().background(bg).windowInsetsPadding(WindowInsets.systemBars)
            .verticalScroll(rememberScrollState()).padding(horizontal = ReaderDimens.readingHorizontalPadding, vertical = Dimens.sectionGap),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            ReaderIconAction(Icons.Filled.KeyboardArrowDown, stringResource(Res.string.audio_return_reading), ReaderColors.audioMutedText) { onEvent(Event.AudioBackToText) }
            Text(stringResource(Res.string.audio_hands_free), color = ReaderColors.audioMutedText, style = type.kicker)
            ReaderIconAction(Icons.Filled.Close, stringResource(Res.string.audio_close), ReaderColors.audioMutedText) { onEvent(Event.CloseReader) }
        }
        Box(Modifier.fillMaxWidth().heightIn(min = ReaderDimens.audioTextMinHeight).padding(vertical = ReaderDimens.audioTextVerticalPadding), contentAlignment = Alignment.CenterStart) {
            Text(annotated, style = type.prose.copy(fontSize = ReaderTypography.proseSize * state.textScale, lineHeight = ReaderTypography.proseLineHeight * state.textScale))
        }

        // Waveform
        Row(Modifier.fillMaxWidth().height(ReaderDimens.audioWaveformHeight), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(ReaderDimens.audioWaveformGap)) {
            val heights = ReaderDimens.audioWaveformHeightFractions
            heights.forEachIndexed { i, h ->
                val barColor = when {
                    i == 4 -> gold
                    i < 4 -> clay
                    i < 8 -> ReaderColors.audioWaveformMiddle
                    else -> ReaderColors.audioWaveformTail
                }
                Box(Modifier.weight(1f).fillMaxHeight(h).clip(RoundedCornerShape(ReaderDimens.audioWaveformCornerRadius)).background(barColor))
            }
        }
        Spacer(Modifier.size(ReaderDimens.sectionGap))
        // Real numbers: elapsed session time; remaining ≈ chars left ÷ rate-adjusted pace.
        val remainingSecs = run {
            val charsLeft = (chapterText.length - spoken).coerceAtLeast(0)
            val wordsLeft = charsLeft / 5.7f
            (wordsLeft / (state.wpm.coerceAtLeast(1) * state.audioRate) * 60f).toInt()
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(Res.string.audio_elapsed, clock(r.sessionSeconds)), color = ReaderColors.audioMutedText, style = type.label)
            Text(stringResource(Res.string.audio_remaining, clock(remainingSecs)), color = ReaderColors.audioMutedText, style = type.label)
        }
        Box(
            Modifier.align(Alignment.CenterHorizontally).defaultMinSize(minHeight = Dimens.touchMin)
                .clip(RoundedCornerShape(ReaderDimens.audioPillCornerRadius)).tap { onEvent(Event.CycleAudioRate) }
                .semantics {
                    contentDescription = changeSpeedLabel
                    stateDescription = speedDescription
                }
                .padding(horizontal = ReaderDimens.audioSpeedHorizontalPadding, vertical = ReaderDimens.audioPillVerticalPadding),
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(Res.string.audio_speed_label, rateLabel(state.audioRate)), color = bright, style = type.label)
        }
        Spacer(Modifier.size(ReaderDimens.detailGap))
        Text(stringResource(Res.string.audio_sleep_heading), color = ReaderColors.audioMutedText, style = type.kicker, modifier = Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.size(ReaderDimens.detailGap))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ReaderDimens.detailGap)) {
            listOf(null, 10, 20, 30).forEach { m ->
                val selected = r.sleepMinutes == m
                val timerDescription = if (m != null) pluralStringResource(Res.plurals.audio_sleep_description, m, m)
                    else stringResource(Res.string.audio_sleep_off_description)
                val timerLabel = if (m != null) stringResource(Res.string.audio_minutes_short, m)
                    else stringResource(Res.string.audio_off)
                Box(
                    Modifier.weight(1f).defaultMinSize(minHeight = Dimens.touchMin).clip(RoundedCornerShape(ReaderDimens.audioPillCornerRadius))
                        .background(if (selected) gold else ReaderColors.audioIdleTimerSurface)
                        .selectable(selected = selected, role = Role.RadioButton, onClick = { onEvent(Event.SetSleepTimer(m)) })
                        .semantics { contentDescription = timerDescription }
                        .padding(horizontal = ReaderDimens.audioTimerHorizontalPadding, vertical = ReaderDimens.audioPillVerticalPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        timerLabel,
                        color = if (selected) bg else ReaderColors.audioMutedText,
                        style = type.label,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        Spacer(Modifier.size(Dimens.sectionGap))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            CircleControl(Icons.Filled.Refresh, stringResource(Res.string.audio_restart_sentence), ReaderColors.audioSecondaryControlSurface, ReaderColors.audioSecondaryControlIcon, ReaderDimens.audioSecondaryControlSize) { onEvent(Event.RestartSentence) }
            Spacer(Modifier.size(ReaderDimens.audioControlGap))
            // Big play/pause with hard edge
            Box(contentAlignment = Alignment.Center) {
                Box(Modifier.size(ReaderDimens.audioPlaySize).clip(CircleShape).background(ReaderColors.audioPlayShadow))
                Box(
                    Modifier.size(ReaderDimens.audioPlaySize).padding(bottom = ReaderDimens.audioPlayBottomEdge).clip(CircleShape).background(clay).tap { onEvent(Event.AudioPlayPause) },
                    contentAlignment = Alignment.Center,
                ) {
                    val icon = if (r.audio == NarratorState.PAUSED) Icons.Filled.PlayArrow else Icons.Filled.Pause
                    Icon(icon, if (r.audio == NarratorState.PAUSED) stringResource(Res.string.audio_resume) else stringResource(Res.string.audio_pause), tint = ReaderColors.audioPlayIcon, modifier = Modifier.size(ReaderDimens.audioPlayIconSize))
                }
            }
            Spacer(Modifier.size(ReaderDimens.audioControlGap))
            CircleControl(Icons.Filled.Visibility, stringResource(Res.string.audio_return_reading), ReaderColors.audioSecondaryControlSurface, ReaderColors.audioSecondaryControlIcon, ReaderDimens.audioSecondaryControlSize) { onEvent(Event.AudioBackToText) }
        }
        Spacer(Modifier.size(ReaderDimens.sectionGap))
        Text(stringResource(Res.string.audio_stop_hint), color = ReaderColors.audioMutedText, fontSize = ReaderTypography.captionSize, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}

@Composable
private fun CircleControl(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, bg: Color, tint: Color, size: Dp, onClick: () -> Unit) {
    Box(
        Modifier.size(size).clip(CircleShape).background(bg).tap { onClick() },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = tint, modifier = Modifier.size(ReaderDimens.audioSecondaryIconSize)) }
}

@Composable
private fun clock(totalSeconds: Int): String =
    stringResource(Res.string.reader_time_mmss, totalSeconds / 60, (totalSeconds % 60).toString().padStart(2, '0'))

private fun rateLabel(rate: Float): String =
    if (rate == rate.toInt().toFloat()) rate.toInt().toString() else rate.toString()
