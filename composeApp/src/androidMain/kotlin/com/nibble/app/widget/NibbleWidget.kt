package com.nibble.app.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.nibble.app.R
import com.nibble.app.core.data.WidgetData
import com.nibble.app.core.design.AccountColors
import com.nibble.app.core.design.AccountDimens
import com.nibble.app.core.design.AccountTypography
import com.nibble.app.core.design.NibbleLightColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.io.File

/** Home-screen widget (§9) rendered from the shared snapshot, never the DB. */
class NibbleWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = readWidgetData(context)
        provideContent { WidgetContent(data, context) }
    }
}

class NibbleWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NibbleWidget()
}

private val widgetJson = Json { ignoreUnknownKeys = true }

private fun readWidgetData(context: Context): WidgetData? = runCatching {
    val f = File(context.filesDir, "nibble_widget.json")
    if (!f.exists()) null else widgetJson.decodeFromString<WidgetData>(f.readText())
}.getOrNull()

@Composable
private fun WidgetContent(data: WidgetData?, context: Context) {
    val onBg = ColorProvider(NibbleLightColors.paper)
    val muted = ColorProvider(AccountColors.widgetMuted)
    val gold = ColorProvider(NibbleLightColors.gold)
    val uri = Uri.parse("nibble://read/${data?.bookId ?: "jekyll"}")
    Column(
        GlanceModifier.fillMaxSize()
            .background(NibbleLightColors.ink)
            .padding(AccountDimens.widgetInset)
            .clickable(actionStartActivity(Intent(Intent.ACTION_VIEW, uri))),
    ) {
        Text(context.getString(R.string.widget_today), style = TextStyle(color = gold, fontSize = AccountTypography.widgetLabel, fontWeight = FontWeight.Bold))
        Spacer(GlanceModifier.height(AccountDimens.widgetContentGap))
        Text(
            data?.chapter ?: context.getString(R.string.widget_open),
            style = TextStyle(color = onBg, fontSize = AccountTypography.widgetHeading, fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
        Spacer(GlanceModifier.height(AccountDimens.widgetContentGap))
        Text(
            data?.excerpt ?: context.getString(R.string.widget_empty),
            style = TextStyle(color = muted, fontSize = AccountTypography.widgetExcerpt),
            maxLines = 3,
        )
        Spacer(GlanceModifier.height(AccountDimens.widgetFooterGap))
        Text(
            if (data != null) context.getString(R.string.widget_remaining, data.minutesLeft, data.title) else "",
            style = TextStyle(color = gold, fontSize = AccountTypography.widgetLabel),
            maxLines = 1,
        )
    }
}

/** Ask the widget host to re-render after the snapshot changes. */
fun refreshNibbleWidget(context: Context) {
    CoroutineScope(Dispatchers.Default).launch {
        runCatching { NibbleWidget().updateAll(context) }
    }
}
