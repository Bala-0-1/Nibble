package com.nibble.app.core.domain

import com.nibble.app.core.text.pluralResource
import com.nibble.app.core.text.textResource
import com.nibble.app.resources.Res
import com.nibble.app.resources.badge_finished_books
import com.nibble.app.resources.badge_first_nibble
import com.nibble.app.resources.badge_longest_streak
import com.nibble.app.resources.badge_words_one_thousand
import com.nibble.app.resources.badge_words_ten_thousand
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Badges are derived, never stored — the same sessions always yield the same shelf. */
class BadgesTest {

    private val day = 86_400_000L
    private fun session(id: Long, ago: Long, seconds: Int, words: Int = seconds * 4) =
        Session(id, "b", Time.nowMillis() - ago, seconds, words, ReaderMode.NIBBLES)

    @Test
    fun noSessionsNoBadges() {
        assertEquals(emptyList(), Badges.derive(emptyList(), 0))
    }

    @Test
    fun firstRealSessionEarnsFirstNibble() {
        val badges = Badges.derive(listOf(session(1, 0, 120, words = 100)), 0)
        assertEquals(listOf(textResource(Res.string.badge_first_nibble)), badges.map { it.label })
    }

    @Test
    fun finishedBooksAreCounted() {
        val badges = Badges.derive(listOf(session(1, 0, 120)), 2)
        assertTrue(badges.any { it.label == pluralResource(Res.plurals.badge_finished_books, 2, 2) })
    }

    @Test
    fun longStreakEarnsItsBadge() {
        val sessions = (0..4).map { session(it + 1L, it * day, 120, words = 10) }
        val badges = Badges.derive(sessions, 0)
        assertTrue(badges.any { it.label == pluralResource(Res.plurals.badge_longest_streak, 5, 5) })
    }

    @Test
    fun wordMilestoneUsesTheHighestCrossed() {
        val sessions = listOf(session(1, 0, 120, words = 12_000))
        val badges = Badges.derive(sessions, 0)
        assertTrue(badges.any { it.label == textResource(Res.string.badge_words_ten_thousand) })
        assertTrue(badges.none { it.label == textResource(Res.string.badge_words_one_thousand) })
    }
}
