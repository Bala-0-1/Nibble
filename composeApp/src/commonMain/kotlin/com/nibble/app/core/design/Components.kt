package com.nibble.app.core.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.onGloballyPositioned
import kotlin.math.roundToInt
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextLayoutResult
import com.nibble.app.core.text.TextWord
import com.nibble.app.core.text.wordAt
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import com.nibble.app.resources.*
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.pluralStringResource

/** Flat tap with no ripple — the design uses hard-edge press, not elevation/ripple. */
@Composable
fun Modifier.tap(enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    return this.clickable(interactionSource = src, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
}

// ---- Buttons ------------------------------------------------------------------

/** Flat clay action with press feedback; grows to fit wrapped or scaled text. */
@Composable
fun ClayButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leading: ImageVector? = null,
    trailing: ImageVector? = null,
    faceHeight: Dp = ComponentDimens.buttonHeight,
    fontSize: TextUnit = ComponentTypography.button,
) {
    val c = LocalNibbleColors.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(ComponentDimens.buttonRadius)
    val face = when {
        !enabled -> c.rule
        pressed -> if (c.isDark) c.clay.copy(alpha = ComponentColors.pressedDarkAlpha) else c.clayPress
        else -> c.clay
    }
    val foreground = if (enabled) c.onClay else c.inkMuted
    Box(
        modifier
            .heightIn(min = faceHeight.coerceAtLeast(Dimens.touchMin))
            .clip(shape)
            .background(face)
            .clickable(
                interactionSource = interaction, indication = null,
                enabled = enabled, role = Role.Button, onClick = onClick,
            )
            .padding(horizontal = ComponentDimens.buttonHorizontalPadding, vertical = ComponentDimens.buttonVerticalPadding),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ComponentDimens.buttonIconGap, Alignment.CenterHorizontally),
        ) {
            if (leading != null) Icon(leading, null, tint = foreground, modifier = Modifier.size(ComponentDimens.buttonLeadingIcon))
            Text(
                text, color = foreground, fontSize = fontSize,
                fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                style = LocalNibbleType.current.body,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (trailing != null) Icon(trailing, null, tint = foreground, modifier = Modifier.size(ComponentDimens.buttonTrailingIcon))
        }
    }
}

/** Text-only secondary action with a 48dp minimum target. */
@Composable
fun QuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalNibbleColors.current
    Box(
        modifier.fillMaxWidth().defaultMinSize(minHeight = Dimens.touchMin).tap(onClick = onClick)
            .padding(horizontal = ComponentDimens.quietHorizontalPadding, vertical = ComponentDimens.quietVerticalPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = c.inkMuted, fontSize = ComponentTypography.quietButton, textAlign = TextAlign.Center, style = LocalNibbleType.current.body)
    }
}

// ---- Surfaces -----------------------------------------------------------------

enum class CardTone { Paper, Ink, Moss }

@Composable
fun PaperCard(
    modifier: Modifier = Modifier,
    tone: CardTone = CardTone.Paper,
    radius: Dp = Radii.card,
    content: @Composable () -> Unit,
) {
    val c = LocalNibbleColors.current
    val shape = RoundedCornerShape(radius)
    val bg = when (tone) {
        CardTone.Paper -> c.card
        CardTone.Ink -> c.ink
        CardTone.Moss -> c.moss
    }
    val base = Modifier.clip(shape).background(bg)
    val bordered = if (tone == CardTone.Paper) base.border(ComponentDimens.border, c.rule, shape) else base
    Box(modifier.then(bordered)) { content() }
}

// ---- Book cover ---------------------------------------------------------------

/** 3:4 cover: the real extracted image when one exists, else the typographic card (§4). */
@Composable
fun BookCover(
    title: String,
    ground: Color,
    accent: Color,
    onColor: Color,
    modifier: Modifier = Modifier,
    author: String? = null,
    imagePath: String? = null,
) {
    val image = rememberBookImage(imagePath)
    if (image != null) {
        androidx.compose.foundation.Image(
            bitmap = image,
            contentDescription = stringResource(Res.string.common_cover_description, title),
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = modifier.aspectRatio(ComponentDimens.bookCoverAspectRatio).clip(RoundedCornerShape(ComponentDimens.coverRadius)),
        )
        return
    }
    Column(
        modifier
            .aspectRatio(ComponentDimens.bookCoverAspectRatio)
            .clip(RoundedCornerShape(ComponentDimens.coverRadius))
            .background(ground)
            .padding(ComponentDimens.coverPadding),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(Modifier.width(ComponentDimens.coverRuleWidth).height(ComponentDimens.coverRuleHeight).background(accent))
        Column {
            Text(
                title, color = onColor,
                style = LocalNibbleType.current.title.copy(fontSize = ComponentTypography.coverTitle, lineHeight = ComponentTypography.coverTitleLineHeight),
            )
            if (author != null) {
                Text(
                    author.uppercase(), color = onColor.copy(alpha = ComponentColors.coverAuthorAlpha),
                    fontSize = ComponentTypography.coverAuthor, letterSpacing = ComponentTypography.coverAuthorTracking, fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = ComponentDimens.coverAuthorGap),
                    style = LocalNibbleType.current.label,
                )
            }
        }
    }
}

