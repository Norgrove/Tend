package com.norgrove.tend.design.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.norgrove.tend.design.Tend
import com.norgrove.tend.design.TendIcons
import com.norgrove.tend.design.TendMotion

@Immutable
data class WeekDiscUi(
    val letter: String,
    val filled: Boolean,
    val isToday: Boolean,
    val heart: Boolean,
    /** Today only: how much of the day is done, drawn as an arc until the disc fills. */
    val progress: Float = 0f,
)

/**
 * The week strip. A day fills when its anchors are done. Empty days stay empty: no red, no
 * crosses, no zeros. On a comeback day, today's disc is the heart.
 */
@Composable
fun WeekStrip(days: List<WeekDiscUi>, description: String, modifier: Modifier = Modifier, popToday: Boolean = false) {
    Row(
        modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        days.forEach { d ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Disc(d, pop = popToday && d.isToday)
                Text(
                    d.letter,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (d.isToday) FontWeight.SemiBold else FontWeight.Medium),
                    color = if (d.isToday) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun Disc(d: WeekDiscUi, pop: Boolean) {
    val colors = MaterialTheme.colorScheme
    val bgTarget = when {
        d.heart -> colors.tertiary
        d.filled -> colors.primary
        else -> Tend.surfaces.discEmpty
    }
    val bg by animateColorAsState(bgTarget, TendMotion.effects(), label = "disc")
    val showArc = d.isToday && !d.filled && !d.heart
    val arc by animateFloatAsState(if (showArc) d.progress.coerceIn(0f, 1f) else 0f, TendMotion.spatial(), label = "arc")
    val scale: Animatable<Float, AnimationVector1D> = remember { Animatable(1f) }
    val celebrate = TendMotion.celebrate<Float>()
    val still = Tend.reducedMotion
    LaunchedEffect(d.filled, d.heart, pop) {
        // The last anchor of the day: one small pop, 1.0 → 1.1 → 1.0.
        if (pop && (d.filled || d.heart) && !still) {
            scale.animateTo(1.1f, celebrate)
            scale.animateTo(1f, celebrate)
        }
    }
    Box(
        Modifier
            .size(36.dp)
            .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            .background(bg, CircleShape)
            .then(if (showArc) Modifier.drawBehind { drawDayArc(colors.primary, arc) } else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        when {
            d.heart -> Icon(TendIcons.Heart, null, tint = colors.onTertiary, modifier = Modifier.size(18.dp))
            d.filled -> Icon(TendIcons.CheckBold, null, tint = colors.onPrimary, modifier = Modifier.size(18.dp))
        }
    }
}

/** Today's ring: a faint track, and an arc that grows with each Done, from the top, clockwise. */
private fun DrawScope.drawDayArc(color: Color, progress: Float) {
    val w = 2.dp.toPx()
    val inset = w / 2
    val topLeft = Offset(inset, inset)
    val arcSize = Size(size.width - w, size.height - w)
    drawArc(color.copy(alpha = 0.35f), 0f, 360f, false, topLeft, arcSize, style = Stroke(w))
    if (progress > 0f) drawArc(color, -90f, 360f * progress, false, topLeft, arcSize, style = Stroke(w, cap = StrokeCap.Round))
}
