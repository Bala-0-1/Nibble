package com.nibble.app.core.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.nibble.app.core.audio.NarratorState
import com.nibble.app.core.data.AppState
import com.nibble.app.core.data.ReaderUi
import com.nibble.app.core.data.Screen
import com.nibble.app.core.domain.Book
import com.nibble.app.core.domain.BookSource
import com.nibble.app.core.domain.Catalog
import com.nibble.app.core.domain.NibbleEngine
import com.nibble.app.core.domain.PositionSource
import com.nibble.app.core.domain.ReaderMode
import com.nibble.app.core.domain.ReadingHistoryEntry
import com.nibble.app.core.domain.ReadingJumpReason
import com.nibble.app.core.domain.ReadingPosition
import com.nibble.app.core.domain.Session
import com.nibble.app.core.domain.SpineItem
import com.nibble.app.feature.auth.AuthScreen
import com.nibble.app.feature.home.HomeTodayScreen
import com.nibble.app.feature.home.ShelfScreen
import com.nibble.app.feature.onboarding.PickBookScreen
import com.nibble.app.feature.reader.ReaderScreen
import com.nibble.app.feature.reward.RewardScreen

// Static, offline fixtures: previews never bootstrap the store or contact an account service.
private fun previewState(mode: ReaderMode = ReaderMode.NIBBLES): AppState {
    val paragraph = "Mr. Utterson the lawyer was a man of a rugged countenance, that was never lighted by a smile; cold, scanty and embarrassed in discourse. At friendly meetings, something eminently human beaconed from his eye. It never found its way into his talk, but spoke in the acts of his life."
    val books = Catalog.bundled.map { meta ->
        Book(
            meta.id, meta.title, meta.shortTitle, meta.author, BookSource.CATALOG,
            meta.ground, meta.accent, meta.onCover, meta.blurb,
            listOf(
                SpineItem(0, "Story of the Door", List(20) { paragraph }.joinToString("\n\n")),
                SpineItem(1, "Search for Mr. Hyde", List(15) { paragraph }.joinToString("\n\n")),
            ),
        )
    }
    return AppState(
        booting = false, onboarded = true, books = books,
        nibblesByBook = books.associate { it.id to NibbleEngine.segmentBook(it, 220) },
        positions = mapOf("jekyll" to ReadingPosition("jekyll", 0, 0, 0, PositionSource.NIBBLE)),
        reader = ReaderUi("jekyll", mode = mode),
        backStack = listOf(Screen.Home, Screen.Reader("jekyll")),
    )
}

private fun previewHistoryState(historyOpen: Boolean = false, audio: Boolean = false): AppState {
    val state = previewState()
    val history = listOf(
        ReadingHistoryEntry(1, ReadingPosition("jekyll", 0, 0, 1000, PositionSource.NIBBLE), ReaderMode.NIBBLES, ReadingJumpReason.SEARCH_RESULT, 1000),
        ReadingHistoryEntry(2, ReadingPosition("jekyll", 0, 450, 2000, PositionSource.CHAPTER), ReaderMode.CHAPTER, ReadingJumpReason.SAVED_LINE, 2000),
        ReadingHistoryEntry(3, ReadingPosition("jekyll", 1, 120, 3000, PositionSource.NIBBLE), ReaderMode.FEED, ReadingJumpReason.CHAPTER, 3000),
        ReadingHistoryEntry(4, ReadingPosition("jekyll", 0, 1250, 4000, PositionSource.CHAPTER), ReaderMode.CHAPTER, ReadingJumpReason.HISTORY, 4000),
    )
    return state.copy(
        positions = mapOf("jekyll" to ReadingPosition("jekyll", 1, 1000, 5000, if (audio) PositionSource.AUDIO else PositionSource.NIBBLE)),
        readingHistory = history,
        undoJump = history.last(),
        reader = state.reader?.copy(
            historyOpen = historyOpen,
            navigationRevision = 1,
            audio = if (audio) NarratorState.SPEAKING else NarratorState.IDLE,
            spokenChar = if (audio) 1000 else null,
        ),
    )
}

@Composable
private fun PreviewSurface(dark: Boolean = false, content: @Composable () -> Unit) {
    NibbleTheme(dark) {
        Box(Modifier.fillMaxSize().background(LocalNibbleColors.current.paper)) { content() }
    }
}

@Preview(name = "Sign in · large text", widthDp = 360, heightDp = 740, fontScale = 1.3f)
@Composable
fun AuthPreview() = PreviewSurface {
    AuthScreen(previewState(), {}, mandatory = true)
}

@Preview(name = "Pick a book", widthDp = 360, heightDp = 740)
@Composable
fun PickBookPreview() = PreviewSurface {
    PickBookScreen(previewState(), {})
}

@Preview(name = "Today", widthDp = 360, heightDp = 740)
@Composable
fun TodayPreview() = PreviewSurface {
    HomeTodayScreen(previewState(), {})
}

@Preview(name = "Shelf", widthDp = 360, heightDp = 740)
@Composable
fun ShelfPreview() = PreviewSurface {
    ShelfScreen(previewState(), {})
}

@Preview(name = "Reader", widthDp = 360, heightDp = 740)
@Composable
fun ReaderPreview() = PreviewSurface {
    ReaderScreen(previewState(), {})
}

@Preview(name = "Feed · dark", widthDp = 360, heightDp = 740)
@Composable
fun FeedPreview() = PreviewSurface(dark = true) {
    ReaderScreen(previewState(ReaderMode.FEED), {})
}

@Preview(name = "Chapter · large text", widthDp = 360, heightDp = 740, fontScale = 1.3f)
@Composable
fun ChapterPreview() = PreviewSurface {
    ReaderScreen(previewState(ReaderMode.CHAPTER), {})
}

@Preview(name = "Controls · short window", widthDp = 360, heightDp = 600, fontScale = 1.3f)
@Composable
fun ReaderControlsPreview() = PreviewSurface {
    val state = previewState()
    ReaderScreen(state.copy(reader = state.reader?.copy(controlsOpen = true)), {})
}

@Preview(name = "Reading history · large text", widthDp = 360, heightDp = 740, fontScale = 1.3f)
@Composable
fun ReadingHistoryPreview() = PreviewSurface {
    ReaderScreen(previewHistoryState(historyOpen = true), {})
}

@Preview(name = "Undo jump · large text", widthDp = 360, heightDp = 740, fontScale = 1.3f)
@Composable
fun UndoJumpPreview() = PreviewSurface {
    ReaderScreen(previewHistoryState(), {})
}

@Preview(name = "Undo jump · audio dark · large text", widthDp = 360, heightDp = 740, fontScale = 1.3f)
@Composable
fun AudioUndoJumpPreview() = PreviewSurface(dark = true) {
    ReaderScreen(previewHistoryState(audio = true), {})
}

@Preview(name = "Reward · large text", widthDp = 360, heightDp = 740, fontScale = 1.3f)
@Composable
fun RewardPreview() = PreviewSurface {
    val state = previewState()
    RewardScreen(
        state.copy(
            backStack = listOf(Screen.Home, Screen.Reader("jekyll"), Screen.Reward(1)),
            lastSessionId = 1,
            positions = mapOf("jekyll" to ReadingPosition("jekyll", 0, state.nibbles("jekyll").first().endChar, 0, PositionSource.NIBBLE)),
            sessions = listOf(Session(1, "jekyll", com.nibble.app.core.domain.Time.nowMillis(), 120, 400, ReaderMode.NIBBLES)),
            reader = state.reader?.copy(rewardNibble = state.nibbles("jekyll").first()),
        ),
        {},
    )
}