/** Small cover thumbnail for list rows: real cover cropped, or the ground colour. */
@Composable
fun CoverThumb(imagePath: String?, ground: Color, modifier: Modifier = Modifier) {
    val image = rememberBookImage(imagePath)
    Box(modifier.background(ground)) {
        if (image != null) {
            androidx.compose.foundation.Image(
                bitmap = image,
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

// ---- Progress -----------------------------------------------------------------

/** Segment pills; the current segment is wider (§4). */
@Composable
fun NibbleProgressBar(total: Int, current: Int, modifier: Modifier = Modifier, window: Int = 5) {
    val c = LocalNibbleColors.current
    // Show a window of pills centred loosely on the current index.
    val start = (current - 2).coerceIn(0, (total - window).coerceAtLeast(0))
    val end = (start + window).coerceAtMost(total)
    val progressLabel = if (total > 0) stringResource(Res.string.common_nibble_position, (current + 1).coerceIn(1, total), total)
        else stringResource(Res.string.common_no_nibbles)
    Row(
        modifier.semantics {
            progressBarRangeInfo = ProgressBarRangeInfo(
                (current + 1).coerceIn(0, total.coerceAtLeast(0)).toFloat(),
                0f..total.coerceAtLeast(1).toFloat(),
            )
            stateDescription = progressLabel
        },
        horizontalArrangement = Arrangement.spacedBy(ComponentDimens.progressGap), verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in start until end) {
            val isCurrent = i == current
            val done = i <= current
            Box(
                Modifier
                    .width(if (isCurrent) ComponentDimens.progressActiveWidth else ComponentDimens.progressWidth)
                    .height(ComponentDimens.progressHeight)
                    .clip(RoundedCornerShape(ComponentDimens.progressRadius))
                    .background(if (done) c.clay else c.rule),
            )
        }
    }
}

// ---- Streak -------------------------------------------------------------------

@Composable
fun StreakPill(count: Int, modifier: Modifier = Modifier) {
    val c = LocalNibbleColors.current
    val streakLabel = pluralStringResource(Res.plurals.common_reading_streak, count, count)
    Row(
        modifier
            .clearAndSetSemantics { contentDescription = streakLabel }
            .clip(RoundedCornerShape(ComponentDimens.pillRadius))
            .background(c.moss)
            .padding(horizontal = ComponentDimens.streakHorizontalPadding, vertical = ComponentDimens.streakVerticalPadding),
        horizontalArrangement = Arrangement.spacedBy(ComponentDimens.streakIconGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.LocalFireDepartment, null, tint = c.mossLeaf, modifier = Modifier.size(ComponentDimens.streakIcon))
        Text(count.toString(), color = c.onMoss, fontSize = ComponentTypography.streakCount, fontWeight = FontWeight.Bold)
    }
}

// ---- Segmented control --------------------------------------------------------

/** Selection is ink-filled, not clay (§4). */
@Composable
fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalNibbleColors.current
    val trackBg = if (c.isDark) ComponentColors.segmentedTrackDark else ComponentColors.segmentedTrackLight
    Row(
        modifier
            .selectableGroup()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(ComponentDimens.segmentedRadius))
            .background(trackBg)
            .padding(ComponentDimens.segmentedPadding),
        horizontalArrangement = Arrangement.spacedBy(ComponentDimens.segmentedGap),
    ) {
        options.forEachIndexed { i, label ->
            val selected = i == selectedIndex
            Box(
                Modifier.weight(1f).fillMaxHeight()
                    .defaultMinSize(minHeight = Dimens.touchMin)
                    .clip(RoundedCornerShape(ComponentDimens.segmentRadius))
                    .background(if (selected) c.ink else Color.Transparent)
                    .selectable(
                        selected = selected, role = Role.RadioButton,
                        interactionSource = remember { MutableInteractionSource() }, indication = null,
                        onClick = { onSelect(i) },
                    )
                    .padding(horizontal = ComponentDimens.segmentHorizontalPadding, vertical = ComponentDimens.segmentVerticalPadding),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = if (selected) c.paper else c.inkMuted,
                    fontSize = ComponentTypography.segmentedLabel,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

// ---- Bottom bar ---------------------------------------------------------------

data class BottomDest(val icon: ImageVector, val label: String)

@Composable
fun NibbleBottomBar(
    destinations: List<BottomDest>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    brandFirst: Boolean = true,
) {
    val c = LocalNibbleColors.current
    Row(
        modifier
            .fillMaxWidth()
            .background(c.card)
            .selectableGroup()
            .padding(top = ComponentDimens.bottomBarTopPadding, start = ComponentDimens.bottomBarHorizontalPadding, end = ComponentDimens.bottomBarHorizontalPadding, bottom = ComponentDimens.bottomBarBottomPadding),
    ) {
        destinations.forEachIndexed { i, dest ->
            val selected = i == selectedIndex
            val tint = if (selected) c.clay else c.inkFaint
            Column(
                Modifier.weight(1f).defaultMinSize(minHeight = ComponentDimens.bottomTabHeight)
                    .clip(RoundedCornerShape(ComponentDimens.bottomTabRadius))
                    .background(if (selected) c.clayWash else Color.Transparent)
                    .selectable(
                        selected = selected, role = Role.Tab,
                        interactionSource = remember { MutableInteractionSource() }, indication = null,
                        onClick = { onSelect(i) },
                    )
                    .padding(horizontal = ComponentDimens.bottomTabHorizontalPadding, vertical = ComponentDimens.bottomTabVerticalPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (brandFirst && i == 0) {
                    CookieIcon(tint, Modifier.size(ComponentDimens.bottomTabIcon))
                } else {
                    Icon(dest.icon, null, tint = tint, modifier = Modifier.size(ComponentDimens.bottomTabIcon))
                }
                Text(
                    dest.label, color = tint, fontSize = ComponentTypography.bottomTabLabel,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.padding(top = ComponentDimens.bottomTabLabelGap),
                )
            }
        }
    }
}

// ---- Prose --------------------------------------------------------------------

/** Marker and upcoming prose share the original text offsets. */
@Composable
fun ProseText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    textColor: Color? = null,   // reading-ink override; defaults to the theme ink
    markerRange: IntRange? = null,
    dimFrom: Int? = null,
    onTapOffset: ((Int) -> Unit)? = null,
    onAdvanceSentence: (() -> Unit)? = null,
    onWordLongPress: ((TextWord) -> Unit)? = null,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    // ---- Drive-style free selection (opt-in via onSelectionChange) ----
    // When wired, a long-press starts a word selection (draggable handles + a floating
    // Copy/Define/Like menu) instead of firing onWordLongPress, and a plain tap clears it.
    selection: IntRange? = null,
    onSelectionChange: ((IntRange?) -> Unit)? = null,
    selectionMenu: (@Composable () -> Unit)? = null,
) {
    val c = LocalNibbleColors.current
    val annotated: AnnotatedString = remember(text, markerRange, dimFrom, selection, c) {
        buildAnnotatedString {
            append(text)
            markerRange?.let {
                val start = it.first.coerceIn(0, text.length)
                val end = (it.last + 1).coerceIn(0, text.length)
                if (end > start) addStyle(SpanStyle(background = c.marker, color = c.ink), start, end)
            }
            dimFrom?.let {
                val start = it.coerceIn(0, text.length)
                if (start < text.length) addStyle(SpanStyle(color = c.inkFaint), start, text.length)
            }
            selection?.let {
                val start = it.first.coerceIn(0, text.length)
                val end = (it.last + 1).coerceIn(0, text.length)
                if (end > start) addStyle(SpanStyle(background = c.clayWash, color = c.ink), start, end)
            }
        }
    }
    var layout by remember(text) { mutableStateOf<TextLayoutResult?>(null) }
    val currentOnTap by rememberUpdatedState(onTapOffset)
    val currentOnWordLongPress by rememberUpdatedState(onWordLongPress)
    val currentOnSelection by rememberUpdatedState(onSelectionChange)
    val currentSelection by rememberUpdatedState(selection)
    val selectionEnabled = onSelectionChange != null
    val gestures = if (onTapOffset != null || onWordLongPress != null || selectionEnabled) {
        Modifier.pointerInput(text, onTapOffset != null, onWordLongPress != null, selectionEnabled) {
            detectTapGestures(
                onTap = { position ->
                    // With a live selection, any tap dismisses it (and a second tap on the
                    // same phrase therefore turns its highlight off); otherwise advance.
                    if (selectionEnabled && currentSelection != null) {
                        currentOnSelection?.invoke(null)
                    } else {
                        layout?.hitOffset(position)?.let { currentOnTap?.invoke(it) }
                    }
                },
                onLongPress = onLongPress@{ position ->
                    val offset = layout?.hitOffset(position) ?: return@onLongPress
                    val word = wordAt(text, offset) ?: return@onLongPress
                    if (selectionEnabled) currentOnSelection?.invoke(word.start..(word.endExclusive - 1))
                    else currentOnWordLongPress?.invoke(word)
                },
            )
        }
    } else Modifier
    val nextSentenceLabel = stringResource(Res.string.common_next_sentence)
    val action = if (onAdvanceSentence != null) Modifier.semantics {
        // Assistive activation has no touch coordinate; keep its explicit next-sentence action.
        onClick(label = nextSentenceLabel) { onAdvanceSentence(); true }
    } else Modifier
    Box(modifier) {
        Text(
            annotated, style = style, color = textColor ?: c.ink,
            onTextLayout = { layout = it; onTextLayout?.invoke(it) },
            modifier = Modifier.fillMaxWidth().then(gestures).then(action),
        )
        val lay = layout
        val sel = selection
        if (selectionEnabled && sel != null && lay != null && text.isNotEmpty()) {
            SelectionOverlay(
                text = text, layout = lay, selection = sel, handleColor = c.clay,
                onSelectionChange = { onSelectionChange?.invoke(it) },
                menu = selectionMenu,
            )
        }
    }
}

/** Draggable start/end handles plus the floating action menu for a live text selection. */
@Composable
private fun SelectionOverlay(
    text: String,
    layout: TextLayoutResult,
    selection: IntRange,
    handleColor: Color,
    onSelectionChange: (IntRange) -> Unit,
    menu: (@Composable () -> Unit)?,
) {
    val density = LocalDensity.current
    val len = text.length
    val first = selection.first.coerceIn(0, len)
    val lastExcl = (selection.last + 1).coerceIn(first, len)
    val startCaret = layout.getCursorRect(first)
    val endCaret = layout.getCursorRect(lastExcl)

    val ringColor = LocalNibbleColors.current.paper
    SelectionHandle(
        anchor = Offset(startCaret.left, startCaret.bottom), pointLeft = false,
        color = handleColor, ringColor = ringColor,
        label = stringResource(Res.string.selection_handle_start),
    ) { boxPos ->
        val off = layout.getOffsetForPosition(boxPos).coerceIn(0, selection.last)
        onSelectionChange(off..selection.last)
    }
    SelectionHandle(
        anchor = Offset(endCaret.left, endCaret.bottom), pointLeft = true,
        color = handleColor, ringColor = ringColor,
        label = stringResource(Res.string.selection_handle_end),
    ) { boxPos ->
        val newLast = (layout.getOffsetForPosition(boxPos) - 1).coerceIn(first, len - 1)
        onSelectionChange(first..newLast)
    }

    menu?.let { content ->
        var menuH by remember { mutableStateOf(0) }
        val gap = with(density) { 10.dp.toPx() }.roundToInt()
        val handlePx = with(density) { SelectionHandleSize.toPx() }.roundToInt()
        Box(
            Modifier
                .onGloballyPositioned { menuH = it.size.height }
                .offset {
                    val rawY = startCaret.top.roundToInt() - menuH - gap
                    // If there's no room above the first line, drop the menu below the selection.
                    val y = if (rawY >= 0) rawY else endCaret.bottom.roundToInt() + handlePx + gap
                    IntOffset(startCaret.left.roundToInt().coerceAtLeast(0), y)
                },
        ) { content() }
    }
}

/** Touch target for a selection handle — generous so the ball is easy to grab. */
private val SelectionHandleSize = 48.dp

@Composable
private fun SelectionHandle(
    anchor: Offset,
    pointLeft: Boolean,
    color: Color,
    ringColor: Color,
    label: String,
    onDrag: (Offset) -> Unit,
) {
    val touch = SelectionHandleSize
    val density = LocalDensity.current
    val halfPx = with(density) { touch.toPx() } / 2f
    val currentAnchor by rememberUpdatedState(anchor)
    val currentOnDrag by rememberUpdatedState(onDrag)
    var point by remember { mutableStateOf(anchor) }
    Canvas(
        Modifier
            // Centre the touch box on the caret; the ball sits just below the baseline.
            .offset { IntOffset((anchor.x - halfPx).roundToInt(), anchor.y.roundToInt()) }
            .size(touch)
            .semantics { contentDescription = label }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { point = currentAnchor },
                    onDrag = { change, amount -> change.consume(); point += amount; currentOnDrag(point) },
                )
            },
    ) {
        // A bigger, solid ball with a short stem to the caret, outlined in the page colour
        // so it stays crisp over any word. Radius scales with the (now larger) touch box.
        val r = size.minDimension * 0.28f
        val cx = size.width / 2f
        val cy = r * 1.5f
        val ring = r * 0.34f
        val tipX = if (pointLeft) cx - r else cx + r
        val stem = Path().apply {
            moveTo(tipX, 0f)
            lineTo(cx - r, cy)
            lineTo(cx + r, cy)
            close()
        }
        // Contrasting outline first (ring + stem halo), then the solid handle on top.
        drawCircle(ringColor, radius = r + ring, center = Offset(cx, cy))
        drawPath(stem, ringColor, style = Stroke(width = ring * 2f))
        drawPath(stem, color)
        drawCircle(color, radius = r, center = Offset(cx, cy))
        drawCircle(ringColor, radius = r * 0.30f, center = Offset(cx, cy))
    }
}

/** Ignore empty margins and resolve the glyph under the finger, rather than its nearest caret. */
private fun TextLayoutResult.hitOffset(position: Offset): Int? {
    if (position.y < 0 || position.y >= size.height) return null
    val line = getLineForVerticalPosition(position.y)
    if (position.x < getLineLeft(line) || position.x >= getLineRight(line)) return null
    // A ligature or multi-unit grapheme can put the caret beyond several zero-width units.
    // Scan this one line so its first, visible unit still owns the entire touched glyph.
    for (offset in getLineStart(line) until getLineEnd(line, visibleEnd = true)) {
        if (getBoundingBox(offset).contains(position)) return offset
    }
    return null
}

// ---- Recap "Who?" callout -----------------------------------------------------

@Composable
fun RecapCallout(lead: String, body: String, modifier: Modifier = Modifier) {
    val c = LocalNibbleColors.current
    val bg = if (c.isDark) ComponentColors.recapSurfaceDark else ComponentColors.recapSurfaceLight
    Row(
        modifier
            .clip(RoundedCornerShape(ComponentDimens.recapRadius))
            .background(bg)
            .padding(ComponentDimens.recapPadding),
        horizontalArrangement = Arrangement.spacedBy(ComponentDimens.recapIconGap),
    ) {
        Icon(
            Icons.Filled.Lightbulb, null, tint = c.gold,
            modifier = Modifier.size(ComponentDimens.recapIcon).padding(top = ComponentDimens.recapIconTopPadding),
        )
        val txt = buildAnnotatedString {
            withStyleBold(c.ink) { append(lead) }
            append(" ")
            append(body)
        }
        Text(txt, color = c.inkMuted, style = LocalNibbleType.current.body.copy(fontSize = ComponentTypography.recap, lineHeight = ComponentTypography.recapLineHeight))
    }
}

private inline fun androidx.compose.ui.text.AnnotatedString.Builder.withStyleBold(
    color: Color,
    block: androidx.compose.ui.text.AnnotatedString.Builder.() -> Unit,
) {
    val i = pushStyle(SpanStyle(color = color, fontWeight = FontWeight.Bold))
    block()
    pop(i)
}

// ---- Small bits ---------------------------------------------------------------

@Composable
fun Kicker(text: String, modifier: Modifier = Modifier, color: Color? = null) {
    val c = LocalNibbleColors.current
    Text(
        text.uppercase(),
        color = color ?: c.inkFaint,
        style = LocalNibbleType.current.kicker,
        modifier = modifier,
    )
}

@Composable
fun Pill(text: String, bg: Color, fg: Color, bold: Boolean = false, modifier: Modifier = Modifier) {
    Box(
        modifier.clip(RoundedCornerShape(ComponentDimens.pillRadius)).background(bg).padding(horizontal = ComponentDimens.pillHorizontalPadding, vertical = ComponentDimens.pillVerticalPadding),
    ) {
        Text(text, color = fg, fontSize = ComponentTypography.pill, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
