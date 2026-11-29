package com.norgrove.tend.design

import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.norgrove.tend.design.tokens.TendDarkColors
import com.norgrove.tend.design.tokens.TendDarkExtraColors
import com.norgrove.tend.design.tokens.TendExtraColors
import com.norgrove.tend.design.tokens.TendLightColors
import com.norgrove.tend.design.tokens.TendLightExtraColors
import com.norgrove.tend.design.tokens.TendShapes

/**
 * Where each surface role lands per theme, matching the screens. To-do rows are white in light
 * and a low container in dark; done rows are the soft grey in light and a quiet container in dark.
 */
@Immutable
data class TendSurfaces(
    val rowToDo: Color,
    val rowToDoEdge: Color,
    val rowDone: Color,
    val discEmpty: Color,
    val navBar: Color,
    val navPill: Color,
    val capture: Color,
    val onCapture: Color,
    val flow: Color,
    val sheet: Color,
    val field: Color,
    val dark: Boolean,
)

private fun surfacesFor(c: ColorScheme, dark: Boolean) = if (dark) {
    TendSurfaces(
        rowToDo = c.surfaceContainerLow,
        rowToDoEdge = c.outlineVariant,
        rowDone = c.surfaceContainer,
        discEmpty = c.surfaceBright,
        navBar = c.surfaceContainerLow,
        navPill = c.surfaceBright,
        capture = c.surfaceBright,
        onCapture = c.onSurface,
        flow = c.surfaceContainerHigh,
        sheet = c.surfaceContainerLow,
        field = c.surfaceContainerLow,
        dark = true,
    )
} else {
    TendSurfaces(
        rowToDo = c.surfaceContainerLowest,
        rowToDoEdge = c.outlineVariant,
        rowDone = c.surfaceContainerHighest,
        discEmpty = c.secondaryContainer,
        navBar = c.surfaceContainer,
        navPill = c.secondaryContainer,
        capture = c.secondaryContainer,
        onCapture = c.onSecondaryContainer,
        flow = c.surfaceContainerHigh,
        sheet = c.surfaceContainerLow,
        field = c.surfaceContainerLowest,
        dark = false,
    )
}

val LocalTendSurfaces = staticCompositionLocalOf { surfacesFor(TendLightColors, dark = false) }
val LocalTendExtraColors = staticCompositionLocalOf { TendLightExtraColors }

/** True when the system's "Remove animations" is on: spatial moves become fades. */
val LocalReducedMotion = staticCompositionLocalOf { false }

object Tend {
    val surfaces: TendSurfaces @Composable @ReadOnlyComposable get() = LocalTendSurfaces.current
    val extraColors: TendExtraColors @Composable @ReadOnlyComposable get() = LocalTendExtraColors.current
    val reducedMotion: Boolean @Composable @ReadOnlyComposable get() = LocalReducedMotion.current

    /** The bouncier springs, kept for Done, the comeback and finishing Sennight. */
    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    val expressive: MotionScheme = MotionScheme.expressive()
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TendTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    reducedMotion: Boolean? = null,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val noAnimations = reducedMotion ?: remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val colors = if (darkTheme) TendDarkColors else TendLightColors
    CompositionLocalProvider(
        LocalTendSurfaces provides surfacesFor(colors, darkTheme),
        LocalTendExtraColors provides if (darkTheme) TendDarkExtraColors else TendLightExtraColors,
        LocalReducedMotion provides noAnimations,
    ) {
        // Wallpaper colour is off on purpose: the greens and the warm tertiary carry meaning.
        MaterialExpressiveTheme(
            colorScheme = colors,
            motionScheme = MotionScheme.standard(),
            shapes = TendShapes,
            typography = TendTypography,
            content = content,
        )
    }
}

/** Shorthand used across components. */
val colors: ColorScheme @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme
