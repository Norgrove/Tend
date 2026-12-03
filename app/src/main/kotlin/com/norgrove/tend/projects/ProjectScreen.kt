package com.norgrove.tend.projects

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.norgrove.tend.data.TendRepository
import com.norgrove.tend.data.db.Step
import com.norgrove.tend.data.toSpec
import com.norgrove.tend.design.Tend
import com.norgrove.tend.design.TendIcons
import com.norgrove.tend.design.components.SerifTitle
import com.norgrove.tend.design.components.TendButton
import com.norgrove.tend.design.components.TendChip
import com.norgrove.tend.design.components.TendIconButton
import com.norgrove.tend.design.components.TendOutlinedButton
import com.norgrove.tend.design.components.TendPage
import com.norgrove.tend.design.components.TendTextField
import com.norgrove.tend.design.grain
import com.norgrove.tend.design.rememberTendHaptics
import com.norgrove.tend.design.tokens.TendRadius
import com.norgrove.tend.design.tokens.TendSpacing
import com.norgrove.tend.rules.ProjectState
import com.norgrove.tend.rules.Projects
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class ProjectViewModel @Inject constructor(
    private val repo: TendRepository,
    private val clock: Clock,
    private val ai: com.norgrove.tend.ai.AiJobs,
    private val claude: com.norgrove.tend.ai.ClaudeKey,
) : ViewModel() {
    val claudeOn: Boolean get() = claude.on.value
    var recheck: com.norgrove.tend.ai.Recheck? by mutableStateOf(null)
        private set
    var checking by mutableStateOf(false)
        private set
    var aiLine: String? by mutableStateOf(null)
        private set

    /** Claude looks again at a step's fact; the answer is shown, and saved only if Jake takes it. */
    fun lookAgain(step: Step) {
        checking = true
        aiLine = null
        viewModelScope.launch {
            try {
                recheck = ai.recheck(step.text, step.hint, step.source, step.checkedOn)
            } catch (e: com.norgrove.tend.ai.AiProblem) {
                aiLine = e.kind.line
            } finally {
                checking = false
            }
        }
    }

    fun takeRecheck(step: Step) {
        val r = recheck ?: return
        viewModelScope.launch {
            repo.stepSource(step.id, r.source.ifBlank { step.source }, repo.today(), r.hint.ifBlank { step.hint })
            recheck = null
        }
    }
    private var id = 0L
    var ui: StateFlow<ProjectUi?> = kotlinx.coroutines.flow.MutableStateFlow(null)
        private set

    /** Thoughts kept for this project: its moodboard. */
    var thoughts: StateFlow<List<com.norgrove.tend.data.db.Thought>> = kotlinx.coroutines.flow.MutableStateFlow(emptyList())
        private set
    val nextText = TextFieldState()
    val waitingText = TextFieldState()

    fun load(projectId: Long) {
        if (id == projectId) return
        id = projectId
        ui = repo.snapshot().map { ProjectsBuilder.project(it, projectId, LocalDate.now(clock)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
        thoughts = repo.galleryThoughtsFor(projectId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    }

    private suspend fun project() = repo.snapshot().first().projects.first { it.id == id }

    fun done(step: Step) = viewModelScope.launch { repo.stepDone(step, true) }

    fun addNext() {
        val t = nextText.text.toString().trim()
        if (t.isEmpty()) return
        viewModelScope.launch { repo.addStep(id, t); nextText.clearText() }
    }

    fun wait(nudge: LocalDate) {
        val t = waitingText.text.toString().trim().ifEmpty { return }
        viewModelScope.launch {
            repo.saveProject(project().copy(state = ProjectState.WAITING, waitingOn = t, waitingSince = repo.today(), nudgeOn = nudge))
            waitingText.clearText()
        }
    }

    fun arrived() = viewModelScope.launch {
        repo.saveProject(project().copy(state = ProjectState.ACTIVE, waitingOn = null, waitingSince = null, nudgeOn = null))
    }

    fun nudgeLater() = viewModelScope.launch {
        val p = project()
        repo.saveProject(p.copy(nudgeOn = (p.nudgeOn ?: repo.today()).plusWeeks(1)))
    }

    fun setState(state: ProjectState) = viewModelScope.launch { repo.saveProject(project().copy(state = state)) }

    /** Whether starting this one would make a third on the go. */
    suspend fun wouldCrowd(): Boolean = Projects.needsLimitPrompt(repo.snapshot().first().projects.map { it.toSpec() }.filter { it.id != id })

    fun today(): LocalDate = repo.today()
}

/** The project screen: target, name and why, then the one next step, the shape of it, and the plan for hard days. */
@Composable
fun ProjectRoute(projectId: Long, onBack: () -> Unit, onThought: (Long) -> Unit = {}, vm: ProjectViewModel = hiltViewModel()) {
    vm.load(projectId)
    val ui by vm.ui.collectAsStateWithLifecycle()
    val thoughts by vm.thoughts.collectAsStateWithLifecycle()
    val haptics = rememberTendHaptics()
    var limitFor by remember { mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val p = ui ?: return
    ProjectContent(
        recheck = RecheckUi(vm.claudeOn, vm.checking, vm.recheck, vm.aiLine),
        ui = p,
        nextText = vm.nextText,
        waitingText = vm.waitingText,
        today = vm.today(),
        thoughts = thoughts,
        actions = ProjectActions(
            onBack = onBack,
            onThought = onThought,
            onDone = { haptics.confirm(); vm.done(it) },
            onAddNext = { haptics.toggleOn(); vm.addNext() },
            onWait = { haptics.toggleOn(); vm.wait(it) },
            onArrived = { haptics.confirm(); vm.arrived() },
            onNudge = { haptics.lightTick(); vm.nudgeLater() },
            onLookAgain = { vm.lookAgain(it) },
            onTakeRecheck = { haptics.confirm(); vm.takeRecheck(it) },
            onState = { s ->
                if (s == ProjectState.ACTIVE) {
                    scope.launch { if (vm.wouldCrowd()) limitFor = true else vm.setState(ProjectState.ACTIVE) }
                } else {
                    vm.setState(s)
                }
            },
        ),
    )
    if (limitFor) {
        LimitPrompt(
            onUpNext = { limitFor = false; vm.setState(ProjectState.UP_NEXT) },
            onAnyway = { limitFor = false; vm.setState(ProjectState.ACTIVE) },
            onDismiss = { limitFor = false },
        )
    }
}

/** Claude's recheck of the next step's fact, when Claude is on. */
data class RecheckUi(
    val claudeOn: Boolean = false,
    val checking: Boolean = false,
    val result: com.norgrove.tend.ai.Recheck? = null,
    val aiLine: String? = null,
)

data class ProjectActions(
    val onLookAgain: (Step) -> Unit = {},
    val onTakeRecheck: (Step) -> Unit = {},
    val onBack: () -> Unit = {},
    val onDone: (Step) -> Unit = {},
    val onAddNext: () -> Unit = {},
    val onWait: (LocalDate) -> Unit = {},
    val onArrived: () -> Unit = {},
    val onNudge: () -> Unit = {},
    val onState: (ProjectState) -> Unit = {},
    val onThought: (Long) -> Unit = {},
)

@Composable
fun ProjectContent(
    ui: ProjectUi,
    nextText: TextFieldState,
    waitingText: TextFieldState,
    today: LocalDate,
    actions: ProjectActions,
    startWaiting: Boolean = false,
    recheck: RecheckUi = RecheckUi(),
    thoughts: List<com.norgrove.tend.data.db.Thought> = emptyList(),
) {
    val colors = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    var waiting by remember { mutableStateOf(startWaiting) }
    TendPage {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                .imePadding()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = TendSpacing.screenMargin, end = TendSpacing.screenMargin, top = 8.dp, bottom = 24.dp),
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 0.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.padding(start = 0.dp)) { TendIconButton(TendIcons.Back, "Back", actions.onBack, tint = colors.onSurface) }
                Spacer(Modifier.weight(1f))
                Box {
                    TendIconButton(TendIcons.More, "Project options", { menu = true })
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = Tend.surfaces.sheet) {
                        val options = buildList {
                            if (ui.state == ProjectState.ACTIVE || ui.state == ProjectState.WAITING) add("Rest for now" to ProjectState.RESTING)
                            if (ui.state != ProjectState.ACTIVE && ui.state != ProjectState.WAITING) add("Start it" to ProjectState.ACTIVE)
                            if (ui.state != ProjectState.UP_NEXT && ui.state != ProjectState.DONE) add("Put in Up next" to ProjectState.UP_NEXT)
                            if (ui.state != ProjectState.DONE) add("Mark it finished" to ProjectState.DONE)
                        }
                        options.forEach { (label, s) -> DropdownMenuItem(text = { Text(label) }, onClick = { menu = false; actions.onState(s) }) }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            ui.label?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant) }
            Spacer(Modifier.height(4.dp))
            SerifTitle(ui.name, style = MaterialTheme.typography.headlineMedium)
            if (ui.why.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(ui.why, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            Spacer(Modifier.height(TendSpacing.screenTop))
            when {
                ui.state == ProjectState.WAITING -> WaitingCard(ui, actions)
                ui.state != ProjectState.ACTIVE -> StateCard(ui, actions)
                waiting -> WaitingForm(waitingText, today, onCancel = { waiting = false }) { actions.onWait(it); waiting = false }
                ui.next != null -> {
                    NextStepCard(ui.next, onDone = { actions.onDone(ui.next) }, onWaiting = { waiting = true })
                    SourceRow(ui.next, today, recheck, actions)
                }
                else -> WhatsNext(nextText, actions.onAddNext)
            }
            ui.timeline?.let {
                Heading("The shape of it")
                TimelineCard(it)
            }
            if (ui.done.isNotEmpty()) {
                Heading("Done so far")
                val shape = RoundedCornerShape(TendRadius.cornerLargeIncreased)
                Column(
                    Modifier.fillMaxWidth().clip(shape).background(Tend.surfaces.rowToDo).grain().border(1.dp, Tend.surfaces.rowToDoEdge, shape)
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    ui.done.forEach { (text, date) ->
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.size(24.dp).clip(CircleShape).background(colors.primary), contentAlignment = Alignment.Center) {
                                Icon(TendIcons.Check, null, Modifier.size(16.dp), tint = colors.onPrimary)
                            }
                            Text(text, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface, modifier = Modifier.weight(1f))
                            Text(date, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        }
                    }
                }
            }
            // Its moodboard: thoughts kept for this project. Hidden when there are none.
            if (thoughts.isNotEmpty()) {
                Heading("Thoughts")
                com.norgrove.tend.thoughts.ThoughtsRow(thoughts, onOpen = actions.onThought)
            }
            if (ui.ifHard.isNotBlank()) {
                Spacer(Modifier.height(TendSpacing.section))
                IfHardCard(ui.ifHard)
            }
        }
    }
}

@Composable
private fun Heading(text: String) {
    Spacer(Modifier.height(TendSpacing.section))
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(start = TendSpacing.inset).semantics { heading() })
    Spacer(Modifier.height(TendSpacing.group))
}

