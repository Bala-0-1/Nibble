package com.nibble.app.feature.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.nibble.app.core.audio.NarratorState
import com.nibble.app.core.data.AppState
import com.nibble.app.core.data.Event
import com.nibble.app.core.data.currentNibble
import com.nibble.app.core.design.ClayButton
import com.nibble.app.core.design.LocalNibbleColors
import com.nibble.app.core.design.LocalAppHaptics
import com.nibble.app.core.design.HapticCue
import com.nibble.app.core.design.LocalNibbleType
import com.nibble.app.core.design.ProseText
import com.nibble.app.core.design.NibbleProgressBar
import com.nibble.app.core.design.tap
import com.nibble.app.core.design.Dimens
import com.nibble.app.core.design.Radii
import com.nibble.app.core.design.ReaderColors
import com.nibble.app.core.design.ReaderDimens
import com.nibble.app.core.design.ReaderTypography
import com.nibble.app.core.domain.ReaderMode
import com.nibble.app.core.dict.WordSelection
import com.nibble.app.core.text.TextWord
import com.nibble.app.core.text.wordAt
import com.nibble.app.core.text.readingTextSlice
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt
import com.nibble.app.resources.*
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.pluralStringResource

@Composable
fun ReaderScreen(state: AppState, onEvent: (Event) -> Unit) {
    val c = LocalNibbleColors.current
    val r = state.reader ?: return
    val book = state.bookOf(r.bookId) ?: return
    val pos = state.position(r.bookId)
    val spineIndex = pos?.spineIndex ?: book.spine.first().index
    val chapter = book.spine.firstOrNull { it.index == spineIndex } ?: book.spine.first()

    val audioActive = r.audio == NarratorState.SPEAKING || r.audio == NarratorState.PAUSED
    val undoAvailable = state.undoJump?.position?.bookId == r.bookId
    Box(Modifier.fillMaxSize().background(if (audioActive) ReaderColors.audioBackground else c.paperSunk)) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.navigationBars)) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    audioActive -> HandsFreeView(state, onEvent, chapter.plainText)
                    else -> when (r.mode) {
                        ReaderMode.NIBBLES -> NibbleView(state, onEvent, chapter.plainText, chapter.images)
                        ReaderMode.CHAPTER -> ChapterView(state, onEvent, chapter.title, chapter.plainText, chapter.images)
                        ReaderMode.FEED -> FeedView(state, onEvent, chapter.plainText)
                    }
                }
            }
            if (undoAvailable) ReadingJumpBanner(audioActive, onEvent)
        }
        if (r.controlsOpen) {
            ReaderControlsSheet(state, onEvent)
        }
        if (r.historyOpen) {
            ReadingHistorySheet(state, onEvent)
        }
        state.lookup?.let { DefinitionSheet(it, onEvent) }
    }
}

private fun defineWordAt(
    state: AppState, onEvent: (Event) -> Unit, spineIndex: Int, textStart: Int, word: TextWord,
) {
    val reader = state.reader ?: return
    onEvent(Event.DefineWord(
        word.word,
        WordSelection(reader.bookId, spineIndex, textStart + word.start, textStart + word.endExclusive),
        reader.navigationRevision,
    ))
}

@Composable
private fun mmss(totalSeconds: Int): String {
    val m = totalSeconds / 60
    val s = totalSeconds % 60
    return stringResource(Res.string.reader_time_mmss, m, s.toString().padStart(2, '0'))
}

/** Floating action pill shown above a live text selection: Copy · Define · Like. */
@Composable
private fun SelectionMenu(saved: Boolean, onCopy: () -> Unit, onDefine: () -> Unit, onLike: () -> Unit) {
    val c = LocalNibbleColors.current
    Row(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(c.card)
            .border(1.dp, c.rule, RoundedCornerShape(12.dp))
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SelectionMenuItem(stringResource(Res.string.selection_copy), c.ink, onCopy)
        SelectionMenuDivider()
        SelectionMenuItem(stringResource(Res.string.selection_define), c.ink, onDefine)
        SelectionMenuDivider()
        SelectionMenuItem(
            if (saved) stringResource(Res.string.selection_liked) else stringResource(Res.string.selection_like),
            if (saved) c.clay else c.ink, onLike,
        )
    }
}

