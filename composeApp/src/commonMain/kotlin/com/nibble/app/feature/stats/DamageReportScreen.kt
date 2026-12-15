package com.nibble.app.feature.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.nibble.app.core.data.AppState
import com.nibble.app.core.data.Event
import com.nibble.app.core.design.Dimens
import com.nibble.app.core.design.Radii
import com.nibble.app.core.design.LibraryDimens
import com.nibble.app.core.design.LibraryTypography
import com.nibble.app.core.design.LibraryColors
import com.nibble.app.core.design.Kicker
import com.nibble.app.core.design.LocalNibbleColors
import com.nibble.app.core.design.LocalNibbleType
import com.nibble.app.core.design.Pill
import com.nibble.app.core.design.resolve
import com.nibble.app.core.domain.Copy
import com.nibble.app.core.domain.Stats
import com.nibble.app.core.domain.Time
import com.nibble.app.core.domain.Wit
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.minus

import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.pluralStringResource
import com.nibble.app.resources.Res
import com.nibble.app.resources.stats_badges_empty
import com.nibble.app.resources.stats_badges_heading
import com.nibble.app.resources.stats_comparison_less
import com.nibble.app.resources.stats_comparison_more
import com.nibble.app.resources.stats_comparison_same
import com.nibble.app.resources.stats_day_description
import com.nibble.app.resources.stats_duration_hours_minutes
import com.nibble.app.resources.stats_duration_minutes
import com.nibble.app.resources.stats_hour_range
import com.nibble.app.resources.stats_last_fourteen_days
import com.nibble.app.resources.stats_month_april
import com.nibble.app.resources.stats_month_august
import com.nibble.app.resources.stats_month_december
import com.nibble.app.resources.stats_month_february
import com.nibble.app.resources.stats_month_january
import com.nibble.app.resources.stats_month_july
import com.nibble.app.resources.stats_month_june
import com.nibble.app.resources.stats_month_march
import com.nibble.app.resources.stats_month_may
import com.nibble.app.resources.stats_month_november
import com.nibble.app.resources.stats_month_october
import com.nibble.app.resources.stats_month_september
import com.nibble.app.resources.stats_month_so_far
import com.nibble.app.resources.stats_no_reading
import com.nibble.app.resources.stats_number
import com.nibble.app.resources.stats_peak_activity_description
import com.nibble.app.resources.stats_rhythm_empty
import com.nibble.app.resources.stats_sessions
import com.nibble.app.resources.stats_streak_days
import com.nibble.app.resources.stats_this_month
import com.nibble.app.resources.stats_time_read
import com.nibble.app.resources.stats_when_heading
import com.nibble.app.resources.stats_words_read