@Composable
fun NextStepCard(step: Step, onDone: () -> Unit, onWaiting: () -> Unit, label: String = "Next step", secondary: String = "Waiting on it", primary: String = "Done") {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(TendRadius.cornerExtraLarge))
            .background(colors.primaryContainer)
            .grain()
            .semantics(mergeDescendants = false) { liveRegion = LiveRegionMode.Polite }
            .padding(16.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = colors.onPrimaryContainer)
        Spacer(Modifier.height(4.dp))
        Text(step.text, style = MaterialTheme.typography.headlineSmall, color = colors.onPrimaryContainer)
        if (step.hint.isNotBlank()) Text(step.hint, style = MaterialTheme.typography.bodyMedium, color = colors.onPrimaryContainer)
        Spacer(Modifier.height(TendSpacing.card))
        ButtonPair(
            { m -> TendButton(primary, onDone, m, icon = if (primary == "Done") TendIcons.Check else null) },
            { m -> TendOutlinedButton(secondary, onWaiting, m, contentColor = colors.onPrimaryContainer) },
        )
    }
}

/**
 * Where the next step's fact came from and when it was checked, shown without AI. Over a month
 * old, with Claude on, it offers to look again; the answer is saved only if taken.
 */
@Composable
private fun SourceRow(step: Step, today: LocalDate, recheck: RecheckUi, actions: ProjectActions) {
    if (step.source.isBlank()) return
    val colors = MaterialTheme.colorScheme
    val line = sourceLine(step.source, step.checkedOn?.toString().orEmpty()) ?: return
    val stale = step.checkedOn?.isBefore(today.minusDays(30)) ?: true
    Column(Modifier.padding(start = 16.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(line, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        val r = recheck.result
        when {
            r != null -> {
                Text(if (r.stillRight) "Still right, says Claude." else "This may have changed: ${r.hint}", style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
                androidx.compose.material3.TextButton(onClick = { actions.onTakeRecheck(step) }) { Text(if (r.stillRight) "Mark as checked today" else "Use this") }
            }
            recheck.checking -> Text("Claude's looking again…", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            recheck.claudeOn && stale -> {
                recheck.aiLine?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant) }
                androidx.compose.material3.TextButton(onClick = { actions.onLookAgain(step) }) { Text("Look again") }
            }
        }
    }
}

@Composable
private fun WhatsNext(text: TextFieldState, onAdd: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(TendRadius.cornerExtraLarge)).background(colors.primaryContainer).grain().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(TendSpacing.card),
    ) {
        Text("What's next?", style = MaterialTheme.typography.headlineSmall, color = colors.onPrimaryContainer)
        TendTextField("The next small step", text, placeholder = "Book your theory test", imeAction = ImeAction.Done)
        TendButton("Add step", onAdd, enabled = text.text.isNotBlank())
    }
}

