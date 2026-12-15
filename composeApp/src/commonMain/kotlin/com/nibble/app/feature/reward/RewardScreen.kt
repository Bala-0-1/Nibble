package com.nibble.app.feature.reward

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import com.nibble.app.core.data.AppState
import com.nibble.app.core.data.Event
import com.nibble.app.core.data.Tab
import com.nibble.app.core.data.currentNibble
import com.nibble.app.core.design.ClayButton
import com.nibble.app.core.design.CookieIcon
import com.nibble.app.core.design.Dimens
import com.nibble.app.core.design.LibraryDimens
import com.nibble.app.core.design.LibraryTypography
import com.nibble.app.core.design.LibraryColors
import com.nibble.app.core.design.Kicker
import com.nibble.app.core.design.LocalNibbleColors
import com.nibble.app.core.design.LocalNibbleType
import com.nibble.app.core.design.Pill
import com.nibble.app.core.design.QuietButton
import com.nibble.app.core.design.resolve
import com.nibble.app.core.domain.Copy
import com.nibble.app.core.domain.Wit

import org.jetbrains.compose.resources.stringResource
import com.nibble.app.resources.Res
import com.nibble.app.resources.reward_back_to_shelf
import com.nibble.app.resources.reward_book_complete
import com.nibble.app.resources.reward_book_progress_label
import com.nibble.app.resources.reward_cliffhanger
import com.nibble.app.resources.reward_done
import com.nibble.app.resources.reward_elapsed_time
import com.nibble.app.resources.reward_finished_title
import com.nibble.app.resources.reward_goal_met
import com.nibble.app.resources.reward_next_chapter
import com.nibble.app.resources.reward_number
import com.nibble.app.resources.reward_percent
import com.nibble.app.resources.reward_place_saved
import com.nibble.app.resources.reward_stopped_heading
import com.nibble.app.resources.reward_streak_label
import com.nibble.app.resources.reward_words_label