/** 2g — Damage report · progress. Dry-equivalence register (§11). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DamageReportScreen(state: AppState, onEvent: (Event) -> Unit) {
    val c = LocalNibbleColors.current
    val type = LocalNibbleType.current
    val stats = Stats.month(state.sessions)
    val daily = Stats.dailySeconds(state.sessions)
    val today = Time.today()
    val last14 = (13 downTo 0).map { today.minus(it, DateTimeUnit.DAY) }
    val maxDaySecs = (last14.maxOfOrNull { daily[it] ?: 0 } ?: 1).coerceAtLeast(1)
    val monthName = statsMonthName(today.monthNumber)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = Dimens.gutter, end = Dimens.gutter, top = LibraryDimens.pageVerticalInset, bottom = LibraryDimens.inlineGap)) {
        Text(stringResource(Copy.statsTitle), style = type.display.copy(fontSize = LibraryTypography.screenTitle), color = c.ink)
        Text(stringResource(Res.string.stats_month_so_far, monthName), color = c.inkFaint, fontSize = LibraryTypography.body, modifier = Modifier.padding(top = LibraryDimens.detailGap, bottom = Dimens.sectionGap))

        // Streak card (Moss)
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(Radii.hero)).background(c.moss).padding(LibraryDimens.spaciousCardInset)) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(LibraryDimens.listItemGap)) {
                Text(stringResource(Res.string.stats_number, state.streak), style = type.display.copy(fontSize = LibraryTypography.streakValue, lineHeight = LibraryTypography.streakValueLineHeight), color = c.onMoss)
                Text(pluralStringResource(Res.plurals.stats_streak_days, state.streak), color = LibraryColors.secondaryOnMoss(c), fontSize = LibraryTypography.bodyEmphasis, modifier = Modifier.padding(bottom = LibraryDimens.relatedGap))
            }
            Text(Wit.statsBoast.resolve(state.voice, rememberSaveable { kotlin.random.Random.nextInt(99) }), color = LibraryColors.supportingOnMoss(c), fontSize = LibraryTypography.compactBody, modifier = Modifier.padding(top = LibraryDimens.relatedGap))
            Spacer(Modifier.size(LibraryDimens.sectionGap))
            // 14-day heat strip, derived from the last 14 days of sessions.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LibraryDimens.progressHeight)) {
                last14.forEach { date ->
                    val secs = daily[date]
                    val activity = if (secs == null) stringResource(Res.string.stats_no_reading) else statsDuration(secs)
                    val dayDescription = stringResource(Res.string.stats_day_description, date.toString(), activity)
                    val cell = Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(LibraryDimens.progressRadius)).semantics {
                        contentDescription = dayDescription
                    }
                    when {
                        secs == null && date == today ->
                            Box(cell.border(LibraryDimens.ruleThickness, LibraryColors.heatTodayOutline(c), RoundedCornerShape(LibraryDimens.progressRadius)))
                        secs == null ->
                            Box(cell.background(LibraryColors.emptyHeatCell))
                        else -> {
                            val ratio = secs.toFloat() / maxDaySecs
                            val color = LibraryColors.heatCell(c, ratio)
                            Box(cell.background(color))
                        }
                    }
                }
            }
            Text(stringResource(Res.string.stats_last_fourteen_days), color = LibraryColors.secondaryOnMoss(c), fontSize = LibraryTypography.smallLabel, modifier = Modifier.padding(top = LibraryDimens.inlineGap))
        }
        Spacer(Modifier.size(LibraryDimens.sectionGap))

        // Two stat tiles (derived)
        val timeRead = statsDuration(stats.totalActiveSeconds)
        val prevMonthName = statsMonthName(today.minus(1, DateTimeUnit.MONTH).monthNumber)
        val difference = stats.totalActiveSeconds - stats.priorMonthSeconds
        val foot = when {
            stats.priorMonthSeconds == 0 -> stringResource(Res.string.stats_this_month)
            difference == 0 -> stringResource(Res.string.stats_comparison_same, prevMonthName)
            difference > 0 -> stringResource(Res.string.stats_comparison_more, statsDuration(difference), prevMonthName)
            else -> stringResource(Res.string.stats_comparison_less, statsDuration(-difference), prevMonthName)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LibraryDimens.listItemGap)) {
            InfoTile(stringResource(Res.string.stats_time_read), timeRead, foot, LibraryColors.mossBadgeText(c), Modifier.weight(1f))
            InfoTile(stringResource(Res.string.stats_sessions), stringResource(Res.string.stats_number, stats.sessionCount), pluralStringResource(Res.plurals.stats_words_read, stats.totalWords, stats.totalWords), c.inkFaint, Modifier.weight(1f))
        }
        Spacer(Modifier.size(LibraryDimens.sectionGap))

        Kicker(stringResource(Res.string.stats_when_heading))
        Spacer(Modifier.size(Dimens.cardGap))
        if (stats.sessionCount == 0) {
            Text(stringResource(Res.string.stats_rhythm_empty), color = c.inkFaint, fontSize = LibraryTypography.compactBody, modifier = Modifier.padding(bottom = LibraryDimens.inlineGap))
        }
        Row(
            Modifier.fillMaxWidth().height(LibraryDimens.activityChartHeight).clip(RoundedCornerShape(LibraryDimens.statCardRadius)).background(c.card).border(LibraryDimens.ruleThickness, c.rule, RoundedCornerShape(LibraryDimens.statCardRadius)).padding(LibraryDimens.cardInset),
            verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(LibraryDimens.badgeGap),
        ) {
            // Derived from the time-of-day distribution of real sessions.
            val timeLabels = listOf(0 to 8, 8 to 11, 11 to 14, 14 to 17, 17 to 20, 20 to 23, 23 to 24)
                .map { (start, end) -> stringResource(Res.string.stats_hour_range, start, end) }
            stats.histogram.forEachIndexed { index, h ->
                val activityDescription = stringResource(Res.string.stats_peak_activity_description, timeLabels[index], (h * 100).toInt())
                val col = LibraryColors.activityBar(c, h)
                Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                        Box(
                            Modifier.fillMaxWidth().fillMaxHeight(if (h > 0f) h.coerceIn(0.06f, 1f) else 0f)
                                .clip(RoundedCornerShape(topStart = LibraryDimens.chartBarRadius, topEnd = LibraryDimens.chartBarRadius)).background(col)
                                .semantics { contentDescription = activityDescription },
                        )
                    }
                    Text(timeLabels[index], color = c.inkFaint, fontSize = LibraryTypography.chartAxis, modifier = Modifier.padding(top = LibraryDimens.progressHeight))
                }
            }
        }
        Spacer(Modifier.size(LibraryDimens.sectionGap))

        Kicker(stringResource(Res.string.stats_badges_heading))
        Spacer(Modifier.size(Dimens.cardGap))
        // Real badges, derived from real sessions and finished books — never stored counters.
        val badges = com.nibble.app.core.domain.Badges.derive(state.sessions, state.finishedBookIds.size)
        if (badges.isEmpty()) {
            Text(
                stringResource(Res.string.stats_badges_empty),
                color = c.inkFaint, fontSize = LibraryTypography.compactBody,
            )
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(LibraryDimens.inlineGap), verticalArrangement = Arrangement.spacedBy(LibraryDimens.inlineGap)) {
                badges.forEach { b ->
                    when (b.tone) {
                        com.nibble.app.core.domain.Badges.BadgeTone.CLAY ->
                            Pill(b.label.resolve(), c.clayWash, LibraryColors.clayBadgeText(c), bold = true)
                        com.nibble.app.core.domain.Badges.BadgeTone.MOSS ->
                            Pill(b.label.resolve(), LibraryColors.mossBadgeBackground(c), LibraryColors.mossBadgeText(c), bold = true)
                        com.nibble.app.core.domain.Badges.BadgeTone.PAPER ->
                            Pill(b.label.resolve(), LibraryColors.paperBadgeBackground(c), c.inkMuted)
                    }
                }
            }
        }
        Spacer(Modifier.size(LibraryDimens.inlineGap))
    }
}

@Composable
private fun InfoTile(label: String, value: String, foot: String, footColor: Color, modifier: Modifier) {
    val c = LocalNibbleColors.current
    val type = LocalNibbleType.current
    Column(modifier.clip(RoundedCornerShape(LibraryDimens.statCardRadius)).background(c.card).border(LibraryDimens.ruleThickness, c.rule, RoundedCornerShape(LibraryDimens.statCardRadius)).padding(LibraryDimens.iconInset)) {
        Text(label, color = c.inkFaint, fontSize = LibraryTypography.smallLabel)
        Text(value, style = type.display.copy(fontSize = LibraryTypography.statValue, lineHeight = LibraryTypography.statValueLineHeight), color = c.ink, modifier = Modifier.padding(top = LibraryDimens.detailGap))
        Text(foot, color = footColor, fontSize = LibraryTypography.smallLabel, fontWeight = if (footColor == c.moss) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.padding(top = LibraryDimens.progressHeight))
    }
}

@Composable
private fun statsDuration(seconds: Int): String {
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    return if (hours > 0) stringResource(Res.string.stats_duration_hours_minutes, hours, minutes)
    else stringResource(Res.string.stats_duration_minutes, minutes)
}

@Composable
private fun statsMonthName(month: Int): String = stringResource(
    when (month) {
        1 -> Res.string.stats_month_january
        2 -> Res.string.stats_month_february
        3 -> Res.string.stats_month_march
        4 -> Res.string.stats_month_april
        5 -> Res.string.stats_month_may
        6 -> Res.string.stats_month_june
        7 -> Res.string.stats_month_july
        8 -> Res.string.stats_month_august
        9 -> Res.string.stats_month_september
        10 -> Res.string.stats_month_october
        11 -> Res.string.stats_month_november
        else -> Res.string.stats_month_december
    },
)
