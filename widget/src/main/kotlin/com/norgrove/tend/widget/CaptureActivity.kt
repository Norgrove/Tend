package com.norgrove.tend.widget

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.first
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.norgrove.tend.data.TendRepository
import com.norgrove.tend.design.Tend
import com.norgrove.tend.design.TendMotion
import com.norgrove.tend.design.TendTheme
import com.norgrove.tend.design.components.CaptureCard
import com.norgrove.tend.design.components.ContentMaxWidth
import com.norgrove.tend.design.rememberTendHaptics
import com.norgrove.tend.design.tokens.TendRadius
import com.norgrove.tend.rules.Copy
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.roundToInt

/**
 * The small capture window the widget opens, with the keyboard already up. When the launcher
 * says where the widget was tapped, its top card lifts off into the editor and goes back after.
 */
@AndroidEntryPoint
class CaptureActivity : ComponentActivity() {
    @Inject lateinit var repo: TendRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Only on a fresh tap: after a rotation the card is already in the editor.
        val source = intent.sourceBounds?.takeIf { savedInstanceState == null && !it.isEmpty }
            ?.let { Rect(it.left.toFloat(), it.top.toFloat(), it.right.toFloat(), it.bottom.toFloat()) }
        setContent {
            TendTheme {
                CaptureWindow(
                    onSave = { text -> repo.saveThought(text).also { if (it) TendWidgets.updateAll(this) } },
                    onClose = ::close,
                    source = source,
                )
            }
        }
    }

    /** The window has already drawn its own way out, so it goes without a system animation. */
    private fun close() {
        finish()
        overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
    }
}

/** The stack's tones, matching the widget: the top card lightest, the ones behind stepping back. */
@Composable
private fun stackColors(): Triple<Color, Color, Color> {
    val c = MaterialTheme.colorScheme
    return if (Tend.surfaces.dark) Triple(c.surfaceBright, c.surfaceContainerHigh, c.surfaceContainerLow)
    else Triple(c.surfaceContainerLowest, c.surfaceContainerHighest, c.primaryContainer)
}

/** Matches the widget: each card behind peeks out this far below the one in front. */
private val PEEK = 12.dp

/**
 * The widget's capture window. With [source] (the widget's bounds on screen) the top card lifts
 * off the widget into the editor; saving carries the thought back and tucks it under the stack
 * as a fresh card lands on top. Without it, the stack arrives in place and steps down there.
 */
@Composable
fun CaptureWindow(
    onSave: suspend (String) -> Boolean,
    onClose: () -> Unit,
    draft: TextFieldState = remember { TextFieldState() },
    source: Rect? = null,
) {
    if (source != null) LiftWindow(source, onSave, onClose, draft) else StackWindow(onSave, onClose, draft)
}