/** 2f — Nibble finished · the reward. Faint-praise register (§11). */
@Composable
fun RewardScreen(state: AppState, onEvent: (Event) -> Unit) {
    val c = LocalNibbleColors.current
    val type = LocalNibbleType.current
    val session = state.sessions.firstOrNull { it.id == state.lastSessionId }
    val seconds = session?.activeSeconds ?: 0
    val words = session?.words ?: 0
    val timeLabel = stringResource(Res.string.reward_elapsed_time, seconds / 60, seconds % 60)
    val nib = state.reader?.rewardNibble ?: state.currentNibble()
    val finishedBook = state.isFinished(session?.bookId)
    val book = state.bookOf(session?.bookId)
    val position = state.position(session?.bookId)
    // Character progress stays meaningful when the reading rate changes nibble boundaries.
    val totalChars = book?.spine?.sumOf { it.plainText.length.toLong() } ?: 0L
    val readChars = if (position == null) 0L else {
        val before = book?.spine?.takeWhile { it.index != position.spineIndex }
            ?.sumOf { it.plainText.length.toLong() } ?: 0L
        before + position.charOffset
    }
    val pct = if (finishedBook) 100 else ((readChars * 100) / totalChars.coerceAtLeast(1L)).toInt().coerceIn(0, 100)
    val cliffhanger = nib?.endsOnCliffhanger ?: false
    // Stop-point recap = the actual last sentences the reader read (§12 fallback).
    val stoppedText = run {
        val chapter = state.bookOf(session?.bookId)?.spine?.firstOrNull { it.index == (nib?.spineIndex ?: -1) }
        fun beatsText(n: Int): String = nib!!.beats.takeLast(n).joinToString(" ") { r ->
            chapter!!.plainText.substring(r.first.coerceIn(0, chapter.plainText.length), (r.last + 1).coerceIn(0, chapter.plainText.length))
        }.trim()
        if (nib != null && chapter != null && nib.beats.isNotEmpty()) {
            // Prefer the last two sentences; fall back to the last one if that's too long.
            val two = beatsText(2)
            if (two.length <= 240) two else beatsText(1)
        } else stringResource(Copy.whereYouStopped)
    }
    val nextTeaser = run {
        val nextChapter = book?.spine?.firstOrNull { it.index == position?.spineIndex }
        when {
            finishedBook -> stringResource(Res.string.reward_book_complete)
            position != null && position.spineIndex > (nib?.spineIndex ?: position.spineIndex) &&
                nextChapter != null -> stringResource(Res.string.reward_next_chapter, nextChapter.title)
            else -> stringResource(Res.string.reward_place_saved)
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = LibraryDimens.pageHeaderInset, vertical = LibraryDimens.pageVerticalInset)) {
        // Medallion + title
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(LibraryDimens.rewardMedallionSize), contentAlignment = Alignment.TopCenter) {
                Box(Modifier.size(LibraryDimens.rewardMedallionSize).clip(CircleShape).background(c.clayPress))
                Box(
                    Modifier.size(LibraryDimens.rewardMedallionSize).padding(bottom = LibraryDimens.relatedGap).clip(CircleShape).background(c.clay),
                    contentAlignment = Alignment.Center,
                ) { CookieIcon(c.onClay, Modifier.size(LibraryDimens.rewardIconSize)) }
            }
            Spacer(Modifier.size(LibraryDimens.sectionGap))
            Text(if (finishedBook) stringResource(Res.string.reward_finished_title) else stringResource(Copy.rewardTitle), style = type.display, color = c.ink)
            Spacer(Modifier.size(LibraryDimens.inlineGap))
            Text(
                Wit.rewardPraise.resolve(state.voice, state.rewardPraiseIndex, timeLabel),
                color = c.inkMuted, fontSize = LibraryTypography.bodyEmphasis, style = type.body,
                modifier = Modifier.fillMaxWidth().padding(horizontal = LibraryDimens.inlineGap),
            )
        }
        Spacer(Modifier.size(LibraryDimens.largeSectionGap))

        // Stat tiles
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Dimens.cardGap)) {
            StatTile(stringResource(Res.string.reward_number, state.streak), stringResource(Res.string.reward_streak_label), moss = true, modifier = Modifier.weight(1f))
            StatTile(stringResource(Res.string.reward_percent, pct), stringResource(Res.string.reward_book_progress_label), moss = false, modifier = Modifier.weight(1f))
            StatTile(stringResource(Res.string.reward_number, words), stringResource(Res.string.reward_words_label), moss = false, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.size(LibraryDimens.sectionGap))

        // Where you stopped
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(LibraryDimens.summaryCardRadius)).background(c.card).border(LibraryDimens.ruleThickness, c.rule, RoundedCornerShape(LibraryDimens.summaryCardRadius)).padding(LibraryDimens.cardInset)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LibraryDimens.inlineGap)) {
                Icon(Icons.Filled.FormatQuote, null, tint = c.clay, modifier = Modifier.size(LibraryDimens.quoteIconSize))
                Kicker(stringResource(Res.string.reward_stopped_heading))
            }
            Spacer(Modifier.size(Dimens.cardGap))
            Text(stoppedText, style = type.proseTight, color = c.ink)
            Spacer(Modifier.size(LibraryDimens.rowHorizontalInset))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(LibraryDimens.badgeGap), verticalArrangement = Arrangement.spacedBy(LibraryDimens.badgeGap)) {
                if (cliffhanger) Pill(stringResource(Res.string.reward_cliffhanger), c.clayWash, LibraryColors.clayBadgeText(c), bold = true)
                if (state.todaySeconds >= state.dailyGoalMinutes * 60) {
                    Pill(stringResource(Res.string.reward_goal_met), LibraryColors.mossBadgeBackground(c), LibraryColors.mossBadgeText(c), bold = true)
                }
                Pill(nextTeaser, LibraryColors.paperBadgeBackground(c), c.inkMuted)
            }
        }
        Spacer(Modifier.size(LibraryDimens.pageHeaderInset))

        ClayButton(
            if (finishedBook) stringResource(Res.string.reward_back_to_shelf) else stringResource(Copy.oneMore),
            onClick = {
                if (finishedBook) {
                    onEvent(Event.DeclineMore)
                    onEvent(Event.SelectTab(Tab.SHELF))
                } else onEvent(Event.OneMore)
            },
            trailing = Icons.AutoMirrored.Filled.ArrowForward,
            modifier = Modifier.fillMaxWidth().padding(top = LibraryDimens.cardInset),
        )
        Spacer(Modifier.size(LibraryDimens.relatedGap))
        QuietButton(stringResource(Res.string.reward_done), onClick = { onEvent(Event.DeclineMore) })
    }
}

@Composable
private fun StatTile(value: String, label: String, moss: Boolean, modifier: Modifier) {
    val c = LocalNibbleColors.current
    val type = LocalNibbleType.current
    val bg = if (moss) c.moss else c.card
    val base = modifier.clip(RoundedCornerShape(LibraryDimens.statCardRadius)).background(bg)
    val withBorder = if (moss) base else base.border(LibraryDimens.ruleThickness, c.rule, RoundedCornerShape(LibraryDimens.statCardRadius))
    Column(withBorder.fillMaxHeight().padding(horizontal = LibraryDimens.contentInset, vertical = LibraryDimens.cardInset)) {
        Text(value, style = type.display.copy(fontSize = LibraryTypography.statValue, lineHeight = LibraryTypography.statValueLineHeight), color = if (moss) c.onMoss else c.ink)
        Text(label, color = if (moss) LibraryColors.secondaryOnMoss(c) else c.inkFaint, fontSize = LibraryTypography.smallLabel, modifier = Modifier.padding(top = LibraryDimens.captionGap))
    }
}