@Composable
private fun WaitingForm(text: TextFieldState, today: LocalDate, onCancel: () -> Unit, onWait: (LocalDate) -> Unit) {
    val colors = MaterialTheme.colorScheme
    var weeks by remember { mutableStateOf(2L) }
    val shape = RoundedCornerShape(TendRadius.cornerExtraLarge)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(colors.surfaceContainerHigh).border(1.dp, colors.outlineVariant, shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(TendSpacing.card),
    ) {
        TendTextField("Waiting on", text, placeholder = "Your provisional licence", imeAction = ImeAction.Done)
        Column(verticalArrangement = Arrangement.spacedBy(TendSpacing.group)) {
            Text("Nudge me", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(TendSpacing.group)) {
                listOf(1L to "In a week", 2L to "In two weeks", 4L to "In a month").forEach { (w, l) -> TendChip(l, weeks == w, { weeks = w }) }
            }
        }
        ButtonPair(
            { m -> TendButton("Wait on it", { onWait(today.plusWeeks(weeks)) }, m, enabled = text.text.isNotBlank()) },
            { m -> TendOutlinedButton("Cancel", onCancel, m) },
        )
    }
}

@Composable
private fun WaitingCard(ui: ProjectUi, actions: ProjectActions) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(TendRadius.cornerExtraLarge)
    Column(Modifier.fillMaxWidth().clip(shape).background(colors.surfaceContainerHigh).border(1.dp, colors.outlineVariant, shape).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(TendIcons.Timer, null, Modifier.size(14.dp), tint = colors.onSurfaceVariant)
            Text("Waiting on", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        }
        Spacer(Modifier.height(4.dp))
        Text(ui.waitingOn.orEmpty().replaceFirstChar(Char::uppercase), style = MaterialTheme.typography.headlineSmall, color = colors.onSurface)
        ui.waitingLine?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant) }
        Spacer(Modifier.height(TendSpacing.card))
        ButtonPair(
            { m -> TendButton("It's arrived", actions.onArrived, m) },
            { m -> TendOutlinedButton(ui.nudgeLabel ?: "Nudge me", actions.onNudge, m) },
        )
    }
}

