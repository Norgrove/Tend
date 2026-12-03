package com.norgrove.tend.projects

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.norgrove.tend.data.TendRepository
import com.norgrove.tend.design.TendIcons
import com.norgrove.tend.design.components.GroupedDivider
import com.norgrove.tend.design.components.GroupedList
import com.norgrove.tend.design.components.GroupedRow
import com.norgrove.tend.design.components.Overline
import com.norgrove.tend.design.components.SerifTitle
import com.norgrove.tend.design.components.TendButton
import com.norgrove.tend.design.grain
import com.norgrove.tend.design.tokens.TendRadius
import com.norgrove.tend.design.tokens.TendSpacing
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class ProjectsViewModel @Inject constructor(repo: TendRepository, clock: Clock) : ViewModel() {
    val ui: StateFlow<ProjectsTabUi?> = repo.snapshot().map { ProjectsBuilder.tab(it, LocalDate.now(clock)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The newest kept thoughts, for the quiet row at the bottom. */
    val thoughts: StateFlow<List<com.norgrove.tend.data.db.Thought>> = repo.galleryThoughts().map { it.take(3) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

data class ProjectsActions(
    val onNew: () -> Unit = {},
    val onOpen: (Long) -> Unit = {},
    val onSeason: (Long) -> Unit = {},
    /** Opens Thoughts, with that thought open, or the grid for 0. */
    val onThoughts: (Long) -> Unit = {},
)

@Composable
fun ProjectsRoute(padding: PaddingValues, actions: ProjectsActions, vm: ProjectsViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val thoughts by vm.thoughts.collectAsStateWithLifecycle()
    ui?.let { ProjectsContent(it, padding, actions, thoughts) }
}

/** Projects: what's on the go, what's up next, and the seasons ahead. Empty sections are hidden. */
@Composable
fun ProjectsContent(
    ui: ProjectsTabUi,
    padding: PaddingValues,
    actions: ProjectsActions = ProjectsActions(),
    thoughts: List<com.norgrove.tend.data.db.Thought> = emptyList(),
) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize().padding(padding)) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = TendSpacing.screenMargin, end = TendSpacing.screenMargin, top = TendSpacing.screenTop, bottom = TendSpacing.section),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Overline(ui.onTheGo ?: " ")
                    Spacer(Modifier.height(4.dp))
                    SerifTitle("Projects")
                }
                TextButton(onClick = actions.onNew, modifier = Modifier.offset(x = 12.dp, y = (-12).dp).semantics { contentDescription = "New project" }) {
                    Icon(TendIcons.Plus, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New", style = MaterialTheme.typography.labelLarge)
                }
            }
            if (ui.cards.isEmpty() && ui.upNext.isEmpty()) {
                Spacer(Modifier.height(TendSpacing.screenTop))
                StartCard(actions.onNew)
            }
            ui.cards.forEach { c ->
                Spacer(Modifier.height(if (c == ui.cards.first()) TendSpacing.screenTop else TendSpacing.card))
                ProjectCard(c) { actions.onOpen(c.id) }
            }
            if (ui.upNext.isNotEmpty()) {
                Heading("Up next")
                Column(verticalArrangement = Arrangement.spacedBy(TendSpacing.group)) {
                    ui.upNext.forEach { (id, name) ->
                        GroupedList { GroupedRow(name, onClick = { actions.onOpen(id) }) }
                    }
                }
            }
            ui.ahead?.let {
                Heading("Ahead")
                TimelineCard(it)
                if (ui.seasons.isNotEmpty()) {
                    Spacer(Modifier.height(TendSpacing.group))
                    GroupedList {
                        ui.seasons.forEachIndexed { i, s ->
                            if (i > 0) GroupedDivider()
                            GroupedRow(s.name, detail = s.detail, onClick = { actions.onSeason(s.id) })
                        }
                    }
                }
            }
            if (ui.ahead == null) {
                Heading("Ahead")
                GroupedList { GroupedRow("Anything big coming up?", onClick = { actions.onSeason(0L) }) }
            } else {
                TextButton(onClick = { actions.onSeason(0L) }, modifier = Modifier.padding(top = 4.dp)) {
                    Icon(TendIcons.Plus, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add a season", style = MaterialTheme.typography.labelLarge)
                }
            }
            if (ui.finished.isNotEmpty()) {
                Heading("Done")
                GroupedList {
                    ui.finished.forEachIndexed { i, (id, name) ->
                        if (i > 0) GroupedDivider()
                        GroupedRow(name, onClick = { actions.onOpen(id) })
                    }
                }
            }
            // Kept thoughts: the newest three, quietly. Tapping the heading row opens them all.
            if (thoughts.isNotEmpty()) {
                Heading("Thoughts")
                com.norgrove.tend.thoughts.ThoughtsRow(thoughts, onOpen = actions.onThoughts)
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

/** An active project, as in the render: target, name, and the next step. */
@Composable
fun ProjectCard(c: ProjectCardUi, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val bg = if (c.waiting) colors.surfaceContainerHigh else colors.primaryContainer
    val fg = if (c.waiting) colors.onSurface else colors.onPrimaryContainer
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(TendRadius.cornerExtraLarge))
            .background(bg)
            .grain()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(16.dp),
    ) {
        c.label?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = fg) }
        Spacer(Modifier.height(4.dp))
        Text(c.name, style = MaterialTheme.typography.headlineSmall, color = fg)
        Spacer(Modifier.height(TendSpacing.card))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(c.line, style = MaterialTheme.typography.bodyMedium, color = fg, modifier = Modifier.weight(1f))
            Icon(TendIcons.Chevron, null, tint = fg)
        }
    }
}

@Composable
private fun StartCard(onNew: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(TendRadius.cornerExtraLarge)).background(colors.primaryContainer).grain().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(TendSpacing.card),
    ) {
        Text("Something you'd like to make happen?", style = MaterialTheme.typography.headlineSmall, color = colors.onPrimaryContainer)
        TendButton("Start a project", onNew)
    }
}