@Composable
private fun SelectionMenuItem(label: String, color: Color, onClick: () -> Unit) {
    val type = LocalNibbleType.current
    Text(
        label, color = color, style = type.kicker,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).tap { onClick() }.padding(horizontal = 12.dp, vertical = 10.dp),
    )
}

@Composable
private fun SelectionMenuDivider() {
    val c = LocalNibbleColors.current
    Box(Modifier.size(width = 1.dp, height = 18.dp).background(c.rule))
}

/** An anchored illustration: full width, alt text as caption and for screen readers. */
@Composable
private fun Illustration(anchor: com.nibble.app.core.domain.ImageAnchor, modifier: Modifier = Modifier) {
    val c = LocalNibbleColors.current
    val image = com.nibble.app.core.design.rememberBookImage(anchor.path) ?: return
    val illustrationLabel = stringResource(Res.string.reader_illustration)
    Column(modifier.fillMaxWidth()) {
        androidx.compose.foundation.Image(
            bitmap = image,
            contentDescription = anchor.alt.ifBlank { illustrationLabel },
            contentScale = androidx.compose.ui.layout.ContentScale.FillWidth,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(ReaderDimens.illustrationCornerRadius)),
        )
        if (anchor.alt.isNotBlank()) {
            Text(anchor.alt, color = c.inkFaint, fontSize = ReaderTypography.captionSize, modifier = Modifier.padding(top = ReaderDimens.captionGap))
        }
    }
}

