package com.norgrove.tend.today

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.norgrove.tend.design.Tend
import com.norgrove.tend.design.TendIcons
import com.norgrove.tend.design.components.AllDoneCard
import com.norgrove.tend.design.components.AnchorRow
import com.norgrove.tend.design.components.HeroCard
import com.norgrove.tend.design.tokens.TendRadius
import com.norgrove.tend.rules.Copy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalTime
import kotlin.math.roundToInt

/** Keys for the parts of Today the handover measures. Rows use their own keys. */
object HandoverKeys {
    const val HERO = "hero"
    const val HERO_DONE = "hero-done"

    /** A row's ring, hidden while the tick is still landing in it. */
    fun ring(rowKey: String) = "ring-$rowKey"
}

/** The springs the handover uses, read from the theme once per composition. */
class HandoverSpecs(
    val rect: FiniteAnimationSpec<Rect>,
    val tickRect: FiniteAnimationSpec<Rect>,
    val dropRect: FiniteAnimationSpec<Rect>,
    val tick: FiniteAnimationSpec<Float>,
    val effects: FiniteAnimationSpec<Float>,
    val fastEffects: FiniteAnimationSpec<Float>,
    val slowEffects: FiniteAnimationSpec<Float>,
    val spatial: FiniteAnimationSpec<Float>,
)

class HandoverColors(
    val container: Color,
    val rowToDo: Color,
    val rowDone: Color,
    val edge: Color,
    val primary: Color,
    val onPrimary: Color,
    val outline: Color,
)

/** Something drawn above Today while the handover runs. */
sealed interface Flight

/**
 * A card that morphs between two places: the hero folding into its row, or a row rising into
 * the hero. Its old content leaves quickly; the new content arrives once the shape has mostly moved.
 */
@Stable
class CardFlight(
    from: Rect,
    val bgFrom: Color,
    val bgTo: Color,
    val edgeFrom: Float,
    val edgeTo: Float,
    val radiusFrom: Float,
    val radiusTo: Float,
    val lifted: Boolean,
    val outgoing: @Composable () -> Unit,
    val incoming: @Composable () -> Unit,
) : Flight {
    val rect = Animatable(from, Rect.VectorConverter)
    val fromWidth = from.width

    /** Where it lands. Known once the next layout has been measured. */
    var to: Rect by mutableStateOf(from)
    val colour = Animatable(0f)
    val outAlpha = Animatable(1f)
    val inAlpha = Animatable(0f)
    val lift = Animatable(0f)

    suspend fun fly(specs: HandoverSpecs) = coroutineScope {
        launch { rect.animateTo(to, specs.rect) }
        launch { colour.animateTo(1f, specs.slowEffects) }
        launch { outAlpha.animateTo(0f, specs.effects) }
        launch {
            delay(150)
            inAlpha.animateTo(1f, specs.effects)
        }
        if (lifted) launch { lift.animateTo(1f, specs.effects) }
    }
}

/** The Done button and a row's ring are the same thing in two shapes; this is it in between. */
@Stable
class DotFlight(from: Rect, fill: Float, ring: Float, label: Float, tick: Float) : Flight {
    val rect = Animatable(from, Rect.VectorConverter)
    val fill = Animatable(fill)
    val ring = Animatable(ring)
    val label = Animatable(label)
    val tick = Animatable(tick)
}

/** A copy that fades away where it stood, when there's nowhere for it to go. */
@Stable
class GhostFlight(val rect: Rect, val content: @Composable () -> Unit) : Flight {
    val alpha = Animatable(1f)
}

/**
 * The handover between one Next up and the next. Done turns the button into a tick that drops
 * into the anchor's row while the card folds down behind it, and the next anchor rises out of
 * the list, its empty ring opening into the new Done button. Today keeps showing the earlier
 * state until the pieces are in the air, and the real items stay hidden until something lands
 * on them, so nothing jumps.
 */
@Stable
class Handover internal constructor(private val scope: CoroutineScope, private val clock: java.time.Clock) {
    internal var specs: HandoverSpecs? = null
    internal var colors: HandoverColors? = null
    internal var density: Density = Density(1f)
    internal var motion: Boolean = true

    /** True when Today's hero changes are the handover's to animate. */
    val animates: Boolean get() = motion

    private val rootBounds = mutableStateMapOf<String, Rect>()
    private var origin by mutableStateOf(Offset.Zero)

    /** What Today draws. Lags the real state while a handover runs. */
    var shown: TodayUi? by mutableStateOf(null)
        private set
    private var latest: TodayUi? by mutableStateOf(null)

