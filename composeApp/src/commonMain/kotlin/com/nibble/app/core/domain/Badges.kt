package com.nibble.app.core.domain

import com.nibble.app.core.text.UiText
import com.nibble.app.core.text.pluralResource
import com.nibble.app.core.text.textResource
import com.nibble.app.resources.Res
import com.nibble.app.resources.badge_chapter_sits
import com.nibble.app.resources.badge_early_bird
import com.nibble.app.resources.badge_finished_books
import com.nibble.app.resources.badge_first_nibble
import com.nibble.app.resources.badge_longest_streak
import com.nibble.app.resources.badge_night_owl
import com.nibble.app.resources.badge_words_fifty_thousand
import com.nibble.app.resources.badge_words_one_hundred_thousand
import com.nibble.app.resources.badge_words_one_thousand
import com.nibble.app.resources.badge_words_ten_thousand

/**
 * Badges are DERIVED from real session rows and the finished-book set (§10) — never
 * stored counters. Labels keep the dry register but state plain facts; a badge that
 * hasn't been earned simply doesn't exist (no greyed-out guilt trips).
 */
object Badges {

    enum class BadgeTone { CLAY, MOSS, PAPER }

    data class Badge(val label: UiText, val tone: BadgeTone)

    fun derive(sessions: List<Session>, finishedBooks: Int): List<Badge> {
        val out = ArrayList<Badge>()
        val real = sessions.filter { it.activeSeconds >= 60 }

        if (finishedBooks > 0) {
            out += Badge(pluralResource(Res.plurals.badge_finished_books, finishedBooks, finishedBooks), BadgeTone.MOSS)
        }

        val longest = Stats.longestStreak(sessions)
        if (longest >= 3) out += Badge(pluralResource(Res.plurals.badge_longest_streak, longest, longest), BadgeTone.CLAY)

        val words = sessions.sumOf { it.words }
        wordMilestone(words)?.let { out += Badge(it, BadgeTone.CLAY) }

        val nightOwl = real.count { Stats.hourOf(it) >= 23 || Stats.hourOf(it) < 4 }
        if (nightOwl >= 3) out += Badge(textResource(Res.string.badge_night_owl, nightOwl), BadgeTone.PAPER)

        val earlyBird = real.count { Stats.hourOf(it) in 5..7 }
        if (earlyBird >= 3) out += Badge(textResource(Res.string.badge_early_bird, earlyBird), BadgeTone.PAPER)

        val chapterSits = real.count { it.mode == ReaderMode.CHAPTER }
        if (chapterSits >= 5) out += Badge(textResource(Res.string.badge_chapter_sits, chapterSits), BadgeTone.PAPER)

        if (out.isEmpty() && real.isNotEmpty()) out += Badge(textResource(Res.string.badge_first_nibble), BadgeTone.CLAY)
        return out
    }

    private fun wordMilestone(words: Int): UiText? = when {
        words >= 100_000 -> textResource(Res.string.badge_words_one_hundred_thousand)
        words >= 50_000 -> textResource(Res.string.badge_words_fifty_thousand)
        words >= 10_000 -> textResource(Res.string.badge_words_ten_thousand)
        words >= 1_000 -> textResource(Res.string.badge_words_one_thousand)
        else -> null
    }
}
