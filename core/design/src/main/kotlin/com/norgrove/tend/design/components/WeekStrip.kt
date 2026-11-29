package com.norgrove.tend.design.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
    val ring = if (d.isToday && !d.filled && !d.heart) colors.primary else Color.Transparent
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
            .border(2.dp, ring, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        when {
            d.heart -> Icon(TendIcons.Heart, null, tint = colors.onTertiary, modifier = Modifier.size(18.dp))
            d.filled -> Icon(TendIcons.CheckBold, null, tint = colors.onPrimary, modifier = Modifier.size(18.dp))
        }
    }
}
