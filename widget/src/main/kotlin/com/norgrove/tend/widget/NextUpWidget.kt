package com.norgrove.tend.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.norgrove.tend.data.db.Via
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Next up: the next anchor and Done, without opening the app. Done shows the tick at once,
 * saves in the background, then moves on to the next anchor.
 */
class NextUpWidget : GlanceAppWidget() {
    companion object {
        val TICKED = longPreferencesKey("ticked")
        private val SMALL = DpSize(150.dp, 150.dp)
        private val WIDE = DpSize(300.dp, 150.dp)
    }

    override val sizeMode = SizeMode.Responsive(setOf(SMALL, WIDE))
    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entry = context.widgetEntry()
        val repo = entry.repository()
        val first = repo.snapshotNow()
        provideContent {
            val snap by remember { repo.snapshot() }.collectAsState(first)
            val ticked = currentState<Preferences>()[TICKED]
            NextUpContent(WidgetStates.nextUp(snap, LocalDateTime.now(entry.clock()), repo.zone), ticked)
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        val entry = context.widgetEntry()
        val repo = entry.repository()
        val snap = repo.snapshotNow()
        provideContent { NextUpContent(WidgetStates.nextUp(snap, LocalDateTime.now(entry.clock()), repo.zone), null) }
    }
}

class NextUpWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NextUpWidget()
}

/** Done's width beside the words in the wide layout. */
private val DONE_WIDE = 128.dp

@Composable
fun NextUpContent(state: NextUpState, ticked: Long?) {
    val context = androidx.glance.LocalContext.current
    val wide = LocalSize.current.width >= 280.dp
    Box(
        GlanceModifier
            .fillMaxSize()
            .cornerRadius(28.dp)
            .background(ImageProvider(R.drawable.widget_bg_container))
            .clickable(actionStartActivity(context.openAppIntent())),
    ) {
        Box(GlanceModifier.fillMaxSize().cornerRadius(28.dp).background(ImageProvider(R.drawable.widget_grain))) {}
        // Layered rather than weighted: the words at the top, Done at the bottom.
        Box(
            // When wide, the words stop short of Done so a long title wraps instead of running under it.
            GlanceModifier.fillMaxSize().padding(start = 16.dp, top = 16.dp, bottom = 16.dp, end = if (wide && state.anchorId != null) 16.dp + DONE_WIDE + 16.dp else 16.dp)
                .semantics { contentDescription = state.spoken },
            contentAlignment = if (wide) Alignment.BottomStart else Alignment.TopStart,
        ) {
            Column { Words(state, LocalSize.current.width - 32.dp - if (wide && state.anchorId != null) DONE_WIDE + 16.dp else 0.dp) }
        }
        Box(GlanceModifier.fillMaxSize().padding(16.dp), contentAlignment = if (wide) Alignment.BottomEnd else Alignment.BottomStart) {
            DoneButton(state, ticked, if (wide) GlanceModifier.width(DONE_WIDE) else GlanceModifier.fillMaxWidth())
        }
    }
}

@Composable
private fun Words(state: NextUpState, room: androidx.compose.ui.unit.Dp) {
    if (state.label.isNotEmpty()) TendText(state.label, WidgetText.Label, WidgetColors.onContainer, maxWidth = room)
    Spacer(GlanceModifier.height(4.dp))
    TendText(state.title, WidgetText.Title, WidgetColors.onContainer, maxWidth = room)
    TendText(state.line, if (state.anchorId != null) WidgetText.BodyOneLine else WidgetText.Body, WidgetColors.onContainer, maxWidth = room)
}

@Composable
private fun DoneButton(state: NextUpState, ticked: Long?, modifier: GlanceModifier) {
    val id = state.anchorId ?: return
    if (ticked == id) {
        // The tick, at once: the button gathers into a ring, as on Today.
        Box(
            GlanceModifier.size(48.dp).background(ImageProvider(R.drawable.widget_disc_primary)),
            contentAlignment = Alignment.Center,
        ) {
            Image(ImageProvider(R.drawable.widget_ic_check), "Done", GlanceModifier.size(24.dp), colorFilter = ColorFilter.tint(WidgetColors.onPrimary.provider))
        }
        return
    }
    Box(
        modifier
            .height(48.dp)
            .cornerRadius(24.dp)
            .background(ImageProvider(R.drawable.widget_bg_pill))
            .clickable(actionRunCallback<DoneAction>(actionParametersOf(DoneAction.ANCHOR to id, DoneAction.DATE to state.date.toString())))
            .semantics { contentDescription = "Done" },
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(ImageProvider(R.drawable.widget_ic_check), null, GlanceModifier.size(18.dp), colorFilter = ColorFilter.tint(WidgetColors.onPrimary.provider))
            Spacer(GlanceModifier.width(8.dp))
            TendText("Done", WidgetText.Button, WidgetColors.onPrimary, maxWidth = 96.dp)
        }
    }
}

/** Done from the widget: logged as via WIDGET. */
class DoneAction : ActionCallback {
    companion object {
        val ANCHOR = ActionParameters.Key<Long>("anchor")
        val DATE = ActionParameters.Key<String>("date")
    }

    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val anchorId = parameters[ANCHOR] ?: return
        val date = parameters[DATE]?.let(LocalDate::parse) ?: return
        val widget = NextUpWidget()
        updateAppWidgetState(context, glanceId) { it[NextUpWidget.TICKED] = anchorId }
        widget.update(context, glanceId)
        context.widgetEntry().repository().done(anchorId, date, via = Via.WIDGET)
        delay(700)
        updateAppWidgetState(context, glanceId) { it.remove(NextUpWidget.TICKED) }
        widget.update(context, glanceId)
        TendWidgets.updateAll(context)
    }
}
