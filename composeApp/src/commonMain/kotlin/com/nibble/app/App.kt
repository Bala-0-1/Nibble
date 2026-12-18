package com.nibble.app

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.nibble.app.core.design.ClayButton
import com.nibble.app.core.design.CookieIcon
import com.nibble.app.core.design.LocalNibbleType
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.nibble.app.core.design.AppDimens
import com.nibble.app.core.design.HapticCue
import com.nibble.app.core.design.LocalAppHaptics
import com.nibble.app.core.design.eventHaptic
import com.nibble.app.core.design.rememberAppHapticFeedback
import com.nibble.app.resources.*
import org.jetbrains.compose.resources.stringResource
import com.nibble.app.core.audio.Narrator
import com.nibble.app.core.audio.NoopNarrator
import com.nibble.app.core.data.Event
import com.nibble.app.core.data.NibbleStore
import com.nibble.app.core.data.Persistence
import com.nibble.app.core.data.NoopPersistence
import com.nibble.app.core.data.Screen
import com.nibble.app.core.data.Tab
import com.nibble.app.core.design.BottomDest
import com.nibble.app.core.design.LocalNibbleColors
import com.nibble.app.core.design.NibbleBottomBar
import com.nibble.app.core.design.NibbleTheme
import com.nibble.app.core.domain.ThemeChoice
import com.nibble.app.feature.home.HomeTodayScreen
import com.nibble.app.feature.home.ShelfScreen
import com.nibble.app.feature.home.YouScreen
import com.nibble.app.feature.onboarding.DiagnosisScreen
import com.nibble.app.feature.onboarding.PickBookScreen
import com.nibble.app.feature.reader.ReaderScreen
import com.nibble.app.feature.reward.RewardScreen
import com.nibble.app.feature.stats.DamageReportScreen

/** Provided by the platform so the Shelf can launch a native file picker for EPUB import. */
val LocalImportEpub = staticCompositionLocalOf<() -> Unit> { {} }

/** Provided by the platform to post a lockscreen drip notification (§9). */
val LocalPostDrip = staticCompositionLocalOf<() -> Unit> { {} }

/** Provided by the platform to hand text to the system share sheet. */
val LocalShareText = staticCompositionLocalOf<(String) -> Unit> { {} }

/** Respect the OS "remove animations" setting (§13). */
val LocalReduceMotion = staticCompositionLocalOf { false }

