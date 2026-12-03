package com.norgrove.tend.week

import androidx.compose.foundation.layout.Box
import com.norgrove.tend.design.rememberTendHaptics
import com.norgrove.tend.design.TendMotion
import com.norgrove.tend.design.Tend
import com.norgrove.tend.design.grain
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Alignment
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.foundation.background
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.norgrove.tend.data.TendRepository
import com.norgrove.tend.design.components.GroupedDivider
import com.norgrove.tend.design.components.GroupedList
import com.norgrove.tend.design.components.GroupedRow
import com.norgrove.tend.design.components.Overline
import com.norgrove.tend.design.components.SectionHeading
import com.norgrove.tend.design.components.SerifTitle
import com.norgrove.tend.design.tokens.TendSpacing
import com.norgrove.tend.rules.Copy
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.style.TextOverflow
import com.norgrove.tend.data.TendSnapshot
import com.norgrove.tend.data.db.CheckIn
import com.norgrove.tend.data.db.Thought
import com.norgrove.tend.data.toEvent
import com.norgrove.tend.data.toSpec
import com.norgrove.tend.data.toWeek
import com.norgrove.tend.design.TendIcons
import com.norgrove.tend.design.components.TendOutlinedButton
import com.norgrove.tend.design.tokens.TendRadius
import com.norgrove.tend.rules.Cues
import com.norgrove.tend.rules.Sennight
import com.norgrove.tend.rules.Upkeep
import java.time.LocalDate
import java.time.Clock
import java.time.LocalDateTime
import javax.inject.Inject

@Immutable
data class ThoughtUi(
    val id: Long,
    val text: String,
    val saved: String,
    /** The words alone, for editing. [text] falls back to the link's title or "Photo". */
    val words: String = text,
    val imagePath: String? = null,
    val colour: Int? = null,
    val isLink: Boolean = false,
)

/** A row in "Your routine": an anchor, the wake time, or an upkeep item. */
@Immutable
data class RoutineUi(val key: String, val title: String, val detail: String, val chip: String, val kind: Kind, val onTap: RoutineTap) {
    enum class Kind { HABIT, UPKEEP, RESTING }
}

sealed interface RoutineTap {
    data object Wake : RoutineTap
    data class Anchor(val id: Long) : RoutineTap
    data class Upkeep(val id: Long) : RoutineTap
}

/** The Sennight card: when it is, what's waiting, and whether it's done. */
@Immutable
data class SennightCardUi(val day: String, val title: String, val line: String, val button: String?)

@Immutable
data class WeekUi(
    val range: String = "",
    val card: SennightCardUi? = null,
    val routine: List<RoutineUi> = emptyList(),
    val thoughts: List<ThoughtUi> = emptyList(),
    /** Steps and loose ends given a day this week, from today on. */
    val planned: List<Pair<String, String>> = emptyList(),
    /** The newest few thoughts in the gallery, for the row when nothing's waiting. */
    val gallery: List<Thought> = emptyList(),
)

