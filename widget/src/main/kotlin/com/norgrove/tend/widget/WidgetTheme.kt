package com.norgrove.tend.widget

import android.content.Context
import android.content.res.ColorStateList
import android.widget.RemoteViews
import androidx.annotation.LayoutRes
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.color.ColorProvider
import androidx.glance.unit.ColorProvider
import com.norgrove.tend.design.tokens.TendDarkColors
import com.norgrove.tend.design.tokens.TendLightColors

/** A colour role in Tend's light and dark schemes. Widgets use Tend's colours, never the wallpaper's. */
class WidgetColor(val day: Color, val night: Color) {
    val provider: ColorProvider get() = ColorProvider(day = day, night = night)
}

private fun role(pick: (ColorScheme) -> Color) = WidgetColor(pick(TendLightColors), pick(TendDarkColors))

object WidgetColors {
    val primary = role { it.primary }
    val onPrimary = role { it.onPrimary }
    val container = role { it.primaryContainer }
    val onContainer = role { it.onPrimaryContainer }
    val surface = role { it.surfaceContainerLowest }
    val surfaceHigh = role { it.surfaceContainerHigh }
    val onSurface = role { it.onSurface }
    val onSurfaceVariant = role { it.onSurfaceVariant }
    val secondaryContainer = role { it.secondaryContainer }
    val onSecondaryContainer = role { it.onSecondaryContainer }
    val tertiary = role { it.tertiary }
    val onTertiary = role { it.onTertiary }

    /** Matches Today: the soft secondary in light, a lifted green in dark. */
    val discEmpty = WidgetColor(TendLightColors.secondaryContainer, TendDarkColors.surfaceBright)
}

/** Text styles in Tend's bundled fonts. Glance text only offers system families, so these are small layouts. */
enum class WidgetText(@LayoutRes val layout: Int) {
    Title(R.layout.widget_text_title),
    Label(R.layout.widget_text_label),
    LabelCentred(R.layout.widget_text_label_center),
    Body(R.layout.widget_text_body),
    BodyOneLine(R.layout.widget_text_body_one),
    Large(R.layout.widget_text_large),
    Button(R.layout.widget_text_button),
    Heading(R.layout.widget_text_heading),
}

fun textViews(context: Context, text: String, style: WidgetText, color: WidgetColor): RemoteViews =
    RemoteViews(context.packageName, style.layout).apply {
        setTextViewText(R.id.text, text)
        setColorStateList(R.id.text, "setTextColor", ColorStateList.valueOf(color.day.toArgb()), ColorStateList.valueOf(color.night.toArgb()))
    }

@Composable
fun TendText(text: String, style: WidgetText, color: WidgetColor, modifier: GlanceModifier = GlanceModifier) {
    AndroidRemoteViews(textViews(LocalContext.current, text, style, color), modifier)
}
