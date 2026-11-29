package com.norgrove.tend.today

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.norgrove.tend.design.Tend
import com.norgrove.tend.design.TendIcons
import com.norgrove.tend.design.TendMotion
import com.norgrove.tend.design.components.AllDoneCard
import com.norgrove.tend.design.components.AnchorRow
import com.norgrove.tend.design.components.ComebackCard
import com.norgrove.tend.design.components.HeroCard
import com.norgrove.tend.design.components.Overline
import com.norgrove.tend.design.components.SerifTitle
import com.norgrove.tend.design.components.TendIconButton
import com.norgrove.tend.design.components.WeekStrip
import com.norgrove.tend.design.rememberTendHaptics
import com.norgrove.tend.design.tokens.TendSpacing
import com.norgrove.tend.rules.Copy
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What Today can ask for. Kept as one object so the screen stays previewable. */
interface TodayActions {
    fun toggle(anchorId: Long)
    fun heroDone(anchorId: Long)
    fun heroSecondary(hero: HeroUi.Anchor)
    fun longPress(anchorId: Long)
    fun bringBack(anchorId: Long)
    fun toggleWatch(ref: String, done: Boolean)
    fun openSettings()

    object None : TodayActions {
        override fun toggle(anchorId: Long) = Unit
        override fun heroDone(anchorId: Long) = Unit
        override fun heroSecondary(hero: HeroUi.Anchor) = Unit
        override fun longPress(anchorId: Long) = Unit
        override fun bringBack(anchorId: Long) = Unit
        override fun toggleWatch(ref: String, done: Boolean) = Unit
        override fun openSettings() = Unit
    }
}

/** The list staggers in once per session, for the first five items only. */
private var staggeredThisSession = false

@Composable
fun TodayRoute(
    onOpenSettings: () -> Unit,
    onChangeCue: (Long) -> Unit,
    contentPadding: PaddingValues,
    vm: TodayViewModel = hiltViewModel(),
) {
    val ui by vm.state.collectAsStateWithLifecycle()
    val haptics = rememberTendHaptics()
    var bloom by remember { mutableStateOf(false) }
    var pop by remember { mutableLongStateOf(0L) }
    var sheetFor by rememberSaveable { mutableStateOf<Long?>(null) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refresh() }

    LaunchedEffect(vm) {
        vm.effectFlow.collect { effect ->
            when (effect) {
                TodayEffect.LAST_OF_DAY -> {
                    pop = System.nanoTime()
                    delay(120)
                    haptics.softTick()
                }
                TodayEffect.COMEBACK -> {
                    bloom = true
                    delay(160)
                    haptics.softTick()
                    delay(90)
                    haptics.softTick()
                }
            }
        }
    }

    val actions = remember(vm, haptics) {
        object : TodayActions {
            override fun toggle(anchorId: Long) {
                val wasDone = (vm.state.value?.rows?.firstOrNull { it is RowUi.Anchor && it.anchorId == anchorId } as? RowUi.Anchor)?.done == true
                if (wasDone) haptics.toggleOff() else haptics.confirm()
                vm.toggle(anchorId)
            }

            override fun heroDone(anchorId: Long) {
                haptics.confirm()
                vm.heroDone(anchorId)
            }

            override fun heroSecondary(hero: HeroUi.Anchor) {
                if (hero.secondaryIsSmallest) {
                    haptics.lightTick()
                    vm.toggleSmallest(hero.anchorId)
                } else {
                    haptics.longPress()
                    sheetFor = hero.anchorId
                }
            }

            override fun longPress(anchorId: Long) {
                haptics.longPress()
                sheetFor = anchorId
            }

            override fun bringBack(anchorId: Long) {
                haptics.toggleOff()
                vm.bringBack(anchorId)
            }

            override fun toggleWatch(ref: String, done: Boolean) {
                if (done) haptics.toggleOff() else haptics.confirm()
                vm.toggleWatch(ref, !done)
            }

            override fun openSettings() = onOpenSettings()
        }
    }

    ui?.let { TodayContent(it, actions, contentPadding, bloom = bloom, popKey = pop) }

    sheetFor?.let { id ->
        val sheet = remember(id, ui) { vm.sheetFor(id) }
        if (sheet != null) {
            AnchorSheet(
                sheet = sheet,
                haptics = haptics,
                onDismiss = { sheetFor = null },
                onSmallest = { vm.doSmallest(id) },
                onSwap = { vm.swap(id, it) },
                onChangeCue = { onChangeCue(id) },
                onRest = { vm.restDay(id) },
            )
        } else {
            sheetFor = null
        }
    }
}

@Composable
fun TodayContent(
    ui: TodayUi,
    actions: TodayActions,
    contentPadding: PaddingValues = PaddingValues(),
    bloom: Boolean = false,
    popKey: Long = 0L,
) {
    val stagger = remember { !staggeredThisSession }
    LaunchedEffect(Unit) { staggeredThisSession = true }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = TendSpacing.screenMargin,
            end = TendSpacing.screenMargin,
            top = contentPadding.calculateTopPadding() + TendSpacing.screenTop,
            bottom = contentPadding.calculateBottomPadding() + TendSpacing.fabClearance,
        ),
    ) {
        item(key = "header") { Header(ui, actions, Modifier.staggerIn(0, stagger)) }
        item(key = "week") {
            WeekStrip(
                ui.week,
                ui.weekDescription,
                Modifier.padding(top = TendSpacing.card).staggerIn(1, stagger),
                popToday = popKey != 0L && ui.dayFilled,
            )
        }
        item(key = "comeback") {
            AnimatedVisibility(
                visible = ui.comeback,
                enter = expandVertically(TendMotion.celebrate(), expandFrom = Alignment.Top) + fadeIn(TendMotion.effects()),
                exit = fadeOut(TendMotion.fastEffects()) + shrinkVertically(TendMotion.spatial()),
            ) {
                ComebackCard(Copy.COMEBACK_TITLE, Copy.COMEBACK_LINE, Modifier.padding(top = TendSpacing.card + 8.dp), bloom = bloom)
            }
        }
        item(key = "hero") { Hero(ui, actions, Modifier.padding(top = TendSpacing.card).staggerIn(2, stagger)) }
        rows(ui.rows, actions, stagger)
    }
}