    /** Held from before the handover until the tick lands: today's disc, the comeback. */
    private var heldFrom: TodayUi? by mutableStateOf(null)

    var busy by mutableStateOf(false)
        private set

    private val hidden = mutableStateMapOf<String, Boolean>()
    val heroAlpha = Animatable(1f)
    val heroRise = Animatable(0f)
    var heroStepBack by mutableStateOf(false)
        private set
    var heroLabel: String? by mutableStateOf(null)
        private set
    val flights = mutableStateListOf<Flight>()

    val display: TodayUi?
        get() {
            val s = shown ?: return null
            val h = heldFrom ?: return s
            return s.copy(week = h.week, weekDescription = h.weekDescription, comeback = h.comeback, dayFilled = h.dayFilled)
        }

    fun isHidden(key: String) = hidden[key] == true

    internal fun report(key: String, rect: Rect) {
        rootBounds[key] = rect
    }

    internal fun reportOrigin(o: Offset) {
        origin = o
    }

    private fun bounds(): Map<String, Rect> = rootBounds.mapValues { (_, r) -> r.translate(-origin) }

    suspend fun awaitIdle() {
        snapshotFlow { busy }.first { !it }
    }

    /** Resumes once the done anchor has landed in its row, when today's disc and the comeback answer. */
    suspend fun awaitLanded() {
        snapshotFlow { busy && heldFrom != null }.first { !it }
    }

    /** New state from the screen. A change of Next up becomes a handover; anything else shows at once. */
    fun offer(ui: TodayUi) {
        latest = ui
        val current = shown
        when {
            current == null -> shown = ui
            busy -> Unit // picked up when the handover lands
            current.hero?.key != ui.hero?.key && motion && current.hero != null && ui.hero != null && specs != null ->
                scope.launch { run(current, ui, dot = null) }
            else -> shown = ui
        }
    }

    /**
     * Done on the hero. The button gathers into a tick at the card's right edge, where a row
     * keeps its ring, so for a beat the card reads as its name and a tick. Then the handover.
     * [commit] writes the Done straight away; only the picture waits.
     */
    fun tick(anchorId: Long, commit: () -> Unit): Boolean {
        val s = specs
        val c = colors
        val current = shown
        if (!motion || busy || s == null || c == null || current == null) return false
        val b = bounds()
        val button = b[HandoverKeys.HERO_DONE] ?: return false
        val hero = b[HandoverKeys.HERO] ?: return false
        busy = true
        commit()
        scope.launch {
            val dot = DotFlight(button, fill = 1f, ring = 0f, label = 1f, tick = 0f)
            flights += dot
            withFrameNanos { } // the dot is on screen before the button it covers hides
            heroStepBack = true
            heroLabel = "Done · ${Copy.time(LocalTime.now(clock))}"
            hidden[HandoverKeys.HERO_DONE] = true
            val size = with(density) { 48.dp.toPx() }
            val inset = with(density) { 16.dp.toPx() }
            val circle = Rect(Offset(hero.right - inset - size, hero.center.y - size / 2), Size(size, size))
            // The bounce keeps going while the tick draws; the drop takes over its speed.
            scope.launch { dot.label.animateTo(0f, s.fastEffects) }
            scope.launch { dot.rect.animateTo(circle, s.tickRect) }
            delay(120)
            dot.tick.animateTo(1f, s.tick)
            // A breath, so "done" registers before anything leaves.
            delay(70)
            val next = withTimeoutOrNull(1_500) {
                snapshotFlow { latest }.first { it != null && it.hero?.key != current.hero?.key }
            } ?: latest ?: current
            run(current, next, dot)
        }
        return true
    }

    /** Waits until the new layout has settled: the hero and the rows stop changing size and place. */
    private suspend fun awaitLayout(keys: List<String>) {
        withFrameNanos { }
        var last = bounds()
        repeat(12) {
            withFrameNanos { }
            val now = bounds()
            if (keys.all { now[it] == last[it] }) return
            last = now
        }
    }

