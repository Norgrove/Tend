package com.norgrove.tend.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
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
    }

    // Exact, so the words are fitted to the widget's real size, not a nearby bucket.
    override val sizeMode = SizeMode.Exact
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

/** Done's width when it sits beside the words, bottom right, in a wider widget. */
private val DONE_WIDE = 128.dp
private val PAD = 16.dp
private val BUTTON = 48.dp
private val GAP = 12.dp

/** How Next up's words are set for one size. */
private class NextUpPlan(val label: SetText?, val title: SetText, val line: SetText?)

/**
 * Fits the words to the widget's real size. In order of preference: the biggest title on the
 * type scale that wraps without breaking a word, the label's time always kept, the supporting
 * line kept while there's room. Words sit at the top; Done at the bottom, full width when
 * narrow, or bottom right when there's room, with the words wrapping short of it if they'd meet.
 */
private fun plan(context: Context, state: NextUpState, width: Dp, height: Dp): NextUpPlan {
    val hasButton = state.anchorId != null
    val beside = hasButton && width >= BESIDE_FROM
    val full = context.dpPx(width - PAD * 2)
    val side = context.dpPx(width - PAD * 2 - DONE_WIDE - GAP)
    val tall = context.dpPx(height - PAD * 2)
    val belowButton = context.dpPx(height - PAD * 2 - BUTTON - GAP)
    val small = context.dpPx(4.dp)
    // The dot stays with the word before it, so a wrapped label reads "Next up ·" then "12:30".
    val labelText = state.label.replace(" · ", "\u00A0· ")
    fun stack(room: Int, size: Pair<Float, Float>, withLine: Boolean): NextUpPlan {
        val label = labelText.takeIf { it.isNotEmpty() }?.let { setText(context, it, WidgetText.Label.spec, room) }
        val title = setText(context, state.title, WidgetText.Title.spec.copy(sizeSp = size.first, lineHeightSp = size.second, maxLines = 3), room)
        val line = if (withLine && state.line.isNotEmpty()) setText(context, state.line, WidgetText.Body.spec, room) else null
        return NextUpPlan(label, title, line)
    }
    fun NextUpPlan.height() = (label?.height?.plus(small) ?: 0) + title.height + (line?.height ?: 0)
    fun NextUpPlan.clean() = (label?.fits ?: true) && title.fits && (line?.fits ?: true)
    for (withLine in listOf(true, false)) for (size in TitleSizes) {
        // Above Done (or with no Done) the words get the room left over; beside it, the whole height.
        val options = buildList {
            add(full to (if (hasButton) belowButton else tall))
            if (beside) add(side to tall)
        }
        for ((room, space) in options) {
            val p = stack(room, size, withLine)
            // A three-line title only at the smallest size.
            if (p.title.layout.lineCount == 3 && size != TitleSizes.last()) continue
            if (p.clean() && p.height() <= space) return p
        }
    }
    // Nothing fits cleanly (very large text in a small widget): the smallest title, cut with "…",
    // the label kept whole (its time matters most), the supporting line only if there's still room.
    val room = if (hasButton) belowButton else tall
    val last = TitleSizes.last()
    val label = labelText.takeIf { it.isNotEmpty() }?.let { setText(context, it, WidgetText.Label.spec, full) }
    val used = label?.height?.plus(small) ?: 0
    val oneTitleLine = setText(context, "Ag", WidgetText.Title.spec.copy(sizeSp = last.first, lineHeightSp = last.second, maxLines = 1), full).height
    val lines = ((room - used) / oneTitleLine.coerceAtLeast(1)).coerceIn(1, 3)
    // Never split a word across lines: with fewer lines it ends in "…" instead.
    val title = (lines downTo 1).asSequence()
        .map { setText(context, state.title, WidgetText.Title.spec.copy(sizeSp = last.first, lineHeightSp = last.second, maxLines = it), full) }
        .firstOrNull { !it.brokenWord }
        ?: setText(context, state.title, WidgetText.Title.spec.copy(sizeSp = last.first, lineHeightSp = last.second, maxLines = 1), full)
    val line = setText(context, state.line, WidgetText.Body.spec.copy(maxLines = 1), full)
        .takeIf { state.line.isNotEmpty() && used + title.height + it.height <= room }
    return NextUpPlan(label, title, line)
}

/** From this width Done sits bottom right instead of across the bottom. */
private val BESIDE_FROM = 260.dp

@Composable
fun NextUpContent(state: NextUpState, ticked: Long?) {
    val context = androidx.glance.LocalContext.current
    val size = LocalSize.current
    val words = plan(context, state, size.width, size.height)
    val beside = state.anchorId != null && size.width >= BESIDE_FROM
    Box(
        GlanceModifier
            .fillMaxSize()
            .cornerRadius(28.dp)
            .background(ImageProvider(R.drawable.widget_bg_container))
            .clickable(actionStartActivity(context.openAppIntent())),
    ) {
        Box(GlanceModifier.fillMaxSize().cornerRadius(28.dp).background(ImageProvider(R.drawable.widget_grain))) {}
        // Layered rather than weighted: the words at the top, Done at the bottom.
        Box(GlanceModifier.fillMaxSize().padding(PAD).semantics { contentDescription = state.spoken }, contentAlignment = Alignment.TopStart) {
            Column {
                words.label?.let {
                    TendText(it, WidgetColors.onContainer)
                    Spacer(GlanceModifier.height(4.dp))
                }
                TendText(words.title, WidgetColors.onContainer)
                words.line?.let { TendText(it, WidgetColors.onContainer) }
            }
        }
        Box(GlanceModifier.fillMaxSize().padding(PAD), contentAlignment = if (beside) Alignment.BottomEnd else Alignment.BottomStart) {
            DoneButton(state, ticked, if (beside) GlanceModifier.width(DONE_WIDE) else GlanceModifier.fillMaxWidth())
        }
    }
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
