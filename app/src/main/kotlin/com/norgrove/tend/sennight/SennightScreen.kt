package com.norgrove.tend.sennight

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.norgrove.tend.data.db.Thought
import com.norgrove.tend.design.Tend
import com.norgrove.tend.design.TendIcons
import com.norgrove.tend.design.TendMotion
import com.norgrove.tend.design.components.DayPicker
import com.norgrove.tend.design.components.FlowFrame
import com.norgrove.tend.design.components.Flower
import com.norgrove.tend.design.components.GroupedDivider
import com.norgrove.tend.design.components.GroupedList
import com.norgrove.tend.design.components.SerifTitle
import com.norgrove.tend.design.components.TendButton
import com.norgrove.tend.design.components.TendChip
import com.norgrove.tend.design.components.TendIconButton
import com.norgrove.tend.design.components.TendOutlinedButton
import com.norgrove.tend.design.components.TickRing
import com.norgrove.tend.design.grain
import com.norgrove.tend.design.rememberTendHaptics
import com.norgrove.tend.design.tokens.TendRadius
import com.norgrove.tend.design.tokens.TendSpacing
import com.norgrove.tend.rules.Copy
import com.norgrove.tend.rules.Upkeep
import java.time.DayOfWeek
import java.time.LocalDate

@Composable
fun SennightRoute(onClose: () -> Unit, onSeason: (Long, String?) -> Unit = { _, _ -> }, vm: SennightViewModel = hiltViewModel()) {
    val plan = vm.plan ?: return
    val haptics = rememberTendHaptics()
    val context = LocalContext.current
    SennightContent(
        plan = plan,
        state = vm.state,
        note = vm.note,
        sortedLine = vm.sortedLine,
        actions = SennightActions(
            onNext = {
                if (vm.step == Step.NEXT_WEEK) haptics.confirm()
                vm.next(onClose)
            },
            onBack = vm::back,
            onClose = onClose,
            onFeel = { haptics.toggleOn(); vm.pickFeel(it) },
            onPacked = { i -> if (i in vm.state.packed) haptics.toggleOff() else haptics.toggleOn(); vm.togglePacked(i) },
            onBook = vm::startBooking,
            onBookDay = { id, d -> haptics.toggleOn(); vm.book(id, d) },
            onUnbook = vm::unbook,
            onUpkeepDone = { id -> if (id in vm.state.upkeepDone) haptics.toggleOff() else haptics.confirm(); vm.toggleUpkeep(id) },
            onSort = vm::startSorting,
            onChoose = vm::choose,
            onDay = { t, d -> haptics.toggleOn(); vm.giveADay(t, d) },
            onUpkeep = { t, days -> haptics.toggleOn(); vm.makeUpkeep(t, days) },
            onKeep = { haptics.lightTick(); vm.keep(it) },
            onKeepThought = { haptics.confirm(); vm.keepForGood(it) },
            onKeepAgain = { haptics.toggleOn(); vm.keepComingBack() },
            onLetGoAgain = { haptics.lightTick(); vm.letComingBackGo() },
            onClear = { haptics.lightTick(); vm.clear(it) },
            onToggleDay = { id, d -> if (d in vm.state.days[id].orEmpty()) haptics.toggleOff() else haptics.toggleOn(); vm.toggleDay(id, d) },
            onEarlier = { haptics.segmentTick(); vm.wakeEarlier() },
            onLater = { haptics.segmentTick(); vm.wakeLater() },
            onMakeProject = { haptics.toggleOn(); vm.makeProject(it) },
            onMakeSeason = { haptics.toggleOn(); vm.makeSeason(it); onSeason(0L, it.text) },
            onChooseStep = vm::chooseStep,
            onPlanStep = { st, d -> haptics.toggleOn(); vm.planStep(st, d) },
            onStepDone = { haptics.confirm(); vm.stepAlreadyDone(it) },
            onPickBackUp = { haptics.toggleOn(); vm.pickBackUp(it) },
            onStillOn = { haptics.toggleOn(); vm.stillOn(it) },
            onSeason = onSeason,
            onUseSuggestion = { t, sug -> haptics.toggleOn(); vm.useSuggestion(t, sug) { name -> onSeason(0L, name) } },
            onReflect = vm::askForReflection,
            onKeepReflection = { haptics.confirm(); vm.keepReflection() },
            claudeOn = vm.claudeOn,
            onShare = {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, vm.shareText())
                context.startActivity(Intent.createChooser(send, null))
            },
        ),
    )
}