private fun LazyListScope.rows(rows: List<RowUi>, actions: TodayActions, stagger: Boolean) {
    // 16 under the hero, then rows sit 8 apart.
    items(rows, key = { it.key }) { row ->
        val position = rows.indexOf(row)
        val m = Modifier
            .animateItem(
                fadeInSpec = TendMotion.effects(),
                placementSpec = TendMotion.spatial(),
                fadeOutSpec = TendMotion.fastEffects(),
            )
            .padding(top = if (position == 0) TendSpacing.card else TendSpacing.group)
            .staggerIn(3 + position, stagger)
        when (row) {
            is RowUi.Wake -> AnchorRow("Woke up", row.detail, done = true, modifier = m, spokenName = "Woke up, ${row.detail}")
            is RowUi.Watch -> AnchorRow(
                row.title, row.detail, row.done, modifier = m,
                onToggle = { actions.toggleWatch(row.ref, row.done) },
            )
            is RowUi.Anchor -> AnchorRow(
                title = row.title,
                detail = row.detail,
                done = row.done,
                modifier = m,
                onToggle = if (row.resting != null) ({ actions.bringBack(row.anchorId) }) else ({ actions.toggle(row.anchorId) }),
                onLongPress = { actions.longPress(row.anchorId) },
                spokenName = row.spokenName,
                restingIcon = when (row.resting) {
                    Resting.REST_DAY -> TendIcons.Moon
                    Resting.MOVED -> TendIcons.Swap
                    null -> null
                },
            )
        }
    }
}

@Composable
private fun Header(ui: TodayUi, actions: TodayActions, modifier: Modifier = Modifier) {
    // The gear's 48dp target reaches 12dp into the margin, so the greeting keeps the full width less 36.
    Box(modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(end = 36.dp)) {
            Overline(ui.dateLine)
            Spacer(Modifier.height(4.dp))
            Greeting(ui)
        }
        TendIconButton(
            TendIcons.Settings,
            "Settings",
            actions::openSettings,
            Modifier.align(Alignment.TopEnd).offset(x = 12.dp, y = (-12).dp),
        )
    }
}

/** "Good morning, Jake", or "Morning, Jake" if the full greeting would wrap at this font size. */
@Composable
private fun Greeting(ui: TodayUi) {
    val style = MaterialTheme.typography.headlineLarge
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val maxPx = with(LocalDensity.current) { maxWidth.roundToPx() }
        val name = if (ui.name.isBlank()) "" else ", ${ui.name}"
        val full = ui.greeting.full + name
        val fits = remember(full, maxPx, style) {
            measurer.measure(full, style, constraints = Constraints(maxWidth = maxPx)).lineCount <= 1
        }
        SerifTitle(if (fits) full else ui.greeting.short + name)
    }
}

@Composable
private fun Hero(ui: TodayUi, actions: TodayActions, modifier: Modifier = Modifier) {
    val hero = ui.hero ?: return
    val rise = with(LocalDensity.current) { 12.dp.roundToPx() }
    val reduced = Tend.reducedMotion
    val spatial = TendMotion.spatial<IntOffset>()
    val effects = TendMotion.effects<Float>()
    val fast = TendMotion.fastEffects<Float>()
    val size = TendMotion.spatial<IntSize>()
    AnimatedContent(
        targetState = hero,
        contentKey = { it.key },
        modifier = modifier.padding(top = 8.dp),
        transitionSpec = {
            // The current anchor lifts away, 12dp up and fading; the next rises into its place.
            if (reduced) {
                fadeIn(effects) togetherWith fadeOut(fast)
            } else {
                (fadeIn(effects) + slideInVertically(spatial) { rise }) togetherWith
                    (fadeOut(fast) + slideOutVertically(spatial) { -rise })
            } using SizeTransform(clip = false) { _, _ -> size }
        },
        label = "hero",
    ) { h ->
        when (h) {
            is HeroUi.Anchor -> HeroCard(
                label = h.label,
                title = h.title,
                line = h.line,
                secondary = h.secondary,
                onDone = { actions.heroDone(h.anchorId) },
                onSecondary = { actions.heroSecondary(h) },
            )
            HeroUi.AllDone -> AllDoneCard(Copy.ALL_DONE, Copy.ALL_DONE_LINE)
        }
    }
}

/** Fade in with an 8dp rise, 30ms apart, once per session. */
@Composable
private fun Modifier.staggerIn(index: Int, enabled: Boolean): Modifier {
    if (!enabled || index >= 5 || Tend.reducedMotion) return this
    val progress = remember { Animatable(0f) }
    val spec = TendMotion.spatial<Float>()
    val rise = with(LocalDensity.current) { 8.dp.toPx() }
    LaunchedEffect(Unit) {
        delay(30L * index)
        launch { progress.animateTo(1f, spec) }
    }
    return graphicsLayer {
        alpha = progress.value.coerceIn(0f, 1f)
        translationY = (1f - progress.value) * rise
    }
}