/** 2d — Reader · the nibble card. */
@Composable
private fun NibbleView(
    state: AppState,
    onEvent: (Event) -> Unit,
    chapterText: String,
    chapterImages: List<com.nibble.app.core.domain.ImageAnchor> = emptyList(),
) {
    val c = LocalNibbleColors.current
    val type = LocalNibbleType.current
    val r = state.reader!!
    val nibs = state.nibbles(r.bookId)
    val nib = state.currentNibble() ?: nibs.firstOrNull() ?: return
    val total = nibs.size

    val slice = readingTextSlice(chapterText, nib.startChar, nib.endChar)
    val text = slice.text
    val nibbleDescription = stringResource(Res.string.reader_nibble_description, nib.index + 1, total, text)
    val beatsRel = nib.beats.map { (it.first - slice.startChar).coerceAtLeast(0)..(it.last - slice.startChar).coerceAtMost(text.length - 1) }
    val cb = r.currentBeat.coerceIn(0, (beatsRel.size - 1).coerceAtLeast(0))

    val remainingFrac = 1f - (cb + 1f) / beatsRel.size.coerceAtLeast(1)
    val secondsLeft = (nib.wordCount * remainingFrac / state.wpm.coerceAtLeast(1) * 60f).toInt().coerceAtLeast(0)
    val scroll = rememberScrollState()
    LaunchedEffect(r.bookId, nib.index, r.navigationRevision) { scroll.scrollTo(0) }

    // Drive-style free selection — local to this nibble, cleared whenever the nibble changes.
    val clipboard = LocalClipboardManager.current
    var selection by remember(r.bookId, nib.index, r.navigationRevision) { mutableStateOf<IntRange?>(null) }

    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)
            .padding(horizontal = ReaderDimens.readingHorizontalPadding, vertical = ReaderDimens.nibbleVerticalPadding),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Box(Modifier.size(Dimens.touchMin).tap { onEvent(Event.CloseReader) }, contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Close, stringResource(Res.string.reader_close), tint = c.inkFaint, modifier = Modifier.size(ReaderDimens.toolbarIconSize))
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                NibbleProgressBar(total = total, current = nib.index, window = 3)
            }
            // Saving a line now lives on the long-press selection menu (Copy / Define / Like),
            // so the toolbar keeps only Close and the reading controls.
            Box(Modifier.size(Dimens.touchMin).tap { onEvent(Event.OpenControls) }, contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Tune, stringResource(Res.string.reader_controls_title), tint = c.inkFaint, modifier = Modifier.size(ReaderDimens.toolbarIconSize))
            }
        }
        Spacer(Modifier.size(Dimens.sectionGap))
        Text(stringResource(Res.string.reader_book_chapter, book(state), nib.spineIndex + 1).uppercase(), color = c.inkFaint, style = type.kicker)
        Spacer(Modifier.size(ReaderDimens.sectionGap))
        Box(Modifier.weight(1f).verticalScroll(scroll)) {
            Column {
                // On-device "previously" recap when resuming mid-book (§12).
                r.recap?.let {
                    com.nibble.app.core.design.RecapCallout(stringResource(Res.string.reader_previously), it)
                    Spacer(Modifier.size(ReaderDimens.nibbleContentGap))
                }
                ProseText(
                    text = text,
                    style = type.prose.copy(fontSize = ReaderTypography.proseSize * state.textScale, lineHeight = ReaderTypography.proseLineHeight * state.textScale),
                    textColor = com.nibble.app.core.design.ReaderColors.ink(state.readerInk, c),
                    // Neither a tap highlight nor upcoming-text dimming — the reader keeps their
                    // own place. Only the long-press drag selection is highlighted now.
                    onTapOffset = { onEvent(Event.SelectBeat(r.bookId, nib.index, slice.startChar + it, r.navigationRevision)) },
                    onAdvanceSentence = { onEvent(Event.TapAdvanceBeat) },
                    // Long-press now opens a draggable selection (Copy / Define / Like) instead of
                    // jumping straight to a definition — Define still lives on the selection menu.
                    selection = selection,
                    onSelectionChange = { selection = it },
                    selectionMenu = selection?.let { sel ->
                        {
                            val startAbs = slice.startChar + sel.first
                            val selText = text.substring(
                                sel.first.coerceIn(0, text.length),
                                (sel.last + 1).coerceIn(0, text.length),
                            )
                            val saved = state.isLineSaved(r.bookId, nib.spineIndex, startAbs)
                            SelectionMenu(
                                saved = saved,
                                onCopy = { clipboard.setText(AnnotatedString(selText)); selection = null },
                                onDefine = {
                                    val w = wordAt(text, sel.first) ?: wordAt(text, sel.first + 1)
                                    if (w != null) defineWordAt(state, onEvent, nib.spineIndex, slice.startChar, w)
                                    selection = null
                                },
                                onLike = {
                                    onEvent(Event.SaveSelection(
                                        r.bookId, nib.spineIndex, startAbs,
                                        slice.startChar + sel.last + 1, selText,
                                    ))
                                    selection = null
                                },
                            )
                        }
                    },
                    // Screen readers get the whole nibble as one block with its position (§13).
                    modifier = Modifier.fillMaxWidth()
                        .semantics(mergeDescendants = true) { contentDescription = nibbleDescription },
                )
                // Illustrations whose anchor falls inside this nibble's range.
                chapterImages.filter { it.charOffset >= nib.startChar && it.charOffset < nib.endChar }.forEach { anchor ->
                    Spacer(Modifier.size(ReaderDimens.nibbleContentGap))
                    Illustration(anchor)
                }
                // On-device character gloss for a character introduced earlier; hidden if none.
                r.gloss?.let {
                    Spacer(Modifier.size(ReaderDimens.nibbleContentGap))
                    com.nibble.app.core.design.RecapCallout(stringResource(Res.string.reader_who), it)
                }
            }
        }
        Spacer(Modifier.size(ReaderDimens.nibbleContentGap))
        val isLast = nib.index >= total - 1
        Column(
            Modifier.fillMaxWidth()
                .pointerInput(nib.index) {
                    var dy = 0f
                    detectVerticalDragGestures(
                        onDragStart = { dy = 0f },
                        onVerticalDrag = { _, delta -> dy += delta },
                        onDragEnd = {
                            if (dy < -ReaderDimens.nibbleSwipeThresholdPx) onEvent(Event.NextNibble)
                            else if (dy > ReaderDimens.nibbleSwipeThresholdPx) onEvent(Event.PrevNibble)
                        },
                    )
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(ReaderDimens.contentGap),
        ) {
            // Overall book progress.
            Box(Modifier.fillMaxWidth().height(ReaderDimens.progressHeight).clip(RoundedCornerShape(ReaderDimens.progressCornerRadius)).background(ReaderColors.progressTrack(c))) {
                Box(Modifier.fillMaxWidth(((nib.index + 1f) / total.coerceAtLeast(1))).height(ReaderDimens.progressHeight).clip(RoundedCornerShape(ReaderDimens.progressCornerRadius)).background(c.clay))
            }
            Text(stringResource(Res.string.reader_nibble_progress, nib.index + 1, total, mmss(secondsLeft)), color = c.inkFaint, fontSize = ReaderTypography.metadataSize)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ReaderDimens.contentGap), verticalAlignment = Alignment.CenterVertically) {
                ReaderTextAction(stringResource(Res.string.reader_previous), enabled = nib.index > 0, onClick = { onEvent(Event.PrevNibble) }, modifier = Modifier.weight(1f))
                ClayButton(
                    if (isLast) stringResource(Res.string.reader_finish) else stringResource(Res.string.reader_next),
                    onClick = { onEvent(Event.NextNibble) },
                    trailing = Icons.AutoMirrored.Filled.ArrowForward,
                    modifier = Modifier.weight(1f),
                    faceHeight = Dimens.touchMin,
                    fontSize = ReaderTypography.navigationActionSize,
                )
            }
        }
    }
}