object WeekBuilder {
    fun build(snap: TendSnapshot, thoughts: List<Thought>, checkIn: CheckIn?, now: LocalDateTime, zone: java.time.ZoneId): WeekUi {
        val today = now.toLocalDate()
        val pattern = snap.pattern()
        val events = snap.activities.map { it.toEvent(zone) }
        val waiting = thoughts.size
        val card = if (checkIn != null) {
            SennightCardUi("Sunday", "Week sorted", checkIn.summary, button = null)
        } else {
            SennightCardUi(
                day = if (today.dayOfWeek == java.time.DayOfWeek.SUNDAY) "Today" else "Sunday",
                title = "Sennight",
                line = if (waiting > 0) "${Copy.countOf(waiting, "thought")} to sort" else "About fifteen minutes",
                button = if (today.dayOfWeek == java.time.DayOfWeek.SUNDAY) "Start" else "Start early",
            )
        }
        val routine = buildList {
            add(RoutineUi("wake", "Wake up", Copy.wakeRoutine(pattern, snap.ramp), "Daily", RoutineUi.Kind.HABIT, RoutineTap.Wake))
            val specs = snap.anchorSpecs()
            val (resting, active) = specs.partition { it.pausedUntil != null && today.isBefore(it.pausedUntil) }
            active.sortedBy { it.sortOrder }.forEach { a ->
                val daily = a.days.size == 7
                val detail = if (daily) Cues.label(a.cue) else "${Cues.label(a.cue)} · ${Copy.daysShort(a.days)}"
                add(RoutineUi("a${a.id}", a.name, detail, if (daily) "Daily" else "${a.days.size} a week", RoutineUi.Kind.HABIT, RoutineTap.Anchor(a.id)))
            }
            snap.upkeep.map { it.toSpec() }.forEach { u ->
                add(RoutineUi("u${u.id}", u.name, Upkeep.routineLine(u, events, today), "Upkeep", RoutineUi.Kind.UPKEEP, RoutineTap.Upkeep(u.id)))
            }
            resting.forEach { a ->
                add(RoutineUi("a${a.id}", a.name, Copy.backLine(a.pausedUntil!!), "Resting", RoutineUi.Kind.RESTING, RoutineTap.Anchor(a.id)))
            }
        }
        val ui = thoughts.map {
            ThoughtUi(
                id = it.id,
                text = it.text.ifBlank { it.linkTitle ?: it.url?.let(com.norgrove.tend.rules.Thoughts::siteOf) ?: "Photo" },
                saved = Copy.savedWhen(LocalDateTime.ofInstant(it.created, zone), now),
                words = it.text,
                imagePath = it.imagePath,
                colour = it.colour,
                isLink = it.url != null,
            )
        }
        val sunday = Sennight.dayOf(today)
        val planned = buildList {
            snap.steps.filter { it.doneOn == null && it.plannedOn != null && !it.plannedOn!!.isBefore(today) && !it.plannedOn!!.isAfter(sunday) }
                .forEach { st -> add(st.plannedOn!! to (st.text to (snap.projects.firstOrNull { it.id == st.projectId }?.name ?: ""))) }
            snap.looseEnds.filter { !it.date.isBefore(today) && !it.date.isAfter(sunday) }
                .filterNot { e -> com.norgrove.tend.rules.LooseEnds.isDone(e.toSpec(), events) }
                .forEach { e -> add(e.date to (e.text to "")) }
        }.sortedBy { it.first }.map { (d, p) ->
            val day = if (d == today) "Today" else Copy.weekday(d.dayOfWeek)
            p.first to listOf(day, p.second).filter { it.isNotEmpty() }.joinToString(" · ")
        }
        return WeekUi(Sennight.weekRange(today), card, routine, ui, planned)
    }
}

@HiltViewModel
class WeekViewModel @Inject constructor(repo: TendRepository, clock: Clock) : ViewModel() {
    val ui: StateFlow<WeekUi> = combine(
        repo.snapshot(),
        repo.waitingThoughts(),
        repo.checkIn(Sennight.weekStart(LocalDate.now(clock))),
        repo.galleryThoughts(),
    ) { snap, thoughts, checkIn, gallery -> WeekBuilder.build(snap, thoughts, checkIn, LocalDateTime.now(clock), clock.zone).copy(gallery = gallery.take(3)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WeekUi())
}

/** What the Week tab can open. */
data class WeekActions(
    val onEdit: (ThoughtUi) -> Unit = {},
    val onClear: (ThoughtUi) -> Unit = {},
    val onStartSennight: () -> Unit = {},
    val onAdd: () -> Unit = {},
    val onRoutine: (RoutineTap) -> Unit = {},
    /** Opens the Thoughts gallery, at one thought or at the grid (0). */
    val onThoughts: (Long) -> Unit = {},
)

@Composable
fun WeekRoute(padding: PaddingValues, actions: WeekActions, vm: WeekViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    WeekContent(ui, padding, actions)
}

/**
 * This week: the dates, the Sennight card, your routine, and the thoughts waiting for Sunday.
 * Empty sections are hidden.
 */
@Composable
fun WeekContent(ui: WeekUi, padding: PaddingValues, actions: WeekActions = WeekActions()) {
    Box(Modifier.fillMaxSize().padding(padding)) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = TendSpacing.screenMargin, end = TendSpacing.screenMargin, top = TendSpacing.screenTop, bottom = TendSpacing.fabClearance),
        ) {
            Overline(ui.range.ifEmpty { " " })
            Spacer(Modifier.height(4.dp))
            SerifTitle("This week")
            ui.card?.let {
                Spacer(Modifier.height(TendSpacing.screenTop))
                SennightCard(it, actions.onStartSennight)
            }
            if (ui.planned.isNotEmpty()) {
                SectionHeading("Planned this week", inset = true)
                GroupedList {
                    ui.planned.forEachIndexed { i, (title, detail) ->
                        if (i > 0) GroupedDivider()
                        GroupedRow(title, detail = detail)
                    }
                }
            }
            if (ui.routine.isNotEmpty()) {
                SectionHeadingWithAction("Your routine", "Add", "Add to your routine", onAction = actions.onAdd)
                GroupedList {
                    ui.routine.forEachIndexed { i, r ->
                        key(r.key) {
                            if (i > 0) GroupedDivider()
                            RoutineRow(r) { actions.onRoutine(r.onTap) }
                        }
                    }
                }
            }
            if (ui.thoughts.isNotEmpty()) {
                SectionHeadingWithAction(Copy.WAITING_FOR_SENNIGHT, "All thoughts", "Open all thoughts", icon = null) { actions.onThoughts(0L) }
                GroupedList {
                    ui.thoughts.forEachIndexed { i, t ->
                        key(t.id) { ThoughtRow(t, divider = i > 0, onEdit = actions.onEdit, onClear = actions.onClear) }
                    }
                }
            } else if (ui.gallery.isNotEmpty()) {
                SectionHeadingWithAction("Thoughts", "All", "Open all thoughts", icon = null) { actions.onThoughts(0L) }
                com.norgrove.tend.thoughts.ThoughtsRow(ui.gallery, onOpen = actions.onThoughts)
            }
        }
    }
}

