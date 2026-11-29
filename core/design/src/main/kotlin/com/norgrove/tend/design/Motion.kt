package com.norgrove.tend.design

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

/**
 * Tend's motion vocabulary on top of MaterialTheme.motionScheme. Springs only, never fixed
 * durations. Things arrive with a fade and an 8dp rise and leave with a quicker fade.
 */
object TendMotion {
    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    @Composable
    @ReadOnlyComposable
    fun <T> effects(): FiniteAnimationSpec<T> = MaterialTheme.motionScheme.defaultEffectsSpec()

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    @Composable
    @ReadOnlyComposable
    fun <T> fastEffects(): FiniteAnimationSpec<T> = MaterialTheme.motionScheme.fastEffectsSpec()

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    @Composable
    @ReadOnlyComposable
    fun <T> fastSpatial(): FiniteAnimationSpec<T> = MaterialTheme.motionScheme.fastSpatialSpec()

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    @Composable
    @ReadOnlyComposable
    fun <T> spatial(): FiniteAnimationSpec<T> = MaterialTheme.motionScheme.defaultSpatialSpec()

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    @Composable
    @ReadOnlyComposable
    fun <T> slowSpatial(): FiniteAnimationSpec<T> = MaterialTheme.motionScheme.slowSpatialSpec()

    /** One visible bounce, then still: Done, the comeback, Week sorted. */
    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    fun <T> celebrate(): FiniteAnimationSpec<T> = Tend.expressive.fastSpatialSpec()

    /** Fade in with an 8dp rise. With animations removed, a plain fade. */
    @Composable
    fun enter(rise: Int = 8): EnterTransition {
        val px = with(LocalDensity.current) { rise.dp.roundToPx() }
        val fade = fadeIn(effects())
        return if (Tend.reducedMotion) fade else fade + slideInVertically(spatial<IntOffset>()) { px }
    }

    /** A quicker fade, no movement. */
    @Composable
    fun exit(): ExitTransition = fadeOut(fastEffects())
}
