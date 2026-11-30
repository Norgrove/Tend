package com.norgrove.tend.widget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import com.norgrove.tend.design.tokens.TendRadius
import com.norgrove.tend.design.Tend
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.norgrove.tend.data.TendRepository
import com.norgrove.tend.design.TendMotion
import com.norgrove.tend.design.TendTheme
import com.norgrove.tend.design.components.CaptureCard
import com.norgrove.tend.design.components.ContentMaxWidth
import com.norgrove.tend.design.rememberTendHaptics
import com.norgrove.tend.rules.Copy
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The small capture window the widget opens, with the keyboard already up. */
@AndroidEntryPoint
class CaptureActivity : ComponentActivity() {
    @Inject lateinit var repo: TendRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            TendTheme {
                CaptureWindow(
                    onSave = { text -> repo.saveThought(text).also { if (it) TendWidgets.updateAll(this) } },
                    onClose = ::finish,
                )
            }
        }
    }
}

/** The stack's tones, matching the widget: the top card lightest, the ones behind stepping back. */
@Composable
private fun stackColors(): Triple<Color, Color, Color> {
    val c = MaterialTheme.colorScheme
    return if (Tend.surfaces.dark) Triple(c.surfaceBright, c.surfaceContainerHigh, c.surfaceContainerLow)
    else Triple(c.surfaceContainerLowest, c.surfaceContainerHighest, c.primaryContainer)
}

/**
 * The widget's capture window: the top card of the stack, ready to write on, with the keyboard
 * up. Saving steps the whole stack down one place, so the thought becomes the card behind, and
 * a fresh blank card settles on top. Then the window closes.
 */
@Composable
fun CaptureWindow(onSave: suspend (String) -> Boolean, onClose: () -> Unit, draft: TextFieldState = remember { TextFieldState() }) {
    val haptics = rememberTendHaptics()
    val scope = rememberCoroutineScope()
    var saved by remember { mutableStateOf(false) }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val step = remember { Animatable(0f) }
    val arrive = remember { Animatable(0f) }
    val stepSpec = TendMotion.slowSpatial<Float>()
    val arriveSpec = TendMotion.spatial<Float>()
    val density = LocalDensity.current
    val (top, mid, back) = stackColors()
    val edge = if (Tend.surfaces.dark) MaterialTheme.colorScheme.outlineVariant else Color.Transparent
    val peek = 12.dp
    val cardShape = RoundedCornerShape(TendRadius.cornerExtraLarge)
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.32f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
    ) {
        AnimatedVisibility(
            shown,
            enter = fadeIn(TendMotion.effects()) + slideInVertically(TendMotion.spatial()) { it / 3 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = ContentMaxWidth)
                .navigationBarsPadding()
                .imePadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        ) {
            val d = step.value
            val stepPx = with(density) { peek.toPx() }
            Box(Modifier.padding(bottom = peek * 2)) {
                // The cards behind, deepest first, peeking out below. On save each moves down a place.
                StackCard(back, edge, cardShape, inset = 24.dp, offset = peek * 2, Modifier.matchParentSize().graphicsLayer {
                    translationY = stepPx * d
                    alpha = 1f - d
                })
                StackCard(lerp(mid, back, d), edge, cardShape, inset = 12.dp + 12.dp * d, offset = peek, Modifier.matchParentSize().graphicsLayer {
                    translationY = stepPx * d
                })
                // The card you write on. On save it narrows into the second place and its words fade.
                Box(Modifier.graphicsLayer {
                    translationY = stepPx * d
                    val w = size.width
                    if (w > 0f) scaleX = 1f - (with(density) { 24.dp.toPx() } / w) * d
                }) {
                    CaptureCard(
                        draft = draft,
                        placeholder = Copy.NEW_THOUGHT,
                        saveLabel = Copy.SAVE_THOUGHT,
                        shape = cardShape,
                        containerColor = lerp(top, mid, d),
                        sheet = false,
                        modifier = Modifier
                            .border(1.dp, edge, cardShape)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                            .graphicsLayer { alpha = 1f },
                        onSave = {
                            scope.launch {
                                // An empty save does nothing; the field keeps focus.
                                if (onSave(draft.text.toString())) {
                                    haptics.confirm()
                                    saved = true
                                    delay(700)
                                    // Your card sinks into the stack, then a fresh one lands on top.
                                    launch { step.animateTo(1f, stepSpec) }
                                    delay(220)
                                    arrive.animateTo(1f, arriveSpec)
                                    delay(300)
                                    onClose()
                                }
                            }
                        },
                        footer = if (saved) {
                            {
                                Box(Modifier.fillMaxWidth().heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
                                    Text(
                                        Copy.THOUGHT_SAVED,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                    )
                                }
                            }
                        } else null,
                    )
                    // As it sinks, it takes on the tone of a card behind and its words fade.
                    if (d > 0f) {
                        Box(
                            Modifier
                                .matchParentSize()
                                .graphicsLayer { alpha = (d * 2.2f).coerceIn(0f, 1f) }
                                .clip(cardShape)
                                .background(mid),
                        )
                    }
                    // A fresh blank card drops onto the top: the top card is always ready.
                    val a = arrive.value
                    if (a > 0f) {
                        Box(
                            Modifier
                                .matchParentSize()
                                .graphicsLayer {
                                    alpha = a.coerceIn(0f, 1f)
                                    translationY = -stepPx * d - with(density) { 40.dp.toPx() } * (1f - a)
                                    val w = size.width
                                    if (w > 0f) scaleX = 1f / (1f - (with(density) { 24.dp.toPx() } / w) * d)
                                }
                                .clip(cardShape)
                                .background(top)
                                .border(1.dp, edge, cardShape)
                                .padding(start = 20.dp, top = 24.dp),
                        ) {
                            Text(Copy.NEW_THOUGHT, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StackCard(color: Color, edge: Color, shape: androidx.compose.ui.graphics.Shape, inset: androidx.compose.ui.unit.Dp, offset: androidx.compose.ui.unit.Dp, modifier: Modifier) {
    Box(modifier.padding(start = inset, end = inset).offset(y = offset)) {
        Box(Modifier.fillMaxSize().clip(shape).background(color).border(1.dp, edge, shape))
    }
}