@Composable
private fun LiftWindow(source: Rect, onSave: suspend (String) -> Boolean, onClose: () -> Unit, draft: TextFieldState) {
    val haptics = rememberTendHaptics()
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val density = LocalDensity.current
    val (top, mid, _) = stackColors()
    val edge = if (Tend.surfaces.dark) MaterialTheme.colorScheme.outlineVariant else Color.Transparent
    val spatial = TendMotion.spatial<Float>()
    val effects = TendMotion.effects<Float>()
    val fastEffects = TendMotion.fastEffects<Float>()

    var rootOnScreen by remember { mutableStateOf<Offset?>(null) }
    var editorRect by remember { mutableStateOf<Rect?>(null) }
    var saved by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    val lift = remember { Animatable(0f) } // 0 on the widget, 1 in the editor
    val tuck = remember { Animatable(0f) } // into the stack's second place
    val drop = remember { Animatable(0f) } // a fresh card landing on top
    val scrim = remember { Animatable(0f) }
    val face = remember { Animatable(1f) } // the widget card's own face
    val content = remember { Animatable(0f) } // the editor's words and button
    val noteAlpha = remember { Animatable(0f) }

    val peekPx = with(density) { PEEK.toPx() }
    // The widget's top card, in this window's coordinates.
    fun topRect(): Rect? = rootOnScreen?.let { o -> Rect(source.left - o.x, source.top - o.y, source.right - o.x, source.bottom - o.y - peekPx * 2) }
    fun midRect(t: Rect) = Rect(t.left + peekPx, t.top, t.right - peekPx, t.bottom + peekPx)
    fun flyRect(): Rect? {
        val t = topRect() ?: return null
        val e = editorRect ?: return null
        val r = lerp(t, e, lift.value)
        return if (tuck.value > 0f) lerp(r, midRect(t), tuck.value) else r
    }

    LaunchedEffect(rootOnScreen != null && editorRect != null) {
        if (rootOnScreen == null || editorRect == null) return@LaunchedEffect
        busy = true
        launch { scrim.animateTo(1f, effects) }
        launch { face.animateTo(0f, fastEffects) }
        launch { delay(140); content.animateTo(1f, effects) }
        lift.animateTo(1f, spatial)
        busy = false
    }

    // The real widget now sits exactly under what's drawn. Android plays its own close animation on
    // the window whatever the app asks, so the window empties first and that animation shows nothing.
    var handedOver by remember { mutableStateOf(false) }
    suspend fun handOver() {
        handedOver = true
        repeat(3) { withFrameNanos { } }
        onClose()
    }

    fun putBack(withThought: String?) = scope.launch {
        if (busy) return@launch
        busy = true
        focusManager.clearFocus()
        keyboard?.hide()
        launch { scrim.animateTo(0f, effects) }
        launch { content.animateTo(0f, fastEffects) }
        if (withThought != null) {
            // The thought stays on the card all the way home: the editor's words hand over to it at once.
            note = withThought
            launch { noteAlpha.animateTo(1f, fastEffects) }
            launch { lift.animateTo(0f, spatial) }
            // As it arrives (not after it settles), it tucks under the stack and a fresh card lands on top.
            snapshotFlow { lift.value }.first { it < 0.08f }
            launch { tuck.animateTo(1f, spatial) }
            delay(40)
            drop.animateTo(1f, spatial)
        } else {
            launch { delay(120); face.animateTo(1f, effects) }
            lift.animateTo(0f, spatial)
        }
        handOver()
    }

    BackHandler { putBack(null) }

    BackHandler { putBack(null) }

    val cardShape = RoundedCornerShape(TendRadius.cornerExtraLarge)
    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { rootOnScreen = it.positionOnScreen() }
            .graphicsLayer { alpha = if (handedOver) 0f else 1f }
            .background(Color.Black.copy(alpha = 0.32f * scrim.value))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { putBack(null) },
    ) {
        // The flying card, drawn at its in-between bounds.
        Box(
            Modifier
                .placeAt { flyRect() }
                .graphicsLayer { alpha = if (flyRect() == null) 0f else 1f }
                .drawWithContent {
                    val r = with(density) { (28.dp - 4.dp * tuck.value).toPx() }
                    val scope = this
                    clipPath(Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(r))) }) {
                        drawRect(lerp(top, mid, tuck.value))
                        scope.drawContent()
                    }
                }
                .border(1.dp, edge, RoundedCornerShape(28.dp)),
        ) {
            CardFace(Modifier.graphicsLayer { alpha = face.value })
            if (note.isNotEmpty()) {
                val w = topRect()?.width?.let { with(density) { it.toDp() } } ?: 0.dp
                Text(
                    note,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(16.dp)
                        .width((w - 32.dp).coerceAtLeast(0.dp))
                        .graphicsLayer { alpha = noteAlpha.value * (1f - (drop.value - 0.2f) * 2f).coerceIn(0f, 1f) },
                )
            }
        }

        // The editor, laid out where it settles; its words travel with the card and are clipped to it.
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = ContentMaxWidth)
                .navigationBarsPadding()
                .imePadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        ) {
            CaptureCard(
                draft = draft,
                placeholder = Copy.NEW_THOUGHT,
                saveLabel = Copy.SAVE_THOUGHT,
                shape = cardShape,
                containerColor = Color.Transparent,
                sheet = false,
                modifier = Modifier
                    .onGloballyPositioned { val p = it.positionInRoot(); editorRect = Rect(p.x, p.y, p.x + it.size.width, p.y + it.size.height) }
                    .graphicsLayer {
                        val f = flyRect(); val e = editorRect
                        if (f != null && e != null) { translationX = f.left - e.left; translationY = f.top - e.top }
                        alpha = content.value
                    }
                    .drawWithContent {
                        val f = flyRect()
                        if (f == null) return@drawWithContent
                        val scope = this
                        clipPath(Path().apply { addRoundRect(RoundRect(0f, 0f, f.width, f.height, CornerRadius(28.dp.toPx()))) }) { scope.drawContent() }
                    }
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
                onSave = {
                    scope.launch {
                        if (busy) return@launch
                        val text = draft.text.toString()
                        // An empty save does nothing; the field keeps focus.
                        if (onSave(text)) {
                            haptics.confirm()
                            saved = true
                            delay(550)
                            putBack(text.trim())
                        }
                    }
                },
                footer = if (saved) { { SavedLine() } } else null,
            )
        }

        // A fresh blank card drops onto the top of the stack, in front of the one being filed.
        if (drop.value > 0f) {
            Box(
                Modifier
                    .placeAt { topRect() }
                    .graphicsLayer {
                        alpha = (drop.value * 10f).coerceIn(0f, 1f)
                        translationY = -with(density) { 40.dp.toPx() } * (1f - drop.value)
                    }
                    .clip(cardShape)
                    .background(top)
                    .border(1.dp, edge, cardShape),
            ) { CardFace() }
        }
    }
}

