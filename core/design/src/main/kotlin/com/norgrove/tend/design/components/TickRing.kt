package com.norgrove.tend.design.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.norgrove.tend.design.TendMotion
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The ring on a row. Ticking fills it from the centre with one expressive bounce, then the
 * tick draws itself in. Unticking runs the same in reverse at effects speed, with no bounce.
 * Springs carry their speed, so fast repeated taps reverse smoothly.
 */
@Composable
fun TickRing(
    done: Boolean,
    ringColor: Color,
    fillColor: Color,
    tickColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    animate: Boolean = true,
) {
    val fill = remember { Animatable(if (done) 1f else 0f) }
    val tick = remember { Animatable(if (done) 1f else 0f) }
    val celebrate = TendMotion.celebrate<Float>()
    val draw = TendMotion.fastSpatial<Float>()
    val back = TendMotion.effects<Float>()

    LaunchedEffect(done, animate) {
        if (!animate) {
            fill.snapTo(if (done) 1f else 0f)
            tick.snapTo(if (done) 1f else 0f)
            return@LaunchedEffect
        }
        coroutineScope {
            if (done) {
                launch { fill.animateTo(1f, celebrate) }
                launch {
                    // The tick waits for the fill to mostly land, then draws in.
                    snapshotFlow { fill.value }.first { it >= 0.6f }
                    tick.animateTo(1f, draw)
                }
            } else {
                launch { tick.animateTo(0f, back) }
                launch { fill.animateTo(0f, back) }
            }
        }
    }

    val tickPath = remember { Path() }
    val segment = remember { Path() }
    val measure = remember { PathMeasure() }

    Canvas(modifier.size(size)) {
        val r = this.size.minDimension / 2f
        val c = Offset(this.size.width / 2f, this.size.height / 2f)
        val f = fill.value
        val ringAlpha = (1f - f).coerceIn(0f, 1f)
        if (ringAlpha > 0f) {
            val w = 2.dp.toPx()
            drawCircle(ringColor.copy(alpha = ringColor.alpha * ringAlpha), radius = r - w / 2f, center = c, style = Stroke(w))
        }
        if (f > 0f) drawCircle(fillColor, radius = (r * f).coerceAtMost(r * 1.04f), center = c)
        val t = tick.value.coerceIn(0f, 1f)
        if (t > 0f) {
            val unit = this.size.minDimension / 48f // the 24-unit tick sits in the middle of 48
            val ox = c.x - 12f * unit
            val oy = c.y - 12f * unit
            tickPath.reset()
            tickPath.moveTo(ox + 5f * unit, oy + 12.5f * unit)
            tickPath.lineTo(ox + 9.5f * unit, oy + 17f * unit)
            tickPath.lineTo(ox + 19f * unit, oy + 7.5f * unit)
            measure.setPath(tickPath, false)
            segment.reset()
            measure.getSegment(0f, measure.length * t, segment, true)
            drawPath(segment, tickColor, style = Stroke(2.4f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