/** Handle to the store so the platform can force a save on background. */
class AppHandle(val store: NibbleStore)

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun App(
    narrator: Narrator = NoopNarrator(),
    persistence: Persistence = NoopPersistence(),
    onImportEpub: () -> Unit = {},
    onPostDrip: () -> Unit = {},
    onShareText: (String) -> Unit = {},
    onReaderActive: (Boolean) -> Unit = {},
    onOpenUrl: (String) -> Unit = {},
    epubFromBytes: (suspend (ByteArray) -> com.nibble.app.core.domain.Book)? = null,
    onSyncEvent: (com.nibble.app.core.drive.SyncEvent) -> Unit = {},
    dictionary: com.nibble.app.core.dict.Dictionary = com.nibble.app.core.dict.NoopDictionary(),
    /** Opens a PDF book in the platform's native viewer (Android). No-op elsewhere. */
    onOpenPdf: (bookId: String) -> Unit = {},
    reduceMotion: Boolean = false,
    onReady: (AppHandle) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val store = remember { NibbleStore(scope, narrator, persistence, openUrl = onOpenUrl, epubFromBytes = epubFromBytes, onSyncEvent = onSyncEvent, dictionary = dictionary, openPdf = onOpenPdf) }
    LaunchedEffect(Unit) {
        store.bootstrap()
        onReady(AppHandle(store))
    }
    val state by store.state.collectAsState()
    val feedback = rememberAppHapticFeedback()
    val onEvent: (Event) -> Unit = remember(store, feedback) {
        { event ->
            val before = store.state.value
            store.onEvent(event)
            eventHaptic(event, before, store.state.value)?.let(feedback)
        }
    }

    // Hard gate: mandatory sign-in. No account (when auth is configured) → nothing but the gate.
    val gated = !state.booting && state.authConfigured && state.account == null

    // Only the visible reader needs to keep the screen awake.
    val readerOpen = state.current is Screen.Reader && !gated
    LaunchedEffect(readerOpen) { onReaderActive(readerOpen) }

    // System back navigates the app's own stack; only a true root lets the app close.
    // While gated there's nowhere to go back to — let the platform close the app.
    androidx.compose.ui.backhandler.BackHandler(enabled = state.canHandleBack && !gated) {
        onEvent(Event.SystemBack)
    }

    val systemDark = isSystemInDarkTheme()
    val dark = when (state.theme) {
        ThemeChoice.SYSTEM -> systemDark
        ThemeChoice.LIGHT -> false
        ThemeChoice.DARK -> true
        ThemeChoice.SUNSET -> com.nibble.app.core.domain.Time.hour().let { it >= 20 || it < 7 }
    }

    NibbleTheme(dark = dark) {
        val colors = LocalNibbleColors.current
        CompositionLocalProvider(
            LocalAppHaptics provides feedback,
            LocalImportEpub provides { feedback(HapticCue.TAP); onImportEpub() },
            LocalPostDrip provides { feedback(HapticCue.TAP); onPostDrip() },
            LocalShareText provides { message -> feedback(HapticCue.TAP); onShareText(message) },
            LocalReduceMotion provides reduceMotion,
        ) {
            // Nibble is a phone layout (no tablet-specific screens in v1); on a large or
            // unfolded screen we cap content to a phone width and centre it (§1 scope).
            Box(Modifier.fillMaxSize().background(colors.paper), contentAlignment = Alignment.TopCenter) {
                if (state.booting || state.books.isEmpty()) {
                    Column(
                        Modifier.align(Alignment.Center).widthIn(max = AppDimens.loadingMaxWidth)
                            .padding(AppDimens.loadingPadding).semantics { liveRegion = LiveRegionMode.Polite },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(AppDimens.loadingGap),
                    ) {
                        CookieIcon(colors.clay, Modifier.size(AppDimens.loadingBrandSize))
                        Text(
                            if (state.booting) stringResource(Res.string.app_opening_library) else stringResource(Res.string.app_library_unavailable),
                            style = LocalNibbleType.current.title,
                            color = colors.ink, textAlign = TextAlign.Center,
                        )
                        if (state.booting) {
                            CircularProgressIndicator(Modifier.size(AppDimens.loadingIndicatorSize), color = colors.clay, strokeWidth = AppDimens.loadingIndicatorStroke)
                        } else {
                            Text(
                                stringResource(Res.string.app_library_retry_description),
                                color = colors.inkMuted, style = LocalNibbleType.current.body,
                                textAlign = TextAlign.Center,
                            )
                            ClayButton(stringResource(Res.string.app_try_again), {
                                feedback(HapticCue.TAP)
                                scope.launch { store.bootstrap() }
                            })
                        }
                    }
                    return@Box
                }
                if (gated) {
                    // Sign-in is required before anything else (§ mandatory onboarding).
                    Box(Modifier.fillMaxHeight().widthIn(max = AppDimens.contentMaxWidth).fillMaxWidth().windowInsetsPadding(WindowInsets.systemBars)) {
                        com.nibble.app.feature.auth.AuthScreen(state, onEvent, mandatory = true)
                    }
                    return@Box
                }
                Box(Modifier.fillMaxHeight().widthIn(max = AppDimens.contentMaxWidth).fillMaxWidth()) {
                // Home leaves composition whenever the reader (or any full screen) is on
                // top; this root-level holder keeps its saveable state — the shelf/tab
                // scroll positions included — so returning lands where you left off.
                val homeState = rememberSaveableStateHolder()
                when (val screen = state.current) {
                    Screen.Diagnosis ->
                        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
                            DiagnosisScreen(state, onEvent)
                        }
                    Screen.PickBook ->
                        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
                            PickBookScreen(state, onEvent)
                        }
                    Screen.Home -> homeState.SaveableStateProvider("home") { HomeScaffold(state, onEvent) }
                    is Screen.Reader -> ReaderScreen(state, onEvent)
                    is Screen.Reward ->
                        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
                            RewardScreen(state, onEvent)
                        }
                    Screen.SavedLines ->
                        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
                            com.nibble.app.feature.lines.SavedLinesScreen(state, onEvent)
                        }
                    Screen.Auth ->
                        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
                            com.nibble.app.feature.auth.AuthScreen(state, onEvent)
                        }
                }
                }
            }
        }
    }
}

@Composable
private fun HomeScaffold(
    state: com.nibble.app.core.data.AppState,
    onEvent: (Event) -> Unit,
) {
    val tabs = listOf(
        BottomDest(Icons.AutoMirrored.Filled.MenuBook, stringResource(Res.string.tab_today)),
        BottomDest(Icons.AutoMirrored.Filled.MenuBook, stringResource(Res.string.tab_shelf)),
        BottomDest(Icons.Filled.ShowChart, stringResource(Res.string.tab_damage)),
        BottomDest(Icons.Filled.Person, stringResource(Res.string.tab_you)),
    )
    val tabState = rememberSaveableStateHolder()
    Column(Modifier.fillMaxSize()) {
        Box(
            Modifier.weight(1f).fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars),
        ) {
            tabState.SaveableStateProvider(state.tab.name) {
                when (state.tab) {
                    Tab.TODAY -> HomeTodayScreen(state, onEvent)
                    Tab.SHELF -> ShelfScreen(state, onEvent)
                    Tab.DAMAGE -> DamageReportScreen(state, onEvent)
                    Tab.YOU -> YouScreen(state, onEvent)
                }
            }
        }
        Box(Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
            NibbleBottomBar(
                destinations = tabs,
                selectedIndex = state.tab.ordinal,
                onSelect = { onEvent(Event.SelectTab(Tab.entries[it])) },
            )
        }
    }
}
