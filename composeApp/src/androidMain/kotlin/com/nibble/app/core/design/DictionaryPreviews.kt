package com.nibble.app.core.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.nibble.app.core.dict.WordEntry
import com.nibble.app.core.dict.WordLookup
import com.nibble.app.core.dict.WordSense
import com.nibble.app.feature.reader.DefinitionSheet

// Offline fixtures render the restored custom popup, including its whole-content scroll.
private fun dictionaryResultFixture() = WordLookup(
    query = "set",
    entry = WordEntry(
        "set",
        listOf(
            WordSense("verb", "Put something in a particular place.", "She set the book on the desk."),
            WordSense("verb", "Cause something to take on a state or condition.", "The news set her mind at rest."),
            WordSense("verb", "Agree on a time, date or value.", "They set a time to meet."),
            WordSense("verb", "Make something ready for use.", "He set the table."),
            WordSense("adjective", "Fixed or ready for something.", "The reader was set for the journey."),
            WordSense("noun", "A group of related things.", "She borrowed a set of essays."),
            WordSense("noun", "A collection of objects considered as a unit.", "The volumes make one set."),
            WordSense("noun", "A part of a match.", "They played the final set."),
        ),
    ),
)

@Composable
private fun DictionaryPreviewSurface(lookup: WordLookup, dark: Boolean = false) {
    NibbleTheme(dark) {
        Box(Modifier.fillMaxSize().background(LocalNibbleColors.current.paperSunk)) {
            DefinitionSheet(lookup, {})
        }
    }
}

@Preview(name = "Dictionary popup · large text", widthDp = 360, heightDp = 740, fontScale = 1.3f)
@Composable
fun DictionaryResultsPreview() = DictionaryPreviewSurface(dictionaryResultFixture())

@Preview(name = "Dictionary popup · loading · large text", widthDp = 360, heightDp = 740, fontScale = 1.3f)
@Composable
fun DictionaryLoadingPreview() = DictionaryPreviewSurface(WordLookup("countenance", loading = true))

@Preview(name = "Dictionary popup · not found · large text", widthDp = 360, heightDp = 740, fontScale = 1.3f)
@Composable
fun DictionaryNotFoundPreview() = DictionaryPreviewSurface(WordLookup("Utterson", notFound = true))

@Preview(name = "Dictionary popup · lookup error · large text", widthDp = 360, heightDp = 740, fontScale = 1.3f)
@Composable
fun DictionaryFailurePreview() = DictionaryPreviewSurface(WordLookup("countenance", failed = true))

@Preview(name = "Dictionary popup · dark · large text", widthDp = 360, heightDp = 740, fontScale = 1.3f)
@Composable
fun DictionaryDarkPreview() = DictionaryPreviewSurface(dictionaryResultFixture(), dark = true)

@Preview(name = "Dictionary popup · short window · extra large text", widthDp = 360, heightDp = 480, fontScale = 1.5f)
@Composable
fun DictionaryShortWindowPreview() = DictionaryPreviewSurface(
    WordLookup(
        "countenance",
        entry = WordEntry(
            "countenance",
            listOf(
                WordSense("noun", "A person’s face or expression.", "He kept a calm countenance."),
                WordSense("verb", "Support or approve of something.", "She would not countenance the plan."),
                WordSense("noun", "Approval or support for a person or plan.", "The plan gained the countenance of its sponsor."),
            ),
        ),
    ),
)