    private suspend fun run(old: TodayUi, new: TodayUi, dot: DotFlight?) {
        val s = specs ?: return
        val c = colors ?: return
        busy = true
        val pre = bounds()
        val oldHero = old.hero as? HeroUi.Anchor
        val newHero = new.hero as? HeroUi.Anchor
        val tuckKey = oldHero?.let { "anchor-${it.anchorId}" }?.takeIf { k -> new.rows.any { it.key == k } }
        val riseKey = newHero?.let { "anchor-${it.anchorId}" }?.takeIf { k -> old.rows.any { it.key == k } && pre[k] != null }
        val doneLabel = heroLabel
        val ring = with(density) { 48.dp.toPx() }
        val ringInset = with(density) { 8.dp.toPx() }
        fun ringOf(r: Rect) = Rect(Offset(r.right - ringInset - ring, r.center.y - ring / 2), Size(ring, ring))
        val radiusCard = with(density) { TendRadius.cornerExtraLarge.toPx() }
        val radiusRow = with(density) { TendRadius.cornerLarge.toPx() }

        // 1. Copies of what's leaving and what's rising, standing exactly where the real ones are.
        val heroFrom = pre[HandoverKeys.HERO]
        val tuckRow = tuckKey?.let { k -> new.rows.first { it.key == k } as RowUi.Anchor }
        val fold = if (oldHero != null && heroFrom != null && tuckRow != null) CardFlight(
            from = heroFrom,
            bgFrom = c.container, bgTo = if (tuckRow.done) c.rowDone else c.rowToDo,
            edgeFrom = 0f, edgeTo = if (tuckRow.done) 0f else 1f,
            radiusFrom = radiusCard, radiusTo = radiusRow, lifted = false,
            outgoing = { HeroSkin(oldHero, stepBack = dot != null, label = doneLabel ?: oldHero.label) },
            incoming = { RowSkin(tuckRow) },
        ) else null
        val closing = if (fold != null && dot == null) pre[HandoverKeys.HERO_DONE]?.let { DotFlight(it, fill = 1f, ring = 0f, label = 1f, tick = 0f) } else null
        val ghost = if (fold == null && heroFrom != null) GhostFlight(heroFrom) {
            when (val h = old.hero) {
                is HeroUi.Anchor -> HeroCard(h.label, h.title, h.line, h.secondary, {}, {})
                HeroUi.AllDone, null -> AllDoneCard(Copy.ALL_DONE, Copy.ALL_DONE_LINE)
            }
        } else null
        val riseFrom = riseKey?.let { pre[it] }
        val riseRow = riseKey?.let { k -> old.rows.first { it.key == k } as RowUi.Anchor }
        val riser = if (newHero != null && riseFrom != null && riseRow != null) CardFlight(
            from = riseFrom,
            bgFrom = c.rowToDo, bgTo = c.container,
            edgeFrom = 1f, edgeTo = 0f,
            radiusFrom = radiusRow, radiusTo = radiusCard, lifted = true,
            outgoing = { RowSkin(riseRow) },
            incoming = { HeroSkin(newHero, stepBack = false, label = newHero.label) },
        ) else null
        val opening = riseFrom?.let { if (riser != null) DotFlight(ringOf(it), fill = 0f, ring = 1f, label = 0f, tick = 0f) else null }

        // Cards under, then the rising card, then the dots on top.
        val dots = flights.filterIsInstance<DotFlight>()
        flights.removeAll(dots)
        listOfNotNull(fold, ghost, riser).forEach { flights += it }
        flights += dots
        listOfNotNull(closing, opening).forEach { flights += it }
        withFrameNanos { } // copies drawn before the real things hide

        // 2. Swap to the new state, with the arriving pieces hidden.
        heldFrom = old
        tuckKey?.let {
            hidden[it] = true
            if (dot != null) hidden[HandoverKeys.ring(it)] = true
        }
        heroAlpha.snapTo(0f)
        if (riser != null) hidden[HandoverKeys.HERO_DONE] = true else hidden.remove(HandoverKeys.HERO_DONE)
        heroStepBack = false
        heroLabel = null
        shown = new
        awaitLayout(listOfNotNull(HandoverKeys.HERO, HandoverKeys.HERO_DONE.takeIf { riser != null }, tuckKey))
        val post = bounds()

        // 3. Fly.
        coroutineScope {
            val tuckTo = tuckKey?.let { post[it] }
            if (fold != null && tuckTo != null) {
                // The card folds down into its row, under the one that rises.
                fold.to = tuckTo
                launch {
                    fold.fly(s)
                    hidden.remove(tuckKey)
                    heldFrom = null // landed: today's disc and the comeback catch up now
                    flights -= fold
                }
                if (dot != null) {
                    // The tick drops into the row's ring and lands with one small bounce.
                    launch {
                        dot.rect.animateTo(ringOf(tuckTo), s.dropRect)
                        hidden.remove(HandoverKeys.ring(tuckKey))
                        flights -= dot
                    }
                }
                closing?.let { d ->
                    // The Done button closes back into an empty ring as the card drops.
                    launch {
                        coroutineScope {
                            launch { d.rect.animateTo(ringOf(tuckTo), s.rect) }
                            launch { d.label.animateTo(0f, s.fastEffects) }
                            launch { d.fill.animateTo(0f, s.effects) }
                            launch { d.ring.animateTo(if (tuckRow!!.done) 0f else 1f, s.effects) }
                        }
                        flights -= d
                    }
                }
            } else {
                fold?.let { flights -= it }
                ghost?.let { g ->
                    // Nowhere to go: the old card fades where it stood.
                    launch {
                        g.alpha.animateTo(0f, s.fastEffects)
                        flights -= g
                    }
                }
                dot?.let { d ->
                    launch {
                        d.fill.animateTo(0f, s.fastEffects)
                        flights -= d
                    }
                }
            }

            val heroTo = post[HandoverKeys.HERO]
            val buttonTo = post[HandoverKeys.HERO_DONE]
            if (riser != null && heroTo != null) {
                // The next anchor lifts out of the list into the hero…
                riser.to = heroTo
                launch {
                    riser.fly(s)
                    heroAlpha.snapTo(1f)
                    flights -= riser
                }
                // …and its empty ring opens out into the new Done button.
                if (opening != null && buttonTo != null) launch {
                    delay(30)
                    coroutineScope {
                        launch { opening.rect.animateTo(buttonTo, s.rect) }
                        launch { opening.fill.animateTo(1f, s.effects) }
                        launch { opening.ring.animateTo(0f, s.effects) }
                        launch {
                            delay(160)
                            opening.label.animateTo(1f, s.effects)
                        }
                    }
                    hidden.remove(HandoverKeys.HERO_DONE)
                    flights -= opening
                } else {
                    opening?.let { flights -= it }
                    hidden.remove(HandoverKeys.HERO_DONE)
                }
            } else {
                riser?.let { flights -= it }
                opening?.let { flights -= it }
                // Nothing to rise: the new card fades up into place.
                launch {
                    delay(60)
                    heroRise.snapTo(with(density) { 8.dp.toPx() })
                    launch { heroAlpha.animateTo(1f, s.effects) }
                    heroRise.animateTo(0f, s.spatial)
                }
            }
        }

        heldFrom = null
        hidden.clear()
        heroAlpha.snapTo(1f)
        busy = false
        latest?.let { if (it !== shown) offer(it) }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun rememberHandover(clock: java.time.Clock = java.time.Clock.systemDefaultZone()): Handover {
    val scope = rememberCoroutineScope()
    val handover = remember(clock) { Handover(scope, clock) }
    val scheme = MaterialTheme.motionScheme
    val colors = MaterialTheme.colorScheme
    val surfaces = Tend.surfaces
    handover.specs = HandoverSpecs(
        rect = scheme.defaultSpatialSpec(),
        tickRect = Tend.expressive.fastSpatialSpec(),
        dropRect = Tend.expressive.defaultSpatialSpec(),
        tick = scheme.fastSpatialSpec(),
        effects = scheme.defaultEffectsSpec(),
        fastEffects = scheme.fastEffectsSpec(),
        slowEffects = scheme.slowEffectsSpec(),
        spatial = scheme.defaultSpatialSpec(),
    )
    handover.colors = HandoverColors(
        container = colors.primaryContainer,
        rowToDo = surfaces.rowToDo,
        rowDone = surfaces.rowDone,
        edge = surfaces.rowToDoEdge,
        primary = colors.primary,
        onPrimary = colors.onPrimary,
        outline = colors.outline,
    )
    handover.density = LocalDensity.current
    handover.motion = !Tend.reducedMotion
    return handover
}

/** Reports where a part of Today is, for the handover. */
fun Modifier.handoverBounds(handover: Handover, key: String): Modifier =
    onGloballyPositioned { handover.report(key, it.boundsInRoot()) }

/** Hides a real item while a flying copy is on its way to it. */
fun Modifier.handoverHidden(handover: Handover, key: String): Modifier =
    graphicsLayer { alpha = if (handover.isHidden(key)) 0f else 1f }

@Composable
private fun HeroSkin(hero: HeroUi.Anchor, stepBack: Boolean, label: String) {
    HeroCard(
        label = label, title = hero.title, line = hero.line, secondary = hero.secondary,
        onDone = {}, onSecondary = {}, stepBack = stepBack, surface = false,
        doneModifier = Modifier.graphicsLayer { alpha = 0f },
    )
}

@Composable
private fun RowSkin(row: RowUi.Anchor) {
    AnchorRow(row.title, row.detail, row.done, bare = true)
}

/** Draws the flights above Today, in the same coordinates as the list. */
@Composable
fun HandoverOverlay(handover: Handover, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxSize()
            .onGloballyPositioned { handover.reportOrigin(it.positionInRoot()) }
            .clearAndSetSemantics { },
    ) {
        handover.flights.forEach { f ->
            when (f) {
                is CardFlight -> Card(f, handover)
                is DotFlight -> Dot(f, handover)
                is GhostFlight -> Ghost(f)
            }
        }
    }
}

@Composable
private fun Card(f: CardFlight, handover: Handover) {
    val density = LocalDensity.current
    val r = f.rect.value
    val p = f.colour.value
    val shape = RoundedCornerShape(with(density) { (f.radiusFrom + (f.radiusTo - f.radiusFrom) * p).toDp() })
    val edge = handover.colors?.edge ?: Color.Transparent
    val rise = with(density) { 8.dp.toPx() }
    Box(
        Modifier
            .offset { IntOffset(r.left.roundToInt(), r.top.roundToInt()) }
            .size(with(density) { r.width.coerceAtLeast(0f).toDp() }, with(density) { r.height.coerceAtLeast(0f).toDp() })
            .shadow(6.dp * f.lift.value * (1f - p).coerceIn(0f, 1f), shape, clip = false)
            .clip(shape)
            .background(lerp(f.bgFrom, f.bgTo, p.coerceIn(0f, 1f)))
            .border(1.dp, edge.copy(alpha = edge.alpha * (f.edgeFrom + (f.edgeTo - f.edgeFrom) * p).coerceIn(0f, 1f)), shape),
    ) {
        Box(
            Modifier
                .wrapContentSize(Alignment.TopStart, unbounded = true)
                .requiredWidth(with(density) { f.fromWidth.toDp() })
                .graphicsLayer { alpha = f.outAlpha.value },
        ) { f.outgoing() }
        Box(
            Modifier
                .wrapContentSize(Alignment.TopStart, unbounded = true)
                .requiredWidth(with(density) { f.to.width.toDp() })
                .graphicsLayer {
                    alpha = f.inAlpha.value
                    translationY = rise * (1f - f.inAlpha.value)
                },
        ) { f.incoming() }
    }
}

private val TickPath = Path().apply {
    moveTo(5f, 12.5f)
    lineTo(9.5f, 17f)
    lineTo(19f, 7.5f)
}

@Composable
private fun Dot(f: DotFlight, handover: Handover) {
    val density = LocalDensity.current
    val c = handover.colors ?: return
    val r = f.rect.value
    val shape = RoundedCornerShape(24.dp)
    Box(
        Modifier
            .offset { IntOffset(r.left.roundToInt(), r.top.roundToInt()) }
            .size(with(density) { r.width.coerceAtLeast(0f).toDp() }, with(density) { r.height.coerceAtLeast(0f).toDp() })
            .clip(shape)
            .background(c.primary.copy(alpha = f.fill.value.coerceIn(0f, 1f)))
            .border(2.dp, c.outline.copy(alpha = f.ring.value.coerceIn(0f, 1f)), shape),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .wrapContentSize(unbounded = true)
                .graphicsLayer { alpha = f.label.value.coerceIn(0f, 1f) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(TendIcons.Check, null, Modifier.size(18.dp), tint = c.onPrimary)
            Spacer(Modifier.width(8.dp))
            Text("Done", style = MaterialTheme.typography.labelLarge, color = c.onPrimary)
        }
        val measure = remember { PathMeasure() }
        val segment = remember { Path() }
        Canvas(Modifier.size(24.dp)) {
            val t = f.tick.value.coerceIn(0f, 1f)
            if (t <= 0f) return@Canvas
            val unit = size.minDimension / 24f
            val scaled = Path().apply { addPath(TickPath) }
            scaled.transform(androidx.compose.ui.graphics.Matrix().apply { scale(unit, unit) })
            measure.setPath(scaled, false)
            segment.reset()
            measure.getSegment(0f, measure.length * t, segment, true)
            drawPath(segment, c.onPrimary, style = Stroke(2.4f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
private fun Ghost(f: GhostFlight) {
    val density = LocalDensity.current
    Box(
        Modifier
            .offset { IntOffset(f.rect.left.roundToInt(), f.rect.top.roundToInt()) }
            .requiredWidth(with(density) { f.rect.width.toDp() })
            .graphicsLayer { alpha = f.alpha.value },
    ) { f.content() }
}
