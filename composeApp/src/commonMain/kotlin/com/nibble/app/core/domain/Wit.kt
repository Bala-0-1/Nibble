package com.nibble.app.core.domain

import com.nibble.app.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/**
 * The voice (§11) as typed data. DRY punches at the behaviour, never the person; PLAIN
 * never jokes (errors, empty, a11y). Variants rotate — a persisted per-key index cycles
 * so a user never sees the same roast twice running. NEUTRAL uses the neutral variant.
 */
data class WittyLine(
    val key: String,
    val tone: Tone,
    val dry: List<StringResource>,
    val neutral: StringResource,
    val formatArgs: List<Any> = emptyList(),
) {
    fun resource(voice: Voice, index: Int): StringResource =
        if (voice == Voice.NEUTRAL || tone == Tone.PLAIN || dry.isEmpty()) neutral
        else dry[index.mod(dry.size)]
}

object Wit {

    val onboardingSub = WittyLine(
        "onboarding.sub", Tone.DRY,
        dry = listOf(
            Res.string.copy_onboarding_sub_dry,
            Res.string.wit_onboarding_sub_variant,
            Res.string.wit_onboarding_sub_variant_2,
        ),
        neutral = Res.string.copy_onboarding_sub_neutral,
    )

    val pickSub = WittyLine(
        "pick.sub", Tone.DRY,
        dry = listOf(
            Res.string.copy_pick_sub_dry,
            Res.string.wit_pick_sub_variant,
            Res.string.wit_pick_sub_variant_2,
        ),
        neutral = Res.string.copy_pick_sub_neutral,
    )

    // Reward praise takes a "%s" time slot.
    val rewardPraise = WittyLine(
        "reward.praise", Tone.DRY,
        dry = listOf(
            Res.string.copy_reward_praise_dry,
            Res.string.wit_reward_praise_variant,
            Res.string.wit_reward_praise_variant_2,
            Res.string.wit_reward_praise_variant_3,
            Res.string.wit_reward_praise_variant_4,
        ),
        neutral = Res.string.copy_reward_praise_neutral,
    )

    val decline = WittyLine(
        "reward.decline", Tone.DRY,
        dry = listOf(
            Res.string.copy_decline_more_dry,
            Res.string.wit_reward_decline_variant,
            Res.string.wit_reward_decline_variant_2,
            Res.string.wit_reward_decline_variant_3,
        ),
        neutral = Res.string.copy_decline_more_neutral,
    )

    val statsBoast = WittyLine(
        "stats.boast", Tone.DRY,
        dry = listOf(
            Res.string.copy_stats_streak_boast_dry,
            Res.string.wit_stats_boast_variant,
            Res.string.wit_stats_boast_variant_2,
            Res.string.wit_stats_boast_variant_3,
        ),
        neutral = Res.string.copy_stats_streak_boast_neutral,
    )

    val screenTimeSaved = WittyLine(
        "stats.saved", Tone.DRY,
        dry = listOf(Res.string.copy_screen_time_saved_dry, Res.string.wit_stats_saved_variant, Res.string.wit_stats_saved_variant_2),
        neutral = Res.string.copy_screen_time_saved_neutral,
    )

    val homeSubStreak = WittyLine(
        "home.streak", Tone.DRY,
        dry = listOf(
            Res.string.wit_home_streak_variant,
            Res.string.wit_home_streak_variant_2,
            Res.string.wit_home_streak_variant_3,
        ),
        neutral = Res.string.wit_home_streak_neutral,
    )

    val homeSubZero = WittyLine(
        "home.zero", Tone.DRY,
        dry = listOf(
            Res.string.wit_home_zero_variant,
            Res.string.wit_home_zero_variant_2,
            Res.string.wit_home_zero_variant_3,
        ),
        neutral = Res.string.wit_home_zero_neutral,
    )

    /** Abandoned-shelf roast, scaled by how long it's been paused. Forgiving, never cruel. */
    suspend fun abandonedRoast(monthsPaused: Int, index: Int): String {
        val lines = when {
            monthsPaused <= 0 -> listOf(Res.string.wit_abandoned_variant, Res.string.wit_abandoned_variant_2)
            monthsPaused < 2 -> listOf(Res.string.wit_abandoned_variant_3, Res.string.wit_abandoned_variant_4)
            monthsPaused < 12 -> listOf(Res.string.wit_abandoned_variant_5, Res.string.wit_abandoned_variant_6)
            else -> listOf(Res.string.wit_abandoned_variant_7, Res.string.wit_abandoned_variant_8)
        }
        return getString(lines[index.mod(lines.size)], monthsPaused)
    }

    /**
     * Streak / dormancy nudge (§11), escalating and capped. Roast-safe: these are the
     * authored templates the model picks among and fills — it never free-writes an insult.
     */
    fun nudge(daysDormant: Int, index: Int): WittyLine = when {
        daysDormant <= 0 -> WittyLine(
            "nudge.today", Tone.DRY,
            listOf(
                Res.string.wit_nudge_today_variant,
                Res.string.wit_nudge_today_variant_2,
            ),
            Res.string.wit_nudge_today_variant_3,
        )
        daysDormant == 1 -> WittyLine(
            "nudge.d1", Tone.DRY,
            listOf(
                Res.string.wit_nudge_d1_variant,
                Res.string.wit_nudge_d1_variant_2,
            ),
            Res.string.wit_nudge_d1_variant_3,
        )
        daysDormant in 2..6 -> WittyLine(
            "nudge.d3", Tone.DRY,
            listOf(
                Res.string.wit_nudge_d3_variant,
                Res.string.wit_nudge_d3_variant_2,
            ),
            Res.string.wit_nudge_d3_variant_3,
            formatArgs = listOf(daysDormant),
        )
        daysDormant == 7 -> WittyLine(
            "nudge.d7", Tone.DRY,
            listOf(Res.string.wit_nudge_d7_variant),
            Res.string.wit_nudge_d7_variant_2,
        )
        else -> WittyLine(
            // day 8+: silence, one plain reminder. Never funny at someone who's given up.
            "nudge.silent", Tone.PLAIN,
            listOf(Res.string.wit_nudge_silent_variant),
            Res.string.wit_nudge_silent_variant,
        )
    }
}
