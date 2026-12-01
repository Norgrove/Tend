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
import android.util.TypedValue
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

/** One way of setting text: font, size and leading in sp, tracking, and how many lines it may take. */
data class TextSpec(@FontRes val font: Int, val sizeSp: Float, val lineHeightSp: Float, val tracking: Float, val maxLines: Int, val centred: Boolean = false)

/**
 * Text styles in Tend's bundled fonts. The launcher inflates widget layouts in a restricted
 * context that ignores an app's own fonts, so widget text is drawn here into a small image
 * with the right font, then tinted day or night by the launcher.
 */
enum class WidgetText(val spec: TextSpec) {
    Title(TextSpec(com.norgrove.tend.design.R.font.young_serif_regular, 32f, 40f, 0f, 2)),
    Label(TextSpec(com.norgrove.tend.design.R.font.figtree_medium, 12f, 16f, 0.04f, 2)),
    LabelCentred(TextSpec(com.norgrove.tend.design.R.font.figtree_medium, 12f, 16f, 0.04f, 1, centred = true)),
    Body(TextSpec(com.norgrove.tend.design.R.font.figtree_regular, 14f, 20f, 0.018f, 2)),
    Large(TextSpec(com.norgrove.tend.design.R.font.figtree_regular, 16f, 24f, 0.03f, 2)),
    Button(TextSpec(com.norgrove.tend.design.R.font.figtree_medium, 14f, 20f, 0.007f, 1)),
    Heading(TextSpec(com.norgrove.tend.design.R.font.figtree_medium, 14f, 20f, 0.007f, 1)),
}

/** Tend's serif sizes from the type scale, largest first, for titles that need to step down to fit. */
val TitleSizes = listOf(32f to 40f, 28f to 36f, 24f to 32f)

/** sp to px with Android's own scaling, which grows large text less than small text at big font sizes. */
private fun Context.sp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, resources.displayMetrics)

/** Text laid out for a widget, with what a fitting pass needs to know about it. */
class SetText(val layout: StaticLayout, val lineHeight: Int) {
    val height get() = max(layout.height, lineHeight)
    val width get() = layout.width
    /** Some text was cut off with "…". */
    val ellipsized get() = (0 until layout.lineCount).any { layout.getEllipsisCount(it) > 0 }
    /** A line ended mid-word: a word was wider than the room. */
    val brokenWord: Boolean get() {
        val t = layout.text
        return (0 until layout.lineCount - 1).any { i ->
            val end = layout.getLineEnd(i)
            end in 1 until t.length && !t[end - 1].isWhitespace() && t[end - 1] != '-' && !t[end].isWhitespace()
        }
    }
    val fits get() = !ellipsized && !brokenWord
}

fun setText(context: Context, text: String, spec: TextSpec, maxWidthPx: Int): SetText {
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = ResourcesCompat.getFont(context, spec.font)
        textSize = context.sp(spec.sizeSp)
        letterSpacing = spec.tracking
        color = android.graphics.Color.WHITE
    }
    val lineHeight = context.sp(spec.lineHeightSp).roundToInt()
    val spanned = SpannableString(text).apply { setSpan(LineHeightSpan.Standard(lineHeight), 0, length, Spanned.SPAN_INCLUSIVE_INCLUSIVE) }
    val width = min(ceil(Layout.getDesiredWidth(spanned, paint)).toInt() + 1, maxWidthPx.coerceAtLeast(1))
    val layout = StaticLayout.Builder.obtain(spanned, 0, spanned.length, paint, width)
        .setMaxLines(spec.maxLines)
        .setEllipsize(TextUtils.TruncateAt.END)
        .setIncludePad(false)
        .setBreakStrategy(Layout.BREAK_STRATEGY_BALANCED)
        .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
        .build()
    return SetText(layout, lineHeight)
}

fun SetText.bitmap(context: Context): Bitmap =
    Bitmap.createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1), Bitmap.Config.ARGB_8888).apply {
        density = context.resources.displayMetrics.densityDpi
        layout.draw(Canvas(this))
    }

fun textViews(context: Context, set: SetText, centred: Boolean, color: WidgetColor): RemoteViews =
    RemoteViews(context.packageName, if (centred) R.layout.widget_text_image_center else R.layout.widget_text_image).apply {
        setImageViewBitmap(R.id.text, set.bitmap(context))
        setColorStateList(R.id.text, "setImageTintList", ColorStateList.valueOf(color.day.toArgb()), ColorStateList.valueOf(color.night.toArgb()))
    }

fun Context.dpPx(v: Dp) = (v.value * resources.displayMetrics.density).roundToInt()

/** Tend's own type in a widget. [maxWidth] is the room the text has; it wraps or ends with "…" there. */
@Composable
fun TendText(text: String, style: WidgetText, color: WidgetColor, modifier: GlanceModifier = GlanceModifier, maxWidth: Dp? = null) {
    val context = LocalContext.current
    val room = maxWidth ?: (LocalSize.current.width - 32.dp)
    TendText(setText(context, text, style.spec, context.dpPx(room)), color, modifier, style.spec.centred)
}

/** Text that a fitting pass has already set. */
@Composable
fun TendText(set: SetText, color: WidgetColor, modifier: GlanceModifier = GlanceModifier, centred: Boolean = false) {
    AndroidRemoteViews(textViews(LocalContext.current, set, centred, color), modifier)
}