@Immutable
data class SennightActions(
    val onNext: () -> Unit = {},
    val onBack: () -> Unit = {},
    val onClose: () -> Unit = {},
    val onFeel: (String) -> Unit = {},
    val onPacked: (Int) -> Unit = {},
    val onBook: (Long) -> Unit = {},
    val onBookDay: (Long, LocalDate) -> Unit = { _, _ -> },
    val onUnbook: (Long) -> Unit = {},
    val onUpkeepDone: (Long) -> Unit = {},
    val onSort: () -> Unit = {},
    val onChoose: (Long, String?) -> Unit = { _, _ -> },
    val onDay: (Thought, LocalDate) -> Unit = { _, _ -> },
    val onUpkeep: (Thought, Int) -> Unit = { _, _ -> },
    val onKeep: (Thought) -> Unit = {},
    val onKeepThought: (Thought) -> Unit = {},
    val onKeepAgain: () -> Unit = {},
    val onLetGoAgain: () -> Unit = {},
    val onClear: (Thought) -> Unit = {},
    val onToggleDay: (Long, DayOfWeek) -> Unit = { _, _ -> },
    val onEarlier: () -> Unit = {},
    val onLater: () -> Unit = {},
    val onShare: () -> Unit = {},
    val onMakeProject: (Thought) -> Unit = {},
    val onMakeSeason: (Thought) -> Unit = {},
    val onChooseStep: (Long) -> Unit = {},
    val onPlanStep: (com.norgrove.tend.data.db.Step, LocalDate) -> Unit = { _, _ -> },
    val onStepDone: (com.norgrove.tend.data.db.Step) -> Unit = {},
    val onPickBackUp: (Long) -> Unit = {},
    val onStillOn: (Long) -> Unit = {},
    val onSeason: (Long, String?) -> Unit = { _, _ -> },
    val onUseSuggestion: (Thought, com.norgrove.tend.ai.SortSuggestion) -> Unit = { _, _ -> },
    val onReflect: () -> Unit = {},
    val onKeepReflection: () -> Unit = {},
    val claudeOn: Boolean = false,
)

/**
 * Sennight: a calm full-screen flow. Back, the progress bar and close at the top; one button at
 * the bottom. Every step can be skipped with Next.
 */
@Composable
fun SennightContent(plan: SennightPlan, state: SennightState, note: TextFieldState, sortedLine: String, actions: SennightActions) {
    val step = plan.steps.getOrElse(state.step) { Step.INTRO }
    // The bar counts the steps between the opening and the end; the opening shows none filled.
    val middle = plan.steps.size - 2
    val label = when {
        state.sorting -> "Done sorting"
        step == Step.INTRO -> "Start"
        step == Step.NEXT_WEEK -> "Finish"
        step == Step.SORTED -> "Done"
        else -> "Next"
    }
    FlowFrame(
        step = (state.step - 1).coerceAtMost(middle - 1),
        steps = middle,
        buttonLabel = label,
        onButton = actions.onNext,
        onBack = if (step != Step.INTRO && step != Step.SORTED) actions.onBack else null,
        onClose = actions.onClose,
        progressLabel = if (step == Step.INTRO) "Not started" else "Sennight",
    ) {
        val forward = TendMotion.spatial<IntOffset>()
        val effects = TendMotion.effects<Float>()
        val fast = TendMotion.fastEffects<Float>()
        AnimatedContent(
            targetState = if (state.sorting) "sort" else step.name,
            transitionSpec = { (fadeIn(effects) + slideInHorizontally(forward) { it / 16 }) togetherWith fadeOut(fast) },
            label = "step",
        ) { s ->
            Column(verticalArrangement = Arrangement.spacedBy(TendSpacing.card)) {
                when (s) {
                    "sort" -> Sorting(plan, state, actions)
                    Step.INTRO.name -> Intro(plan)
                    Step.FEEL.name -> Feel(state.feel, actions.onFeel)
                    Step.HELPED.name -> Helped(note)
                    Step.PACK.name -> Pack(plan.packing!!, state.packed, actions.onPacked)
                    Step.UPKEEP.name -> UpkeepStep(plan, state, actions)
                    Step.PROJECTS.name -> ProjectsStep(plan, state, actions)
                    Step.COMES_BACK.name -> ComesBack(plan.comingBack!!, state.cameBack, actions)
                    Step.AHEAD.name -> AheadStep(plan, state, actions)
                    Step.NEXT_WEEK.name -> NextWeek(plan, state, actions)
                    Step.SORTED.name -> {
                        Sorted(sortedLine, actions.onShare)
                        if (actions.claudeOn) ReflectionCard(state, actions)
                    }
                }
            }
        }
    }
}

