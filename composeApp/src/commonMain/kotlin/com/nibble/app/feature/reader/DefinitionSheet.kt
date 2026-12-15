package com.nibble.app.feature.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import com.nibble.app.core.data.Event
import com.nibble.app.core.design.DictionaryDimens
import com.nibble.app.core.design.DictionaryTypography
import com.nibble.app.core.design.LocalNibbleColors
import com.nibble.app.core.design.LocalNibbleType
import com.nibble.app.core.dict.WordLookup
import com.nibble.app.resources.*
import org.jetbrains.compose.resources.stringResource

/** The reader's original custom definition popup, with its entire content scrolling together. */
@Composable
internal fun DefinitionSheet(lookup: WordLookup, onEvent: (Event) -> Unit) {
    val c = LocalNibbleColors.current
    val type = LocalNibbleType.current
    ReaderSheetHost(onDismiss = { onEvent(Event.DismissDefinition) }) { sheetModifier ->
        Column(
            sheetModifier
                .clip(RoundedCornerShape(topStart = DictionaryDimens.sheetCornerRadius, topEnd = DictionaryDimens.sheetCornerRadius))
                .background(c.card)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = DictionaryDimens.horizontalPadding, vertical = DictionaryDimens.verticalPadding),
        ) {
            Box(
                Modifier.align(Alignment.CenterHorizontally)
                    .width(DictionaryDimens.handleWidth).height(DictionaryDimens.handleHeight)
                    .clip(RoundedCornerShape(DictionaryDimens.handleCornerRadius)).background(c.rule),
            )
            Spacer(Modifier.size(DictionaryDimens.handleBottomGap))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    lookup.entry?.word ?: lookup.query,
                    style = type.display.copy(fontSize = DictionaryTypography.wordSize),
                    color = c.ink,
                    modifier = Modifier.weight(1f),
                )
                ReaderIconAction(Icons.Filled.Close, stringResource(Res.string.reader_close_definition), c.inkFaint) { onEvent(Event.DismissDefinition) }
            }
            Spacer(Modifier.size(DictionaryDimens.contentGap))
            when {
                lookup.loading -> Text(stringResource(Res.string.dictionary_loading), color = c.inkFaint, fontSize = DictionaryTypography.loadingSize)
                lookup.failed -> Text(stringResource(Res.string.dictionary_failed_detail), color = c.inkMuted, fontSize = DictionaryTypography.statusBodySize, style = type.body)
                lookup.notFound || lookup.entry == null ->
                    Text(stringResource(Res.string.dictionary_not_found_detail), color = c.inkMuted, fontSize = DictionaryTypography.statusBodySize, style = type.body)
                else -> Column(verticalArrangement = Arrangement.spacedBy(DictionaryDimens.senseGap)) {
                    lookup.entry.senses.take(6).forEachIndexed { i, sense ->
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(DictionaryDimens.senseLabelGap),
                            ) {
                                Text(stringResource(Res.string.dictionary_sense_number, i + 1), color = c.clay, fontSize = DictionaryTypography.senseNumberSize, fontWeight = FontWeight.Bold)
                                if (sense.pos.isNotBlank()) {
                                    Text(
                                        sense.pos,
                                        color = c.gold,
                                        fontSize = DictionaryTypography.partOfSpeechSize,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.clip(RoundedCornerShape(DictionaryDimens.partOfSpeechRadius))
                                            .background(c.clayWash)
                                            .padding(horizontal = DictionaryDimens.partOfSpeechHorizontalPadding, vertical = DictionaryDimens.partOfSpeechVerticalPadding),
                                    )
                                }
                            }
                            Spacer(Modifier.size(DictionaryDimens.definitionGap))
                            Text(sense.definition, color = c.ink, fontSize = DictionaryTypography.definitionSize, style = type.body, lineHeight = DictionaryTypography.definitionLineHeight)
                            sense.example?.let { example ->
                                Spacer(Modifier.size(DictionaryDimens.exampleGap))
                                Text(stringResource(Res.string.dictionary_example, example), color = c.inkFaint, fontSize = DictionaryTypography.exampleSize, style = type.proseTight)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.size(DictionaryDimens.bottomGap))
        }
    }
}
