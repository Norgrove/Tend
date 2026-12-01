package com.norgrove.tend.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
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
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import java.time.LocalDateTime

/** This week: seven circles that fill in as you go. No counts, no zeros. Tapping opens Tend. */
class WeekWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entry = context.widgetEntry()
        val repo = entry.repository()
        val first = repo.snapshotNow()
        provideContent {
            val snap by remember { repo.snapshot() }.collectAsState(first)
            WeekContent(WidgetStates.week(snap, LocalDateTime.now(entry.clock()), repo.zone))
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        val entry = context.widgetEntry()
        val repo = entry.repository()
        val snap = repo.snapshotNow()
        provideContent { WeekContent(WidgetStates.week(snap, LocalDateTime.now(entry.clock()), repo.zone)) }
    }
}

class WeekWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeekWidget()
}

private val arcs = intArrayOf(
    R.drawable.widget_arc_0, R.drawable.widget_arc_1, R.drawable.widget_arc_2, R.drawable.widget_arc_3,
    R.drawable.widget_arc_4, R.drawable.widget_arc_5, R.drawable.widget_arc_6, R.drawable.widget_arc_7,
    R.drawable.widget_arc_8, R.drawable.widget_arc_9, R.drawable.widget_arc_10, R.drawable.widget_arc_11,
    R.drawable.widget_arc_12,
)

@Composable
fun WeekContent(state: WeekState) {
    val context = LocalContext.current
    Box(
        GlanceModifier
            .fillMaxSize()
            .cornerRadius(28.dp)
            .background(ImageProvider(R.drawable.widget_bg_week))
            .clickable(actionStartActivity(context.openAppIntent())),
    ) {
        Box(GlanceModifier.fillMaxSize().cornerRadius(28.dp).background(ImageProvider(R.drawable.widget_grain))) {}
        val size = LocalSize.current
        // One row tall, it's just the circles; taller, "This week" and the flower sit at the top
        // and the circles grow into the space below.
        val roomy = size.height >= 120.dp
        val pad = if (roomy) 16.dp else 8.dp
        val title = setText(context, "This week", WidgetText.Heading.spec, context.dpPx(size.width - 72.dp))
        val heading = if (roomy) (maxOf(title.height, context.dpPx(24.dp)) / context.resources.displayMetrics.density).dp + 8.dp else 0.dp
        val letter = setText(context, "M", WidgetText.LabelCentred.spec, context.dpPx(40.dp))
        val letterDp = (letter.height / context.resources.displayMetrics.density).dp
        val column = (size.width - 32.dp) / 7
        // Each circle keeps a little air either side, never touching its neighbour.
        val disc = minOf(column - 8.dp, size.height - pad * 2 - heading - 4.dp - letterDp, if (roomy) 44.dp else 36.dp).coerceAtLeast(20.dp)
        if (roomy) {
            Box(GlanceModifier.fillMaxSize().padding(16.dp)) {
                Box(GlanceModifier.fillMaxWidth()) {
                    TendText(title, WidgetColors.onSurfaceVariant)
                    Box(GlanceModifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                        Image(ImageProvider(R.drawable.widget_flower), null, GlanceModifier.size(24.dp))
                    }
                }
            }
        }
        Box(
            GlanceModifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = pad + heading, bottom = pad).semantics { contentDescription = state.spoken },
            contentAlignment = Alignment.Center,
        ) {
            Row(GlanceModifier.fillMaxWidth()) {
                state.days.forEach { d ->
                    Column(GlanceModifier.defaultWeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Disc(d, disc)
                        Spacer(GlanceModifier.height(4.dp))
                        TendText(
                            setText(context, d.letter, WidgetText.LabelCentred.spec, context.dpPx(40.dp)),
                            if (d.isToday) WidgetColors.onSurface else WidgetColors.onSurfaceVariant,
                            GlanceModifier.fillMaxWidth(), centred = true,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Disc(d: WidgetDay, size: androidx.compose.ui.unit.Dp) {
    val bg = when {
        d.heart -> R.drawable.widget_disc_heart
        d.filled -> R.drawable.widget_disc_filled
        else -> R.drawable.widget_disc_empty
    }
    Box(GlanceModifier.size(size).background(ImageProvider(bg)), contentAlignment = Alignment.Center) {
        val mark = size / 2
        when {
            d.heart -> Image(ImageProvider(R.drawable.widget_ic_heart), null, GlanceModifier.size(mark), colorFilter = ColorFilter.tint(WidgetColors.onTertiary.provider))
            d.filled -> Image(ImageProvider(R.drawable.widget_ic_check), null, GlanceModifier.size(mark), colorFilter = ColorFilter.tint(WidgetColors.onPrimary.provider))
            d.isToday -> Image(ImageProvider(arcs[d.arcStep]), null, GlanceModifier.size(size))
        }
    }
}