/** Places a child at explicit bounds in its parent, read at layout time so animation only relayouts. */
private fun Modifier.placeAt(bounds: () -> Rect?): Modifier = layout { measurable, _ ->
    val r = bounds()
    val w = (r?.width ?: 0f).roundToInt().coerceAtLeast(0)
    val h = (r?.height ?: 0f).roundToInt().coerceAtLeast(0)
    val p = measurable.measure(Constraints.fixed(w, h))
    layout(p.width, p.height) { p.place((r?.left ?: 0f).roundToInt(), (r?.top ?: 0f).roundToInt()) }
}

/** The widget's top card as it looks on the home screen: a cursor waiting, and the pencil. */
@Composable
private fun CardFace(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(2.dp).height(22.dp).background(colors.primary, RoundedCornerShape(1.dp)))
            Spacer(Modifier.width(6.dp))
            Text(Copy.NEW_THOUGHT, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant, maxLines = 1)
        }
        Box(
            Modifier.align(Alignment.BottomEnd).size(40.dp).background(colors.secondaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.widget_ic_capture), null, Modifier.size(20.dp), tint = colors.onSecondaryContainer)
        }
    }
}

@Composable
private fun SavedLine() {
    Box(Modifier.fillMaxWidth().heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
        Text(
            Copy.THOUGHT_SAVED,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

/**
 * Without the widget's bounds: the stack rises into place under the editor. Saving steps the
 * whole stack down one place, so the thought becomes the card behind and a fresh blank card
 * lands on top. Then the keyboard goes down and the window fades away.
 */
@Composable
private fun StackWindow(onSave: suspend (String) -> Boolean, onClose: () -> Unit, draft: TextFieldState) {
    val haptics = rememberTendHaptics()
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    var saved by remember { mutableStateOf(false) }
    val rise = remember { Animatable(0f) }
    val step = remember { Animatable(0f) }
    val arrive = remember { Animatable(0f) }
    val leave = remember { Animatable(0f) }
    val spatial = TendMotion.spatial<Float>()
    val effects = TendMotion.effects<Float>()
    val fastEffects = TendMotion.fastEffects<Float>()
    val density = LocalDensity.current
    val (top, mid, back) = stackColors()
    val edge = if (Tend.surfaces.dark) MaterialTheme.colorScheme.outlineVariant else Color.Transparent
    val cardShape = RoundedCornerShape(TendRadius.cornerExtraLarge)
    LaunchedEffect(Unit) { rise.animateTo(1f, spatial) }

    fun close() = scope.launch {
        focusManager.clearFocus()
        keyboard?.hide()
        leave.animateTo(1f, fastEffects)
        repeat(3) { withFrameNanos { } }
        onClose()
    }
    BackHandler { close() }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.32f * rise.value.coerceIn(0f, 1f) * (1f - leave.value)))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { close() },
    ) {
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = ContentMaxWidth)
                .navigationBarsPadding()
                .imePadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                .graphicsLayer { alpha = 1f - leave.value },
        ) {
            val d = step.value
            val stepPx = with(density) { PEEK.toPx() }
            val risePx = with(density) { 220.dp.toPx() }
            fun Modifier.rising(lag: Float) = graphicsLayer {
                val p = ((rise.value - lag) / (1f - lag)).coerceIn(0f, 1f)
                translationY += risePx * (1f - rise.value)
                alpha = (p * 1.5f).coerceIn(0f, 1f)
            }
            Box(Modifier.padding(bottom = PEEK * 2)) {
                // The cards behind, deepest first, peeking out below. On save each moves down a place.
                StackCard(back, edge, cardShape, inset = 24.dp, offset = PEEK * 2, Modifier.matchParentSize().rising(0.1f).graphicsLayer {
                    translationY += stepPx * d
                    alpha *= 1f - d
                })
                StackCard(lerp(mid, back, d), edge, cardShape, inset = 12.dp + 12.dp * d, offset = PEEK, Modifier.matchParentSize().rising(0.05f).graphicsLayer {
                    translationY += stepPx * d
                })
                Box(Modifier.rising(0f).graphicsLayer {
                    translationY += stepPx * d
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
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
                        onSave = {
                            scope.launch {
                                // An empty save does nothing; the field keeps focus.
                                if (onSave(draft.text.toString())) {
                                    haptics.confirm()
                                    saved = true
                                    delay(700)
                                    // Your card sinks into the stack as a fresh one lands on top.
                                    launch { step.animateTo(1f, spatial) }
                                    delay(40)
                                    arrive.animateTo(1f, spatial)
                                    delay(200)
                                    close()
                                }
                            }
                        },
                        footer = if (saved) { { SavedLine() } } else null,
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
                    // A fresh blank card drops onto the top, solid from its first frames.
                    val a = arrive.value
                    if (a > 0f) {
                        Box(
                            Modifier
                                .matchParentSize()
                                .graphicsLayer {
                                    alpha = (a * 4f).coerceIn(0f, 1f)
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
private fun StackCard(color: Color, edge: Color, shape: Shape, inset: Dp, offset: Dp, modifier: Modifier) {
    Box(modifier.padding(start = inset, end = inset).offset(y = offset)) {
        Box(Modifier.fillMaxSize().clip(shape).background(color).border(1.dp, edge, shape))
    }
}
