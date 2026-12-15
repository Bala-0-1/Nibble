package com.nibble.app.core.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.nibble.app.core.domain.Voice
import com.nibble.app.core.domain.Wit
import com.nibble.app.core.text.UiText
import com.nibble.app.core.text.pluralResource
import com.nibble.app.core.text.textResource
import com.nibble.app.resources.*
import org.jetbrains.compose.resources.stringResource

/** Offline examples for validating placeholder, apostrophe, percent and join formatting. */
@Preview(name = "Resource formatting", widthDp = 360, heightDp = 420)
@Composable
fun ResourceFormattingPreview() {
    NibbleTheme(dark = false) {
        Column(
            Modifier.fillMaxSize().background(LocalNibbleColors.current.paper).padding(Dimens.gutter),
            verticalArrangement = Arrangement.spacedBy(Dimens.sectionGap),
        ) {
            Text(Wit.homeSubStreak.resolve(Voice.DRY, 0, 3))
            Text(textResource(Res.string.error_auth_credentials).resolve())
            Text(UiText.Joined(
                listOf(
                    textResource(Res.string.state_synced),
                    pluralResource(Res.plurals.state_books_uploaded, 2, 2),
                    pluralResource(Res.plurals.state_lines_kept, 1, 1),
                ),
                Res.string.state_sync_separator,
            ).resolve())
            Text(stringResource(Res.string.reward_percent, 22))
            Text(textResource(Res.string.state_drip_remaining, "Jekyll & Hyde", 2, 1, "05").resolve())
        }
    }
}