@Composable
private fun book(state: AppState): String = state.bookOf(state.reader?.bookId)?.shortTitle ?: stringResource(Res.string.reader_default_book_title)

/** Full chapter view restores and reports the same canonical bookmark as the other modes. */
@Composable
private fun ChapterView(
    state: AppState,
    onEvent: (Event) -> Unit,
    title: String,
    chapterText: String,
    chapterImages: List<com.nibble.app.core.domain.ImageAnchor> = emptyList(),
) {
    val c = LocalNibbleColors.current
    val type = LocalNibbleType.current
    val r = state.reader!!
    val book = state.bookOf(r.bookId)
    val pos = state.position(r.bookId)
    val ordinal = book?.spine?.indexOfFirst { it.index == pos?.spineIndex }?.coerceAtLeast(0) ?: 0
    val chapters = book?.spine?.size ?: 1
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars).padding(horizontal = Dimens.gutter, vertical = ReaderDimens.screenVerticalPadding)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ReaderIconAction(Icons.Filled.Close, stringResource(Res.string.reader_close), c.inkFaint) { onEvent(Event.CloseReader) }
            Text(title, style = type.title.copy(fontSize = ReaderTypography.chapterTitleSize, lineHeight = ReaderTypography.chapterTitleLineHeight), color = c.ink, modifier = Modifier.weight(1f))
            ReaderIconAction(Icons.Filled.Tune, stringResource(Res.string.reader_controls_title), c.inkFaint) { onEvent(Event.OpenControls) }
        }
        Spacer(Modifier.size(ReaderDimens.contentGap))
        key(r.bookId, pos?.spineIndex, state.textScale, r.navigationRevision) {
            ChapterContent(
                chapterText = chapterText,
                images = chapterImages,
                initialCharOffset = pos?.charOffset ?: 0,
                textScale = state.textScale,
                inkColor = com.nibble.app.core.design.ReaderColors.ink(state.readerInk, c),
                onScroll = { onEvent(Event.ScrollTo(it, r.navigationRevision)) },
                onWordLongPress = { word, start -> defineWordAt(state, onEvent, pos?.spineIndex ?: 0, start, word) },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }
        Spacer(Modifier.size(ReaderDimens.contentGap))
        Text(stringResource(Res.string.reader_chapter_progress, ordinal + 1, chapters), color = c.inkFaint, fontSize = ReaderTypography.metadataSize, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        Spacer(Modifier.size(ReaderDimens.detailGap))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ReaderDimens.contentGap), verticalAlignment = Alignment.CenterVertically) {
            ReaderTextAction(stringResource(Res.string.reader_previous), enabled = ordinal > 0, onClick = { onEvent(Event.PrevChapter) }, modifier = Modifier.weight(1f))
            ClayButton(
                if (ordinal < chapters - 1) stringResource(Res.string.reader_next_chapter) else stringResource(Res.string.reader_done_for_now),
                onClick = { onEvent(if (ordinal < chapters - 1) Event.NextChapter else Event.CloseReader) },
                modifier = Modifier.weight(1f),
                faceHeight = Dimens.touchMin,
                fontSize = ReaderTypography.compactNavigationActionSize,
            )
        }
    }
}

