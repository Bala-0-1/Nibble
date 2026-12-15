package com.nibble.app.core.domain

import com.nibble.app.resources.*
import org.jetbrains.compose.resources.StringResource

/**
 * Copy as typed data, not string literals scattered through composables (§11).
 * Tone.DRY lines punch at the behaviour, never the person. Tone.PLAIN never jokes
 * (errors, empty states, accessibility). [Voice.NEUTRAL] uses the neutral variant.
 */
enum class Tone { DRY, PLAIN }

data class Line(
    val key: String,
    val tone: Tone,
    val dry: StringResource,
    val neutral: StringResource,
) {
    fun resource(voice: Voice): StringResource =
        if (voice == Voice.NEUTRAL || tone == Tone.PLAIN) neutral else dry
}

object Copy {
    val onboardingTitle = Res.string.copy_onboarding_title
    val onboardingSub = Line(
        "onboarding.sub", Tone.DRY,
        dry = Res.string.copy_onboarding_sub_dry,
        neutral = Res.string.copy_onboarding_sub_neutral,
    )
    val prescription = Res.string.copy_prescription

    val pickTitle = Res.string.copy_pick_title
    val pickSub = Line(
        "pick.sub", Tone.DRY,
        dry = Res.string.copy_pick_sub_dry,
        neutral = Res.string.copy_pick_sub_neutral,
    )

    val rewardTitle = Res.string.copy_reward_title
    val rewardPraise = Line(
        "reward.praise", Tone.DRY,
        dry = Res.string.copy_reward_praise_dry,
        neutral = Res.string.copy_reward_praise_neutral,
    )
    val declineMore = Line(
        "reward.decline", Tone.DRY,
        dry = Res.string.copy_decline_more_dry,
        neutral = Res.string.copy_decline_more_neutral,
    )
    val oneMore = Res.string.copy_one_more

    val statsTitle = Res.string.copy_stats_title
    val statsStreakBoast = Line(
        "stats.streak", Tone.DRY,
        dry = Res.string.copy_stats_streak_boast_dry,
        neutral = Res.string.copy_stats_streak_boast_neutral,
    )
    val screenTimeSaved = Line(
        "stats.saved", Tone.DRY,
        dry = Res.string.copy_screen_time_saved_dry,
        neutral = Res.string.copy_screen_time_saved_neutral,
    )

    val streakNudge = Line(
        "nudge.streak", Tone.DRY,
        dry = Res.string.copy_streak_nudge_dry,
        neutral = Res.string.copy_streak_nudge_neutral,
    )
    val letItGo = Res.string.copy_let_it_go
    val catchMeUp = Res.string.copy_catch_me_up

    // PLAIN — never funny at someone who is stuck.
    val importDrm = Line(
        "error.drm", Tone.PLAIN,
        dry = Res.string.copy_import_drm_dry,
        neutral = Res.string.copy_import_drm_dry,
    )

    /** A neutral, non-graphic stop-point summary for the reward screen. */
    val whereYouStopped =
        Res.string.copy_where_you_stopped
    val nextTeaser = Res.string.copy_next_teaser
    val whoGloss = Res.string.copy_who_gloss
}