@Composable
private fun StepTitle(text: String) {
    Text(text, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.semantics { heading() })
}

@Composable
private fun Intro(plan: SennightPlan) {
    val colors = MaterialTheme.colorScheme
    Column {
        Spacer(Modifier.height(40.dp))
        Flower(size = 80.dp, bloom = true)
        Spacer(Modifier.height(32.dp))
        Text(plan.dateLine, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        SerifTitle("Your Sennight", style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(8.dp))
        Text("About fifteen minutes. Every step can be skipped.", style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
        if (plan.summary.isNotEmpty()) {
            Spacer(Modifier.height(TendSpacing.card + TendSpacing.group))
            Column(verticalArrangement = Arrangement.spacedBy(TendSpacing.group)) {
                plan.summary.forEach { Text(it, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface) }
            }
        }
    }
}

private val feels = listOf("Rough", "Okay", "Good")

@Composable
private fun Feel(selected: String?, onPick: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    StepTitle("How did the week feel?")
    Row(Modifier.fillMaxWidth().semantics { contentDescription = "How the week felt" }, horizontalArrangement = Arrangement.spacedBy(TendSpacing.group)) {
        feels.forEach { f ->
            val on = f == selected
            val shape = RoundedCornerShape(TendRadius.cornerLarge)
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 72.dp)
                    .clip(shape)
                    .background(if (on) colors.primaryContainer else Tend.surfaces.rowToDo)
                    .then(if (on) Modifier else Modifier.border(1.dp, colors.outlineVariant, shape))
                    .toggleable(on, role = Role.RadioButton) { onPick(f) },
                contentAlignment = Alignment.Center,
            ) {
                Text(f, style = MaterialTheme.typography.titleMedium, color = if (on) colors.onPrimaryContainer else colors.onSurface)
            }
        }
    }
}

@Composable
private fun Helped(note: TextFieldState) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(TendRadius.cornerMedium)
    StepTitle("What helped, and what got in the way?")
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 120.dp)
            .clip(shape)
            .background(Tend.surfaces.field)
            .border(1.dp, colors.outline, shape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        if (note.text.isEmpty()) {
            Text("Lunchtime gym worked. Late nights on Wednesday didn't.", style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
        }
        BasicTextField(
            state = note,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
            cursorBrush = SolidColor(colors.primary),
            lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 4),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "What helped, and what got in the way?" },
        )
    }
}

@Composable
private fun Pack(packing: com.norgrove.tend.rules.Sennight.Packing, packed: Set<Int>, onToggle: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    StepTitle(packing.title)
    Column {
        packing.items.forEachIndexed { i, item ->
            val on = i in packed
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(TendRadius.cornerLarge))
                    .toggleable(on, role = Role.Checkbox) { onToggle(i) }
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                val box = RoundedCornerShape(6.dp)
                Box(
                    Modifier
                        .size(24.dp)
                        .clip(box)
                        .background(if (on) colors.primary else Color.Transparent)
                        .then(if (on) Modifier else Modifier.border(2.dp, colors.outline, box)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (on) Icon(TendIcons.Check, null, Modifier.size(18.dp), tint = colors.onPrimary)
                }
                Text(item, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
            }
        }
    }
}