/** Sennight is the one warm thing on Week: the tertiary container, as in the render. */
@Composable
private fun SennightCard(card: SennightCardUi, onStart: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    // With large text the button moves under the words, so "Sennight" never breaks.
    val stacked = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.5f
    val words: @Composable (Modifier) -> Unit = { m ->
        Column(m) {
            Text(card.day, style = MaterialTheme.typography.labelMedium, color = colors.onTertiaryContainer)
            Spacer(Modifier.height(4.dp))
            Text(card.title, style = MaterialTheme.typography.headlineSmall, color = colors.onTertiaryContainer)
            Text(card.line, style = MaterialTheme.typography.bodyMedium, color = colors.onTertiaryContainer, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
    val button: @Composable () -> Unit = {
        card.button?.let { TendOutlinedButton(it, onStart, contentColor = colors.onTertiaryContainer, outline = colors.onTertiaryContainer.copy(alpha = 0.55f)) }
    }
    val box = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(TendRadius.cornerExtraLarge))
        .background(colors.tertiaryContainer)
        .then(if (card.button != null) Modifier.clickable(role = Role.Button, onClick = onStart) else Modifier)
        .padding(16.dp)
    if (stacked) {
        Column(box, verticalArrangement = Arrangement.spacedBy(TendSpacing.card)) {
            words(Modifier)
            button()
        }
    } else {
        Row(box, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            words(Modifier.weight(1f))
            button()
        }
    }
}

@Composable
private fun SectionHeadingWithAction(text: String, action: String, actionLabel: String, icon: androidx.compose.ui.graphics.vector.ImageVector? = TendIcons.Plus, onAction: () -> Unit) {
    Spacer(Modifier.height(TendSpacing.section))
    Row(
        Modifier.fillMaxWidth().padding(start = TendSpacing.inset).heightIn(min = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f).semantics { heading() })
        // The 48dp target hangs over the spacing so the heading keeps its 20dp line.
        TextButton(
            onClick = onAction,
            modifier = Modifier.offset(x = 12.dp).height(20.dp).wrapContentHeight(unbounded = true).semantics { contentDescription = actionLabel },
            contentPadding = PaddingValues(horizontal = 12.dp),
        ) {
            icon?.let {
                Icon(it, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(action, style = MaterialTheme.typography.labelLarge)
        }
    }
    Spacer(Modifier.height(TendSpacing.group))
}

/** A routine row as in the render: 56dp, the name and its rhythm, and a small chip. */
@Composable
private fun RoutineRow(r: RoutineUi, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(r.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(r.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        RoutineChip(r)
    }
}

@Composable
private fun RoutineChip(r: RoutineUi) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(TendRadius.cornerSmall)
    val (bg, fg) = when (r.kind) {
        RoutineUi.Kind.HABIT -> colors.primaryContainer to colors.onPrimaryContainer
        RoutineUi.Kind.UPKEEP -> colors.surfaceContainerHigh to colors.onSurfaceVariant
        RoutineUi.Kind.RESTING -> Color.Transparent to colors.onSurfaceVariant
    }
    Text(
        r.chip,
        style = MaterialTheme.typography.labelMedium,
        color = fg,
        modifier = Modifier
            .clip(shape)
            .background(bg)
            .then(if (r.kind == RoutineUi.Kind.RESTING) Modifier.border(1.dp, colors.outlineVariant, shape) else Modifier)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/**
 * A waiting thought. Tap to edit it; swipe it towards the left to clear it. A quiet "Clear"
 * shows behind as it slides, one light tick marks the point of no return, and the row closes
 * up before the thought is cleared, with Undo.
 */
@Composable
private fun ThoughtRow(t: ThoughtUi, divider: Boolean, onEdit: (ThoughtUi) -> Unit, onClear: (ThoughtUi) -> Unit) {
    val haptics = rememberTendHaptics()
    val visible = remember { MutableTransitionState(true) }
    val swipe = rememberSwipeToDismissBoxState()
    LaunchedEffect(swipe.targetValue) {
        if (swipe.targetValue == SwipeToDismissBoxValue.EndToStart) haptics.lightTick()
    }
    // Once the row has closed up, the thought is cleared.
    LaunchedEffect(visible.isIdle, visible.currentState) {
        if (visible.isIdle && !visible.currentState) onClear(t)
    }
    AnimatedVisibility(
        visibleState = visible,
        exit = shrinkVertically(TendMotion.spatial()) + fadeOut(TendMotion.fastEffects()),
    ) {
        Column {
            if (divider) GroupedDivider()
            SwipeToDismissBox(
                state = swipe,
                enableDismissFromStartToEnd = false,
                onDismiss = { visible.targetState = false },
                backgroundContent = { ClearBehind(swipe.progress, swipe.dismissDirection == SwipeToDismissBoxValue.EndToStart) },
                modifier = Modifier.semantics {
                    customActions = listOf(CustomAccessibilityAction(Copy.CLEAR) { visible.targetState = false; true })
                },
            ) {
                // The row keeps its own surface, so it slides over the "Clear" behind it.
                Box(Modifier.background(Tend.surfaces.rowToDo).grain()) {
                    GroupedRow(t.text, detail = t.saved, onClick = { onEdit(t) }, trailing = when {
                        t.imagePath != null -> { { Thumb(t.imagePath, t.colour) } }
                        t.isLink -> { { androidx.compose.material3.Icon(com.norgrove.tend.design.TendIcons.Link, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) } }
                        else -> null
                    })
                }
            }
        }
    }
}

@Composable
private fun ClearBehind(progress: Float, active: Boolean) {
    val colors = MaterialTheme.colorScheme
    val p = if (active) progress.coerceIn(0f, 1f) else 0f
    // "Clear" exists only while the row is moving left, so nothing shows at rest or the other way.
    Box(
        Modifier
            .fillMaxSize()
            .background(if (active && progress > 0f) colors.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent)
            .padding(end = 24.dp),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Text(
            Copy.CLEAR,
            style = MaterialTheme.typography.labelLarge,
            color = colors.onSecondaryContainer,
            modifier = Modifier.graphicsLayer {
                alpha = (p * 2.5f).coerceIn(0f, 1f)
                val s = 0.9f + 0.1f * (p * 2f).coerceIn(0f, 1f)
                scaleX = s
                scaleY = s
            },
        )
    }
}

/** A small square of a waiting thought's photo. */
@Composable
private fun Thumb(name: String, colour: Int?) {
    val photo = com.norgrove.tend.thoughts.rememberThoughtPhoto(name, maxPx = 160)
    Box(
        Modifier
            .size(40.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(com.norgrove.tend.design.tokens.TendRadius.cornerSmall))
            .background(colour?.let { androidx.compose.ui.graphics.Color(it) } ?: MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        photo?.let { androidx.compose.foundation.Image(it, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop) }
    }
}