@Composable
private fun StateCard(ui: ProjectUi, actions: ProjectActions) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(TendRadius.cornerExtraLarge)
    val (label, title, button) = when (ui.state) {
        ProjectState.RESTING -> Triple("Resting", ui.stateLine.orEmpty(), "Pick it back up")
        ProjectState.DONE -> Triple("Done", ui.stateLine.orEmpty(), null)
        else -> Triple("Up next", ui.stateLine.orEmpty(), "Start it")
    }
    Column(Modifier.fillMaxWidth().clip(shape).background(colors.surfaceContainerHigh).border(1.dp, colors.outlineVariant, shape).padding(16.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, color = colors.onSurface)
        ui.next?.let { Text("Next: ${it.text.replaceFirstChar(Char::lowercase)}", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant) }
        button?.let {
            Spacer(Modifier.height(TendSpacing.card))
            TendOutlinedButton(it, { actions.onState(ProjectState.ACTIVE) })
        }
    }
}

@Composable
fun IfHardCard(text: String) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(TendRadius.cornerLarge)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Tend.surfaces.rowToDo).grain().border(1.dp, Tend.surfaces.rowToDoEdge, shape).padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(TendIcons.Heart, null, Modifier.size(20.dp), tint = colors.tertiary)
        Column {
            Text("If it gets hard", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
        }
    }
}

/**
 * A main button and a quieter one side by side, as in the renders. With large text they stack,
 * full width, so neither label breaks.
 */
@Composable
fun ButtonPair(primary: @Composable (Modifier) -> Unit, secondary: @Composable (Modifier) -> Unit) {
    if (androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.5f) {
        Column(verticalArrangement = Arrangement.spacedBy(TendSpacing.group)) {
            primary(Modifier.fillMaxWidth())
            secondary(Modifier.fillMaxWidth())
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(TendSpacing.group)) {
            primary(Modifier.weight(1f))
            secondary(Modifier)
        }
    }
}

/** A third on the go: a kind nudge to rest one first, never a block. */
@Composable
fun LimitPrompt(onUpNext: () -> Unit, onAnyway: () -> Unit, onDismiss: () -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("Two on the go already", style = MaterialTheme.typography.headlineSmall) },
        text = { Text("A third can spread things thin. Keep this one in Up next, or rest one of the others first.", style = MaterialTheme.typography.bodyMedium) },
        confirmButton = { androidx.compose.material3.TextButton(onClick = onUpNext) { Text("Keep it in Up next") } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onAnyway) { Text("Start it anyway") } },
    )
}