@Composable
private fun ChapterContent(
    chapterText: String,
    images: List<com.nibble.app.core.domain.ImageAnchor>,
    initialCharOffset: Int,
    textScale: Float,
    inkColor: androidx.compose.ui.graphics.Color,
    onScroll: (Int) -> Unit,
    onWordLongPress: (TextWord, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val type = LocalNibbleType.current
    val paragraphs = remember(chapterText) {
        var start = 0
        chapterText.split("\n\n").map { text -> (start to text).also { start += text.length + 2 } }
    }
    val savedChar = remember { initialCharOffset.coerceIn(0, chapterText.length) }
    val target = remember { paragraphs.indexOfLast { it.first <= savedChar }.coerceAtLeast(0) }
    val tops = remember { mutableStateMapOf<Int, Float>() }
    val layouts = remember { mutableStateMapOf<Int, TextLayoutResult>() }
    val scroll = rememberScrollState()
    var restored by remember { mutableStateOf(false) }

    // Only restore when entering this chapter or changing text size, never after a bookmark write.
    LaunchedEffect(Unit) {
        if (savedChar > 0) {
            val (top, layout) = snapshotFlow {
                val top = tops[target]
                val layout = layouts[target]
                if (top != null && layout != null && scroll.maxValue != Int.MAX_VALUE) top to layout else null
            }.filterNotNull().first()
            val relative = (savedChar - paragraphs[target].first).coerceIn(0, paragraphs[target].second.length)
            val y = top + layout.getLineTop(layout.getLineForOffset(relative))
            scroll.scrollTo(y.roundToInt().coerceIn(0, scroll.maxValue))
        }
        restored = true
    }
    LaunchedEffect(Unit) {
        snapshotFlow {
            if (!restored || !scroll.isScrollInProgress) null
            else {
                val index = tops.entries.filter { it.value <= scroll.value }
                    .maxByOrNull { it.value }?.key ?: 0
                layouts[index]?.let { layout ->
                    val line = layout.getLineForVerticalPosition((scroll.value - (tops[index] ?: 0f)).coerceAtLeast(0f))
                    (paragraphs[index].first + layout.getLineStart(line)).coerceIn(0, chapterText.length)
                }
            }
        }.filterNotNull().distinctUntilChanged().collect { onScroll(it) }
    }

    Column(modifier.verticalScroll(scroll)) {
        paragraphs.forEachIndexed { index, (start, text) ->
            images.filter { it.charOffset in start until start + text.length + 2 }.forEach { anchor ->
                Illustration(anchor, Modifier.padding(bottom = Dimens.sectionGap))
            }
            ProseText(
                text,
                style = type.prose.copy(fontSize = ReaderTypography.chapterProseSize * textScale, lineHeight = ReaderTypography.chapterProseLineHeight * textScale),
                textColor = inkColor,
                onWordLongPress = { onWordLongPress(it, start) },
                onTextLayout = { layouts[index] = it },
                modifier = Modifier.padding(bottom = Dimens.sectionGap).onGloballyPositioned {
                    tops[index] = it.positionInParent().y
                },
            )
        }
    }
}

/** Feed keeps one sentence in focus, with room to scroll at any text size. */
@Composable
private fun FeedView(state: AppState, onEvent: (Event) -> Unit, chapterText: String) {
    val haptics = LocalAppHaptics.current
    val c = LocalNibbleColors.current
    val type = LocalNibbleType.current
    val r = state.reader!!
    val nib = state.currentNibble() ?: return
    val beats = nib.beats
    if (beats.isEmpty()) return
    val cb = r.currentBeat.coerceIn(0, beats.lastIndex)
    fun beatText(i: Int): String = if (i in beats.indices) chapterText.substring(beats[i].first, beats[i].last + 1).trim() else ""
    val focusedText = readingTextSlice(chapterText, beats[cb].first, beats[cb].last + 1)
    val beatWords = (nib.wordCount.toFloat() / beats.size).coerceAtLeast(1f)
    val beatSecs = (beatWords / state.wpm.coerceAtLeast(1) * 60f).toInt().coerceAtLeast(5)
    val beatSaved = state.isLineSaved(r.bookId, nib.spineIndex, beats[cb].first)
    var whoOpen by remember(r.bookId, nib.index, cb) { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars).padding(horizontal = Dimens.gutter, vertical = ReaderDimens.screenVerticalPadding),
        verticalArrangement = Arrangement.spacedBy(ReaderDimens.contentGap),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ReaderIconAction(Icons.Filled.Close, stringResource(Res.string.reader_close), c.inkFaint) { onEvent(Event.CloseReader) }
            Text(book(state), style = type.label, color = c.inkMuted, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            ReaderIconAction(Icons.Filled.Tune, stringResource(Res.string.reader_controls_title), c.inkFaint) { onEvent(Event.OpenControls) }
        }
        Text(stringResource(Res.string.reader_feed_progress, nib.index + 1, cb + 1, beats.size), color = c.clay, style = type.label)
        key(r.bookId, nib.index, cb, r.navigationRevision) {
            Column(
                Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(Radii.hero)).background(c.card)
                    .verticalScroll(rememberScrollState()).padding(Dimens.gutter),
                verticalArrangement = Arrangement.spacedBy(ReaderDimens.sectionGap),
            ) {
                if (cb > 0) Text(stringResource(Res.string.reader_previous_excerpt, beatText(cb - 1).takeLast(70)), style = type.proseTight, color = c.inkFaint)
                Text(pluralStringResource(Res.plurals.reader_about_seconds, beatSecs, beatSecs), color = c.inkFaint, style = type.label)
                ProseText(
                    text = focusedText.text,
                    style = type.prose.copy(fontSize = ReaderTypography.proseSize * state.textScale, lineHeight = ReaderTypography.proseLineHeight * state.textScale),
                    textColor = com.nibble.app.core.design.ReaderColors.ink(state.readerInk, c),
                    onWordLongPress = { defineWordAt(state, onEvent, nib.spineIndex, focusedText.startChar, it) },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (whoOpen) com.nibble.app.core.design.RecapCallout(stringResource(Res.string.reader_who), r.gloss ?: stringResource(Res.string.reader_who_fallback))
                if (cb < beats.lastIndex) {
                    Text(stringResource(Res.string.reader_up_next), style = type.kicker, color = c.inkFaint)
                    Text(stringResource(Res.string.reader_next_excerpt, beatText(cb + 1).take(90)), style = type.proseTight, color = c.inkFaint)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ReaderDimens.detailGap)) {
            ReaderTextAction(if (beatSaved) stringResource(Res.string.reader_saved) else stringResource(Res.string.reader_save_line_short), onClick = { onEvent(Event.SaveCurrentLine) }, modifier = Modifier.weight(1f))
            ReaderTextAction(if (whoOpen) stringResource(Res.string.reader_who_hide) else stringResource(Res.string.reader_who_prompt), onClick = {
                whoOpen = !whoOpen
                haptics(if (whoOpen) HapticCue.TOGGLE_ON else HapticCue.TOGGLE_OFF)
            }, modifier = Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ReaderDimens.contentGap)) {
            ReaderTextAction(stringResource(Res.string.reader_previous_nibble), enabled = nib.index > 0, onClick = { onEvent(Event.PrevNibble) }, modifier = Modifier.weight(1f))
            ClayButton(
                text = when {
                    cb < beats.lastIndex -> stringResource(Res.string.reader_next_sentence)
                    nib.index == state.nibbles(r.bookId).lastIndex -> stringResource(Res.string.reader_finish)
                    else -> stringResource(Res.string.reader_next_nibble)
                },
                onClick = { onEvent(if (cb >= beats.lastIndex) Event.NextNibble else Event.TapAdvanceBeat) },
                modifier = Modifier.weight(1f),
                faceHeight = Dimens.touchMin,
                fontSize = ReaderTypography.compactNavigationActionSize,
            )
        }
    }
}

@Composable
internal fun ReaderIconAction(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    Box(
        Modifier.size(Dimens.touchMin).clip(RoundedCornerShape(ReaderDimens.actionCornerRadius)).tap(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, tint = tint, modifier = Modifier.size(ReaderDimens.actionIconSize))
    }
}

@Composable
private fun ReaderTextAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val c = LocalNibbleColors.current
    Box(
        modifier.defaultMinSize(minHeight = Dimens.touchMin).clip(RoundedCornerShape(ReaderDimens.actionCornerRadius))
            .tap(enabled = enabled, onClick = onClick).padding(horizontal = ReaderDimens.actionHorizontalPadding, vertical = ReaderDimens.actionVerticalPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (enabled) c.clay else c.inkFaint, style = LocalNibbleType.current.label, textAlign = TextAlign.Center)
    }
}
