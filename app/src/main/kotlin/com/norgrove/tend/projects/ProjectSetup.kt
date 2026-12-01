package com.norgrove.tend.projects

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.norgrove.tend.data.TendRepository
import com.norgrove.tend.data.TendSnapshot
import com.norgrove.tend.data.toSpec
import com.norgrove.tend.design.Tend
import com.norgrove.tend.design.TendIcons
import com.norgrove.tend.design.components.FlowFrame
import com.norgrove.tend.design.components.TendTextField
import com.norgrove.tend.design.grain
import com.norgrove.tend.design.rememberTendHaptics
import com.norgrove.tend.design.tokens.TendRadius
import com.norgrove.tend.design.tokens.TendSpacing
import com.norgrove.tend.rules.ProjectState
import com.norgrove.tend.rules.Projects
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/** Project setup: what, roughly when, the best bit, what might get in the way, the first step, then the plan. */
@HiltViewModel
class ProjectSetupViewModel @Inject constructor(private val repo: TendRepository) : ViewModel() {
    var snap: TendSnapshot? by mutableStateOf(null)
        private set
    var step by mutableStateOf(0)
    val name = TextFieldState()
    val why = TextFieldState()
    val firstStep = TextFieldState()
    val ifHard = TextFieldState()
    var whenIndex by mutableStateOf<Int?>(null)
    var obstacleIndex by mutableStateOf<Int?>(null)
    var crowded by mutableStateOf(false)
    val today: LocalDate get() = repo.today()

    init {
        viewModelScope.launch { repo.snapshot().first().let { if (snap == null) snap = it } }
    }

    /** For screenshots and previews: a known snapshot instead of the live one. */
    fun use(s: TendSnapshot) { snap = s }

    fun prefill(text: String?) {
        if (!text.isNullOrBlank() && name.text.isEmpty()) name.setTextAndPlaceCursorAtEnd(text)
    }

    val whens get() = Projects.whenChoices(today, snap?.seasonSpecs().orEmpty())
    val obstacles get() = snap?.let { ProjectsBuilder.obstacles(it, today) }.orEmpty()

    fun pickObstacle(i: Int) {
        obstacleIndex = i
        ifHard.setTextAndPlaceCursorAtEnd(obstacles[i].second)
    }

    val canGoOn: Boolean get() = when (step) {
        0 -> name.text.isNotBlank()
        4 -> firstStep.text.isNotBlank()
        else -> true
    }

    /** Starting a third active project asks first. */
    fun start(state: ProjectState, onDone: (Long) -> Unit) {
        val s = snap ?: return
        val p = ProjectsBuilder.newProject(
            name.text.toString(), why.text.toString(), whenIndex?.let { whens[it] },
            obstacleIndex?.let { obstacles[it].first }.orEmpty(), ifHard.text.toString(), today, state,
        )
        viewModelScope.launch {
            val id = repo.saveProject(p)
            repo.addStep(id, firstStep.text.toString())
            onDone(id)
        }
    }

    fun wouldCrowd(): Boolean = Projects.needsLimitPrompt(snap?.projects.orEmpty().map { it.toSpec() })
}

const val SETUP_STEPS = 6

@Composable
fun ProjectSetupRoute(prefill: String?, onClose: () -> Unit, onStarted: (Long) -> Unit, vm: ProjectSetupViewModel = hiltViewModel()) {
    if (vm.snap == null) return
    vm.prefill(prefill)
    val haptics = rememberTendHaptics()
    ProjectSetupContent(
        vm = vm,
        onBack = { if (vm.step == 0) onClose() else vm.step-- },
        onClose = onClose,
        onNext = {
            if (vm.step < SETUP_STEPS - 1) vm.step++
            else if (vm.wouldCrowd()) vm.crowded = true
            else { haptics.confirm(); vm.start(ProjectState.ACTIVE, onStarted) }
        },
    )
    if (vm.crowded) {
        LimitPrompt(
            onUpNext = { vm.crowded = false; vm.start(ProjectState.UP_NEXT, onStarted) },
            onAnyway = { vm.crowded = false; haptics.confirm(); vm.start(ProjectState.ACTIVE, onStarted) },
            onDismiss = { vm.crowded = false },
        )
    }
}

@Composable
fun ProjectSetupContent(vm: ProjectSetupViewModel, onBack: () -> Unit, onClose: () -> Unit, onNext: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    FlowFrame(
        step = vm.step,
        steps = SETUP_STEPS,
        buttonLabel = if (vm.step == SETUP_STEPS - 1) "Start project" else "Next",
        onButton = onNext,
        onBack = if (vm.step > 0) onBack else null,
        onClose = onClose,
        buttonEnabled = vm.canGoOn,
        progressLabel = "New project",
    ) {
        when (vm.step) {
            0 -> {
                Title("What do you want to make happen?")
                TendTextField("Project", vm.name, placeholder = "Learn to drive", imeAction = ImeAction.Done)
            }
            1 -> {
                Title("Roughly when by?")
                Choices(vm.whens.map { it.label }, vm.whenIndex) { vm.whenIndex = it }
            }
            2 -> {
                Title("Picture it done. What's the best bit?")
                TendTextField("In your words", vm.why, placeholder = "Being able to just go.", imeAction = ImeAction.Default, minLines = 2)
            }
            3 -> {
                Title("What's most likely to get in the way?")
                Text("Naming it now makes the plan stronger.", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                Choices(vm.obstacles.map { it.first }, vm.obstacleIndex) { vm.pickObstacle(it) }
            }
            4 -> {
                Title("What's the first small step?")
                TendTextField("First step", vm.firstStep, placeholder = "Check you have a provisional licence", imeAction = ImeAction.Done)
            }
            else -> {
                Title("Here's your plan")
                TendTextField("If it gets hard", vm.ifHard, placeholder = "If something gets in the way, I'll pick the next step back up at Sennight.", imeAction = ImeAction.Default, minLines = 2)
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(TendRadius.cornerExtraLarge)).background(colors.primaryContainer).grain().padding(16.dp),
                ) {
                    Text("Your first step", style = MaterialTheme.typography.labelMedium, color = colors.onPrimaryContainer)
                    Spacer(Modifier.height(4.dp))
                    Text(vm.firstStep.text.toString(), style = MaterialTheme.typography.headlineSmall, color = colors.onPrimaryContainer)
                }
            }
        }
    }
}

@Composable
private fun Title(text: String) {
    Text(text, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.semantics { heading() })
}

/** Large choice rows: white and outlined, the chosen one green with a tick. */
@Composable
fun Choices(labels: List<String>, selected: Int?, onPick: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(TendSpacing.group)) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            val shape = RoundedCornerShape(TendRadius.cornerMedium)
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(shape)
                    .background(if (on) colors.primaryContainer else Tend.surfaces.rowToDo)
                    .then(if (on) Modifier else Modifier.border(1.dp, colors.outlineVariant, shape))
                    .selectable(on, role = Role.RadioButton) { onPick(i) }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, style = MaterialTheme.typography.bodyLarge, color = if (on) colors.onPrimaryContainer else colors.onSurface, modifier = Modifier.weight(1f))
                if (on) Icon(TendIcons.Check, null, Modifier.size(20.dp), tint = colors.onPrimaryContainer)
            }
        }
    }
}
