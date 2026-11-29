package com.norgrove.tend.design.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.norgrove.tend.design.Tend
import com.norgrove.tend.design.TendMotion
import com.norgrove.tend.design.tokens.TendPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val petalPaths by lazy { FlowerPaths.petals.map { PathParser().parsePathString(it).toPath() } }

/**
 * The Tend flower: seven petals for the seven days, around a warm centre. With [bloom], the
 * petals open one after another, 40ms apart, on the expressive spring.
 */
@Composable
fun Flower(
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    bloom: Boolean = false,
    petals: Color = if (Tend.surfaces.dark) TendPalette.green100 else TendPalette.green800,
    centre: Color = if (Tend.surfaces.dark) TendPalette.warm500 else TendPalette.warm600,
) {
    val animate = bloom && !Tend.reducedMotion
    val scales = remember { List(7) { Animatable(if (animate) 0f else 1f) } }
    val centreScale = remember { Animatable(if (animate) 0.6f else 1f) }
    val spec = TendMotion.celebrate<Float>()
    LaunchedEffect(animate) {
        if (!animate) return@LaunchedEffect
        launch { centreScale.animateTo(1f, spec) }
        scales.forEachIndexed { i, a ->
            launch {
                delay(40L * i)
                a.animateTo(1f, spec)
            }
        }
    }
    Canvas(modifier.size(size)) {
        // The mark's petals live inside a 108 viewport; the flower spans roughly 28..80 of it.
        val unit = this.size.minDimension / 52f
        withTransform({
            translate(-28f * unit, -28f * unit)
            scale(unit, unit, pivot = Offset.Zero)
        }) {
            val c = Offset(54f, 54f)
            petalPaths.forEachIndexed { i, p ->
                val s = scales[i].value
                if (s > 0f) scale(s, s, pivot = c) { drawPath(p, petals) }
            }
            drawCircle(centre, radius = FlowerPaths.CENTRE_RADIUS * centreScale.value, center = c)
        }
    }
}
