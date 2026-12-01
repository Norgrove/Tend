package com.norgrove.tend.widget

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.text.Layout
import android.text.SpannableString
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.text.style.LineHeightSpan
import androidx.annotation.FontRes
import androidx.core.content.res.ResourcesCompat
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.glance.LocalSize
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import android.widget.RemoteViews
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

/**
 * Text styles in Tend's bundled fonts. The launcher inflates widget layouts in a restricted
 * context that ignores an app's own fonts, so widget text is drawn here into a small image
 * with the right font, then tinted day or night by the launcher.
 */
enum class WidgetText(@FontRes val font: Int, val sizeSp: Float, val lineHeightSp: Float, val tracking: Float, val maxLines: Int, val centred: Boolean = false) {
    Title(com.norgrove.tend.design.R.font.young_serif_regular, 32f, 40f, 0f, 2),
    Label(com.norgrove.tend.design.R.font.figtree_medium, 12f, 16f, 0.04f, 1),
    LabelCentred(com.norgrove.tend.design.R.font.figtree_medium, 12f, 16f, 0.04f, 1, centred = true),
    Body(com.norgrove.tend.design.R.font.figtree_regular, 14f, 20f, 0.018f, 3),
    BodyOneLine(com.norgrove.tend.design.R.font.figtree_regular, 14f, 20f, 0.018f, 1),
    Large(com.norgrove.tend.design.R.font.figtree_regular, 16f, 24f, 0.03f, 1),
    Button(com.norgrove.tend.design.R.font.figtree_medium, 14f, 20f, 0.007f, 1),
    Heading(com.norgrove.tend.design.R.font.figtree_medium, 14f, 20f, 0.007f, 1),
}

/** Lays [text] out in [style] no wider than [maxWidthPx], in white, at the screen's density and text size. */
fun textBitmap(context: Context, text: String, style: WidgetText, maxWidthPx: Int): Bitmap {
    val res = context.resources
    val spPx = res.displayMetrics.density * res.configuration.fontScale
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = ResourcesCompat.getFont(context, style.font)
        textSize = style.sizeSp * spPx
        letterSpacing = style.tracking
        color = android.graphics.Color.WHITE
    }
    val lineHeight = (style.lineHeightSp * spPx).roundToInt()
    val spanned = SpannableString(text).apply { setSpan(LineHeightSpan.Standard(lineHeight), 0, length, Spanned.SPAN_INCLUSIVE_INCLUSIVE) }
    val width = min(ceil(Layout.getDesiredWidth(spanned, paint)).toInt() + 1, maxWidthPx.coerceAtLeast(1))
    val layout = StaticLayout.Builder.obtain(spanned, 0, spanned.length, paint, width)
        .setMaxLines(style.maxLines)
        .setEllipsize(TextUtils.TruncateAt.END)
        .setIncludePad(false)
        .build()
    val height = max(layout.height, lineHeight)
    return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
        density = res.displayMetrics.densityDpi
        layout.draw(Canvas(this))
    }
}

fun textViews(context: Context, text: String, style: WidgetText, color: WidgetColor, maxWidthPx: Int): RemoteViews =
    RemoteViews(context.packageName, if (style.centred) R.layout.widget_text_image_center else R.layout.widget_text_image).apply {
        setImageViewBitmap(R.id.text, textBitmap(context, text, style, maxWidthPx))
        setColorStateList(R.id.text, "setImageTintList", ColorStateList.valueOf(color.day.toArgb()), ColorStateList.valueOf(color.night.toArgb()))
    }

/** Tend's own type in a widget. [maxWidth] is the room the text has; it wraps or ends with "…" there. */
@Composable
fun TendText(text: String, style: WidgetText, color: WidgetColor, modifier: GlanceModifier = GlanceModifier, maxWidth: Dp? = null) {
    val context = LocalContext.current
    val room = maxWidth ?: (LocalSize.current.width - 32.dp)
    val px = (room.value * context.resources.displayMetrics.density).roundToInt()
    AndroidRemoteViews(textViews(context, text, style, color, px), modifier)
}