@Composable
private fun UpkeepStep(plan: SennightPlan, state: SennightState, actions: SennightActions) {
    val colors = MaterialTheme.colorScheme
    StepTitle("Upkeep and loose ends")
    val waiting = plan.thoughts.count { it.id !in state.sorted }
    GroupedList {
        plan.upkeep.forEachIndexed { i, u ->
            if (i > 0) GroupedDivider()
            Column {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(u.name, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                        val booked = state.booked[u.id]
                        Text(
                            if (booked != null) "On ${Copy.weekday(booked.dayOfWeek)}" else u.detail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    if (u.needsBooking) {
                        val booked = u.id in state.booked
                        TendButton(
                            if (booked) "Booked" else "Book",
                            { if (booked) actions.onUnbook(u.id) else actions.onBook(u.id) },
                            containerColor = if (booked) colors.primaryContainer else colors.secondaryContainer,
                            contentColor = if (booked) colors.onPrimaryContainer else colors.onSecondaryContainer,
                            icon = if (booked) TendIcons.Check else null,
                        )
                    } else {
                        val done = u.id in state.upkeepDone
                        TickRing(
                            done = done,
                            ringColor = colors.outline,
                            fillColor = colors.primary,
                            tickColor = colors.onPrimary,
                            modifier = Modifier
                                .clip(CircleShape)
                                .toggleable(done, role = Role.Checkbox) { actions.onUpkeepDone(u.id) }
                                .semantics { contentDescription = "Mark ${u.name.lowercase()} done"; stateDescription = if (done) "Done" else "Not done" },
                        )
                    }
                }
                AnimatedVisibility(state.bookingFor == u.id, enter = expandVertically(TendMotion.spatial()) + fadeIn(TendMotion.effects()), exit = shrinkVertically(TendMotion.spatial()) + fadeOut(TendMotion.fastEffects())) {
                    DayChoice(plan.nextMonday, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) { actions.onBookDay(u.id, it) }
                }
            }
        }
        if (waiting > 0) {
            if (plan.upkeep.isNotEmpty()) GroupedDivider()
            com.norgrove.tend.design.components.GroupedRow("${Copy.countOf(waiting, "thought")} to sort", onClick = actions.onSort)
        }
    }
}

/** Next week's days, Monday to Sunday, as chips. */
@Composable
private fun DayChoice(nextMonday: LocalDate, modifier: Modifier = Modifier, onPick: (LocalDate) -> Unit) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(TendSpacing.group), verticalArrangement = Arrangement.spacedBy(TendSpacing.group)) {
        (0L..6L).map { nextMonday.plusDays(it) }.forEach { d ->
            TendChip(d.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.UK), selected = false, onClick = { onPick(d) })
        }
    }
}

@Composable
private fun Sorting(plan: SennightPlan, state: SennightState, actions: SennightActions) {
    val colors = MaterialTheme.colorScheme
    StepTitle("Sort your thoughts")
    if (state.asking) Text("Asking Claude…", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
    state.aiLine?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant) }
    val left = plan.thoughts.filter { it.id !in state.sorted }
    if (left.isEmpty()) {
        Text("All sorted.", style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
    }
    left.forEach { t ->
        val shape = RoundedCornerShape(TendRadius.cornerExtraLarge)
        Column(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Tend.surfaces.rowToDo)
                .grain()
                .border(1.dp, Tend.surfaces.rowToDoEdge, shape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(TendSpacing.card),
        ) {
            if (t.imagePath != null || t.url != null) {
                com.norgrove.tend.thoughts.ThoughtCard(t.copy(text = ""), onClick = null)
            }
            if (t.text.isNotBlank()) Text(t.text, style = MaterialTheme.typography.headlineSmall, color = colors.onSurface)
            state.suggestions[t.id]?.let { sug -> Suggestion(sug) { actions.onUseSuggestion(t, sug) } }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(TendSpacing.group), verticalArrangement = Arrangement.spacedBy(TendSpacing.group)) {
                val open = state.choosingFor == t.id
                TendChip("Give it a day", selected = open && state.choosing == "day", onClick = { actions.onChoose(t.id, "day") })
                TendChip("Make it upkeep", selected = open && state.choosing == "upkeep", onClick = { actions.onChoose(t.id, "upkeep") })
                TendChip("Make it a project", selected = false, onClick = { actions.onMakeProject(t) })
                TendChip("It's a season", selected = false, onClick = { actions.onMakeSeason(t) })
                TendChip("Keep", selected = false, onClick = { actions.onKeepThought(t) })
                TendChip("Next week", selected = false, onClick = { actions.onKeep(t) })
                TendChip(Copy.CLEAR, selected = false, onClick = { actions.onClear(t) })
            }
            AnimatedVisibility(state.choosingFor == t.id && state.choosing != null, enter = expandVertically(TendMotion.spatial()) + fadeIn(TendMotion.effects()), exit = shrinkVertically(TendMotion.spatial()) + fadeOut(TendMotion.fastEffects())) {
                if (state.choosing == "day") {
                    DayChoice(plan.nextMonday) { actions.onDay(t, it) }
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(TendSpacing.group), verticalArrangement = Arrangement.spacedBy(TendSpacing.group)) {
                        listOf(7, 14, 28, 42).forEach { d -> TendChip(Upkeep.interval(d), selected = false, onClick = { actions.onUpkeep(t, d) }) }
                    }
                }
            }
        }
    }
}

