package com.norgrove.tend.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import com.norgrove.tend.rules.Copy

/**
 * The capture stack: a blank card on top of a stack of cards. The top card is always empty and
 * ready to write on; tapping it opens the capture window with the keyboard up, since widgets
 * can't take text. Saved cards go into the stack underneath and can't be browsed from here.
 * The stack always shows two cards behind, so it never hints at how many are waiting.
 */
class CaptureWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent { CaptureContent() }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideContent { CaptureContent() }
    }
}

class CaptureWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CaptureWidget()
}

/** How far each card behind peeks out below the one in front, and how much narrower it is. */
private val PEEK = 12.dp
private val STEP_IN = 12.dp

@Composable
fun CaptureContent() {
    val context = LocalContext.current
    val size = LocalSize.current
    Box(GlanceModifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        // The cards behind, deepest first: shapes only, stepping back in tone.
        Card(R.drawable.widget_card_back, inset = STEP_IN * 2, height = size.height)
        Card(R.drawable.widget_card_mid, inset = STEP_IN, height = size.height - PEEK)
        // The top card: blank, with a cursor waiting.
        Box(
            GlanceModifier
                .fillMaxWidth()
                .height(size.height - PEEK * 2)
                .cornerRadius(28.dp)
                .background(ImageProvider(R.drawable.widget_card_top)),
        ) {
            Box(GlanceModifier.fillMaxSize().cornerRadius(28.dp).background(ImageProvider(R.drawable.widget_grain))) {}
            // Layered, not a row: a row stays as tall as the cursor and would squash two lines of text.
            val placeholder = setText(context, Copy.NEW_THOUGHT, WidgetText.Large.spec, context.dpPx(size.width - 32.dp - 8.dp))
            val line = (placeholder.lineHeight / context.resources.displayMetrics.density).dp
            Box(GlanceModifier.fillMaxSize().padding(start = 16.dp, top = 16.dp + line * 0.1f)) {
                Box(GlanceModifier.width(2.dp).height(line * 0.8f).background(ImageProvider(R.drawable.widget_cursor))) {}
            }
            Box(GlanceModifier.fillMaxSize().padding(start = 16.dp + 8.dp, top = 16.dp, end = 16.dp)) {
                TendText(placeholder, WidgetColors.onSurfaceVariant)
            }
            Box(GlanceModifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.BottomEnd) {
                Box(GlanceModifier.size(40.dp).background(ImageProvider(R.drawable.widget_disc_secondary)), contentAlignment = Alignment.Center) {
                    Image(
                        ImageProvider(R.drawable.widget_ic_capture), null, GlanceModifier.size(20.dp),
                        colorFilter = ColorFilter.tint(WidgetColors.onSecondaryContainer.provider),
                    )
                }
            }
        }
        // On top, a clear tap layer. Its PendingIntent is mutable so the launcher can fill in where
        // the stack sits on screen (Glance's own clicks are immutable and lose that).
        AndroidRemoteViews(tapLayer(context), GlanceModifier.fillMaxSize())
    }
}

private fun tapLayer(context: Context): RemoteViews = RemoteViews(context.packageName, R.layout.widget_tap).apply {
    val intent = Intent(context, CaptureActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    val pending = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    setOnClickPendingIntent(R.id.tap, pending)
    setContentDescription(R.id.tap, Copy.NEW_THOUGHT)
}

@Composable
private fun Card(drawable: Int, inset: androidx.compose.ui.unit.Dp, height: androidx.compose.ui.unit.Dp) {
    Box(GlanceModifier.fillMaxSize().padding(start = inset, end = inset)) {
        Box(GlanceModifier.fillMaxWidth().height(height).cornerRadius(24.dp).background(ImageProvider(drawable))) {}
    }
}
