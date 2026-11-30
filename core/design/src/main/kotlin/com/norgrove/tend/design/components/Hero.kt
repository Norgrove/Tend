package com.norgrove.tend.design.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.norgrove.tend.design.TendIcons
import com.norgrove.tend.design.TendMotion
import com.norgrove.tend.design.grain
import com.norgrove.tend.design.tabular
import com.norgrove.tend.design.tokens.TendRadius

/**
 * The Next up hero: the green card at the top of Today.
 *
 * [stepBack] is the beat after Done: the cue and the second button step back so the card reads
 * as just its name and a tick. [surface] false draws the content alone, for the handover's
 * flying copies. [doneModifier] lets Today find and hide the Done button while it becomes a tick.
 */
@Composable
fun HeroCard(
    label: String,
    title: String,
    line: String,
    secondary: String?,
    onDone: () -> Unit,
    onSecondary: () -> Unit,
    modifier: Modifier = Modifier,
    stepBack: Boolean = false,
    surface: Boolean = true,
    doneModifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val back by animateFloatAsState(if (stepBack) 0f else 1f, TendMotion.fastEffects(), label = "stepBack")
    HeroSurface(modifier, surface = surface) {
        val labelIn = fadeIn(TendMotion.effects())
        val labelOut = fadeOut(TendMotion.fastEffects())
        AnimatedContent(targetState = label, transitionSpec = { labelIn togetherWith labelOut }, label = "heroLabel") {
            Overline(it, color = colors.onPrimaryContainer)
        }
        SerifTitle(title, Modifier.padding(top = 4.dp), color = colors.onPrimaryContainer)
        val fadeIn = fadeIn(TendMotion.effects())
        val fadeOut = fadeOut(TendMotion.fastEffects())
        AnimatedContent(
            targetState = line,
            transitionSpec = { fadeIn togetherWith fadeOut },
            label = "heroLine",
            modifier = Modifier.graphicsLayer { alpha = back },
        ) {
            Text(it, style = MaterialTheme.typography.bodyMedium.tabular(), color = colors.onPrimaryContainer)
        }
        Spacer(Modifier.height(16.dp))
        HeroButtons(
            done = { m -> TendButton("Done", onDone, m.then(doneModifier), icon = TendIcons.Check) },
            secondary = secondary?.let {
                { m: Modifier ->
                    TendOutlinedButton(
                        it, onSecondary, m.graphicsLayer { alpha = back },
                        contentColor = colors.onPrimaryContainer, outline = colors.outline,
                    )
                }
            },
            secondaryLabel = secondary,
        )
    }
}

/**
 * Done and the second button side by side, as in the designs. When large text means they
 * won't fit without wrapping, they stack, full width, rather than squeeze.
 */
@Composable
private fun HeroButtons(
    done: @Composable (Modifier) -> Unit,
    secondary: (@Composable (Modifier) -> Unit)?,
    secondaryLabel: String?,
) {
    val style = MaterialTheme.typography.labelLarge
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stack = remember(secondaryLabel, maxWidth, style, density) {
            if (secondaryLabel == null) return@remember false
            with(density) {
                val doneWidth = measurer.measure("Done", style).size.width.toDp() + 18.dp + 8.dp + 40.dp
                val secondWidth = measurer.measure(secondaryLabel, style).size.width.toDp() + 40.dp
                // Done keeps at least half the row, as in the designs.
                maxOf(doneWidth, maxWidth / 2) + 8.dp + secondWidth > maxWidth
            }
        }
        if (stack) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                done(Modifier.fillMaxWidth())
                secondary?.invoke(Modifier.fillMaxWidth())
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                done(Modifier.weight(1f))
                secondary?.invoke(Modifier)
            }
        }
    }
}

/** "All done for today": quiet, with no button. */
@Composable
fun AllDoneCard(title: String, line: String, modifier: Modifier = Modifier, surface: Boolean = true) {
    val colors = MaterialTheme.colorScheme
    HeroSurface(modifier.semantics { liveRegion = LiveRegionMode.Polite }, surface = surface) {
        SerifTitle(title, style = MaterialTheme.typography.headlineSmall, color = colors.onPrimaryContainer)
        Text(line, style = MaterialTheme.typography.bodyMedium, color = colors.onPrimaryContainer)
    }
}

@Composable
fun HeroSurface(modifier: Modifier = Modifier, surface: Boolean = true, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(TendRadius.cornerExtraLarge)
    Column(
        modifier
            .fillMaxWidth()
            .then(if (surface) Modifier.clip(shape).background(MaterialTheme.colorScheme.primaryContainer).grain() else Modifier)
            .semantics(mergeDescendants = false) { paneTitle = "Next up" }
            .padding(16.dp),
    ) { content() }
}