/** Each active project's next step, to give a day; resting projects get a monthly check-in. */
@Composable
private fun ProjectsStep(plan: SennightPlan, state: SennightState, actions: SennightActions) {
    val colors = MaterialTheme.colorScheme
    StepTitle(plan.projectSteps.singleOrNull()?.projectName ?: if (plan.projectSteps.isEmpty()) "Resting projects" else "Projects")
    plan.projectSteps.forEach { ps ->
        val planned = state.plannedSteps[ps.step.id]
        val done = ps.step.id in state.doneSteps
        when {
            done -> Text("${ps.step.text}: done.", style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
            planned != null -> Text("${ps.step.text}: ${Copy.weekday(planned.dayOfWeek)}.", style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
            else -> Column(verticalArrangement = Arrangement.spacedBy(TendSpacing.group)) {
                com.norgrove.tend.projects.NextStepCard(
                    ps.step,
                    onDone = { actions.onChooseStep(ps.step.id) },
                    onWaiting = { actions.onStepDone(ps.step) },
                    label = if (plan.projectSteps.size > 1) "${ps.projectName} · next step" else "Next step",
                    primary = "Pick a day",
                    secondary = "Already done",
                )
                AnimatedVisibility(state.choosingStep == ps.step.id, enter = expandVertically(TendMotion.spatial()) + fadeIn(TendMotion.effects()), exit = shrinkVertically(TendMotion.spatial()) + fadeOut(TendMotion.fastEffects())) {
                    DayChoice(plan.nextMonday) { actions.onPlanStep(ps.step, it) }
                }
            }
        }
    }
    plan.resting.forEach { (id, name) ->
        val shape = RoundedCornerShape(TendRadius.cornerExtraLarge)
        Column(
            Modifier.fillMaxWidth().clip(shape).background(colors.surfaceContainerHigh).border(1.dp, colors.outlineVariant, shape).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(TendSpacing.group),
        ) {
            Text("$name is resting", style = MaterialTheme.typography.headlineSmall, color = colors.onSurface)
            if (id in state.pickedUp) {
                Text("Back on the go.", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            } else {
                Text("Nothing to do this month.", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                TendOutlinedButton("Pick it back up", { actions.onPickBackUp(id) })
            }
        }
    }
}

/** Anything coming up: seasons starting soon, a monthly "still on?" for maybes, and adding one. */
@Composable
private fun AheadStep(plan: SennightPlan, state: SennightState, actions: SennightActions) {
    val colors = MaterialTheme.colorScheme
    StepTitle("Anything coming up?")
    plan.comingUp?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant) }
    plan.seasonChecks.forEach { c ->
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(TendRadius.cornerExtraLarge)).background(colors.primaryContainer).grain().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(TendSpacing.card),
        ) {
            Text(c.question, style = MaterialTheme.typography.headlineSmall, color = colors.onPrimaryContainer)
            if (c.id in state.stillOn) {
                Text("Good to know.", style = MaterialTheme.typography.bodyMedium, color = colors.onPrimaryContainer)
            } else {
                com.norgrove.tend.projects.ButtonPair(
                    { m -> TendButton("Yes, still on", { actions.onStillOn(c.id) }, m) },
                    { m -> TendOutlinedButton("Move it", { actions.onSeason(c.id, null) }, m, contentColor = colors.onPrimaryContainer) },
                )
            }
        }
    }
    TendOutlinedButton("Add something coming up", { actions.onSeason(0L, null) }, icon = TendIcons.Plus, contentColor = colors.primary)
}

/** "A thought from Claude": one observation and one suggestion, kept only if Jake wants it. */
@Composable
private fun ReflectionCard(state: SennightState, actions: SennightActions) {
    val colors = MaterialTheme.colorScheme
    val r = state.reflection
    when {
        r != null -> Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(TendRadius.cornerExtraLarge)).background(colors.secondaryContainer).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(TendSpacing.group),
        ) {
            Text("A thought from Claude", style = MaterialTheme.typography.labelMedium, color = colors.onSecondaryContainer)
            Text(r.observation, style = MaterialTheme.typography.bodyLarge, color = colors.onSecondaryContainer)
            Text(r.suggestion, style = MaterialTheme.typography.bodyLarge, color = colors.onSecondaryContainer)
            if (state.reflectionKept) {
                Text("Kept with this week.", style = MaterialTheme.typography.bodyMedium, color = colors.onSecondaryContainer)
            } else {
                TendOutlinedButton("Keep it", actions.onKeepReflection, contentColor = colors.onSecondaryContainer)
            }
        }
        state.asking -> Text("Asking Claude…", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        else -> {
            state.aiLine?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant) }
            TendOutlinedButton("A thought from Claude", actions.onReflect, contentColor = colors.primary)
        }
    }
}

/** Claude's suggestion for one thought, with one tap to take it. */
@Composable
private fun Suggestion(s: com.norgrove.tend.ai.SortSuggestion, onUse: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val what = when (s.choice) {
        "day" -> s.day.ifBlank { "A day next week" }
        "upkeep" -> Upkeep.interval((s.everyWeeks.coerceIn(1, 52)) * 7)
        "project" -> "A project"
        "season" -> "A season"
        "clear" -> Copy.CLEAR
        else -> "Next week"
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(TendRadius.cornerLarge)).background(colors.secondaryContainer).padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Claude suggests: $what", style = MaterialTheme.typography.labelLarge, color = colors.onSecondaryContainer)
            if (s.why.isNotBlank()) Text(s.why, style = MaterialTheme.typography.bodyMedium, color = colors.onSecondaryContainer)
        }
        androidx.compose.material3.TextButton(onClick = onUse) { Text("Use it") }
    }
}

@Composable
private fun NextWeek(plan: SennightPlan, state: SennightState, actions: SennightActions) {
    val colors = MaterialTheme.colorScheme
    StepTitle("Next week")
    plan.planned.forEach { a ->
        Column(verticalArrangement = Arrangement.spacedBy(TendSpacing.group)) {
            Text("${a.name} days", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
            DayPicker(state.days[a.anchorId].orEmpty(), { d -> actions.onToggleDay(a.anchorId, d) })
        }
    }
    val shape = RoundedCornerShape(TendRadius.cornerExtraLarge)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Tend.surfaces.rowToDo)
            .grain()
            .border(1.dp, Tend.surfaces.rowToDoEdge, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(TendSpacing.group),
    ) {
        Text("Wake time on home days", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Stepper(TendIcons.Minus, "15 minutes earlier", actions.onEarlier)
            Text(
                Copy.time(state.wake),
                style = MaterialTheme.typography.headlineLarge,
                color = colors.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).semantics { contentDescription = "Wake time ${Copy.time(state.wake)}" },
            )
            Stepper(TendIcons.Plus, "15 minutes later", actions.onLater)
        }
        // Why Tend proposed this time. If Jake moves it himself, the watch still needs telling.
        val reason = if (state.wake == plan.wake.proposed) plan.wake.reason
        else if (state.wake == plan.currentWake) "This stays at ${Copy.time(state.wake)}."
        else "Up at ${Copy.time(state.wake)} on home days. Set it on your watch tonight."
        Text(reason, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
    }
}

@Composable
private fun Stepper(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.size(48.dp).clip(CircleShape).background(colors.secondaryContainer).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = colors.onSecondaryContainer)
    }
}

@Composable
private fun Sorted(line: String, onShare: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column {
        Spacer(Modifier.height(24.dp))
        Flower(size = 80.dp, bloom = true)
        Spacer(Modifier.height(TendSpacing.card))
        SerifTitle("Week sorted.", style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(8.dp))
        Text(line, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
        Spacer(Modifier.height(TendSpacing.card))
        TendOutlinedButton("Talk it through with Claude", onShare, icon = TendIcons.Share, contentColor = colors.primary)
    }
}

/** One kept thought from a while ago, at most once a month: keep it, or let it go. */
@Composable
private fun ComesBack(t: Thought, chosen: String?, actions: SennightActions) {
    val colors = MaterialTheme.colorScheme
    StepTitle("Still worth keeping?")
    com.norgrove.tend.thoughts.ThoughtCard(t, onClick = null)
    if (chosen != null) {
        Text("$chosen.", style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(TendSpacing.group)) {
            com.norgrove.tend.design.components.TendButton(
                "Keep it",
                actions.onKeepAgain,
                modifier = Modifier.weight(1f),
                containerColor = colors.secondaryContainer,
                contentColor = colors.onSecondaryContainer,
            )
            androidx.compose.material3.TextButton(onClick = actions.onLetGoAgain, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                Text("Let it go", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
